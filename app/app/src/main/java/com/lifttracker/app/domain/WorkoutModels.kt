package com.lifttracker.app.domain

import androidx.annotation.StringRes
import com.lifttracker.app.R
import com.lifttracker.app.l10n.str
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Core domain constants & calculations extracted from the target APK:
 * - TimerNotificationModule.timerVolumeFromSetting
 * - WorkoutStorageModule$SQLiteWorkoutStorage
 * - HealthConnect
 * - WearOSConnectorModule & WearListenerService
 */
object WorkoutMechanics {
    // hasaneyldrm/exercises-dataset raw GitHub media base URL
    const val DATASET_REPO_URL: String = "https://github.com/hasaneyldrm/exercises-dataset"
    const val DATASET_RAW_BASE_URL: String = "https://raw.githubusercontent.com/hasaneyldrm/exercises-dataset/main/"
    const val DATASET_ASSET_JSON: String = "exercises_dataset.json"

    // TimerNotificationModule.timerVolumeFromSetting(String) -> Float
    const val TIMER_VOLUME_OFF: Float = 0.0f
    const val TIMER_VOLUME_LOW: Float = 0.2f
    const val TIMER_VOLUME_NORMAL: Float = 0.6f
    const val TIMER_VOLUME_HIGH: Float = 1.0f

    // TimerNotificationModule.startOrUpdateForegroundService fallback indices
    const val DEFAULT_EXERCISE_INDEX: Int = -1
    const val DEFAULT_SET_INDEX: Int = -1

    // Health Connect (values of HealthConnectClient.SDK_*)
    const val HEALTH_CONNECT_PROVIDER_PACKAGE: String = "com.google.android.apps.healthdata"
    const val HEALTH_CONNECT_SDK_UNAVAILABLE: Int = 1
    const val HEALTH_CONNECT_SDK_UPDATE_REQUIRED: Int = 2
    const val HEALTH_CONNECT_SDK_AVAILABLE: Int = 3
    const val HEALTH_CONNECT_PERMISSION_COUNT: Int = 9

    // SQLiteWorkoutStorage constants
    const val SQLITE_STORAGE_DIR: String = "BigStorage"
    const val SQLITE_DB_NAME: String = "workouts.sqlite"
    const val SQLITE_OPEN_CREATE_IF_NECESSARY: Int = 0x10000000 // 268435456
    const val SQLITE_CONFLICT_REPLACE: Int = 5

    // Epley 1RM divisor
    const val EPLEY_1RM_DIVISOR: Double = 30.0

    fun timerVolumeFromSetting(setting: String?): Float {
        return when (setting) {
            "off" -> TIMER_VOLUME_OFF
            "low" -> TIMER_VOLUME_LOW
            "normal", null -> TIMER_VOLUME_NORMAL
            "high" -> TIMER_VOLUME_HIGH
            else -> TIMER_VOLUME_HIGH
        }
    }

    /**
     * Epley 1RM estimation formula: weight * (1 + reps / 30.0) for reps > 1
     */
    fun estimateOneRepMax(weightKg: Double, reps: Int): Double {
        if (reps <= 0 || weightKg <= 0.0) return 0.0
        if (reps == 1) return weightKg
        return weightKg * (1.0 + reps.toDouble() / EPLEY_1RM_DIVISOR)
    }

    /**
     * Set volume in kg (warmup sets are excluded from working volume)
     */
    fun calculateSetVolume(weightKg: Double, reps: Int, setType: SetType, completed: Boolean): Double {
        if (!completed || setType == SetType.WARMUP) return 0.0
        return weightKg * reps.toDouble()
    }

    /**
     * Estimated workout calories burned for Health Connect TotalCaloriesBurnedRecord
     */
    fun estimateWorkoutCalories(durationSeconds: Long, completedWorkingSets: Int): Double {
        val minutes = durationSeconds.toDouble() / 60.0
        return ((minutes * 6.2) + (completedWorkingSets * 4.5)).coerceAtLeast(15.0)
    }

    fun formatDuration(seconds: Long): String {
        val hrs = seconds / 3600
        val mins = (seconds % 3600) / 60
        val secs = seconds % 60
        return if (hrs > 0) {
            String.format("%d:%02d:%02d", hrs, mins, secs)
        } else {
            String.format("%02d:%02d", mins, secs)
        }
    }

    fun convertWeightForDisplay(weightKg: Double, unit: WeightUnit): Double {
        return when (unit) {
            WeightUnit.KG -> weightKg
            WeightUnit.LBS -> ((weightKg * unit.factorFromKg) * 2.0).roundToInt() / 2.0
        }
    }

    fun formatWeightValue(weightKg: Double, unit: WeightUnit): String {
        val converted = convertWeightForDisplay(weightKg, unit)
        return if (converted % 1.0 == 0.0) {
            String.format(Locale.US, "%.0f", converted)
        } else {
            String.format(Locale.US, "%.1f", converted)
        }
    }

    fun formatWeight(weightKg: Double, unit: WeightUnit): String {
        return "${formatWeightValue(weightKg, unit)} ${unit.label}"
    }

    /** "2:30", "0:45" — or "Off" for a disabled rest timer. */
    fun formatRest(seconds: Int): String =
        if (seconds <= 0) str(R.string.rest_off) else String.format(Locale.US, "%d:%02d", seconds / 60, seconds % 60)

    fun formatClock(seconds: Int): String =
        String.format(Locale.US, "%d:%02d", seconds.coerceAtLeast(0) / 60, seconds.coerceAtLeast(0) % 60)

    fun formatDistance(meters: Double): String {
        val m = meters.coerceAtLeast(0.0)
        return if (m % 1.0 == 0.0) "${m.toLong()} m" else String.format(Locale.US, "%.1f m", m)
    }

    /**
     * The completed sets of [exerciseId] in the most recent workout that has any. Exercises are
     * matched by id, or by title for workouts imported under another id.
     */
    fun lastPerformedSets(
        history: List<WorkoutSession>,
        exerciseId: String,
        exerciseTitle: String
    ): List<WorkoutSetEntry> = lastPerformedSets(history, ExerciseFamily(setOf(exerciseId), listOf(exerciseTitle)))

    /** [lastPerformedSets] for an exercise together with its aliases. */
    fun lastPerformedSets(history: List<WorkoutSession>, family: ExerciseFamily): List<WorkoutSetEntry> =
        lastPerformance(history, family)?.sets.orEmpty()

    /** [lastPerformedSets] with the time the last of them was done; null when there are none. */
    fun lastPerformance(history: List<WorkoutSession>, family: ExerciseFamily): LastPerformance? = history
        .sortedByDescending { it.endTimeEpochSeconds }
        .firstNotNullOfOrNull { session ->
            session.exercises
                .filter { family.matches(it) }
                .flatMap { ex -> ex.sets.filter { it.completed } }
                .takeIf { it.isNotEmpty() }
                ?.let { sets ->
                    // Sets logged before their times were recorded, or imported, go by the workout's end.
                    val doneAt = sets.maxOf { it.completedAtEpochMs }.takeIf { it > 0L }
                    LastPerformance(sets, doneAt ?: (session.endTimeEpochSeconds * 1000L))
                }
        }

    /**
     * Pairs each planned set with the set it should start from: the set done last time at the same
     * position among warm-ups or among working sets. Extra planned sets repeat the last one of
     * their kind; a set with nothing to start from is returned unchanged and paired with null.
     * The plan keeps its own set count, set types and rep types.
     */
    fun carryOverLastSets(
        planned: List<WorkoutSetEntry>,
        last: List<WorkoutSetEntry>
    ): List<Pair<WorkoutSetEntry, WorkoutSetEntry?>> {
        val (lastWarmups, lastWorking) = last.partition { it.setType == SetType.WARMUP }
        var warmupIndex = 0
        var workingIndex = 0
        return planned.map { set ->
            val pool = if (set.setType == SetType.WARMUP) lastWarmups else lastWorking
            val position = if (set.setType == SetType.WARMUP) warmupIndex++ else workingIndex++
            val from = pool.getOrNull(position) ?: pool.lastOrNull()
            if (from == null) {
                set to null
            } else {
                set.copy(
                    weightKg = from.weightKg,
                    reps = from.reps,
                    durationSeconds = from.durationSeconds,
                    distanceMeters = from.distanceMeters
                ) to from
            }
        }
    }

    /**
     * The exercise being worked on: the one whose set was ticked off most recently while it still
     * has sets to do, else the next exercise after it with sets left, else the first with sets
     * left anywhere, else the last exercise. Null when nothing is logged yet or [exercises] is empty.
     */
    fun currentExerciseIndex(exercises: List<WorkoutExerciseEntry>): Int? {
        if (exercises.isEmpty()) return null
        val lastDone = exercises.indices
            .flatMap { idx -> exercises[idx].sets.filter { it.completed }.map { idx to it.completedAtEpochMs } }
            // Stable sort: among sets with the same time, the later one in the list wins.
            .sortedBy { it.second }
            .lastOrNull()
            ?.first
            ?: return null
        fun hasSetsLeft(idx: Int) = exercises[idx].sets.any { !it.completed }
        if (hasSetsLeft(lastDone)) return lastDone
        return ((lastDone + 1) until exercises.size).firstOrNull(::hasSetsLeft)
            ?: exercises.indices.firstOrNull(::hasSetsLeft)
            ?: exercises.lastIndex
    }

    /** One-line description of a set for the way its exercise is tracked, e.g. "100 kg × 8", "0:45", "40 kg × 30 m". */
    fun formatSetSummary(set: WorkoutSetEntry, measure: ExerciseMeasure, unit: WeightUnit): String {
        val load = formatWeight(set.weightKg, unit)
        return when (measure) {
            ExerciseMeasure.WEIGHT_REPS ->
                if (set.repType == RepType.SECONDS) str(R.string.set_summary_seconds, load, set.reps) else "$load × ${set.reps}"
            ExerciseMeasure.BODYWEIGHT_REPS ->
                if (set.weightKg > 0.0) "+$load × ${set.reps}" else str(R.string.set_summary_reps, set.reps)
            ExerciseMeasure.DURATION -> formatClock(set.durationSeconds)
            ExerciseMeasure.WEIGHT_DISTANCE ->
                if (set.weightKg > 0.0) "$load × ${formatDistance(set.distanceMeters)}" else formatDistance(set.distanceMeters)
        }
    }

    fun mapBodyPartToMuscleGroup(bodyPart: String, target: String = ""): MuscleGroup {
        val bp = bodyPart.trim().lowercase(Locale.US)
        val tg = target.trim().lowercase(Locale.US)
        return when {
            bp == "chest" -> MuscleGroup.CHEST
            bp == "back" -> MuscleGroup.BACK
            bp == "shoulders" || bp == "neck" -> MuscleGroup.SHOULDERS
            bp == "upper arms" || bp == "lower arms" -> MuscleGroup.ARMS
            bp == "upper legs" || bp == "lower legs" -> MuscleGroup.LEGS
            bp == "waist" -> MuscleGroup.CORE
            bp == "cardio" -> MuscleGroup.FULL_BODY
            tg.contains("pector") -> MuscleGroup.CHEST
            tg.contains("lat") || tg.contains("trap") || tg.contains("back") -> MuscleGroup.BACK
            tg.contains("delt") -> MuscleGroup.SHOULDERS
            tg.contains("bicep") || tg.contains("tricep") || tg.contains("forearm") -> MuscleGroup.ARMS
            tg.contains("glute") || tg.contains("quad") || tg.contains("hamstring") || tg.contains("calv") -> MuscleGroup.LEGS
            tg.contains("ab") || tg.contains("spine") -> MuscleGroup.CORE
            else -> MuscleGroup.FULL_BODY
        }
    }

    fun mapEquipmentString(equipment: String): EquipmentType {
        val eq = equipment.trim().lowercase(Locale.US)
        return when {
            eq.contains("barbell") -> EquipmentType.BARBELL
            eq.contains("dumbbell") -> EquipmentType.DUMBBELL
            eq.contains("cable") || eq.contains("rope") -> EquipmentType.CABLE
            eq.contains("kettlebell") -> EquipmentType.KETTLEBELL
            eq.contains("machine") || eq.contains("hammer") || eq.contains("bike") ||
                eq.contains("elliptical") || eq.contains("stepmill") || eq.contains("sled") ||
                eq.contains("skierg") || eq.contains("ergometer") -> EquipmentType.MACHINE
            else -> EquipmentType.BODYWEIGHT
        }
    }
}

enum class WeightUnit(val label: String, val factorFromKg: Double) {
    KG("kg", 1.0),
    LBS("lbs", 2.20462)
}

enum class SetType(val code: String, val label: String) {
    WARMUP("W", "Warmup"),
    NORMAL("N", "Normal"),
    FAILURE("F", "Failure"),
    DROPSET("D", "Dropset")
}

enum class RepType(val code: String, @StringRes private val labelRes: Int, @StringRes private val unitLabelRes: Int) {
    REPS("REPS", R.string.rep_type_fixed_reps, R.string.rep_type_reps),
    REP_RANGE("RANGE", R.string.rep_type_rep_range, R.string.rep_type_reps),
    AMRAP("AMRAP", R.string.rep_type_amrap_to_failure, R.string.rep_type_amrap),
    SECONDS("SEC", R.string.rep_type_duration_seconds, R.string.rep_type_sec);

    val label: String get() = str(labelRes)
    val unitLabel: String get() = str(unitLabelRes)
}

/**
 * How an exercise is tracked. Decides which inputs a set shows:
 * weight + reps, reps only (bodyweight, added weight optional), time only, or weight + distance.
 */
enum class ExerciseMeasure(val code: String, @StringRes private val labelRes: Int, @StringRes private val shortLabelRes: Int) {
    WEIGHT_REPS("weight_reps", R.string.exercise_measure_weight_reps, R.string.exercise_measure_weight_reps_phrase),
    BODYWEIGHT_REPS("bodyweight_reps", R.string.exercise_measure_bodyweight_reps_weight_optional, R.string.exercise_measure_bodyweight),
    DURATION("duration", R.string.exercise_measure_duration, R.string.exercise_measure_duration),
    WEIGHT_DISTANCE("weight_distance", R.string.exercise_measure_weight_distance, R.string.exercise_measure_weight_distance_phrase);

    val label: String get() = str(labelRes)
    val shortLabel: String get() = str(shortLabelRes)

    val usesReps: Boolean get() = this == WEIGHT_REPS || this == BODYWEIGHT_REPS
    val usesWeight: Boolean get() = this != DURATION
    val weightOptional: Boolean get() = this == BODYWEIGHT_REPS

    companion object {
        fun fromCode(code: String?): ExerciseMeasure? {
            val c = code?.trim()?.lowercase(Locale.US) ?: return null
            return entries.find { it.code == c || it.name.lowercase(Locale.US) == c }
        }

        private val LOADED_TAG = Regex(
            "\\b(barbell|dumbbell|machine|cable|kettlebell|smith|assisted|weighted|plate|plates|lever|band|sled|ez)\\b"
        )
        private val CARRY = Regex("\\b(farmer|farmers|farmer's|carry|yoke)\\b")
        private val HOLD = Regex("\\b(dead hang|active hang|bar hang|plank|wall sit|l-sit|l sit|hold|isometric)\\b")
        private val BODYWEIGHT = Regex(
            "\\b(pull[- ]?ups?|chin[- ]?ups?|dips?|push[- ]?ups?|sit[- ]?ups?|muscle[- ]?ups?|leg raises?|knee raises?|" +
                "crunch|crunches|burpees?|pistol squat|inverted row|mountain climbers?|jumping jacks?|toes to bar)\\b"
        )

        /** Best guess from the exercise name (and equipment, when known). The user can override it per exercise. */
        fun infer(title: String, equipment: EquipmentType? = null): ExerciseMeasure {
            val t = title.lowercase(Locale.US)
            if (CARRY.containsMatchIn(t)) return WEIGHT_DISTANCE
            if (t.trim() == "hang" || HOLD.containsMatchIn(t)) return DURATION
            if (LOADED_TAG.containsMatchIn(t)) return WEIGHT_REPS
            if (BODYWEIGHT.containsMatchIn(t)) return BODYWEIGHT_REPS
            return if (equipment == EquipmentType.BODYWEIGHT) BODYWEIGHT_REPS else WEIGHT_REPS
        }
    }
}

enum class MuscleGroup(val displayName: String) {
    CHEST("Chest"),
    BACK("Back"),
    LEGS("Legs"),
    SHOULDERS("Shoulders"),
    ARMS("Arms"),
    CORE("Core"),
    FULL_BODY("Full Body")
}

enum class EquipmentType(val displayName: String) {
    BARBELL("Barbell"),
    DUMBBELL("Dumbbell"),
    MACHINE("Machine"),
    CABLE("Cable"),
    BODYWEIGHT("Bodyweight"),
    KETTLEBELL("Kettlebell")
}

data class ExerciseDefinition(
    val id: String,
    val datasetId: String = "",
    val title: String,
    val primaryMuscle: MuscleGroup,
    val secondaryMuscles: List<MuscleGroup>,
    val equipment: EquipmentType,
    val targetMuscle: String = "",
    val bodyPart: String = "",
    val imagePath: String = "",
    val gifPath: String = "",
    val summaryNotes: String,
    val instructions: List<String>,
    val coachingCues: List<String>,
    /** Created by the user (or by an import); stored on the phone, editable, and part of backups. */
    val isCustom: Boolean = false,
    /** Secondary muscles by name, as the dataset lists them ("triceps", "rear deltoids"). */
    val secondaryTargets: List<String> = emptyList(),
    /** For a custom exercise that is another name for an existing one: that exercise's id. See [ExerciseAliases]. */
    val aliasOfId: String = ""
) {
    /** "#0025" for dataset exercises, "Custom" for the user's own. */
    val sourceLabel: String
        get() = if (isCustom || datasetId.isBlank()) "Custom" else "#$datasetId"
    val imageUrl: String
        get() = if (imagePath.isNotBlank()) "${WorkoutMechanics.DATASET_RAW_BASE_URL}$imagePath" else ""
    val gifUrl: String
        get() = if (gifPath.isNotBlank()) "${WorkoutMechanics.DATASET_RAW_BASE_URL}$gifPath" else ""
}

data class WorkoutSetEntry(
    val id: String,
    val setNumber: Int,
    val setType: SetType = SetType.NORMAL,
    val previousText: String = "—",
    val weightKg: Double,
    val reps: Int,
    val rpe: Double? = null,
    val completed: Boolean = false,
    val repType: RepType = RepType.REPS,
    /** Used by [ExerciseMeasure.DURATION] exercises (e.g. dead hang). */
    val durationSeconds: Int = 0,
    /** Used by [ExerciseMeasure.WEIGHT_DISTANCE] exercises (e.g. farmers walk). */
    val distanceMeters: Double = 0.0,
    /** When the set was ticked off (epoch ms); 0 when not completed or logged before this was recorded. */
    val completedAtEpochMs: Long = 0L,
    /**
     * Only for a routine's set: when its numbers were last changed by hand (epoch ms), 0 when never.
     * Until the exercise is done again they count instead of the ones used last time.
     */
    val setByHandAtEpochMs: Long = 0L
)

/** The sets done the last time an exercise was logged, and when that was (epoch ms). */
data class LastPerformance(val sets: List<WorkoutSetEntry>, val atEpochMs: Long)

data class WorkoutExerciseEntry(
    val id: String,
    val exerciseId: String,
    val exerciseTitle: String,
    val notes: String = "",
    /** Rest after each set of this exercise; 0 turns the rest timer off for it. */
    val restTimerSeconds: Int = 90,
    val sets: List<WorkoutSetEntry>,
    val measure: ExerciseMeasure = ExerciseMeasure.WEIGHT_REPS,
    /**
     * The exercises that can be done in this one's place, each with its own sets, rest and tracking,
     * in the routine's order without this one. They have no alternatives themselves.
     */
    val alternatives: List<WorkoutExerciseEntry> = emptyList(),
    /** This exercise's place among [options]; 0 is the routine's own exercise. */
    val optionIndex: Int = 0
) {
    /** Every exercise to choose from in the routine's order, this one included. */
    val options: List<WorkoutExerciseEntry>
        get() {
            val self = copy(alternatives = emptyList(), optionIndex = 0)
            return alternatives.toMutableList().apply { add(optionIndex.coerceIn(0, size), self) }
        }

    /** False once a set is done: the logged sets belong to the exercise they were done with. */
    val canSwitchOption: Boolean
        get() = alternatives.isNotEmpty() && sets.none { it.completed }

    /** The same place in the workout with option [index] chosen; the others keep their sets. */
    fun showingOption(index: Int): WorkoutExerciseEntry {
        val all = options
        if (index !in all.indices) return this
        return all[index].copy(id = id, alternatives = all.filterIndexed { i, _ -> i != index }, optionIndex = index)
    }

    /** Adds [entry] as the last option and shows it. */
    fun withOption(entry: WorkoutExerciseEntry): WorkoutExerciseEntry =
        copy(alternatives = alternatives + entry.copy(alternatives = emptyList(), optionIndex = 0))
            .showingOption(alternatives.size + 1)

    /** Drops option [index]; the only option stays. */
    fun withoutOption(index: Int): WorkoutExerciseEntry {
        val left = options.filterIndexed { i, _ -> i != index }
        if (left.isEmpty() || left.size == options.size) return this
        val shown = (if (index < optionIndex) optionIndex - 1 else optionIndex).coerceIn(0, left.lastIndex)
        return left[shown].copy(id = id, alternatives = left.filterIndexed { i, _ -> i != shown }, optionIndex = shown)
    }
}

data class WorkoutSession(
    val id: String,
    val title: String,
    val startTimeEpochSeconds: Long,
    val endTimeEpochSeconds: Long,
    val notes: String = "",
    val exercises: List<WorkoutExerciseEntry>,
    /** 0 when no heart rate was recorded for the session. */
    val averageHeartRateBpm: Int = 0,
    val caloriesBurnedKcal: Double = 0.0,
    val syncedToHealthConnect: Boolean = false,
    val archived: Boolean = false,
    /** Heart rate samples streamed from the watch during the session. */
    val heartRateSamples: List<HeartRateSamplePoint> = emptyList(),
    /** The routine the workout was started from; blank for an empty workout or one logged before this was recorded. */
    val routineId: String = "",
    /** Set ticks, unticks and rest ends in the order they happened, for matching heart rate to sets. */
    val events: List<WorkoutEvent> = emptyList(),
    /**
     * Watch samples the chest strap's replaced in [heartRateSamples] (see [HeartRateMerge]); kept only
     * to compare the two devices, never used for the workout's numbers.
     */
    val watchComparisonSamples: List<HeartRateSamplePoint> = emptyList()
) {
    val durationSeconds: Long
        get() = (endTimeEpochSeconds - startTimeEpochSeconds).coerceAtLeast(0L)

    val totalVolumeKg: Double
        get() = exercises.sumOf { ex ->
            ex.sets.sumOf { s -> WorkoutMechanics.calculateSetVolume(s.weightKg, s.reps, s.setType, s.completed) }
        }

    val completedSetsCount: Int
        get() = exercises.sumOf { ex -> ex.sets.count { it.completed } }
}

/** Something the user did during a workout, kept with the workout for analysis. */
enum class WorkoutEventType(val code: String) {
    /** A set was ticked off: the set has just ended. */
    SET_COMPLETED("done"),
    /** A tick was taken back, usually a mis-press. */
    SET_UNCOMPLETED("undone"),
    /** The rest countdown ran out: the next set is about to start. */
    REST_ENDED("rest_end"),
    /** The rest was skipped: the next set is starting now. */
    REST_SKIPPED("rest_skip");

    companion object {
        fun fromCode(code: String?): WorkoutEventType? = entries.find { it.code == code }
    }
}

data class WorkoutEvent(
    val type: WorkoutEventType,
    val atEpochMs: Long,
    /** [WorkoutExerciseEntry.id] for set events; blank for rest events. */
    val exerciseEntryId: String = "",
    /** [WorkoutSetEntry.id] for set events; blank for rest events. */
    val setId: String = ""
)

data class ExerciseHistoryPoint(
    val workoutId: String,
    val workoutTitle: String,
    val dateLabel: String,
    val timestampEpochSeconds: Long,
    val bestWeightKg: Double,
    val best1RmKg: Double,
    val sessionVolumeKg: Double,
    val setsSummary: List<String>,
    /** The name(s) the exercise was logged under in that workout; differs from the exercise's own for an alias. */
    val loggedAs: String = ""
)

data class RoutineTemplateExercise(
    val exerciseId: String,
    val exerciseTitle: String,
    val targetSets: Int,
    val targetReps: Int,
    val targetWeightKg: Double,
    val restSeconds: Int,
    val repType: RepType = RepType.REPS,
    val sets: List<WorkoutSetEntry> = emptyList(),
    val measure: ExerciseMeasure = ExerciseMeasure.WEIGHT_REPS,
    /** Exercises that can be done in this one's place, each with its own plan. They have none themselves. */
    val alternatives: List<RoutineTemplateExercise> = emptyList()
) {
    /** This exercise, then its alternatives. */
    val options: List<RoutineTemplateExercise>
        get() = listOf(copy(alternatives = emptyList())) + alternatives

    /** [sets], or the sets its targets stand for when none are listed. */
    val plannedSets: List<WorkoutSetEntry>
        get() = sets.ifEmpty {
            (1..targetSets).map { WorkoutSetEntry("target_$it", it, weightKg = targetWeightKg, reps = targetReps, repType = repType) }
        }
}

/**
 * These exercises with the alternatives they have in [previous], for a changed routine from a source
 * that knows nothing of alternatives (the AI, a workout logged earlier). An alternative that became the
 * main exercise keeps the others, the old main one included. Alternatives given here are kept as they are.
 */
fun List<RoutineTemplateExercise>.keepingAlternativesOf(previous: List<RoutineTemplateExercise>): List<RoutineTemplateExercise> {
    val left = previous.filter { it.alternatives.isNotEmpty() }.toMutableList()
    val mainIds = map { it.exerciseId }.toSet()
    val previousMainIds = previous.map { it.exerciseId }.toSet()
    return map { ex ->
        val match = left.firstOrNull { it.exerciseId == ex.exerciseId }
            ?: left.firstOrNull { old -> old.exerciseId !in mainIds && old.alternatives.any { it.exerciseId == ex.exerciseId } }
            ?: return@map ex
        left.remove(match)
        if (ex.alternatives.isNotEmpty()) return@map ex
        // One that now has a place of its own would be in the routine twice.
        ex.copy(alternatives = match.options.filter {
            it.exerciseId != ex.exerciseId && (it.exerciseId !in mainIds || it.exerciseId in previousMainIds)
        })
    }
}

/**
 * These exercises, proposed in place of [previous] and accepted by the user, with every set that is new
 * or has other numbers marked as set by hand at [nowMs]: the user agreed to them, so they count over the
 * ones used last time. The other sets keep the mark they had. Alternatives are left as they are.
 */
fun List<RoutineTemplateExercise>.markingChangedSets(previous: List<RoutineTemplateExercise>, nowMs: Long): List<RoutineTemplateExercise> {
    // The main exercises first: an alternative only stands in for one that became the main exercise.
    val left = (previous + previous.flatMap { it.alternatives }).toMutableList()
    return map { ex ->
        val before = left.firstOrNull { it.exerciseId == ex.exerciseId }?.also { left.remove(it) }
        // Compared by place among the warm-ups or among the working sets.
        val (oldWarmups, oldWorking) = before?.plannedSets.orEmpty().partition { it.setType == SetType.WARMUP }
        val warmups = oldWarmups.iterator()
        val working = oldWorking.iterator()
        ex.copy(sets = ex.plannedSets.map { set ->
            val places = if (set.setType == SetType.WARMUP) warmups else working
            val old = if (places.hasNext()) places.next() else null
            val same = old != null && abs(set.weightKg - old.weightKg) <= SAME_WEIGHT_KG && set.reps == old.reps &&
                set.durationSeconds == old.durationSeconds && set.distanceMeters == old.distanceMeters
            set.copy(setByHandAtEpochMs = if (same) old?.setByHandAtEpochMs ?: 0L else nowMs)
        })
    }
}

/** Weights closer than this are the same one, rounded for display in kg or lbs. */
private const val SAME_WEIGHT_KG = 0.15

data class RoutineTemplate(
    val id: String,
    val folderName: String = "",
    val title: String,
    val notes: String = "",
    val exercises: List<RoutineTemplateExercise>
)

data class HealthConnectPermissionItem(
    val key: String,
    val androidPermission: String,
    val recordClassName: String,
    val description: String,
    val granted: Boolean
)

data class BodyMeasurementRecord(
    val id: String,
    val recordTypeKey: String, // "write_weight" / "read_weight" or "write_bodyFat" / "read_bodyFat"
    val value: Double,
    val unit: String,
    val dateLabel: String,
    val epochSeconds: Long,
    val source: String
)

data class HeartRateSamplePoint(
    val heartRateTimestampMs: Long,
    val heartRate: Double,
    val source: HeartRateSampleSource = HeartRateSampleSource.WATCH
)

/** Where a heart-rate sample came from. Samples saved before this was recorded came from the watch. */
enum class HeartRateSampleSource(val code: String) {
    WATCH("watch"),
    POLAR_H10("polar_h10");

    companion object {
        fun fromCode(code: String?): HeartRateSampleSource = entries.firstOrNull { it.code == code } ?: WATCH
    }
}

data class HealthConnectExportLog(
    val id: String,
    val recordType: String,
    val summary: String,
    val details: String,
    val timestampLabel: String
)

data class WearWatchStatus(
    val hasConnectedWatch: Boolean,
    val hasWatchAppInstalled: Boolean,
    val isWatchWithAppReachable: Boolean,
    val watchNodeId: String = "",
    /** Empty while no watch is connected. */
    val watchModelName: String = ""
)

data class WearMessageLog(
    val id: String,
    val direction: String, // "PHONE -> WATCH" or "WATCH -> PHONE"
    val path: String,
    val payload: String,
    val sourceNodeId: String,
    val timestampLabel: String
)
