package com.lifttracker.app.voice

import android.icu.text.Transliterator

/**
 * The words voice input should know: the user's own words first, then the exercises they train and
 * their routine names, then the lifting words of the chosen [VocabularyPack]s. [biasing] goes to the
 * recognizer, [corrector] fixes what it still mishears.
 */
class VoiceDictionary(val terms: List<String>, private val heardAs: Map<String, String> = emptyMap()) {

    /** The recognizer takes a limited list; [terms] has the most useful ones first. */
    val biasing: List<String> get() = terms.take(MAX_BIASING)

    fun corrector(): VoiceCorrector = VoiceCorrector(terms, heardAs, Pinyin::of)

    companion object {
        private const val MAX_TERMS = 1000
        private const val MAX_BIASING = 400
        /** The user's exercises that come before the packs' words; the rest follow them. */
        private const val LIBRARY_FIRST = 50
        private val BRACKETS = Regex("\\s*[(（][^)）]*[)）]")

        /** [library]: the names of the user's exercises and routines, most used first. */
        fun of(settings: VoiceSettings, library: List<String>): VoiceDictionary {
            val own = if (settings.useLibrary) clean(library) else emptyList()
            val words = clean(settings.ownWords) + own.take(LIBRARY_FIRST) +
                VocabularyPack.termsOf(settings.packs) + own.drop(LIBRARY_FIRST)
            return VoiceDictionary(words.distinctBy { it.lowercase() }.take(MAX_TERMS), VocabularyPack.heardAsOf(settings.packs))
        }

        /** Names as said aloud: "(…)" notes dropped, blanks and repeats removed, long names skipped. */
        fun clean(names: List<String>): List<String> = names.asSequence()
            .map { BRACKETS.replace(it, "").trim() }
            .filter { it.length in 2..40 }
            .distinctBy { it.lowercase() }
            .take(MAX_TERMS)
            .toList()
    }
}

/** Pinyin with tone marks for one Chinese character, from Android's ICU ("蹲" → "dūn"); null before Android 10. */
object Pinyin {
    private val cache = HashMap<Char, String?>()
    private val transliterator: Transliterator? by lazy {
        if (android.os.Build.VERSION.SDK_INT < 29) null else runCatching { Transliterator.getInstance("Han-Latin") }.getOrNull()
    }

    @Synchronized
    fun of(c: Char): String? = cache.getOrPut(c) {
        if (!VoiceCorrector.isHan(c)) return@getOrPut null
        transliterator?.transliterate(c.toString())?.trim()?.lowercase()?.takeIf { s -> s.isNotEmpty() && s.none { VoiceCorrector.isHan(it) } }
    }
}
