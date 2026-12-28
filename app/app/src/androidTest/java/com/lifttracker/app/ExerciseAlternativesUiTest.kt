package com.lifttracker.app

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.onFirst
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.lifttracker.app.ui.ExercisePickerDialog
import com.lifttracker.app.ui.LiftTrackerRoot
import com.lifttracker.app.ui.RoutineEditorLayerScreen
import com.lifttracker.app.ui.theme.LiftTrackerTheme
import com.lifttracker.app.viewmodel.LiftTrackerViewModel
import com.lifttracker.app.viewmodel.MainTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Sample data only (no storage attached): the device's real routines and workouts are never read or changed. */
@RunWith(AndroidJUnit4::class)
class ExerciseAlternativesUiTest {
    @get:Rule
    val rule = createComposeRule()

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val benchId = "ex_bench_press"
    private val inclineId = "ex_incline_db_press"

    private fun newApp() = LiftTrackerViewModel().apply { appContext = context }

    private fun top(tag: String) = rule.onNodeWithTag(tag).fetchSemanticsNode().positionInRoot.y

    @Test
    fun thePickerListsSimilarExercisesFirst() {
        val vm = newApp()
        val bench = vm.exercises.first { it.id == benchId }
        rule.setContent {
            LiftTrackerTheme {
                ExercisePickerDialog(
                    title = "Replace", exercises = vm.exercises, onDismiss = {}, onSelect = {},
                    similarTo = bench, excludedIds = setOf(benchId)
                )
            }
        }
        rule.onNodeWithTag("exercise_picker_similar").assertIsDisplayed()
        rule.onNodeWithTag("exercise_picker_item_$benchId").assertDoesNotExist()
        assertTrue(top("exercise_picker_item_$inclineId") < top("exercise_picker_others"))
        assertTrue(top("exercise_picker_others") < top("exercise_picker_item_ex_deadlift"))
        // Also while searching: both are presses, the chest press comes first.
        rule.onNodeWithTag("exercise_picker_search").performTextInput("press")
        assertTrue(top("exercise_picker_item_$inclineId") < top("exercise_picker_item_ex_overhead_press"))
    }

    @Test
    fun theEditorAddsAnAlternativeAndSwipesBetweenThem() {
        val vm = newApp()
        rule.runOnIdle { vm.openEditRoutineEditor(vm.routines.first()) }
        rule.setContent { LiftTrackerTheme { RoutineEditorLayerScreen(vm) } }
        val slot = rule.runOnIdle { vm.routineEditorExercises[0].id }
        val list = rule.onAllNodes(hasScrollToNodeAction()).onFirst()

        list.performScrollToNode(hasTestTag("routine_editor_add_option_$slot"))
        rule.onNodeWithTag("routine_editor_add_option_$slot").performScrollTo().performClick()
        rule.onNodeWithTag("exercise_picker_item_$inclineId").performScrollTo().performClick()
        rule.runOnIdle { assertEquals(inclineId, vm.routineEditorExercises[0].exerciseId) }

        list.performScrollToNode(hasTestTag("routine_editor_exercise_header_$slot"))
        rule.onNodeWithTag("exercise_option_label").assertTextEquals("2 of 2 · swipe to switch")
        rule.onNodeWithTag("routine_editor_exercise_header_$slot").performTouchInput { swipeRight() }
        rule.waitForIdle()
        rule.runOnIdle { assertEquals(benchId, vm.routineEditorExercises[0].exerciseId) }
        rule.runOnIdle { assertTrue(vm.saveRoutineDraft()) }
        assertEquals(listOf(benchId, inclineId), vm.routines.first().exercises[0].options.map { it.exerciseId })
    }

    @Test
    fun swipingInAWorkoutSwitchesUntilASetIsDone() {
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            InstrumentationRegistry.getInstrumentation().uiAutomation
                .grantRuntimePermission(context.packageName, android.Manifest.permission.POST_NOTIFICATIONS)
        }
        val vm = newApp()
        rule.setContent { LiftTrackerRoot(vm) }
        rule.runOnIdle {
            vm.openEditRoutineEditor(vm.routines.first())
            vm.addRoutineDraftOption(0, vm.exercises.first { it.id == inclineId })
            vm.saveRoutineDraft()
            vm.closeRoutineEditorLayer()
            vm.selectedTab = MainTab.WORKOUT
            vm.startRoutineAsWorkout(vm.routines.first())
        }
        rule.waitForIdle()
        val header = "workout_exercise_header_" + rule.runOnIdle { vm.activeExercises[0].id }
        fun shown() = rule.runOnIdle { vm.activeExercises[0].exerciseId }
        rule.onNodeWithTag(header).assertIsDisplayed()
        assertEquals(benchId, shown())

        rule.onNodeWithTag(header).performTouchInput { swipeLeft() }
        rule.waitForIdle()
        assertEquals(inclineId, shown())
        // Past the last one comes the first again.
        rule.onNodeWithTag(header).performTouchInput { swipeLeft() }
        rule.waitForIdle()
        assertEquals(benchId, shown())
        rule.onNodeWithTag("exercise_option_next").performClick()
        rule.waitForIdle()
        assertEquals(inclineId, shown())

        // Quick taps each count, also during the slide: two of them end where they began.
        rule.mainClock.autoAdvance = false
        rule.onNodeWithTag("exercise_option_next").performClick()
        rule.mainClock.advanceTimeBy(48)
        rule.onNodeWithTag("exercise_option_next").performClick()
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        assertEquals(inclineId, shown())

        // A vertical swipe that starts on the card scrolls the list and switches nothing.
        val before = rule.onNodeWithTag(header).fetchSemanticsNode().positionInRoot.y
        rule.onNodeWithTag(header).performTouchInput { swipe(center, center.copy(y = center.y - 300f), 300) }
        rule.waitForIdle()
        assertEquals(inclineId, shown())
        val after = rule.onAllNodes(hasTestTag(header)).fetchSemanticsNodes().firstOrNull()?.positionInRoot?.y
        assertTrue("$before -> $after", after == null || after < before)
        rule.onNode(hasScrollToNodeAction() and hasAnyDescendant(hasTestTag("exercise_option_label")))
            .performScrollToNode(hasTestTag(header))

        rule.runOnIdle { vm.toggleSetCompleted(0, 0) }
        rule.onNodeWithTag("exercise_option_next").assertIsNotEnabled()
        rule.onNodeWithTag(header).performTouchInput { swipeLeft() }
        rule.waitForIdle()
        assertEquals(inclineId, shown())
        val label = rule.onNodeWithTag("exercise_option_label").fetchSemanticsNode().config
            .getOrNull(SemanticsProperties.Text)?.joinToString("") { it.text }
        assertEquals("2 of 2 · untick the done sets to switch", label)
    }
}
