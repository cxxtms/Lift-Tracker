package com.lifttracker.app.l10n

import com.lifttracker.app.TestTexts
import com.lifttracker.app.domain.EquipmentType
import com.lifttracker.app.domain.ExerciseDefinition
import com.lifttracker.app.domain.ExerciseMatching
import com.lifttracker.app.domain.ExerciseSearch
import com.lifttracker.app.domain.MuscleGroup
import com.lifttracker.app.domain.SampleCatalog
import com.lifttracker.app.domain.WorkoutMechanics
import com.lifttracker.app.viewmodel.LiftTrackerViewModel
import org.json.JSONArray
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

class ExerciseNamesTest {
    private val names = File("src/main/assets/exercise_names_zh.tsv")
    private val dataset = JSONArray(File("src/main/assets/exercises_dataset.json").readText()).let { all ->
        (0 until all.length()).map { all.getJSONObject(it) }
    }
    private val library = dataset.map { item ->
        val id = item.getString("id")
        ExerciseDefinition(
            id = SampleCatalog.canonicalDatasetIds[id] ?: "ds_$id", datasetId = id, title = item.getString("name"),
            primaryMuscle = WorkoutMechanics.mapBodyPartToMuscleGroup(item.getString("body_part"), item.getString("target")),
            secondaryMuscles = emptyList(), equipment = WorkoutMechanics.mapEquipmentString(item.getString("equipment")),
            targetMuscle = item.getString("target"), bodyPart = item.getString("body_part"),
            summaryNotes = "", instructions = emptyList(), coachingCues = emptyList(),
        )
    }

    @Before fun load() { TestTexts.use("en"); ExerciseNames.testTable = names.bufferedReader().use(ExerciseNames::parse) }
    @After fun back() { TestTexts.use("en"); ExerciseNames.testTable = null }

    @Test
    fun everyExerciseHasItsOwnChineseName() {
        val lines = names.readLines().map { it.split('\t') }.filter { it.size == 3 }
        // The English name in the table is the one in the dataset: a line can't slip by one.
        assertEquals(dataset.associate { it.getString("id") to it.getString("name") }, lines.associate { it[0] to it[1] })
        assertEquals(dataset.size, lines.size)
        val twice = lines.groupBy { it[2] }.filter { it.value.size > 1 }.mapValues { (_, same) -> same.map { it[1] } }
        assertEquals(emptyMap<String, List<String>>(), twice)
        assertTrue(lines.all { cells -> cells[2].any { Character.UnicodeScript.of(it.code) == Character.UnicodeScript.HAN } })
    }

    /** Equipment and the position in the English name are in the Chinese one too. */
    @Test
    fun namesSayTheSameAsTheEnglishOnes() {
        val pairs = listOf(
            "Incline Bench Press" to "上斜",
            "Decline Bench Press" to "下斜", "Romanian" to "罗马尼亚", "Hammer Curl" to "锤式", "Reverse Grip" to "反",
        )
        val starts = listOf("Dumbbell " to "哑铃", "Cable " to "绳索", "Kettlebell " to "壶铃", "Smith " to "史密斯", "Band " to "弹力带", "Weighted " to "负重")
        val wrong = library.flatMap { def ->
            val chinese = ExerciseNames.chinese(def.id, def.title).orEmpty()
            (pairs.filter { (english, _) -> english in def.title } + starts.filter { (english, _) -> def.title.startsWith(english) })
                .filter { (_, expected) -> expected !in chinese }.map { def.title to chinese }
        }
        assertEquals(emptyList<Pair<String, String>>(), wrong)
    }

    @Test
    fun everyDatasetWordHasAChineseOne() {
        val words = dataset.flatMap { item ->
            val secondary = item.getJSONArray("secondary_muscles")
            listOf(item.getString("body_part"), item.getString("target"), item.getString("equipment")) +
                (0 until secondary.length()).map { secondary.getString(it) }
        }.toSet() + MuscleGroup.entries.map { it.displayName } + EquipmentType.entries.map { it.displayName }
        assertEquals(emptyList<String>(), words.filter { ExerciseNames.chineseWord(it) == null })
    }

    @Test
    fun titlesFollowTheLanguageAndCustomOnesStay() {
        val bench = library.first { it.title == "Barbell Bench Press" }
        assertEquals("Barbell Bench Press", bench.shownTitle)
        TestTexts.use("zh")
        assertEquals("杠铃卧推", bench.shownTitle)
        // Logged long ago under another id: found by its name.
        assertEquals("杠铃卧推", shownExerciseTitle("gone", "barbell bench press"))
        assertEquals("My Press", shownExerciseTitle("custom_1", "My Press"))
        assertEquals("Barbell Bench Press", shownExerciseTitle("custom_barbell_bench_press", "Barbell Bench Press"))
        val custom = bench.copy(id = "custom_2", isCustom = true)
        assertEquals("Barbell Bench Press", custom.shownTitle)
        assertNull(ExerciseNames.chinese("custom_1", "My Press"))
    }

    @Test
    fun ownExercisesWithChineseNamesHaveDifferentIds() {
        assertEquals("custom_bench_press", ExerciseMatching.customId("Bench Press"))
        assertEquals("custom_d_velopp", ExerciseMatching.customId("Développé"))
        val ids = listOf("哑铃弯举", "杠铃弯举", "哑铃 curl", "杠铃 curl").map { ExerciseMatching.customId(it) }
        assertEquals(ids.toSet().size, ids.size)
        assertTrue(ids.all { it.matches(Regex("custom_[a-z0-9_]+")) })
        assertEquals(ids[0], ExerciseMatching.customId(" 哑铃弯举 "))
        assertEquals(4, listOf("哑铃弯举", "杠铃弯举", "哑铃 curl", "杠铃 curl").map { ExerciseMatching.nameKey(it) }.toSet().size)
    }

    @Test
    fun importsFindBuiltInExercisesByTheirChineseNames() {
        val resolver = LiftTrackerViewModel.ImportResolver(library, emptyMap())
        assertEquals(library.first { it.title == "Barbell Bench Press" }.id, resolver.resolve("", "杠铃卧推").id)
        val own = listOf("龙门架自创动作", "我的热身").map { resolver.resolve("", it).id }
        assertEquals(2, own.toSet().size)
        assertEquals(listOf("龙门架自创动作", "我的热身"), resolver.newCustomTitles.values.toList())
    }

    private fun titles(query: String) = ExerciseSearch.filter(library, query).map { ExerciseNames.chinese(it.id, it.title) }

    @Test
    fun chineseFindsExercisesInEitherLanguage() {
        for (language in listOf("en", "zh")) {
            TestTexts.use(language)
            assertEquals("杠铃卧推", titles("杠铃卧推").first())
            // Any order, with or without spaces
            assertTrue("哑铃上斜卧推" in titles("上斜哑铃卧推"))
            assertTrue("哑铃上斜卧推" in titles("卧推 哑铃 上斜"))
            assertTrue("哑铃单臂俯身划船" in titles("单手哑铃划船"))
            // Other usual names
            assertTrue("绳索坐姿划船" in titles("龙门架坐姿划船"))
            assertTrue("杠铃卧推" in titles("平板卧推"))
            assertTrue("杠铃弓步蹲" in titles("杠铃箭步蹲"))
            // Muscles
            assertTrue("杠铃弯举" in titles("二头肌") || "杠铃二头弯举" in titles("二头肌"))
            assertTrue(titles("胸").isNotEmpty())
            // Chinese and English together
            assertTrue("哑铃锤式弯举" in titles("哑铃 hammer curl"))
            assertEquals(emptyList<String>(), titles("钢琴"))
            // Letters in a name are typed without spaces, and the name itself comes first in any order.
            assertEquals("T 杠划船", titles("T杠划船").first())
            assertTrue("哑铃 W 推举" in titles("哑铃W推举"))
            assertEquals("杠铃卧推", titles("杠铃 卧推").first())
            assertTrue("杠铃坐姿推举" in titles("杠铃坐姿推肩"))
            assertTrue("哑铃肩推" in titles("哑铃推肩") || "哑铃坐姿肩推" in titles("哑铃推肩"))
            assertTrue("哑铃飞鸟" in titles("平卧哑铃飞鸟"))
            // Pieces of one character are not enough: this isn't every exercise with 卧 and 推.
            assertFalse("杠铃卧推" in titles("推卧"))
        }
    }

    @Test
    fun searchingTheWholeLibraryIsFast() {
        repeat(3) { titles("上斜哑铃卧推") }
        val start = System.nanoTime()
        repeat(10) { ExerciseSearch.filter(library, "上斜哑铃卧推") }
        val eachMs = (System.nanoTime() - start) / 10 / 1_000_000
        assertTrue("$eachMs ms", eachMs < 100)
    }
}
