package com.lifttracker.app.domain

import com.lifttracker.app.l10n.ExerciseNames

/**
 * Exercise search shared by the exercise library and the exercise pickers (add, replace, "another
 * name for…").
 *
 * The query is split into words and an exercise matches when every word appears somewhere in its
 * name, muscles, body part, equipment, dataset number or one of its other names (aliases), so
 * "press bench" and a name pasted with line breaks still find "Bench Press". Chinese names work in
 * either interface language.
 */
object ExerciseSearch {
    private val lineBreaks = Regex("\\s*[\\r\\n]+\\s*")
    private val whitespace = Regex("\\s+")

    /** [raw] as one line: pasted line breaks become spaces, so the search box shows the whole text. */
    fun singleLine(raw: String): String = raw.replace(lineBreaks, " ")

    fun tokens(query: String): List<String> =
        query.trim().split(whitespace).filter { it.isNotEmpty() }.map { it.lowercase() }

    /**
     * The exercises in [exercises] that match [query], best first: names that start with the query,
     * then names that contain it, then other matches. [otherNames] gives an exercise's alias names.
     */
    fun filter(
        exercises: List<ExerciseDefinition>,
        query: String,
        otherNames: (ExerciseDefinition) -> List<String> = { emptyList() }
    ): List<ExerciseDefinition> {
        val words = tokens(query)
        if (words.isEmpty()) return exercises
        val phrase = words.joinToString(" ")
        val chinese = words.any { it.any(::isHan) }
        val joined = words.joinToString("")
        return exercises
            .filter { def -> matches(def, words, otherNames(def)) }
            .sortedBy { def ->
                val title = def.title.lowercase()
                val chineseTitle = if (chinese) chineseTitle(def)?.lowercase()?.let(::unspaced) else null
                when {
                    title.startsWith(phrase) || chineseTitle?.startsWith(joined) == true -> 0
                    title.contains(phrase) || chineseTitle?.contains(joined) == true -> 1
                    // Chinese in another order: the name says it all, before exercises found by a muscle.
                    chineseTitle != null && words.all { matchesChinese(chineseTitle, it) } -> 2
                    else -> 3
                }
            }
    }

    fun matches(def: ExerciseDefinition, words: List<String>, otherNames: List<String> = emptyList()): Boolean {
        if (words.isEmpty()) return true
        val haystack = buildString {
            append(def.title).append('\n')
            append(def.targetMuscle).append('\n')
            append(def.bodyPart).append('\n')
            append(def.primaryMuscle.displayName).append('\n')
            def.secondaryMuscles.forEach { append(it.displayName).append('\n') }
            def.secondaryTargets.forEach { append(it).append('\n') }
            append(def.equipment.displayName).append('\n')
            append(def.datasetId).append('\n')
            otherNames.forEach { append(it).append('\n') }
            // Chinese typed: the Chinese names too, whichever language the interface is in.
            if (words.any { it.any(::isHan) }) {
                chineseTitle(def)?.let { append(it).append('\n').append(unspaced(it)).append('\n') }
                otherNames.forEach { name -> ExerciseNames.chinese("", name)?.let { append(it).append('\n') } }
                (def.secondaryTargets + def.secondaryMuscles.map { it.displayName } +
                    def.targetMuscle + def.bodyPart + def.primaryMuscle.displayName + def.equipment.displayName)
                    .forEach { word -> ExerciseNames.chineseWord(word)?.let { append(it).append('\n') } }
            }
        }.lowercase()
        return words.all { haystack.contains(it) || matchesChinese(haystack, it) }
    }

    /** "T 杠划船" is typed "T杠划船" just as often. */
    private fun unspaced(name: String) = name.replace(" ", "")

    private fun chineseTitle(def: ExerciseDefinition): String? = if (def.isCustom) null else ExerciseNames.chinese(def.id, def.title)

    /** Other common names for what the library calls something else. */
    private val CHINESE_SYNONYMS = listOf(
        "龙门架" to "绳索", "拉力器" to "绳索", "钢索" to "绳索", "钢线" to "绳索", "平板卧推" to "卧推", "平卧推举" to "卧推", "平卧" to "",
        "上胸卧推" to "上斜卧推", "弯举杆" to "曲杆", "箭步蹲" to "弓步蹲", "箭步" to "弓步", "平凳" to "", "瑜伽球" to "健身球",
        "飞燕" to "反向飞鸟", "蝴蝶机" to "夹胸", "史密斯机" to "史密斯", "二头肌" to "二头", "三头肌" to "三头",
        "臀推" to "臀桥", "保加利亚分腿蹲" to "单腿分腿蹲", "保加利亚蹲" to "单腿分腿蹲", "弹力绳" to "弹力带", "瑞士球" to "健身球",
        "农夫走" to "农夫行走", "平板撑" to "平板支撑", "腿外展" to "髋外展", "腿内收" to "髋内收", "实力推" to "推举",
        "平板杠铃" to "杠铃", "平板哑铃" to "哑铃", "胸肌" to "胸部", "背肌" to "背部", "肩膀" to "肩部", "腹部" to "腹肌",
        "推肩" to "肩推", "单手" to "单臂", "双手" to "双臂",
    )

    /**
     * Chinese has no spaces between words and people order them differently: "上斜杠铃卧推" finds
     * "杠铃上斜卧推" because it can be cut into pieces of two or more characters that are all there.
     */
    private fun matchesChinese(haystack: String, word: String): Boolean {
        if (word.none(::isHan)) return false
        if (canBeCut(word, haystack)) return true
        val usual = CHINESE_SYNONYMS.fold(word) { text, (said, name) -> text.replace(said, name) }
        // A shoulder press is a 肩推 on machines and dumbbells, a 推举 with a barbell.
        return listOf(usual, usual.replace("肩推", "推举")).any { it != word && it.isNotEmpty() && canBeCut(it, haystack) }
    }

    private fun isHan(c: Char): Boolean = Character.UnicodeScript.of(c.code) == Character.UnicodeScript.HAN

    private fun canBeCut(word: String, haystack: String): Boolean {
        val reachable = BooleanArray(word.length + 1)
        reachable[0] = true
        for (end in 1..word.length) {
            reachable[end] = (0 until end).any { start ->
                reachable[start] && (end - start >= 2 || word.length == 1) && haystack.contains(word.substring(start, end))
            }
        }
        return reachable[word.length]
    }
}
