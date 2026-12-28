package com.lifttracker.app.domain

import com.lifttracker.app.R
import com.lifttracker.app.l10n.str
import java.util.Locale

/**
 * Matches exercise names written differently by different apps, e.g. "Bench Press (Barbell)" and
 * "Barbell Bench Press", or "Pull Up" and "Pull-up", and builds definitions for names with no match.
 */
object ExerciseMatching {
    /** Words of a-z and digits, and runs of letters of other scripts ("哑铃弯举"), which would all look alike if dropped. */
    private val WORD = Regex("[a-z0-9]+|[\\p{L}&&[^\\p{IsLatin}]]+")
    private val SYNONYMS = mapOf("machine" to "lever", "triceps" to "tricep", "biceps" to "bicep")

    /** Order-independent key: lowercase words, simple plurals and equipment synonyms folded. */
    fun nameKey(title: String): Set<String> =
        WORD.findAll(title.lowercase(Locale.US).replace("'", ""))
            .map { it.value }
            .map { if (it.length > 3) it.trimEnd('s') else it }
            .map { SYNONYMS[it] ?: it }
            .toSet()

    /** What the ids of the user's own exercises start with. */
    const val CUSTOM_ID = "custom_"

    fun customId(title: String): String {
        val name = title.trim().lowercase(Locale.US)
        val latin = name.replace(Regex("[^a-z0-9]+"), "_").trim('_')
        // Only letters and digits a-z are kept, so names in other scripts ("哑铃弯举") need more to differ.
        // Accented Latin names keep the ids they have always had.
        val otherScript = name.any { it.isLetter() && Character.UnicodeScript.of(it.code) != Character.UnicodeScript.LATIN }
        return CUSTOM_ID + if (otherScript) listOf(latin, Integer.toHexString(name.hashCode())).filter { it.isNotEmpty() }.joinToString("_") else latin
    }

    fun guessMuscle(title: String): MuscleGroup {
        val t = title.lowercase(Locale.US)
        fun has(vararg words: String) = words.any { t.contains(it) }
        return when {
            has("leg raise", "knee raise", "crunch", "plank", "sit up", "sit-up", "twist", "ab wheel", "woodchop") -> MuscleGroup.CORE
            has("squat", "leg ", "lunge", "calf", "deadlift", "hip thrust", "glute", "hamstring", "step up") -> MuscleGroup.LEGS
            has("lateral raise", "shoulder", "overhead press", "face pull", "delt", "arnold", "upright row", "shrug") -> MuscleGroup.SHOULDERS
            has("curl", "tricep", "skullcrusher", "pushdown", "kickback") -> MuscleGroup.ARMS
            has("row", "pulldown", "pull up", "pull-up", "chin up", "chin-up", "lat ", "hang") -> MuscleGroup.BACK
            has("bench", "chest", "fly", "push up", "push-up", "dip", "pec", "hex press") -> MuscleGroup.CHEST
            else -> MuscleGroup.FULL_BODY
        }
    }

    fun customDefinition(title: String): ExerciseDefinition = ExerciseDefinition(
        id = customId(title),
        title = title,
        primaryMuscle = guessMuscle(title),
        secondaryMuscles = emptyList(),
        equipment = WorkoutMechanics.mapEquipmentString(title),
        summaryNotes = str(R.string.import_custom_exercise_note),
        instructions = emptyList(),
        coachingCues = emptyList(),
        isCustom = true
    )
}
