package com.lifttracker.app

import com.lifttracker.app.l10n.L10n
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** The app's string resources for unit tests, which run without Android: [use] makes `str(…)` read them. */
object TestTexts {
    /** Every string of a language by its name: "values" (English) or "values-zh". */
    fun strings(folder: String, res: String = "src/main/res"): Map<String, String> {
        val all = LinkedHashMap<String, String>()
        File(res, folder).listFiles { f -> f.name.startsWith("strings") }.orEmpty().sorted().forEach { file ->
            val nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).getElementsByTagName("string")
            for (i in 0 until nodes.length) {
                val node = nodes.item(i) as Element
                check(all.put(node.getAttribute("name"), unescape(node.textContent)) == null) { "Twice: ${node.getAttribute("name")}" }
            }
        }
        return all
    }

    private fun unescape(raw: String): String {
        val text = if (raw.length > 1 && raw.startsWith('"') && raw.endsWith('"')) raw.substring(1, raw.length - 1) else raw.trim()
        val out = StringBuilder()
        var i = 0
        while (i < text.length) {
            val c = text[i++]
            if (c != '\\' || i == text.length) { out.append(c); continue }
            out.append(when (val e = text[i++]) { 'n' -> '\n'; 't' -> '\t'; else -> e })
        }
        return out.toString()
    }

    private val names: Map<Int, String> by lazy {
        R.string::class.java.fields.filter { it.type == Int::class.javaPrimitiveType }.associate { it.getInt(null) to it.name }
    }
    private val english by lazy { strings("values") }
    private val chinese by lazy { strings("values-zh") }

    fun use(language: String) {
        val texts = if (language == "zh") chinese else english
        L10n.testTexts = { id -> names[id]?.let { texts[it] ?: english[it] } ?: error("No string for $id") }
    }
}
