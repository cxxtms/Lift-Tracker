package com.lifttracker.app

import android.graphics.Bitmap
import android.util.Log
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.lifttracker.app.ai.AiChat
import com.lifttracker.app.ai.AiChatMessage
import com.lifttracker.app.ai.ChatTurn
import com.lifttracker.app.ai.ProviderDraft
import com.lifttracker.app.ai.RoutineChange
import com.lifttracker.app.ai.SavedNote
import com.lifttracker.app.export.RoutineCodec
import com.lifttracker.app.ui.LiftTrackerRoot
import com.lifttracker.app.viewmodel.LiftTrackerViewModel
import com.lifttracker.app.viewmodel.MainTab
import com.lifttracker.app.viewmodel.ProfileLayer
import com.lifttracker.app.viewmodel.SettingsSection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import java.io.File

/**
 * The app in Chinese: walks through the screens with the built-in sample data (no storage attached, so
 * the device's workouts are never read) and fails on any English sentence left on one of them.
 * Saves a picture of each in chinese-screenshots.
 */
@RunWith(AndroidJUnit4::class)
class ChineseInterfaceTest {
    private val rule = createComposeRule()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(AppLanguageRule("zh-CN")).around(rule)

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    /** Gradle copies this folder to build/outputs/connected_android_test_additional_output. */
    private val outDir by lazy {
        val given = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")?.let(::File)
        File(given ?: context.getExternalFilesDir(null) ?: context.filesDir, "chinese-screenshots").apply { mkdirs() }
    }
    private val english = sortedMapOf<String, MutableSet<String>>()

    private fun texts(node: SemanticsNode, into: MutableList<String>) {
        node.config.getOrNull(SemanticsProperties.Text)?.forEach { into += it.text }
        node.config.getOrNull(SemanticsProperties.ContentDescription)?.let { into += it }
        node.children.forEach { texts(it, into) }
    }

    /** Two or more English words in a row, names of products and services aside. */
    private fun englishPart(text: String): String? {
        val rest = NAMES.fold(text) { left, name -> left.replace(name, "", ignoreCase = true) }
        return Regex("[A-Za-z][A-Za-z'’]+[ ,]+[A-Za-z][A-Za-z'’]+").find(rest)?.value
    }

    private fun look(name: String, scrolls: Int = 2) {
        rule.waitForIdle()
        for (page in 0..scrolls) {
            rule.waitForIdle()
            val seen = mutableListOf<String>()
            rule.onAllNodes(isRoot(), useUnmergedTree = true).fetchSemanticsNodes().forEach { texts(it, seen) }
            seen.filter { englishPart(it) != null }.forEach { english.getOrPut(name) { sortedSetOf() } += it.take(160) }
            if (page == 0) shoot(name)
            if (page < scrolls) runCatching { rule.onAllNodes(hasScrollAction()).onFirst().performTouchInput { swipeUp() } }
        }
    }

    private fun shoot(name: String) {
        Thread.sleep(400) // let images and animations settle
        val bitmap = rule.onAllNodes(isRoot()).onFirst().captureToImage().asAndroidBitmap()
        File(outDir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun proposedChange(vm: LiftTrackerViewModel): RoutineChange {
        val routine = vm.routines.first()
        val lighter = routine.copy(exercises = routine.exercises.dropLast(1).map { ex -> ex.copy(sets = ex.sets.dropLast(1)) })
        return RoutineChange("c1", routine.id, routine.title, "少一点训练量。", listOf("每个动作少一组"), RoutineCodec.routineToJson(lighter).toString())
    }

    @Test
    fun everyScreenIsInChinese() {
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            InstrumentationRegistry.getInstrumentation().uiAutomation
                .grantRuntimePermission(context.packageName, android.Manifest.permission.POST_NOTIFICATIONS)
        }
        val vm = LiftTrackerViewModel().apply { appContext = context }
        rule.setContent { LiftTrackerRoot(vm) }

        rule.runOnIdle { vm.selectedTab = MainTab.WORKOUT }
        look("01_workout")
        rule.runOnIdle { vm.openActiveWorkoutLayer() }
        look("02_active_workout")
        rule.runOnIdle { vm.minimizeWorkoutLayer(); vm.discardActiveWorkout() }
        rule.runOnIdle { vm.selectedTab = MainTab.ROUTINES }
        look("03_routines")
        rule.runOnIdle { vm.openEditRoutineEditor(vm.routines.first()) }
        look("04_routine_editor")
        rule.runOnIdle { vm.closeRoutineEditorLayer() }
        rule.runOnIdle { vm.selectedTab = MainTab.EXERCISES }
        look("05_exercises")
        rule.runOnIdle { vm.openExerciseDetailLayer("ex_bench_press") }
        look("06_exercise_detail", scrolls = 0)
        rule.runOnIdle { vm.isExerciseDetailLayerOpen = false; vm.selectedTab = MainTab.PROFILE }
        look("07_profile", scrolls = 3)
        ProfileLayer.entries.forEach { layer ->
            rule.runOnIdle { vm.openProfileLayer(layer) }
            look("08_${layer.name.lowercase()}")
        }
        rule.runOnIdle { vm.closeProfileLayer(); vm.selectedTab = MainTab.COACH }
        look("09_coach")
        rule.runOnIdle { vm.ai.addNote("左肩做过头推举时会疼", byCoach = true); vm.ai.isNotesOpen = true }
        look("09_coach_note", scrolls = 0)
        rule.runOnIdle { vm.ai.isNotesOpen = false; val change = proposedChange(vm); vm.ai.chats.add(AiChat("chat1", "t", 1L, 1L, messages = listOf(AiChatMessage("m1", ChatTurn.ASSISTANT, "我记下了你的左肩问题，并建议减少一点训练量。", 1L, savedNotes = vm.ai.notes.map { SavedNote(it.id, it.text) }, routineChanges = listOf(change))))); vm.assist.openCoachChange(change) }
        look("09_coach_change")
        rule.runOnIdle {
            vm.assist.closeCoachChange()
            vm.ai.saveProvider(ProviderDraft(name = "DeepSeek", baseUrl = "http://127.0.0.1:9/v1", model = "deepseek-chat"))
        }
        look("09_coach_new_chat", scrolls = 0)
        rule.runOnIdle { vm.ai.openChat("chat1") }
        look("09_coach_chat", scrolls = 0)
        rule.runOnIdle { vm.openSettingsLayer() }
        look("10_settings", scrolls = 3)
        SettingsSection.entries.forEach { section ->
            rule.runOnIdle { vm.openSettingsSubScreen(section) }
            look("11_settings_${section.name.lowercase()}", scrolls = 3)
        }
        english.forEach { (screen, left) -> left.forEach { Log.w("ChineseInterface", "$screen: $it") } }
        assertTrue(english.entries.joinToString("\n") { (screen, left) -> "$screen: ${left.joinToString(" | ")}" }, english.isEmpty())
    }

    @Test
    fun exercisesHaveChineseNamesAndAreFoundByThem() {
        val vm = LiftTrackerViewModel()
        rule.setContent { LiftTrackerRoot(vm) }
        rule.runOnIdle {
            vm.selectedTab = MainTab.EXERCISES
            assertEquals("训练", MainTab.WORKOUT.title)
            vm.exerciseSearchQuery = "卧推 杠铃"
        }
        rule.waitUntil(20_000) { rule.onAllNodes(hasText("杠铃卧推")).fetchSemanticsNodes().isNotEmpty() }
        assertTrue(rule.onAllNodes(hasText("Barbell Bench Press")).fetchSemanticsNodes().isEmpty())
    }

    private companion object {
        val NAMES = listOf(
            "Lift Tracker", "Health Connect", "Polar H10", "Google Gemini", "Wear OS", "Now Bar", "Galaxy Watch", "Garmin Connect",
            "Silero VAD", "sherpa-onnx", "Apple Health", "One UI", "Apache-2.0", "Google Drive",
            "Android Keystore", "LM Studio",
            // The examples of a corrected mishearing.
            "front squad", "front squat",
        )
    }
}
