package com.lifttracker.app

import com.lifttracker.app.domain.ExerciseMeasure
import com.lifttracker.app.domain.RoutineTemplate
import com.lifttracker.app.domain.WorkoutSession
import com.lifttracker.app.domain.markingChangedSets
import com.lifttracker.app.export.ResolvedExercise
import com.lifttracker.app.export.RoutineCodec
import com.lifttracker.app.viewmodel.LiftTrackerViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** A routine uses the weight last used, unless it was changed by hand in the routine since. */
class RoutineWeightsTest {
    init { TestTexts.use("en") }

    private val benchId = "ex_bench_press"

    private val LiftTrackerViewModel.routine: RoutineTemplate get() = routines.first()

    /** Logs [weightKg] × [reps] for every set of the routine's first exercise. */
    private fun LiftTrackerViewModel.train(weightKg: Double, reps: Int = 6) {
        startRoutineAsWorkout(routine)
        activeExercises[0].sets.indices.forEach { set ->
            setSetWeightInCurrentUnit(0, set, weightKg)
            setSetReps(0, set, reps)
            toggleSetCompleted(0, set)
        }
        finishActiveWorkout()
        nextMoment()
    }

    /** Two things done in the same millisecond have no order. */
    private fun nextMoment() = Thread.sleep(3)

    private fun LiftTrackerViewModel.startingSets() = run {
        startRoutineAsWorkout(routine)
        activeExercises[0].sets.also { discardActiveWorkout() }
    }

    private fun appThatLifted(weightKg: Double) = LiftTrackerViewModel().apply {
        assertEquals(benchId, routine.exercises[0].exerciseId)
        train(weightKg)
    }

    @Test
    fun theRoutineAndItsEditorShowTheLastUsedWeight() {
        val vm = appThatLifted(111.0)
        val saved = vm.routine
        val shown = vm.currentPlan(saved).exercises[0]
        assertEquals(111.0, shown.targetWeightKg, 0.01)
        // Only the weight follows the last workout; the planned reps stay the plan's.
        assertEquals(saved.exercises[0].targetReps, shown.targetReps)

        vm.openEditRoutineEditor(saved)
        assertTrue(vm.routineEditorExercises[0].sets.all { it.weightKg == 111.0 })
        assertEquals(saved.exercises[0].plannedSets.map { it.reps }, vm.routineEditorExercises[0].sets.map { it.reps })
        assertFalse(vm.hasUnsavedRoutineDraftChanges())
        // Saving without touching a number doesn't pin the weight.
        assertTrue(vm.saveRoutineDraft())
        vm.train(115.0)
        assertTrue(vm.startingSets().all { it.weightKg == 115.0 })
    }

    @Test
    fun aWeightChangedInTheRoutineCountsUntilTheExerciseIsDoneAgain() {
        val vm = appThatLifted(111.0)
        vm.openEditRoutineEditor(vm.routine)
        vm.setRoutineDraftWeightInCurrentUnit(0, 0, 90.0)
        val planned = vm.routineEditorExercises[0].sets[0]
        assertTrue(vm.saveRoutineDraft())
        nextMoment()

        val sets = vm.startingSets()
        assertEquals(90.0, sets[0].weightKg, 0.01)
        assertEquals(planned.reps, sets[0].reps)
        assertTrue(sets[0].previousText, "111" in sets[0].previousText)
        // The sets that weren't changed still follow the last workout.
        assertTrue(sets.drop(1).all { it.weightKg == 111.0 })
        assertEquals(90.0, vm.currentPlan(vm.routine).exercises[0].plannedSets[0].weightKg, 0.01)

        vm.train(95.0)
        assertTrue(vm.startingSets().all { it.weightKg == 95.0 })
    }

    @Test
    fun aRepChangeInTheRoutineCountsToo() {
        val vm = appThatLifted(111.0)
        vm.openEditRoutineEditor(vm.routine)
        vm.setRoutineDraftReps(0, 0, 12)
        assertTrue(vm.saveRoutineDraft())
        val set = vm.startingSets()[0]
        assertEquals(12, set.reps)
        assertEquals(111.0, set.weightKg, 0.01)
    }

    @Test
    fun theChangeSurvivesSavingButNotImportingAFile() {
        val vm = appThatLifted(111.0)
        vm.openEditRoutineEditor(vm.routine)
        vm.adjustRoutineDraftWeight(0, 0, 5.0)
        assertTrue(vm.saveRoutineDraft())
        val json = RoutineCodec.exportRoutines(listOf(vm.routine))
        val read = RoutineCodec.parseRoutines(json, { id, _ -> ResolvedExercise(id, ExerciseMeasure.WEIGHT_REPS) }).single()
        assertEquals(vm.routine.exercises[0].sets[0].setByHandAtEpochMs, read.exercises[0].sets[0].setByHandAtEpochMs)
        assertTrue(read.exercises[0].sets[0].setByHandAtEpochMs > 0L)

        assertEquals(1, vm.importRoutinesFromText(json))
        assertTrue(vm.startingSets().all { it.weightKg == 111.0 })
    }

    @Test
    fun aWorkoutLoggedWithoutSetTimesGoesByItsEnd() {
        val vm = appThatLifted(111.0)
        val session: WorkoutSession = vm.workoutHistory.first()
        vm.workoutHistory[0] = session.copy(exercises = session.exercises.map { ex ->
            ex.copy(sets = ex.sets.map { it.copy(completedAtEpochMs = 0L) })
        })
        vm.openEditRoutineEditor(vm.routine)
        vm.setRoutineDraftWeightInCurrentUnit(0, 0, 90.0)
        assertTrue(vm.saveRoutineDraft())
        // The workout's end is rounded up to a full second, so move it clearly before or after the edit.
        val editedSec = System.currentTimeMillis() / 1000L
        vm.workoutHistory[0] = vm.workoutHistory[0].copy(endTimeEpochSeconds = editedSec - 10L)
        assertEquals(90.0, vm.startingSets()[0].weightKg, 0.01)
        vm.workoutHistory[0] = vm.workoutHistory[0].copy(endTimeEpochSeconds = editedSec + 10L)
        assertEquals(111.0, vm.startingSets()[0].weightKg, 0.01)
    }

    @Test
    fun anotherExerciseInItsPlaceStartsFromItsOwnLastWeight() {
        val vm = appThatLifted(111.0)
        val bench = vm.exercises.first { it.id == benchId }
        // Picked for a new routine, it comes with its last used weight.
        vm.openNewRoutineEditor("New")
        vm.addExerciseToRoutineDraft(bench)
        assertTrue(vm.routineEditorExercises[0].sets.all { it.weightKg == 111.0 })

        // A weight typed for one exercise isn't meant for the one replacing it.
        val other = vm.exercises.first { def -> def.id != benchId && vm.lastPerformedSets(def.id, def.title).isEmpty() }
        vm.addExerciseToRoutineDraft(other)
        vm.setRoutineDraftWeightInCurrentUnit(1, 0, 33.0)
        vm.replaceRoutineDraftExercise(1, bench)
        assertEquals(111.0, vm.routineEditorExercises[1].sets[0].weightKg, 0.01)
        assertEquals(0L, vm.routineEditorExercises[1].sets[0].setByHandAtEpochMs)
    }

    @Test
    fun onlyTheSetsAnAcceptedProposalChangesAreMarked() {
        val vm = appThatLifted(111.0)
        val current = vm.currentPlan(vm.routine).exercises
        val proposed = current.map { ex -> ex.copy(sets = ex.plannedSets.mapIndexed { i, set -> if (i == 0) set.copy(weightKg = 113.5) else set.copy(weightKg = set.weightKg + 0.05) }) }
        val marked = proposed.markingChangedSets(current, 5_000L)[0].sets.map { it.setByHandAtEpochMs }
        assertEquals(5_000L, marked[0])
        assertTrue(marked.drop(1).all { it == 0L })

        // An exercise or a set that wasn't there before was agreed to as well.
        assertTrue(proposed.markingChangedSets(emptyList(), 5_000L).flatMap { it.sets }.all { it.setByHandAtEpochMs == 5_000L })
        val longer = current.map { it.copy(sets = it.plannedSets + it.plannedSets.last()) }.markingChangedSets(current, 5_000L)[0].sets
        assertEquals(5_000L, longer.last().setByHandAtEpochMs)
        assertTrue(longer.dropLast(1).all { it.setByHandAtEpochMs == 0L })
    }

    @Test
    fun setsKeepTheWeightOnScreenWhenOneBeforeThemIsRemoved() {
        val vm = LiftTrackerViewModel()
        vm.startRoutineAsWorkout(vm.routine)
        val count = vm.activeExercises[0].sets.size
        (0 until count).forEach { set ->
            vm.setSetWeightInCurrentUnit(0, set, 80.0 + 10 * set)
            vm.toggleSetCompleted(0, set)
        }
        vm.finishActiveWorkout()
        nextMoment()

        vm.openEditRoutineEditor(vm.routine)
        vm.removeSetFromRoutineDraftExercise(0, 0)
        val shown = vm.routineEditorExercises[0].sets.map { it.weightKg }
        assertTrue(vm.saveRoutineDraft())
        assertEquals(shown, vm.currentPlan(vm.routine).exercises[0].sets.map { it.weightKg })
        assertEquals(shown, vm.startingSets().map { it.weightKg })
    }
}
