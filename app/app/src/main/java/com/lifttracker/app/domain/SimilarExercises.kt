package com.lifttracker.app.domain

/**
 * Finds the exercises that can stand in for another one: variants of the same movement
 * ("Dumbbell Bench Press" for "Barbell Bench Press") and exercises for the same target muscle.
 * Used to put them first when an exercise is replaced or gets an alternative in a routine.
 */
object SimilarExercises {
    /** [similar], best first, and the [others] in the order they came in. */
    data class Split(val similar: List<ExerciseDefinition>, val others: List<ExerciseDefinition>)

    fun split(reference: ExerciseDefinition, candidates: List<ExerciseDefinition>): Split {
        val movement = movementWords(reference.title)
        val scores = HashMap<String, Double>()
        candidates.forEach { def -> score(reference, movement, def)?.let { scores[def.id] = it } }
        val (similar, others) = candidates.partition { it.id in scores }
        return Split(similar.sortedByDescending { scores.getValue(it.id) }, others)
    }

    /** How well [def] stands in for [reference]; null when it is not similar. */
    private fun score(reference: ExerciseDefinition, movement: Set<String>, def: ExerciseDefinition): Double? {
        // A stretch trains nothing a lift does, whatever muscle it names.
        if (isStretch(def.title) != isStretch(reference.title)) return null
        val words = movementWords(def.title)
        val shared = if (movement.isEmpty()) 0.0 else movement.count { it in words }.toDouble() / movement.size
        val sameTarget = if (reference.targetMuscle.isBlank() || def.targetMuscle.isBlank()) {
            reference.primaryMuscle == def.primaryMuscle
        } else {
            reference.targetMuscle.trim().equals(def.targetMuscle.trim(), ignoreCase = true)
        }
        // The same movement may be filed under another muscle (a close-grip bench press under triceps),
        // but a leg curl is no variant of a biceps curl.
        val sameMovement = shared == 1.0 && (
            def.primaryMuscle == reference.primaryMuscle ||
                reference.primaryMuscle in def.secondaryMuscles ||
                def.primaryMuscle in reference.secondaryMuscles
            )
        if (!sameTarget && !sameMovement) return null
        val extraWords = (words - movement).size.coerceAtMost(5)
        return (if (sameTarget) 4.0 else 0.0) + 3.0 * shared + helperOverlap(reference, def) - 0.1 * extraWords
    }

    /** Share of the secondary muscles the two have in common, 0 to 1. */
    private fun helperOverlap(a: ExerciseDefinition, b: ExerciseDefinition): Double {
        fun helpers(def: ExerciseDefinition) =
            def.secondaryTargets.ifEmpty { def.secondaryMuscles.map { it.displayName } }.map { it.lowercase() }.toSet()
        val first = helpers(a)
        val second = helpers(b)
        val all = first + second
        return if (all.isEmpty()) 0.0 else first.count { it in second }.toDouble() / all.size
    }

    private fun isStretch(title: String) = title.contains("stretch", ignoreCase = true)

    private val UP_DOWN = Regex("\\b(push|pull|chin|sit|step|muscle|press)[- ]?(up|down)s?\\b")
    private val NOT_LETTERS = Regex("[^\\p{L}]+")

    /** Words that name the equipment, position or grip: they make a variant, not another movement. */
    private val VARIANT_WORDS = (
        "barbell dumbbell cable machine lever smith kettlebell band resistance bodyweight weighted assisted sled ez bar rope " +
            "ball stability exercise bosu medicine plate olympic suspended suspension roller " +
            "incline decline flat seated standing lying kneeling prone supine bent over close wide narrow grip reverse underhand " +
            "overhand neutral hammer parallel one single two arm armed double alternate alternating full half range of motion " +
            "with on the a an to and at in for from by v version male female high low bicep tricep"
        ).split(" ").toSet()

    /** The words of [title] that name the movement: "Dumbbell Incline Bench Press" gives bench, press. */
    internal fun movementWords(title: String): Set<String> =
        title.lowercase().replace(UP_DOWN, "$1$2").split(NOT_LETTERS)
            .map { word ->
                when {
                    word == "flyes" || word == "flye" || word == "flies" || word == "flys" -> "fly"
                    word.length > 3 && word.endsWith("s") && !word.endsWith("ss") -> word.dropLast(1)
                    else -> word
                }
            }
            .filter { it.isNotEmpty() && it !in VARIANT_WORDS }
            .toSet()
}
