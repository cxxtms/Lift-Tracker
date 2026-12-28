package com.lifttracker.app.voice

import com.lifttracker.app.TestTexts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiftingVocabularyTest {
    init { TestTexts.use("en") }

    private val all = VocabularyPack.entries
    /** As in the app without the Chinese sound matching, which needs Android's ICU (see VoiceInputTest on the device). */
    private fun corrector(library: List<String> = emptyList()): VoiceCorrector {
        val dictionary = VoiceDictionary.of(VoiceSettings(), library)
        return VoiceCorrector(dictionary.terms, VocabularyPack.heardAsOf(all)) { null }
    }

    @Test fun everyPackKnowsBothLanguages() {
        for (pack in all) {
            assertTrue("${pack.name} English", pack.english.size >= 25)
            assertTrue("${pack.name} Chinese", pack.chinese.size >= 20)
            assertTrue(pack.chinese.all { word -> word.all(VoiceCorrector::isHan) })
            assertTrue(pack.english.none { word -> word.any(VoiceCorrector::isHan) })
            assertTrue(pack.label.isNotBlank() && pack.examples.isNotBlank())
        }
        // Bodybuilding, powerlifting and Olympic lifting words the user asked for.
        val words = VocabularyPack.termsOf(all)
        for (word in listOf("bodybuilder", "健美", "powerlifting", "力量举", "weightlifting", "举重", "snatch", "抓举", "clean and jerk", "挺举", "deadlift", "硬拉")) {
            assertTrue(word, word in words)
        }
        assertEquals("a word is in two packs", words.size, all.sumOf { it.terms.size })
    }

    @Test fun mishearingsLeadToAWordAndAreNoWordThemselves() {
        val terms = VocabularyPack.termsOf(all).map { it.lowercase() }.toSet()
        for ((heard, term) in VocabularyPack.heardAsOf(all)) {
            assertFalse("$heard is a word of its own", heard.lowercase() in terms)
            assertEquals(term.lowercase(), corrector().correct(heard).text.lowercase())
        }
    }

    @Test fun rightWordsStayAsTheyAre() {
        val corrector = corrector()
        for (word in VocabularyPack.termsOf(all)) assertEquals(word, corrector.correct(word).text)
    }

    @Test fun everydaySentencesAreNotRewritten() {
        val corrector = corrector(listOf("Barbell Bench Press", "Lat Pulldown", "Push A"))
        for (sentence in listOf(
            "My squad trained legs, then I had to pull over and say hi. It was a good morning.",
            "I want to push up the weight next week and clean and rest more.",
            "The plan is to cut down on rest, stand up, sit up and set up the bench.",
            "She will press on, row home and curl up after a hard day.",
            "今天训练腿，明天休息。我推了六十公斤，感觉很轻松。",
        )) {
            val result = corrector.correct(sentence)
            assertEquals(sentence, result.text)
        }
    }

    @Test fun commonMishearingsAreFixed() {
        val corrector = corrector()
        assertEquals("three sets of front squat and lat pulldown", corrector.correct("three sets of front squad and let pull down").text)
        assertEquals("Deadlift then drop set", corrector.correct("Dead lift then dropset").text)
        assertEquals("今天做了哈克深蹲和 hip thrust", corrector.correct("今天做了哈克身蹲和 hip trust").text)
    }

    @Test fun ownWordsComeFirstThenExercisesThenPacks() {
        val settings = VoiceSettings(extraWords = "Jefferson curl", packs = setOf(VocabularyPack.WEIGHTLIFTING))
        val terms = VoiceDictionary.of(settings, listOf("Barbell Bench Press", "杠铃卧推", "Sled (loaded)")).terms
        assertEquals(listOf("Jefferson curl", "Barbell Bench Press", "杠铃卧推", "Sled", "snatch", "抓举"), terms.take(6))
        assertFalse("RPE" in terms)
        // A long library never crowds out the lifting words.
        val many = VoiceDictionary.of(VoiceSettings(), (1..900).map { "Exercise number $it" })
        assertTrue("snatch" in many.biasing && "抓举" in many.biasing && "bodybuilding" in many.terms)
        assertTrue(many.biasing.size <= 400 && many.terms.size <= 1000)
        // Switched off: only the user's own words and the packs.
        assertFalse("Barbell Bench Press" in VoiceDictionary.of(VoiceSettings(useLibrary = false), listOf("Barbell Bench Press")).terms)
    }
}
