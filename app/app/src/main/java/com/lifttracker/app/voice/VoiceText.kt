package com.lifttracker.app.voice

import com.lifttracker.app.R
import com.lifttracker.app.l10n.str

/** Joining dictated text onto what is already typed. */
object VoiceText {
    private const val CJK_PUNCTUATION = "，。！？；：、（）《》「」『』"

    /** [current] followed by [heard]: a space between words, none between Chinese characters. */
    fun append(current: String, heard: String): String {
        val add = heard.trim()
        if (add.isEmpty()) return current
        if (current.isBlank()) return add
        val last = current.last()
        val glue = when {
            last.isWhitespace() -> ""
            last in CJK_PUNCTUATION || add.first() in CJK_PUNCTUATION -> ""
            VoiceCorrector.isHan(last) && VoiceCorrector.isHan(add.first()) -> ""
            else -> " "
        }
        return current + glue + add
    }

    /** "Fixed: 哈克身蹲 → 哈克深蹲, dead lift → deadlift" (null when nothing was fixed). */
    fun fixesNote(fixes: List<VoiceCorrector.Fix>): String? =
        fixes.takeIf { it.isNotEmpty() }?.let { list -> str(R.string.voice_fixed, list.joinToString(", ") { "${it.heard} → ${it.term}" }) }

    /** Dictated text as a search query: one line, without the sentence punctuation the recognizer adds. */
    fun asQuery(heard: String): String = heard.replace(SENTENCE_MARKS, " ").replace(SPACES, " ").trim()

    private val SENTENCE_MARKS = Regex("[，。！？；：、,!?;:\"“”]|\\.(?!\\d)")
    private val SPACES = Regex("\\s+")
}
