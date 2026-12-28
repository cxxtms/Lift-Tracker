package com.lifttracker.app.voice

import android.content.Context
import androidx.annotation.StringRes
import com.lifttracker.app.R
import com.lifttracker.app.l10n.L10n
import com.lifttracker.app.l10n.str
import com.lifttracker.app.notify.RestTimerAlerts
import java.util.Locale

/**
 * The language the recognizer listens for. [AUTO] starts in the phone's language and may switch
 * between English and Chinese. Chinese is Simplified unless the phone's Chinese is Traditional.
 */
enum class VoiceLanguage(@StringRes private val labelRes: Int, @StringRes private val descriptionRes: Int) {
    AUTO(R.string.voice_language_auto, R.string.voice_language_auto_about),
    ENGLISH(R.string.language_english, R.string.voice_language_english_about),
    CHINESE(R.string.language_chinese, R.string.voice_language_chinese_about);

    val label: String get() = str(labelRes)
    val description: String get() = str(descriptionRes)

    /** The language to start in. */
    fun primaryTag(locales: List<Locale> = phoneLocales()): String = when (this) {
        ENGLISH -> "en-US"
        CHINESE -> chineseTag(locales)
        AUTO -> autoTag(locales)
    }

    /** The languages it may switch to while listening ([AUTO] only). */
    fun alsoTags(locales: List<Locale> = phoneLocales()): List<String> =
        if (this != AUTO) emptyList() else offlineTags(locales).filterNot { OfflineSpeech.sameLanguage(it, primaryTag(locales)) }

    companion object {
        /** English and the phone's kind of Chinese: the languages voice input uses. */
        fun offlineTags(locales: List<Locale> = phoneLocales()): List<String> = listOf("en-US", chineseTag(locales))

        fun chineseTag(locales: List<Locale>): String {
            val zh = locales.firstOrNull { it.language == "zh" } ?: return "zh-CN"
            return if (zh.script == "Hant" || zh.country in setOf("TW", "HK", "MO")) "zh-TW" else "zh-CN"
        }

        fun autoTag(locales: List<Locale>): String {
            val first = locales.firstOrNull { it.language == "zh" || it.language == "en" } ?: return "en-US"
            return if (first.language == "en") "en-US" else chineseTag(locales)
        }

        /** The phone's languages, not the one the app's interface is set to. */
        private fun phoneLocales(): List<Locale> = L10n.systemLocales()
    }
}

/**
 * Who turns speech into text. [XASR] is the downloaded offline model (English and Mandarin, mixed
 * freely); until it is downloaded, and with [PHONE], the phone's own recognizer is used.
 */
enum class VoiceEngineChoice(@StringRes private val labelRes: Int) {
    XASR(R.string.voice_engine_xasr),
    PHONE(R.string.voice_engine_phone);

    val label: String get() = str(labelRes)
}

/**
 * Voice input preferences, kept with the app's settings (so settings backups carry them).
 * [packs] are the kinds of lifting whose words it knows; [useLibrary] adds the user's exercises.
 * [extraWords] is the user's own dictionary: one word or phrase per line (commas also split).
 */
data class VoiceSettings(
    val language: VoiceLanguage = VoiceLanguage.AUTO,
    val useLibrary: Boolean = true,
    val autoCorrect: Boolean = true,
    val extraWords: String = "",
    val engine: VoiceEngineChoice = VoiceEngineChoice.XASR,
    val packs: Set<VocabularyPack> = VocabularyPack.entries.toSet(),
) {
    /** The user's own words, in their order, without blanks or repeats. */
    val ownWords: List<String> get() = splitWords(extraWords)

    companion object {
        private const val PREFS = RestTimerAlerts.PREFS
        private const val LANGUAGE = "voice.language"
        private const val LIBRARY = "voice.use_library"
        private const val CORRECT = "voice.auto_correct"
        private const val WORDS = "voice.words"
        private const val ENGINE = "voice.engine"
        /** The packs switched off, so that a pack added in a later version starts switched on. */
        private const val PACKS_OFF = "voice.packs_off"

        fun splitWords(text: String): List<String> =
            text.split('\n', ',', '，', '、', ';', '；').map { it.trim() }.filter { it.isNotEmpty() }.distinct()

        fun load(context: Context): VoiceSettings {
            val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            return VoiceSettings(
                language = p.getString(LANGUAGE, null)?.let { n -> VoiceLanguage.entries.firstOrNull { it.name == n } } ?: VoiceLanguage.AUTO,
                useLibrary = p.getBoolean(LIBRARY, true),
                autoCorrect = p.getBoolean(CORRECT, true),
                extraWords = p.getString(WORDS, "").orEmpty(),
                engine = p.getString(ENGINE, null)?.let { n -> VoiceEngineChoice.entries.firstOrNull { it.name == n } } ?: VoiceEngineChoice.XASR,
                packs = p.getString(PACKS_OFF, "").orEmpty().split(',').let { off -> VocabularyPack.entries.filterNot { it.name in off }.toSet() },
            )
        }

        fun save(context: Context, s: VoiceSettings) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(LANGUAGE, s.language.name)
                .putBoolean(LIBRARY, s.useLibrary)
                .putBoolean(CORRECT, s.autoCorrect)
                .putString(WORDS, s.extraWords.trim())
                .putString(ENGINE, s.engine.name)
                .putString(PACKS_OFF, VocabularyPack.entries.filterNot { it in s.packs }.joinToString(",") { it.name })
                .apply()
        }
    }
}
