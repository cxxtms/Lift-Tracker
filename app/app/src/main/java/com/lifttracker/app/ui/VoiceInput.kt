package com.lifttracker.app.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.lifttracker.app.LiftTrackerApp
import com.lifttracker.app.R
import com.lifttracker.app.l10n.str
import com.lifttracker.app.voice.VoiceCorrector
import com.lifttracker.app.voice.VoiceDictionary
import com.lifttracker.app.voice.VoiceEngine
import com.lifttracker.app.voice.VoiceListener
import com.lifttracker.app.voice.VoiceRequest
import com.lifttracker.app.voice.VoiceSettings
import com.lifttracker.app.voice.VoiceText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The activity a composable's context belongs to. */
internal fun Context.findActivity(): Activity? =
    generateSequence(this) { (it as? ContextWrapper)?.baseContext }.filterIsInstance<Activity>().firstOrNull()

/** The names of the user's exercises and routines for voice input to expect, most used first. */
val LocalVoiceLibrary = staticCompositionLocalOf<() -> List<String>> { { emptyList() } }

/** Dictation for one text field: listening state, what is heard so far, and the last note. */
@Stable
class VoiceInputState internal constructor(
    private val app: LiftTrackerApp,
    private val engine: VoiceEngine,
    private val scope: CoroutineScope,
    private val library: () -> List<String>,
    private val onText: (String) -> Unit,
) {
    private enum class Phase { IDLE, STARTING, LISTENING, FINISHING }

    private var phase by mutableStateOf(Phase.IDLE)
    /** From the tap that starts it until the text is in the field (or it stops). */
    val listening: Boolean get() = phase != Phase.IDLE
    /** Stopped listening; the last of it is being turned into text. */
    val finishing: Boolean get() = phase == Phase.FINISHING
    var partial by mutableStateOf("")
        private set
    var level by mutableFloatStateOf(0f)
        private set
    /** The fixes made or an error, until the next dictation. */
    var note by mutableStateOf<String?>(null)
        internal set
    var noteIsError by mutableStateOf(false)
        private set
    /** How it is being heard (e.g. it may go online), until the next dictation. */
    var notice by mutableStateOf<String?>(null)
        private set
    internal var askPermission: () -> Unit = {}
    internal var permanentlyDenied: () -> Boolean = { false }
    private var startJob: Job? = null
    private var finishJob: Job? = null
    private var corrector: Deferred<VoiceCorrector?>? = null
    /** Bumped by each start and stop: work for an older take must not touch this one. */
    private var generation = 0

    /** Tap: starts; tap while listening: finishes with what was heard; tap again: gives up. */
    fun toggle() {
        when (phase) {
            Phase.IDLE -> {
                val granted = !engine.needsMicrophone ||
                    ContextCompat.checkSelfPermission(app, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                // Cleared first, so that being refused again is said again.
                if (granted) start() else { note = null; askPermission() }
            }
            Phase.LISTENING -> { phase = Phase.FINISHING; engine.stop() }
            Phase.STARTING, Phase.FINISHING -> cancel()
        }
    }

    internal fun permissionResult(granted: Boolean) {
        when {
            granted -> start()
            permanentlyDenied() -> fail(str(R.string.voice_permission_off))
            else -> fail(str(R.string.voice_needs_permission))
        }
    }

    /** The app is out of sight: no more recording. What was heard so far still goes into the field. */
    internal fun leave() {
        when (phase) {
            Phase.LISTENING -> { phase = Phase.FINISHING; engine.stop() }
            Phase.STARTING -> cancel()
            Phase.IDLE, Phase.FINISHING -> Unit
        }
    }

    /** Stops without a result. */
    fun cancel() {
        generation++
        stopWork()
        engine.cancel()
        reset()
    }

    private fun stopWork() {
        startJob?.cancel()
        finishJob?.cancel()
        corrector?.cancel()
    }

    private fun reset() {
        phase = Phase.IDLE
        partial = ""
        level = 0f
    }

    private fun fail(message: String) {
        generation++
        stopWork()
        reset()
        note = message
        noteIsError = true
    }

    private fun start() {
        val take = ++generation
        stopWork()
        phase = Phase.STARTING
        partial = ""
        note = null
        noteIsError = false
        notice = null
        startJob = scope.launch {
            try {
                val settings = VoiceSettings.load(app)
                val names = library()
                val dictionary = withContext(Dispatchers.Default) { VoiceDictionary.of(settings, names) }
                if (take != generation) return@launch
                corrector = if (settings.autoCorrect && dictionary.terms.isNotEmpty()) scope.async(Dispatchers.Default) { runCatching { dictionary.corrector() }.getOrNull() } else null
                val request = VoiceRequest(settings.language.primaryTag(), settings.language.alsoTags(), dictionary.biasing)
                engine.start(request, listener)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                if (take != generation) return@launch
                engine.cancel()
                fail(str(R.string.voice_start_failed, e.message ?: e.javaClass.simpleName))
            }
        }
    }

    private val listener = object : VoiceListener {
        override fun onListening() { if (phase == Phase.STARTING) phase = Phase.LISTENING }
        override fun onLevel(level: Float) { if (phase != Phase.IDLE) this@VoiceInputState.level = level }
        override fun onPartial(text: String) { if (phase != Phase.IDLE) partial = text }
        override fun onNotice(message: String) { if (phase != Phase.IDLE) notice = message }
        override fun onError(message: String) { if (phase != Phase.IDLE) fail(message) }
        override fun onFinal(text: String) {
            if (phase == Phase.IDLE) return
            phase = Phase.FINISHING
            val fixer = corrector
            val take = generation
            finishJob = scope.launch {
                val result = try {
                    fixer?.await()?.let { c -> withContext(Dispatchers.Default) { c.correct(text) } }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    null
                }
                if (take != generation || phase == Phase.IDLE) return@launch
                reset()
                onText(result?.text ?: text)
                note = VoiceText.fixesNote(result?.fixes.orEmpty())
                noteIsError = false
            }
        }
    }
}

/** A [VoiceInputState] whose dictated text goes to [onText]; stops listening when it leaves the screen. */
@Composable
fun rememberVoiceInput(onText: (String) -> Unit): VoiceInputState {
    val context = LocalContext.current
    val app = context.applicationContext as LiftTrackerApp
    val scope = rememberCoroutineScope()
    val latest by rememberUpdatedState(onText)
    val library by rememberUpdatedState(LocalVoiceLibrary.current)
    val state = remember { VoiceInputState(app, app.newVoiceEngine(), scope, { library() }) { latest(it) } }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { state.permissionResult(it) }
    SideEffect {
        state.askPermission = { permission.launch(Manifest.permission.RECORD_AUDIO) }
        state.permanentlyDenied = {
            val activity = context.findActivity()
            activity != null && !androidx.core.app.ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.RECORD_AUDIO)
        }
    }
    DisposableEffect(state) { onDispose { state.cancel() } }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { state.leave() }
    // The fixes note fades a while after the text is in; errors stay until the next try.
    LaunchedEffect(state.note, state.listening) {
        if (state.note != null && !state.noteIsError && !state.listening) { delay(10_000); state.note = null }
    }
    return state
}

/** The microphone button: tap to dictate, tap again to finish. */
@Composable
fun MicButton(state: VoiceInputState, tag: String, enabled: Boolean = true) {
    val pulse by animateFloatAsState(if (state.listening) 1f + state.level * 0.35f else 1f, label = "mic_level")
    IconButton(
        onClick = state::toggle,
        enabled = enabled,
        modifier = Modifier.testTag(tag).semantics { contentDescription = str(if (state.listening) R.string.voice_stop_dictation else R.string.voice_dictate) },
    ) {
        if (state.listening) {
            Box(
                Modifier.size(34.dp).scale(pulse).background(MaterialTheme.colorScheme.errorContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) { AppIcons.Mic(Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onErrorContainer, filled = true) }
        } else {
            AppIcons.Mic()
        }
    }
}

/** What is being heard, or the last note, for under the text field. */
@Composable
fun VoiceStatus(state: VoiceInputState, tag: String) {
    val main = when {
        state.finishing -> state.partial.ifBlank { str(R.string.voice_transcribing) }
        state.listening -> state.partial.ifBlank { str(R.string.voice_listening) }
        else -> state.note
    }
    val text = listOfNotNull(main, state.notice).joinToString("\n").ifEmpty { return }
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = if (!state.listening && state.noteIsError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.testTag(tag).semantics { if (!state.listening) liveRegion = LiveRegionMode.Polite },
    )
}

/**
 * An [OutlinedTextField] for talking to the AI, with a microphone: dictated text is added at the
 * end, with mis-heard exercise names and lifting words fixed from the dictionary. [voiceTag] tags the microphone;
 * the status line below is tagged "<voiceTag>_status".
 */
@Composable
fun VoiceTextField(
    value: String,
    onValueChange: (String) -> Unit,
    voiceTag: String,
    modifier: Modifier = Modifier,
    label: (@Composable () -> Unit)? = null,
    placeholder: (@Composable () -> Unit)? = null,
    minLines: Int = 1,
    maxLines: Int = Int.MAX_VALUE,
    enabled: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
) {
    val current by rememberUpdatedState(value)
    val change by rememberUpdatedState(onValueChange)
    val voice = rememberVoiceInput { heard -> change(VoiceText.append(current, heard)) }
    LaunchedEffect(enabled) { if (!enabled) voice.cancel() }
    val showStatus = voice.listening || voice.note != null || voice.notice != null
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        label = label,
        placeholder = placeholder,
        minLines = minLines,
        maxLines = maxLines,
        keyboardOptions = keyboardOptions,
        trailingIcon = { MicButton(voice, voiceTag, enabled) },
        supportingText = if (showStatus) ({ VoiceStatus(voice, "${voiceTag}_status") }) else null,
    )
}
