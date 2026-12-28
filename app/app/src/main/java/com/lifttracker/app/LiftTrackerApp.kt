package com.lifttracker.app

import android.app.Application
import android.content.ComponentCallbacks2
import com.lifttracker.app.l10n.ExerciseNames
import com.lifttracker.app.l10n.L10n
import com.lifttracker.app.voice.ChoosingVoiceEngine
import com.lifttracker.app.voice.SpeechModels
import com.lifttracker.app.voice.SystemVoiceEngine
import com.lifttracker.app.voice.VoiceEngine
import com.lifttracker.app.voice.VoiceEngineChoice
import com.lifttracker.app.voice.VoiceSettings
import com.lifttracker.app.voice.XAsrModel
import com.lifttracker.app.voice.XAsrRuntime
import com.lifttracker.app.voice.XAsrVoiceEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.File

/** Holds what outlives a screen: the interface language and the offline speech model. */
class LiftTrackerApp : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        L10n.init(this)
        ExerciseNames.init(this)
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        // The speech model takes about 0.6 GB: not kept for a later dictation once the app is out of sight.
        @Suppress("DEPRECATION")
        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) XAsrRuntime.trim()
    }

    // ---- voice input ----

    private val defaultSpeechModels by lazy {
        SpeechModels(
            root = File(noBackupFilesDir, "speech"),
            downloads = File(noBackupFilesDir, "speech-download"),
            scope = appScope,
            onRemoved = { XAsrRuntime.releaseForRemoval() },
        )
    }
    @Volatile private var testSpeechModels: SpeechModels? = null
    @Volatile private var testVoiceEngine: (() -> VoiceEngine)? = null

    /** Downloads and holds the offline speech model. */
    val speechModels: SpeechModels get() = testSpeechModels ?: defaultSpeechModels

    /**
     * A new speech-to-text engine for one text field: the X-ASR model once it is downloaded (unless
     * the phone's recognizer is chosen in Settings › Voice Input), else the phone's recognizer.
     */
    fun newVoiceEngine(): VoiceEngine = testVoiceEngine?.invoke() ?: ChoosingVoiceEngine {
        if (VoiceSettings.load(this).engine == VoiceEngineChoice.XASR && XAsrModel.runsHere && speechModels.isInstalled()) {
            XAsrVoiceEngine(speechModels.dir)
        } else {
            SystemVoiceEngine(this)
        }
    }

    /** Instrumented tests download their own model into their own folder (null goes back to the real one). */
    fun useSpeechModelsForTests(models: SpeechModels?) { testSpeechModels = models }

    /** Instrumented tests speak through their own engine (null goes back to the phone's). */
    fun useVoiceEngineForTests(factory: (() -> VoiceEngine)?) { testVoiceEngine = factory }
}
