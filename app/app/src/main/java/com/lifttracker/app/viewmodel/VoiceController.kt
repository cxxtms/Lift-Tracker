package com.lifttracker.app.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.lifttracker.app.LiftTrackerApp
import com.lifttracker.app.R
import com.lifttracker.app.l10n.str
import com.lifttracker.app.voice.OfflineSpeech
import com.lifttracker.app.voice.SpeechModels
import com.lifttracker.app.voice.VoiceDictionary
import com.lifttracker.app.voice.VoiceLanguage
import com.lifttracker.app.voice.VoiceSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What the phone's own recognizer says about its offline languages. */
sealed class OfflineSpeechUi {
    data object Checking : OfflineSpeechUi()
    /** No on-device recognizer that reports languages (or Android 12 and older). */
    data object NotReported : OfflineSpeechUi()
    data class Known(val states: Map<String, OfflineSpeech.State>) : OfflineSpeechUi()
}

/** The Settings › Voice Input page: its preferences, the speech model and the words it knows. */
class VoiceController(private val scope: CoroutineScope, private val library: () -> List<String>) {
    private var app: LiftTrackerApp? = null

    var settings by mutableStateOf(VoiceSettings())
        private set
    /** How many words and names voice input knows; null while counting. */
    var dictionarySize by mutableStateOf<Int?>(null)
        private set
    var offlineSpeech by mutableStateOf<OfflineSpeechUi>(OfflineSpeechUi.Checking)
        private set
    /** An offline language of the phone's recognizer is being asked for or waited on. */
    var isDownloadingSpeech by mutableStateOf(false)
        private set
    var speechDownloadNote by mutableStateOf<String?>(null)
        private set
    private var dictionaryJob: Job? = null

    /** The offline model's download; null without an app (unit tests). */
    val models: SpeechModels? get() = app?.speechModels

    fun attach(app: LiftTrackerApp) {
        this.app = app
        settings = VoiceSettings.load(app)
    }

    /** Reads everything again, e.g. after a restored backup changed the settings. */
    fun refresh() {
        val app = app ?: return
        settings = VoiceSettings.load(app)
        refreshDictionary()
        refreshOfflineSpeech()
    }

    fun update(change: (VoiceSettings) -> VoiceSettings) {
        val next = change(settings)
        app?.let { VoiceSettings.save(it, next) }
        settings = next
        refreshDictionary()
    }

    private fun refreshDictionary() {
        dictionaryJob?.cancel()
        dictionaryJob = scope.launch {
            val chosen = settings
            val names = library()
            dictionarySize = withContext(Dispatchers.Default) { VoiceDictionary.of(chosen, names).terms.size }
        }
    }

    private fun refreshOfflineSpeech() {
        val app = app ?: return
        scope.launch {
            val status = OfflineSpeech.status(app, VoiceLanguage.offlineTags())
            offlineSpeech = if (status == null) OfflineSpeechUi.NotReported else OfflineSpeechUi.Known(status)
        }
    }

    fun downloadOfflineSpeech(tag: String) {
        val app = app ?: return
        if (isDownloadingSpeech) return
        isDownloadingSpeech = true
        scope.launch {
            try {
                val name = OfflineSpeech.languageName(tag)
                speechDownloadNote = str(R.string.voice_download_asking, name)
                val result = OfflineSpeech.download(app, tag) { percent -> speechDownloadNote = str(R.string.voice_download_progress, name, percent) }
                speechDownloadNote = str(
                    when (result) {
                        OfflineSpeech.Download.DONE -> R.string.voice_download_done
                        OfflineSpeech.Download.SCHEDULED -> R.string.voice_download_scheduled
                        OfflineSpeech.Download.STARTED -> R.string.voice_download_started
                        OfflineSpeech.Download.FAILED -> R.string.voice_download_failed
                    },
                    name,
                )
                refreshOfflineSpeech()
            } finally {
                isDownloadingSpeech = false
            }
        }
    }
}
