package com.lifttracker.app.l10n

import com.lifttracker.app.R
import com.lifttracker.app.ai.AiContextItem
import com.lifttracker.app.domain.EquipmentType
import com.lifttracker.app.domain.ExerciseDefinition
import com.lifttracker.app.domain.HealthConnectPermissionItem
import com.lifttracker.app.domain.HeartRateZoneTime
import com.lifttracker.app.domain.MuscleGroup
import com.lifttracker.app.domain.RoutineTemplateExercise
import com.lifttracker.app.domain.SetType
import com.lifttracker.app.domain.WorkoutExerciseEntry

// Names for the interface. The English ones stay in the data, exports, search and AI prompts.

val MuscleGroup.shownName: String
    get() = str(
        when (this) {
            MuscleGroup.CHEST -> R.string.muscle_group_chest
            MuscleGroup.BACK -> R.string.muscle_group_back
            MuscleGroup.LEGS -> R.string.muscle_group_legs
            MuscleGroup.SHOULDERS -> R.string.muscle_group_shoulders
            MuscleGroup.ARMS -> R.string.muscle_group_arms
            MuscleGroup.CORE -> R.string.muscle_group_core
            MuscleGroup.FULL_BODY -> R.string.muscle_group_full_body
        },
    )

val EquipmentType.shownName: String
    get() = str(
        when (this) {
            EquipmentType.BARBELL -> R.string.equipment_barbell
            EquipmentType.DUMBBELL -> R.string.equipment_dumbbell
            EquipmentType.MACHINE -> R.string.equipment_machine
            EquipmentType.CABLE -> R.string.equipment_cable
            EquipmentType.BODYWEIGHT -> R.string.equipment_bodyweight
            EquipmentType.KETTLEBELL -> R.string.equipment_kettlebell
        },
    )

val SetType.shownLabel: String
    get() = str(
        when (this) {
            SetType.WARMUP -> R.string.set_type_warmup
            SetType.NORMAL -> R.string.set_type_normal
            SetType.FAILURE -> R.string.set_type_failure
            SetType.DROPSET -> R.string.set_type_dropset
        },
    )

val HeartRateZoneTime.shownLabel: String
    get() = when (zone) {
        0 -> str(R.string.zone_below)
        1 -> str(R.string.zone_1)
        2 -> str(R.string.zone_2)
        3 -> str(R.string.zone_3)
        4 -> str(R.string.zone_4)
        5 -> str(R.string.zone_5)
        else -> label
    }

/** "#0025" for dataset exercises, "Custom" for the user's own. */
val ExerciseDefinition.shownSource: String
    get() = if (isCustom || datasetId.isBlank()) str(R.string.exercise_source_custom) else sourceLabel

/** The muscle it works, as precisely as it is known. */
val ExerciseDefinition.shownTarget: String get() = shownWord(targetMuscle).ifBlank { primaryMuscle.shownName }

val ExerciseDefinition.shownBodyPart: String get() = shownWord(bodyPart).ifBlank { primaryMuscle.shownName }

val WorkoutExerciseEntry.shownTitle: String get() = shownExerciseTitle(exerciseId, exerciseTitle)

val RoutineTemplateExercise.shownTitle: String get() = shownExerciseTitle(exerciseId, exerciseTitle)

val AiContextItem.shownTitle: String get() = if (kind == AiContextItem.EXERCISE) shownExerciseTitle(id, title) else title

val HealthConnectPermissionItem.shownDescription: String
    get() = when (key) {
        "read_bodyFat" -> str(R.string.permission_read_body_fat)
        "read_weight" -> str(R.string.permission_read_weight)
        "read_height" -> str(R.string.permission_read_height)
        "read_restingHeartRate" -> str(R.string.permission_read_resting_heart_rate)
        "write_bodyFat" -> str(R.string.permission_write_body_fat)
        "write_weight" -> str(R.string.permission_write_weight)
        "write_workout" -> str(R.string.permission_write_workout)
        "write_total_calories" -> str(R.string.permission_write_calories)
        "write_heart_rate" -> str(R.string.permission_write_heart_rate)
        else -> description
    }

/** The AI set-up's answer chips: [answer] itself goes into the prompt, in English. */
fun shownSetupAnswer(answer: String): String = SETUP_ANSWERS[answer]?.let { str(it) } ?: answer

private val SETUP_ANSWERS = mapOf(
    "Beginner (under 6 months)" to R.string.setup_level_beginner,
    "Intermediate (6 months – 2 years)" to R.string.setup_level_intermediate,
    "Advanced (2+ years)" to R.string.setup_level_advanced,
    "Build muscle" to R.string.setup_goal_muscle,
    "Get stronger" to R.string.setup_goal_strength,
    "Lose fat" to R.string.setup_goal_fat,
    "General fitness" to R.string.setup_goal_fitness,
    "Full gym" to R.string.setup_equipment_gym,
    "Dumbbells only" to R.string.setup_equipment_dumbbells,
    "Home gym (barbell & rack)" to R.string.setup_equipment_home,
    "Machines & cables" to R.string.setup_equipment_machines,
    "Bodyweight only" to R.string.setup_equipment_bodyweight,
)
