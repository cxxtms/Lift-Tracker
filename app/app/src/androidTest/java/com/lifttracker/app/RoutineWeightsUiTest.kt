package com.lifttracker.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.lifttracker.app.ui.RoutineEditorLayerScreen
import com.lifttracker.app.ui.theme.LiftTrackerTheme
import com.lifttracker.app.viewmodel.LiftTrackerViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Sample data only (no storage attached): the device's real routines are never read or changed. */
@RunWith(AndroidJUnit4::class)
class RoutineWeightsUiTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun theEditorShowsTheLastUsedWeightAndAWeightTypedThereStartsTheNextWorkout() {
        val vm = LiftTrackerViewModel()
        rule.runOnIdle {
            // No context yet: a workout begun and ended at once would stop its notification service
            // before Android has started it, which crashes the process.
            vm.startRoutineAsWorkout(vm.routines.first())
            vm.activeExercises[0].sets.indices.forEach { set ->
                vm.setSetWeightInCurrentUnit(0, set, 111.0)
                vm.toggleSetCompleted(0, set)
            }
            vm.finishActiveWorkout()
            vm.appContext = InstrumentationRegistry.getInstrumentation().targetContext
            vm.openEditRoutineEditor(vm.routines.first())
        }
        rule.setContent { LiftTrackerTheme { RoutineEditorLayerScreen(vm) } }

        val list = rule.onAllNodes(hasScrollToNodeAction()).onFirst()
        list.performScrollToNode(hasTestTag("routine_editor_weights_hint"))
        rule.onNodeWithTag("routine_editor_weights_hint").assertIsDisplayed()
        list.performScrollToNode(hasText("111"))
        rule.onAllNodesWithText("111").onFirst().performTextReplacement("90")
        rule.runOnIdle {
            assertTrue(vm.saveRoutineDraft())
            vm.appContext = null
            vm.startRoutineAsWorkout(vm.routines.first())
            assertEquals(90.0, vm.activeExercises[0].sets[0].weightKg, 0.01)
            assertEquals(111.0, vm.activeExercises[0].sets[1].weightKg, 0.01)
            vm.discardActiveWorkout()
        }
    }
}
