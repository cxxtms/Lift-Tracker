package com.lifttracker.app.l10n

import com.lifttracker.app.TestTexts
import com.lifttracker.app.backup.BackupKind
import com.lifttracker.app.backup.BackupManifest
import com.lifttracker.app.domain.EquipmentType
import com.lifttracker.app.domain.MuscleGroup
import com.lifttracker.app.domain.SampleCatalog
import com.lifttracker.app.domain.SetType
import com.lifttracker.app.viewmodel.MainTab
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ChineseTextsTest {
    @After fun back() {
        TestTexts.use("en")
        ExerciseNames.testTable = null
    }

    private val watchRes = "../wear/src/main/res"
    private fun hasChinese(text: String) = text.any { Character.UnicodeScript.of(it.code) == Character.UnicodeScript.HAN }
    private val place = Regex("%(\\d+)\\$[.\\d]*([a-z])|%[.\\d]*[a-z]|#[a-z]+#")
    private fun places(text: String) = place.findAll(text).map { it.value }.toSortedSet()

    @Test
    fun everyTextIsInBothLanguages() {
        assertEquals(TestTexts.strings("values").keys, TestTexts.strings("values-zh").keys)
        // The watch keeps the app's name in one place.
        assertEquals(TestTexts.strings("values", watchRes).keys - "app_name", TestTexts.strings("values-zh", watchRes).keys)
    }

    /** A place the Chinese text has and the English one doesn't would crash or show rubbish. */
    @Test
    fun chineseTextsUseTheSamePlaces() {
        listOf("src/main/res", watchRes).forEach { res ->
            val english = TestTexts.strings("values", res)
            TestTexts.strings("values-zh", res).forEach { (name, chinese) ->
                val extra = places(chinese) - places(english.getValue(name))
                assertTrue("$name: $extra", extra.isEmpty())
            }
        }
    }

    @Test
    fun textsAreInTheirOwnLanguage() {
        val english = TestTexts.strings("values")
        // Only the language and speech settings name Chinese in Chinese.
        val wrong = english.filter { (name, text) -> hasChinese(text) && !name.startsWith("language_") && !name.startsWith("voice_") }
        assertEquals(emptyMap<String, String>(), wrong)
        // A sentence without a single Chinese character was forgotten.
        val forgotten = TestTexts.strings("values-zh").filter { (_, text) ->
            !hasChinese(text) && Regex("[A-Za-z]{2,} +[a-z]{2,} +[a-z]{2,}").containsMatchIn(text)
        }
        assertEquals(emptyMap<String, String>(), forgotten)
    }

    @Test
    fun labelsFollowTheLanguageWhileStoredNamesDoNot() {
        TestTexts.use("en")
        assertEquals("Legs", MuscleGroup.LEGS.shownName)
        val tabs = MainTab.entries.map { it.title }
        TestTexts.use("zh")
        assertTrue(L10n.isChinese)
        assertTrue(MuscleGroup.entries.all { hasChinese(it.shownName) })
        assertTrue(EquipmentType.entries.all { hasChinese(it.shownName) })
        assertTrue(SetType.entries.all { hasChinese(it.shownLabel) })
        assertTrue(MainTab.entries.map { it.title }.none { it in tabs })
        assertEquals("Legs", MuscleGroup.LEGS.displayName)
    }

    @Test
    fun backupContentsAreNamedInChineseButKeptInEnglish() {
        val manifest = BackupManifest(BackupKind.DATA, "2026-12-28T10:00:00Z", "phone", "1.3.0", mapOf("workouts" to 221, "routines" to 8))
        TestTexts.use("zh")
        val shown = manifest.summary()
        assertTrue(shown, hasChinese(shown) && "221" in shown && "8" in shown && "workouts" !in shown)
        assertTrue(manifest.toJson().contains("workouts"))
    }

    @Test
    fun languageTagsGiveTheChoice() {
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromTag(""))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromTag(null))
        assertEquals(AppLanguage.CHINESE, AppLanguage.fromTag("zh-Hans-CN"))
        assertEquals(AppLanguage.CHINESE, AppLanguage.fromTag("zh"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromTag("en-US"))
    }

    @Test
    fun theSampleTrainingIsInChinese() {
        ExerciseNames.testTable = File("src/main/assets/exercise_names_zh.tsv").bufferedReader().use(ExerciseNames::parse)
        TestTexts.use("zh")
        val texts = SampleCatalog.defaultExercises.map { it.summaryNotes } +
            SampleCatalog.defaultRoutines.flatMap { listOf(it.title, it.notes, it.folderName) } +
            SampleCatalog.defaultWorkouts.flatMap { w -> listOf(w.title, w.notes) + w.exercises.map { it.notes } }
        TestTexts.use("en")
        val left = texts.filter { Regex("[A-Za-z]{3,}").containsMatchIn(it.replace("Galaxy Watch7 Ultra", "").replace("RPE", "")) }
        assertEquals(emptyList<String>(), left)
        assertEquals(
            "Dataset #0025 • Body part: chest • Target: pectorals • Secondary: triceps, shoulders • Equipment: barbell.",
            SampleCatalog.defaultExercises.first().summaryNotes,
        )
    }
}
