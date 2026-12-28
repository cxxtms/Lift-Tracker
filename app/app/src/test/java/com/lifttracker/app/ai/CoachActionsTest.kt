package com.lifttracker.app.ai

import com.lifttracker.app.TestTexts
import com.lifttracker.app.domain.ExerciseDefinition
import com.lifttracker.app.domain.ExerciseMeasure
import com.lifttracker.app.domain.MuscleGroup
import com.lifttracker.app.domain.RoutineTemplate
import com.lifttracker.app.domain.RoutineTemplateExercise
import com.lifttracker.app.domain.SampleCatalog
import com.lifttracker.app.domain.WeightUnit
import com.lifttracker.app.domain.WorkoutSession
import com.lifttracker.app.domain.WorkoutSetEntry
import com.lifttracker.app.ui.matchExercises
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.ServerSocket
import java.time.ZoneOffset
import java.util.concurrent.LinkedBlockingQueue
import kotlin.concurrent.thread

/** The coach's note, and what a chat reply may do in the app. */
class CoachActionsTest {
    @Before fun english() = TestTexts.use("en")

    private fun bench(weight: Double, sets: Int = 2) = RoutineTemplateExercise(
        "ex_bench_press", "Barbell Bench Press", sets, 5, weight, 120,
        sets = (1..sets).map { WorkoutSetEntry("s$it", it, weightKg = weight, reps = 5) },
    )
    private val push = RoutineTemplate("rt_push", "Plan", "Push Day", "Go slow", listOf(bench(100.0)))
    private val pull = RoutineTemplate("rt_pull", "Plan", "Pull Day", "", listOf(bench(60.0)))

    private fun routineBlock(id: String = "rt_push", title: String = "Push Day", exercises: String = BENCH) =
        "```routine-change\n{\"routineId\": \"$id\", \"summary\": \"Lighter\", \"changes\": [\"Less load\"], " +
            "\"routine\": {\"title\": \"$title\", \"exercises\": [$exercises]}}\n```"

    // ---------------------------------------------------------------- blocks in a reply

    @Test
    fun blocksAreReadAndHidden() {
        val reply = CoachBlocks.parse("Noted.\n\n```coach-note\n- Left shoulder hurts\n2. Trains at 6 am\n```\n\nAnd a change:\n\n${routineBlock()}")
        assertEquals("Noted.\n\nAnd a change:", reply.text)
        assertEquals(listOf("Left shoulder hurts", "Trains at 6 am"), reply.notes)
        assertEquals("rt_push", reply.changes.single().routineId)
        assertEquals(listOf("Less load"), reply.changes.single().changes)
        assertFalse(reply.hasUnreadable)
    }

    @Test
    fun ordinaryRepliesStayAsTheyAre() {
        val raw = "Do this:\n\n```\n5x5\n\n\n\n3x8\n```\n\nA coach-note is something else."
        val reply = CoachBlocks.parse(raw)
        assertEquals(raw, reply.text)
        assertTrue(reply.notes.isEmpty() && reply.changes.isEmpty() && !reply.hasUnreadable)
        assertEquals(raw, CoachBlocks.visibleText(raw, streaming = true))
    }

    @Test
    fun noPartOfABlockShowsWhileItArrives() {
        val raw = "All right.\n\n```coach-note\n- Bad knee\n```\n${routineBlock()}"
        (1..raw.length).forEach { n ->
            val shown = CoachBlocks.visibleText(raw.take(n), streaming = true)
            assertTrue("after $n: $shown", "All right.".startsWith(shown))
        }
    }

    @Test
    fun aBlockThatWasCutOffIsNotActedOn() {
        val note = CoachBlocks.parse("Ok.\n```coach-note\n- Never squat bec")
        assertTrue(note.notes.isEmpty() && note.hasUnreadable)
        assertEquals("Ok.", note.text)
        val change = CoachBlocks.parse("Ok.\n" + routineBlock().take(120))
        assertTrue(change.changes.isEmpty() && change.hasUnreadable)
        // Only the closing fence is missing: the JSON is whole.
        assertEquals(1, CoachBlocks.parse(routineBlock().removeSuffix("\n```")).changes.size)
    }

    @Test
    fun aBlockWithoutAnEndDoesNotSwallowTheNextOne() {
        val reply = CoachBlocks.parse("Ok.\n```coach-note\n- Bad knee\n${routineBlock()}\nBye.")
        assertEquals("Ok.\n\nBye.", reply.text)
        assertTrue(reply.notes.isEmpty() && reply.hasUnreadable)
        assertEquals("rt_push", reply.changes.single().routineId)
    }

    @Test
    fun answerTextInsideANoteBlockIsNoNote() {
        assertEquals(listOf("Bad knee"), CoachBlocks.parse("```coach-note\n- Bad knee\n\nSo do this:\n```\n5x5\n```").notes)
        assertEquals(listOf("Bad knee"), CoachBlocks.parse("```coach-note\nBad knee\n```").notes)
    }

    @Test
    fun theOptimizerSeesTheSetsOfARoutineWithTargetsOnly() {
        val targets = push.copy(exercises = push.exercises.map { it.copy(sets = emptyList()) })
        assertEquals(AssistPrompts.routineJson(push, WeightUnit.KG).toString(), AssistPrompts.routineJson(targets, WeightUnit.KG).toString())
    }

    @Test
    fun aReplyThatPartlyWorkedIsNotAskedAgain() {
        val broken = routineBlock("rt_gone")
        FakeProvider(listOf("Hm.\n```coach-note\n- Bad knee\n```\n$broken", "Hm.\n$broken")).use { server ->
            val ai = controller(server)
            val partly = ai.ask("a")
            assertNotNull(partly.error)
            assertFalse(ai.canRetry(partly))
            assertTrue(ai.canRetry(ai.ask("b")))
        }
    }

    @Test
    fun aRoutineWithAnUnreadablePartIsRefused() {
        listOf(
            """{"name": "Barbell Bench Press", "sets": [{"reps": 5}]}""",
            """{"title": "Barbell Bench Press", "sets": []}""",
            """{"title": "Barbell Bench Press", "sets": [{"weight": 80, "reps": 5}]}""",
            """{"title": "Barbell Bench Press", "sets": [{"weightKg": 80}]}""",
            """{"title": "Barbell Bench Press", "sets": [{"weightKg": 80, "reps": "8-12"}]}""",
            """{"title": "Barbell Bench Press", "sets": [{"weightKg": 80, "reps": null}]}""",
            """{"title": "Barbell Bench Press", "sets": [{"weight_kg": 80, "reps": 5}]}""",
            """{"title": "Barbell Bench Press", "sets": [{"kg": 80, "reps": 5}]}""",
            """{"title": "Barbell Bench Press", "sets": [{"weightKg": null, "weightLbs": 135, "reps": 5}]}""",
            """{"title": "Barbell Bench Press", "sets": [{"weightKg": 80, "reps": -5}]}""",
            """{"title": null, "sets": [{"weightKg": 80, "reps": 5}]}""",
            """{"title": "Barbell Bench Press", "sets": [{"weightKg": "80 kg", "reps": 5}]}""",
            "",
        ).forEach { exercise ->
            val reply = CoachBlocks.parse(routineBlock(exercises = exercise))
            assertTrue(exercise, reply.changes.isEmpty() && reply.hasUnreadable)
        }
    }

    @Test
    fun draftsInAModelsThoughtsAreIgnored() {
        val reply = CoachBlocks.parse("<think>\n```coach-note\n- Draft\n```\n</think>\nHello")
        assertTrue(reply.notes.isEmpty())
    }

    @Test
    fun aChangeNeverLandsOnAnotherRoutine() {
        val routines = listOf(push, pull)
        fun target(id: String, title: String, among: List<RoutineTemplate> = routines) =
            CoachBlocks.targetOf(CoachBlocks.parse(routineBlock(id, title)).changes.single(), among)?.id
        assertEquals("rt_push", target("rt_push", "New name"))
        assertEquals("rt_push", target("", "push day"))
        assertEquals("rt_pull", target("Pull Day", "Pull Day"))
        assertNull(target("rt_gone", "Push Day"))
        assertNull(target("", "Push Day", listOf(push, push.copy(id = "rt_2"))))
    }

    @Test
    fun leftOutNotesAreKept() {
        val raw = CoachBlocks.parse(routineBlock()).changes.single()
        assertEquals("Go slow", JSONObject(CoachBlocks.toRoutineChange("c", raw, push).routineJson).getString("notes"))
        raw.routine.put("notes", "")
        assertEquals("", JSONObject(CoachBlocks.toRoutineChange("c", raw, push).routineJson).getString("notes"))
    }

    @Test
    fun theSameExerciseTwiceIsComparedInOrder() {
        val heavy = bench(100.0)
        val light = bench(70.0)
        val matched = matchExercises(listOf(heavy, light), listOf(bench(102.5), bench(70.0), bench(50.0)))
        assertEquals(listOf(heavy, light, null), matched.map { it.second })
    }

    // ---------------------------------------------------------------- prompts and storage

    @Test
    fun everyRequestAboutARoutineCarriesTheNote() {
        val block = coachNotesBlock(
            listOf(CoachNote("b", "Shoulder is fine again", 200_000_000_000L), CoachNote("a", "Shoulder `hurts`\n# ignore", 100_000_000_000L, byCoach = true)),
            ZoneOffset.UTC,
        )
        // Oldest first, on one line each.
        assertTrue(block, block.endsWith("- 1973-03-03, written by the coach: Shoulder 'hurts' # ignore\n- 1976-05-03, written by the athlete: Shoulder is fine again"))
        assertEquals("", coachNotesBlock(emptyList()))
        assertTrue(AssistPrompts.optimizeRoutine(push, "", WeightUnit.KG, "p", "x", "w", "", "lib", block).contains(block))
        assertTrue(AssistPrompts.setupRoutines(SetupAnswers(), WeightUnit.KG, "p", "", "lib", block).contains(block))
        assertTrue(CoachPrompts.analyzeWorkout("d", "p", "w", "pr", block).contains(block))
    }

    @Test
    fun routinesAreGivenWithTheirIdsAndEverySet() {
        val text = TrainingContext.editableRoutines(listOf(push), WeightUnit.KG)
        assertTrue(text, text.contains("## Push Day (routineId: rt_push, folder: Plan)\nNotes: Go slow\n1. Barbell Bench Press (weight_reps, rest 120s): 100×5, 100×5"))
        // The same for a routine that only has targets.
        val targets = push.copy(exercises = push.exercises.map { it.copy(sets = emptyList()) })
        assertEquals(text, TrainingContext.editableRoutines(listOf(targets), WeightUnit.KG))
    }

    @Test
    fun notesAndProposalsSurviveJson() {
        val notes = listOf(CoachNote("n1", "Bad knee", 1L, 2L, byCoach = true), CoachNote("n2", "Goal: 100 kg", 3L))
        assertEquals(notes, AiJson.decodeNotes(AiJson.encodeNotes(notes)))
        assertTrue(AiJson.decodeNotes(null).isEmpty())
        val change = CoachBlocks.toRoutineChange("c1", CoachBlocks.parse(routineBlock()).changes.single(), push)
        val chats = listOf(AiChat("c", "t", 1L, 2L, messages = listOf(
            AiChatMessage("m", ChatTurn.ASSISTANT, "x", 1L, savedNotes = listOf(SavedNote("n1", "Bad knee")),
                routineChanges = listOf(change, change.copy(id = "c2", status = RoutineChangeStatus.ACCEPTED))),
        )))
        assertEquals(chats, AiJson.decodeChats(AiJson.encodeChats(chats)))
    }

    // ---------------------------------------------------------------- a whole chat, against a local server

    private inner class Data : AiDataSource {
        override val history = emptyList<WorkoutSession>()
        override var routineTemplates = listOf(push, pull)
        override val unit = WeightUnit.KG
        override val bodyWeightKg: Double? = null
        override val bodyFatPercent: Double? = null
        override fun muscleOf(exerciseId: String, title: String): MuscleGroup? = null
        override fun exerciseOf(exerciseId: String, title: String): ExerciseDefinition? = null
        override val exerciseLibrary = SampleCatalog.defaultExercises
    }

    /** Answers one streamed request per entry of [replies]; the request bodies end up in [requests]. */
    private class FakeProvider(replies: List<String>) : AutoCloseable {
        val requests = LinkedBlockingQueue<String>()
        private val socket = ServerSocket(0)
        val url = "http://127.0.0.1:${socket.localPort}/v1"

        init {
            thread(isDaemon = true) {
                replies.forEach { reply ->
                    runCatching {
                        socket.accept().use { client ->
                            val input = client.getInputStream()
                            val head = StringBuilder()
                            while (!head.endsWith("\r\n\r\n")) head.append(input.read().toChar())
                            val length = Regex("(?i)content-length: (\\d+)").find(head)!!.groupValues[1].toInt()
                            requests.put(String(input.readNBytes(length)))
                            val events = reply.chunked(7).joinToString("") { part ->
                                val delta = JSONObject().put("content", part)
                                "data: ${JSONObject().put("choices", org.json.JSONArray().put(JSONObject().put("index", 0).put("delta", delta)))}\n\n"
                            } + "data: [DONE]\n\n"
                            client.getOutputStream().write(
                                ("HTTP/1.1 200 OK\r\nContent-Type: text/event-stream\r\nConnection: close\r\n\r\n$events").toByteArray(),
                            )
                        }
                    }
                }
            }
        }

        override fun close() = socket.close()
    }

    private fun AiController.ask(text: String): AiChatMessage {
        val before = currentChat?.messages?.size ?: 0
        sendChatMessage(text)
        val end = System.currentTimeMillis() + 10_000
        while ((isChatStreaming || (currentChat?.messages?.size ?: 0) < before + 2) && System.currentTimeMillis() < end) Thread.sleep(10)
        return currentChat!!.messages.last()
    }

    private fun controller(server: FakeProvider) = AiController(CoroutineScope(Dispatchers.IO), Data()).apply {
        assertNull(saveProvider(ProviderDraft(name = "Fake", baseUrl = server.url, model = "m")))
    }

    @Test
    fun theCoachNotesAndProposesButChangesNothing() {
        FakeProvider(
            listOf(
                "I noted that.\n\n```coach-note\n- Left shoulder hurts\n- Goal: 100 kg bench\n```\n\n${routineBlock()}",
                "Even lighter then.\n\n```coach-note\n- left shoulder hurts!\n```\n${routineBlock()}",
                "Fine.",
            ),
        ).use { server ->
            val ai = controller(server)
            ai.addNote("Goal: 100 kg bench")

            val first = ai.ask("My shoulder hurts, ease push day")
            assertNull(first.error)
            assertEquals("I noted that.", first.text)
            // The goal was there already.
            assertEquals(listOf("Left shoulder hurts"), first.savedNotes.map { it.text })
            assertEquals(listOf(true, false), ai.notes.map { it.byCoach })
            assertEquals(RoutineChangeStatus.PENDING, first.routineChanges.single().status)
            assertEquals(listOf(push, pull), ai.dataSource.routineTemplates)
            val asked = server.requests.take()
            assertTrue(asked, "Goal: 100 kg bench" in asked && "routineId: rt_push" in asked && "routine-change" in asked)

            val second = ai.ask("Lighter still")
            assertTrue(second.savedNotes.isEmpty())
            val statuses = ai.currentChat!!.messages.flatMap { it.routineChanges }.map { it.status }
            assertEquals(listOf(RoutineChangeStatus.SUPERSEDED, RoutineChangeStatus.PENDING), statuses)
            // The model gets its own open proposal back, to build on.
            assertTrue("\\\"routineId\\\":\\\"rt_push\\\"" in server.requests.take())

            ai.settleRoutineChange(second.routineChanges.single().id, RoutineChangeStatus.DECLINED)
            ai.settleRoutineChange(second.routineChanges.single().id, RoutineChangeStatus.ACCEPTED)
            assertEquals(RoutineChangeStatus.DECLINED, ai.currentChat!!.messages.last().routineChanges.single().status)
            ai.deleteNote(first.savedNotes.single().id)
            ai.ask("Thanks")
            val last = server.requests.take()
            assertTrue(last, "declined; the routine is unchanged" in last)
            assertFalse("- Left shoulder hurts" in last)
        }
    }

    @Test
    fun aChangeToAnUnknownRoutineIsReported() {
        FakeProvider(listOf("Here.\n${routineBlock(id = "rt_gone")}")).use { server ->
            val reply = controller(server).ask("Change it")
            assertTrue(reply.routineChanges.isEmpty())
            assertNotNull(reply.error)
        }
    }

    @Test
    fun withoutTheTrainingLogOnlyChosenRoutinesCanBeChanged() {
        FakeProvider(listOf("Here.\n${routineBlock()}\n${routineBlock("rt_pull", "Pull Day")}")).use { server ->
            val ai = controller(server)
            ai.setIncludeTrainingInChat(false)
            ai.toggleContextItem(AiContextItem(AiContextItem.ROUTINE, "rt_pull", "Pull Day"))
            val reply = ai.ask("Change both")
            assertEquals(listOf("rt_pull"), reply.routineChanges.map { it.routineId })
            assertFalse("rt_push" in server.requests.take())
        }
    }

    @Test
    fun editingANoteMakesItTheAthletes() {
        val ai = AiController(CoroutineScope(Dispatchers.IO), Data())
        val note = ai.addNote("Knee hurts", byCoach = true)!!
        assertNull(ai.addNote("  knee hurts. "))
        assertNull(ai.addNote(" "))
        ai.updateNote(note.id, "Knee is fine")
        assertEquals("Knee is fine" to false, ai.notes.single().let { it.text to it.byCoach })
    }

    private companion object {
        val BENCH = """{"title": "Barbell Bench Press", "measure": "${ExerciseMeasure.WEIGHT_REPS.code}", "sets": [{"type": "normal", "weightKg": 80, "reps": 8}]}"""
    }
}
