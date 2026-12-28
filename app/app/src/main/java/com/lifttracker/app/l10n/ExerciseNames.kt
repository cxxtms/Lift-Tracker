package com.lifttracker.app.l10n

import android.content.Context
import com.lifttracker.app.domain.ExerciseDefinition
import com.lifttracker.app.domain.ExerciseMatching
import com.lifttracker.app.domain.SampleCatalog
import java.io.BufferedReader

/**
 * Chinese names of the built-in exercises and of the dataset's muscles, body parts and equipment.
 *
 * Only for showing and searching: workouts, routines, exports and AI prompts keep the English names,
 * so data stays the same whichever language the interface is in. The user's own exercises have the
 * name they gave them.
 *
 * The asset has one entry per line: `<dataset id>\t<English name>\t<Chinese name>`, and
 * `@<English word>\t<Chinese word>` for the words.
 */
object ExerciseNames {
    private const val ASSET = "exercise_names_zh.tsv"

    internal class Table(
        /** By the app's exercise id. */
        val byId: Map<String, String>,
        /** By lowercase English name, for entries logged under another id. */
        val byTitle: Map<String, String>,
        val words: Map<String, String>,
    )

    @Volatile private var context: Context? = null
    private val loaded: Table by lazy { load() }
    /** Unit tests give their own table. */
    @Volatile internal var testTable: Table? = null
    private val table: Table get() = testTable ?: loaded

    fun init(context: Context) { this.context = context.applicationContext ?: context }

    private fun load(): Table = runCatching {
        context?.assets?.open(ASSET)?.bufferedReader()?.use(::parse)
    }.getOrNull() ?: Table(emptyMap(), emptyMap(), emptyMap())

    internal fun parse(reader: BufferedReader): Table {
        val byId = HashMap<String, String>(2048)
        val byTitle = HashMap<String, String>(2048)
        val words = HashMap<String, String>()
        reader.forEachLine { line ->
            val cells = line.split('\t')
            if (cells.size == 2 && cells[0].startsWith('@')) {
                words[cells[0].drop(1)] = cells[1]
            } else if (cells.size == 3) {
                byId[SampleCatalog.canonicalDatasetIds[cells[0]] ?: "ds_${cells[0]}"] = cells[2]
                byTitle.putIfAbsent(cells[1].lowercase(), cells[2])
            }
        }
        return Table(byId, byTitle, words)
    }

    /** The Chinese name of a built-in exercise; null for the user's own. */
    fun chinese(exerciseId: String, title: String): String? = table.byId[exerciseId] ?: table.byTitle[title.lowercase()]

    /** The Chinese for a dataset word such as "pectorals"; null when it isn't one. */
    fun chineseWord(word: String): String? = table.words[word.trim().lowercase()]
}

/** The name to show for a logged or planned exercise, in the interface's language. */
fun shownExerciseTitle(exerciseId: String, title: String): String =
    // One of the user's own keeps its name, also when a built-in exercise is called the same.
    if (L10n.isChinese && !exerciseId.startsWith(ExerciseMatching.CUSTOM_ID)) ExerciseNames.chinese(exerciseId, title) ?: title else title

/** The exercise's name in the interface's language. */
val ExerciseDefinition.shownTitle: String
    get() = if (isCustom) title else shownExerciseTitle(id, title)

/** A muscle, body part or piece of equipment as the dataset names it ("upper legs"), in the interface's language. */
fun shownWord(word: String): String = if (L10n.isChinese) ExerciseNames.chineseWord(word) ?: word else word
