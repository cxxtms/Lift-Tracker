package com.lifttracker.app

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.lifttracker.app.ai.ProviderDraft
import com.lifttracker.app.ai.RoutineChangeStatus
import com.lifttracker.app.ui.LiftTrackerRoot
import com.lifttracker.app.viewmodel.LiftTrackerViewModel
import com.lifttracker.app.viewmodel.MainTab
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.concurrent.thread

/**
 * The coach's note, and routine changes from the coach chat. Uses the built-in sample data (no storage
 * attached, so the device's own data is never read or changed) and an AI provider on the device itself.
 */
@RunWith(AndroidJUnit4::class)
class CoachNoteAndRoutineChangeTest {
    private val rule = createComposeRule()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(AppLanguageRule("en")).around(rule)

    private var server: ServerSocket? = null

    @After fun stopServer() { server?.close() }

    private fun showCoach(): LiftTrackerViewModel {
        val vm = LiftTrackerViewModel().apply {
            appContext = InstrumentationRegistry.getInstrumentation().targetContext
            selectedTab = MainTab.COACH
        }
        rule.setContent { LiftTrackerRoot(vm) }
        return vm
    }

    /** Sends a message that the fake provider answers with [reply]. */
    private fun chat(vm: LiftTrackerViewModel, reply: String) {
        val socket = ServerSocket(0, 5, InetAddress.getByName("127.0.0.1")).also { server = it }
        thread(isDaemon = true) {
            runCatching {
                socket.accept().use { client ->
                    val input = client.getInputStream()
                    val head = StringBuilder()
                    while (!head.endsWith("\r\n\r\n")) head.append(input.read().toChar())
                    var left = Regex("(?i)content-length: (\\d+)").find(head)!!.groupValues[1].toInt()
                    val buffer = ByteArray(8192)
                    while (left > 0) left -= input.read(buffer, 0, minOf(left, buffer.size))
                    val chunk = JSONObject().put("choices", JSONArray().put(JSONObject().put("index", 0).put("delta", JSONObject().put("content", reply))))
                    client.getOutputStream().write(
                        "HTTP/1.1 200 OK\r\nContent-Type: text/event-stream\r\nConnection: close\r\n\r\ndata: $chunk\n\ndata: [DONE]\n\n".toByteArray(),
                    )
                }
            }
        }
        rule.runOnIdle {
            assertEquals(null, vm.ai.saveProvider(ProviderDraft(name = "Fake", baseUrl = "http://127.0.0.1:${socket.localPort}/v1", model = "m")))
            vm.ai.sendChatMessage("Ease it, my shoulder hurts")
        }
        rule.waitUntil(15_000) { !vm.ai.isChatStreaming && vm.ai.currentChat?.messages?.size == 2 }
        assertEquals(null, vm.ai.currentChat!!.messages.last().error)
    }

    private fun changeFor(vm: LiftTrackerViewModel): String {
        val routine = vm.routines.first()
        val first = routine.exercises.first()
        val changed = JSONObject()
            .put("routineId", routine.id)
            .put("summary", "One exercise, lighter.")
            .put("changes", JSONArray().put("Lighter first exercise"))
            .put("routine", JSONObject().put("title", routine.title).put("exercises", JSONArray().put(
                JSONObject().put("title", first.exerciseTitle).put("measure", first.measure.code).put("restSeconds", 77)
                    .put("sets", JSONArray().put(JSONObject().put("type", "normal").put("weightKg", 12).put("reps", 11))),
            )))
        return "I noted your shoulder.\n\n```coach-note\n- Left shoulder hurts\n```\n\n```routine-change\n$changed\n```"
    }

    private fun scrollTo(tag: String) =
        rule.onAllNodes(hasScrollToNodeAction()).onLast().performScrollToNode(hasTestTag(tag))

    @Test
    fun notesAreAddedEditedAndDeleted() {
        val vm = showCoach()
        rule.runOnIdle { vm.ai.isNotesOpen = true }
        rule.onNodeWithTag("coach_note_input").performTextInput("No deadlifts")
        rule.onNodeWithTag("coach_note_add").performClick()
        rule.onNodeWithText("No deadlifts").assertIsDisplayed()

        rule.onNodeWithText("Edit").performClick()
        rule.onNodeWithTag("coach_note_edit").performTextReplacement("Deadlifts are fine again")
        rule.onNodeWithText("Save").performClick()
        rule.onNodeWithText("Deadlifts are fine again").assertIsDisplayed()

        rule.onNodeWithText("Delete").performClick()
        rule.onNodeWithText("Delete this entry?").assertIsDisplayed()
        assertEquals(1, vm.ai.notes.size)
        rule.onAllNodesWithText("Delete").onLast().performClick()
        rule.onNodeWithText("Nothing noted yet.").assertIsDisplayed()
        assertTrue(vm.ai.notes.isEmpty())
    }

    @Test
    fun theCoachAddsANoteThatCanBeUndone() {
        val vm = showCoach()
        chat(vm, changeFor(vm))
        rule.onNodeWithText("I noted your shoulder.").assertExists()
        rule.onAllNodesWithText("coach-note", substring = true).assertCountEquals(0)
        assertEquals(listOf("Left shoulder hurts"), vm.ai.notes.map { it.text })
        rule.onNodeWithTag("coach_note_chip").assert(hasText("Coach's note (1)"))
        scrollTo("undo_note")
        rule.onNodeWithTag("undo_note").performClick()
        rule.onAllNodesWithTag("undo_note").assertCountEquals(0)
        assertTrue(vm.ai.notes.isEmpty())
    }

    @Test
    fun aRoutineChangesOnlyAfterReviewAndAccept() {
        val vm = showCoach()
        val before = vm.routines.first()
        val count = vm.routines.size
        chat(vm, changeFor(vm))
        assertEquals(before, vm.routines.first())

        scrollTo("routine_change_review")
        rule.onNodeWithTag("routine_change_review").performClick()
        rule.onNodeWithText("Lighter first exercise").assertIsDisplayed()
        assertEquals(before, vm.routines.first())
        scrollTo("coach_change_accept")
        rule.onNodeWithTag("coach_change_accept").performClick()

        rule.waitForIdle()
        val after = vm.routines.first()
        assertEquals(before.id to before.folderName, after.id to after.folderName)
        assertEquals(before.notes, after.notes)
        assertEquals(count, vm.routines.size)
        val exercise = after.exercises.single()
        assertEquals(before.exercises.first().exerciseId, exercise.exerciseId)
        assertEquals(77, exercise.restSeconds)
        assertEquals(12.0, exercise.sets.single().weightKg, 0.001)
        rule.onNodeWithText("✓ Accepted, your routine was updated").assertExists()
        rule.onAllNodesWithTag("routine_change_review").assertCountEquals(0)
    }

    @Test
    fun aDeclinedChangeLeavesTheRoutineAlone() {
        val vm = showCoach()
        val before = vm.routines.toList()
        chat(vm, changeFor(vm))
        scrollTo("routine_change_review")
        rule.onNodeWithTag("routine_change_review").performClick()
        scrollTo("coach_change_decline")
        rule.onNodeWithTag("coach_change_decline").performClick()
        rule.onNodeWithText("Declined, nothing was changed").assertExists()
        assertEquals(before, vm.routines.toList())
        assertEquals(RoutineChangeStatus.DECLINED, vm.ai.currentChat!!.messages.last().routineChanges.single().status)
    }

    @Test
    fun aChangeReplacedDuringTheReviewCannotBeAccepted() {
        val vm = showCoach()
        val before = vm.routines.toList()
        chat(vm, changeFor(vm))
        scrollTo("routine_change_review")
        rule.onNodeWithTag("routine_change_review").performClick()
        rule.runOnIdle { vm.ai.settleRoutineChange(vm.assist.coachReview!!.change.id, RoutineChangeStatus.SUPERSEDED) }
        rule.onAllNodesWithTag("coach_change_accept").assertCountEquals(0)
        rule.runOnIdle { vm.assist.acceptCoachChange(asCopy = false) }
        assertEquals(before, vm.routines.toList())
    }

    @Test
    fun aChangeCanBeKeptNextToTheOriginal() {
        val vm = showCoach()
        val before = vm.routines.toList()
        chat(vm, changeFor(vm))
        scrollTo("routine_change_review")
        rule.onNodeWithTag("routine_change_review").performClick()
        scrollTo("coach_change_copy")
        rule.onNodeWithTag("coach_change_copy").performClick()
        rule.waitForIdle()
        assertEquals(before.size + 1, vm.routines.size)
        assertEquals(before, vm.routines.drop(1))
        assertEquals("${before.first().title} (coach)", vm.routines.first().title)
    }
}
