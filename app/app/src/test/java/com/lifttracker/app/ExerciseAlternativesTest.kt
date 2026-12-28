package com.lifttracker.app

import com.lifttracker.app.domain.ExerciseDefinition
import com.lifttracker.app.domain.ExerciseMeasure
import com.lifttracker.app.domain.SimilarExercises
import com.lifttracker.app.domain.WorkoutMechanics
import com.lifttracker.app.domain.WorkoutSession
import com.lifttracker.app.domain.keepingAlternativesOf
import com.lifttracker.app.export.ResolvedExercise
import com.lifttracker.app.export.RoutineCodec
import com.lifttracker.app.storage.SQLiteWorkoutStorage
import com.lifttracker.app.viewmodel.LiftTrackerViewModel
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Similar exercises first in the picker, and routine exercises with alternatives to switch between. */
class ExerciseAlternativesTest {
    init { TestTexts.use("en") }

    // ---------------------------------------------------------------- similar exercises

    /** The bundled library as the app reads it, as far as similarity needs it. */
    private val library: List<ExerciseDefinition> by lazy {
        val array = JSONArray(File("src/main/assets/${WorkoutMechanics.DATASET_ASSET_JSON}").readText())
        (0 until array.length()).map { i ->
            val o = array.getJSONObject(i)
            val secondary = o.optJSONArray("secondary_muscles") ?: JSONArray()
            val names = (0 until secondary.length()).map { secondary.getString(it) }
            ExerciseDefinition(
                id = o.getString("id"), title = o.getString("name"),
                primaryMuscle = WorkoutMechanics.mapBodyPartToMuscleGroup(o.getString("body_part"), o.getString("target")),
                secondaryMuscles = names.map { WorkoutMechanics.mapBodyPartToMuscleGroup("", it) }.distinct(),
                equipment = WorkoutMechanics.mapEquipmentString(o.getString("equipment")),
                targetMuscle = o.getString("target"), bodyPart = o.getString("body_part"),
                summaryNotes = "", instructions = emptyList(), coachingCues = emptyList(), secondaryTargets = names
            )
        }
    }

    private fun named(title: String) = library.first { it.title.equals(title, ignoreCase = true) }

    @Test
    fun variantsComeFirstThenTheSameMuscleThenTheRest() {
        val bench = named("Barbell Bench Press")
        val split = SimilarExercises.split(bench, library - bench)
        val titles = split.similar.map { it.title.lowercase() }
        assertTrue(titles.take(10).toString(), titles.take(10).all { "bench press" in it })
        assertTrue("dumbbell bench press" in titles.take(15))
        // Chest exercises of another kind are similar too, after the variants.
        val fly = titles.indexOfFirst { "fly" in it }
        assertTrue("$fly", fly > titles.indexOf("dumbbell bench press"))
        assertFalse(titles.any { "stretch" in it || "squat" in it || "leg press" in it })
        // Nothing is lost, and the rest keeps its order.
        assertEquals(library.size - 1, split.similar.size + split.others.size)
        assertEquals((library - bench).filter { it in split.others.toSet() }, split.others)
    }

    @Test
    fun aSharedWordAloneIsNotSimilar() {
        val curl = named("Dumbbell Biceps Curl")
        val similar = SimilarExercises.split(curl, library).similar.map { it.title.lowercase() }
        assertTrue(similar.take(10).toString(), similar.take(10).all { "curl" in it })
        assertFalse(similar.any { "leg curl" in it })
        assertEquals(setOf("bench", "press"), SimilarExercises.movementWords("Dumbbell Incline Bench Press"))
        assertEquals(setOf("pullup"), SimilarExercises.movementWords("Wide Grip Pull-Up"))
    }

    @Test
    fun anExerciseWithoutATargetGoesByItsMuscleGroup() {
        val custom = named("Barbell Bench Press").copy(id = "custom", title = "My press", targetMuscle = "", isCustom = true)
        val similar = SimilarExercises.split(custom, library).similar
        assertTrue(similar.isNotEmpty() && similar.all { it.primaryMuscle == custom.primaryMuscle })
    }

    // ---------------------------------------------------------------- alternatives

    private val benchId = "ex_bench_press"
    private val inclineId = "ex_incline_db_press"
    private val deadliftId = "ex_deadlift"

    private fun LiftTrackerViewModel.def(id: String) = exercises.first { it.id == id }

    /** The first sample routine, saved with an incline press as the alternative to its bench press. */
    private fun appWithAlternative(): LiftTrackerViewModel = LiftTrackerViewModel().apply {
        openEditRoutineEditor(routines.first())
        addRoutineDraftOption(0, def(inclineId))
        assertTrue(saveRoutineDraft())
    }

    @Test
    fun theEditorSavesAlternativesInTheRoutinesOrder() {
        val vm = appWithAlternative()
        val saved = vm.routines.first().exercises
        // The added one was on show when the routine was saved; the bench press stays first.
        assertEquals(listOf(benchId, inclineId), saved[0].options.map { it.exerciseId })
        assertEquals(saved[0].sets.size, saved[0].alternatives[0].sets.size)
        assertTrue(saved.drop(1).all { it.alternatives.isEmpty() })

        // Looking at the other option is no change; removing it is.
        vm.openEditRoutineEditor(vm.routines.first())
        vm.showRoutineDraftOption(0, 1)
        assertEquals(inclineId, vm.routineEditorExercises[0].exerciseId)
        assertFalse(vm.hasUnsavedRoutineDraftChanges())
        vm.removeShownRoutineDraftOption(0)
        assertEquals(benchId, vm.routineEditorExercises[0].exerciseId)
        assertTrue(vm.hasUnsavedRoutineDraftChanges())
        vm.removeShownRoutineDraftOption(0) // the last one stays
        assertEquals(benchId, vm.routineEditorExercises[0].exerciseId)
        // The same exercise can't be added twice.
        vm.addRoutineDraftOption(0, vm.def(benchId))
        assertTrue(vm.routineEditorExercises[0].alternatives.isEmpty())
    }

    @Test
    fun switchingKeepsEachExercisesOwnSets() {
        val vm = appWithAlternative()
        vm.startRoutineAsWorkout(vm.routines.first())
        val slotId = vm.activeExercises[0].id
        assertEquals(benchId, vm.activeExercises[0].exerciseId)
        vm.setSetReps(0, 0, 3)

        vm.showActiveExerciseOption(0, 1)
        assertEquals(inclineId, vm.activeExercises[0].exerciseId)
        assertEquals(slotId, vm.activeExercises[0].id)
        vm.setSetReps(0, 0, 15)
        vm.showActiveExerciseOption(0, 0)
        assertEquals(benchId, vm.activeExercises[0].exerciseId)
        assertEquals(3, vm.activeExercises[0].sets[0].reps)
        vm.showActiveExerciseOption(0, 1)
        assertEquals(15, vm.activeExercises[0].sets[0].reps)
        val ids = vm.activeExercises.flatMap { it.options }.flatMap { it.sets }.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun aDoneSetLocksTheChoiceUntilItIsUnticked() {
        val vm = appWithAlternative()
        vm.startRoutineAsWorkout(vm.routines.first())
        vm.toggleSetCompleted(0, 0)
        vm.showActiveExerciseOption(0, 1)
        assertEquals(benchId, vm.activeExercises[0].exerciseId)
        vm.toggleSetCompleted(0, 0)
        vm.showActiveExerciseOption(0, 1)
        assertEquals(inclineId, vm.activeExercises[0].exerciseId)
    }

    @Test
    fun replacingWithAnAlternativeTradesPlaces() {
        val vm = appWithAlternative()
        vm.startRoutineAsWorkout(vm.routines.first())
        val planned = vm.activeExercises[0].alternatives[0]
        vm.toggleSetCompleted(0, 0)
        vm.replaceActiveExercise(0, vm.def(inclineId))
        val entry = vm.activeExercises[0]
        assertEquals(planned.sets.drop(1), entry.sets.drop(1))
        assertEquals(planned.restTimerSeconds, entry.restTimerSeconds)
        assertEquals(inclineId, entry.exerciseId)
        assertTrue(entry.sets[0].completed) // as with any other replacement
        assertEquals(listOf(benchId, inclineId), entry.options.map { it.exerciseId })
        assertTrue(entry.alternatives.single().sets.none { it.completed })
        val ids = entry.options.flatMap { it.sets }.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun updatingTheRoutineKeepsItsOrderAndAlternatives() {
        val vm = appWithAlternative()
        vm.startRoutineAsWorkout(vm.routines.first())
        vm.showActiveExerciseOption(0, 1)
        vm.updateSourceRoutineFromActiveWorkout()
        assertEquals(listOf(benchId, inclineId), vm.routines.first().exercises[0].options.map { it.exerciseId })
        vm.toggleSetCompleted(0, 0)
        vm.finishActiveWorkout()
        // Only the exercise that was done counts in the log.
        assertEquals(inclineId, vm.workoutHistory.first().exercises[0].exerciseId)
        assertTrue(vm.lastPerformedSets(inclineId, "").isNotEmpty())

        // A workout without alternatives (logged before they were added) doesn't remove them.
        val session = vm.workoutHistory.first()
        val plain = session.copy(exercises = session.exercises.map { it.showingOption(0).copy(alternatives = emptyList()) })
        vm.updateSourceRoutineFromSession(plain)
        assertEquals(listOf(benchId, inclineId), vm.routines.first().exercises[0].options.map { it.exerciseId })
    }

    @Test
    fun routineFilesAndWorkoutsKeepAlternatives() {
        val vm = appWithAlternative()
        val routine = vm.routines.first()
        val read = RoutineCodec.parseRoutines(
            RoutineCodec.exportRoutines(listOf(routine)), { id, _ -> ResolvedExercise(id, ExerciseMeasure.WEIGHT_REPS) }
        ).single()
        assertEquals(routine.exercises.map { ex -> ex.options.map { it.exerciseId } }, read.exercises.map { ex -> ex.options.map { it.exerciseId } })
        assertEquals(routine.exercises[0].alternatives[0].targetWeightKg, read.exercises[0].alternatives[0].targetWeightKg, 0.001)

        // A file that names an exercise twice in one place gives it once.
        val main = routine.exercises[0]
        val twice = routine.copy(exercises = listOf(main.copy(alternatives = main.options + main.alternatives)))
        val once = RoutineCodec.parseRoutines(
            RoutineCodec.exportRoutines(listOf(twice)), { id, _ -> ResolvedExercise(id, ExerciseMeasure.WEIGHT_REPS) }
        ).single()
        assertEquals(listOf(benchId, inclineId), once.exercises[0].options.map { it.exerciseId })

        vm.startRoutineAsWorkout(routine)
        vm.showActiveExerciseOption(0, 1)
        val session = WorkoutSession("w", "W", 1L, 2L, exercises = vm.activeExercises.toList())
        val restored = SQLiteWorkoutStorage.workoutSessionFromJson(SQLiteWorkoutStorage.workoutSessionToJson(session), "x", 0L)!!
        assertEquals(session.exercises, restored.exercises)
        assertEquals(1, restored.exercises[0].optionIndex)
    }

    @Test
    fun aRoutineFromTheAiKeepsTheAlternativesOfExercisesItKept() {
        val before = appWithAlternative().routines.first().exercises
        val proposed = before.reversed().map { it.copy(alternatives = emptyList(), targetReps = 5) }
        val merged = proposed.keepingAlternativesOf(before)
        assertEquals(listOf(inclineId), merged.last().alternatives.map { it.exerciseId })
        assertEquals(5, merged.last().targetReps)
        val swapped = listOf(proposed.last().copy(exerciseId = deadliftId)).keepingAlternativesOf(before)
        assertTrue(swapped.single().alternatives.isEmpty())
        // The alternative made the main exercise: the old main one becomes its alternative.
        val promoted = listOf(proposed.last().copy(exerciseId = inclineId)).keepingAlternativesOf(before)
        assertEquals(listOf(inclineId, benchId), promoted.single().options.map { it.exerciseId })
        // The alternative added as an exercise of its own isn't in the routine twice.
        val both = listOf(before[0].copy(alternatives = emptyList()), before[0].alternatives[0]).keepingAlternativesOf(listOf(before[0]))
        assertEquals(listOf(listOf(benchId), listOf(inclineId)), both.map { ex -> ex.options.map { it.exerciseId } })
    }
}
