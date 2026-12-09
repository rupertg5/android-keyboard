package org.futo.inputmethod.latin.uix

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Locale

internal data class DictionaryWord(val english: String, val hanzi: String, val pinyin: String)

internal class LearningDictionary private constructor(
    private val english: Map<String, List<DictionaryWord>>,
    private val chinese: Map<String, List<DictionaryWord>>,
    private val frequencies: Map<String, Double>
) {
    fun lookup(word: String, zh: Boolean): List<DictionaryWord> =
        if (zh) chinese[word].orEmpty() else english[word.trim().lowercase(Locale.ROOT)].orEmpty()
            .sortedWith(compareBy<DictionaryWord> {
                val rank = matchRank(it.english, word)
                val frequency = frequencies[it.hanzi] ?: 0.0
                val penalty = when (rank) { 0, 1 -> 0.0; 2 -> 5.0; 3 -> 8.0; else -> 15.0 }
                penalty - frequency.coerceIn(0.0, 9.0) -
                    (if (preferred[word.trim().lowercase(Locale.ROOT)] == it.hanzi) 12.0 else 0.0)
            }
                .thenBy { if (it.hanzi.length == 2) 0 else 1 }
                .thenBy { it.english.length }.thenBy { it.hanzi.length })
            .distinctBy { it.hanzi to it.pinyin }
            .take(30)

    fun sentencePinyin(text: String): String = sentenceSegments(text).joinToString(" ") { it.second.ifEmpty { it.first } }

    fun sentenceSegments(text: String): List<Pair<String, String>> {
        val result = mutableListOf<Pair<String, String>>()
        var i = 0
        while (i < text.length) {
            val length = (minOf(8, text.length - i) downTo 1).firstOrNull { chinese.containsKey(text.substring(i, i + it)) }
            if (length != null) {
                val word = text.substring(i, i + length)
                result.add(word to chinese[word]!!.first().pinyin)
                i += length
            } else {
                result.add(text[i].toString() to "")
                i++
            }
        }
        return result
    }

    companion object {
        private val qualifier = Regex("""\([^()]*\)""")
        private val whitespace = Regex("""\s+""")
        private val preferred = mapOf(
            "university" to "大学", "environment" to "环境",
            "research" to "研究", "beautiful" to "美丽",
            "design" to "设计", "geography" to "地理"
        )
        private fun matchRank(gloss: String, word: String): Int {
            val key = word.trim().lowercase(Locale.ROOT)
            val raw = gloss.lowercase(Locale.ROOT).trim()
            val normalized = raw.replace(qualifier, " ").replace(whitespace, " ").trim()
            val parts = normalized.split(',', ';').map { it.trim().removePrefix("to ").trim() }
            return when {
                raw.startsWith("surname ") || raw.startsWith("variant of ") || raw.startsWith("abbr.") -> 5
                raw == key || raw == "to " + key -> 0
                key in parts -> 1
                normalized.startsWith(key + " ") -> 2
                else -> 3
            }
        }
        private val mutex = Mutex()
        private var cached: LearningDictionary? = null
        private val linePattern = Regex("""^\S+\s+(\S+)\s+\[([^]]+)]\s+/(.*)/$""")
        private val syllable = Regex("([A-Za-züÜvV:]+)([1-5])")
        private val marks = listOf("āáǎà", "ēéěè", "īíǐì", "ōóǒò", "ūúǔù", "ǖǘǚǜ")
        private fun pinyin(raw: String): String = syllable.replace(raw) { m ->
            val s = m.groupValues[1].replace("u:", "ü").replace("U:", "Ü").replace('v', 'ü').replace('V', 'Ü')
            val tone = m.groupValues[2].toInt()
            val lower = s.lowercase(Locale.ROOT)
            val i = when {
                'a' in lower -> lower.indexOf('a')
                'e' in lower -> lower.indexOf('e')
                "ou" in lower -> lower.indexOf("ou")
                else -> lower.indexOfLast { it in "aeiouü" }
            }
            if (tone == 5 || i < 0) s else {
                val mark = marks["aeiouü".indexOf(lower[i])][tone - 1]
                s.replaceRange(i, i + 1, if (s[i].isUpperCase()) mark.uppercaseChar().toString() else mark.toString())
            }
        }

        suspend fun load(context: Context): LearningDictionary? = withContext(Dispatchers.IO) {
            mutex.withLock {
                cached ?: try {
                    android.util.Log.i("LearningDictionary", "Loading dictionary asset")
                    val en = HashMap<String, MutableList<DictionaryWord>>()
                    val zh = HashMap<String, MutableList<DictionaryWord>>()
                    context.assets.open("learning/cedict.txt").use { asset ->
                        asset.bufferedReader(Charsets.UTF_8).useLines { lines ->
                            lines.forEach { line ->
                                val match = linePattern.matchEntire(line) ?: return@forEach
                                val (hanzi, reading, definitions) = match.destructured
                                val py = pinyin(reading)
                                definitions.split('/').forEach { raw ->
                                    val gloss = raw.trim()
                                    if (gloss.isEmpty() || gloss.startsWith("CL:")) return@forEach
                                    val entry = DictionaryWord(gloss, hanzi, py)
                                    zh.getOrPut(hanzi) { ArrayList() }.add(entry)
                                    val normalized = gloss.lowercase(Locale.ROOT)
                                        .replace(qualifier, " ")
                                        .replace(whitespace, " ").trim()
                                    val keys = linkedSetOf(normalized.removePrefix("to ").trim())
                                    normalized.split(',', ';').forEach { part ->
                                        val clean = part.trim().removePrefix("to ").trim()
                                        if (clean.isNotEmpty()) keys.add(clean)
                                    }
                                    Regex("""[a-z]+(?:['-][a-z]+)*""").findAll(normalized).forEach { token ->
                                        if (token.value.length >= 3 && token.value !in setOf("the", "and", "for", "with", "from", "that", "one", "not", "used", "also", "see")) keys.add(token.value)
                                    }
                                    keys.filter { it.isNotBlank() }.forEach { key ->
                                        en.getOrPut(key) { ArrayList() }.add(entry)
                                    }
                                }
                            }
                        }
                    }
                    android.util.Log.i("LearningDictionary", "Loaded ${en.size} English keys, ${zh.size} Chinese keys; university=${en["university"]?.size ?: 0}")
                    val frequencies = HashMap<String, Double>()
                    try {
                        context.assets.open("learning/zh_frequency.tsv").bufferedReader(Charsets.UTF_8).useLines { lines ->
                            lines.forEach { line ->
                                val parts = line.split('\t')
                                val score = parts.getOrNull(1)?.toDoubleOrNull()
                                if (score != null && score.isFinite() && parts[0].isNotBlank()) frequencies[parts[0]] = score
                            }
                        }
                    } catch (e: java.io.IOException) {
                        android.util.Log.w("LearningDictionary", "Frequency asset unavailable; using dictionary ranking", e)
                    }
                    android.util.Log.i("LearningDictionary", "Loaded ${frequencies.size} Mandarin frequency scores")
                    LearningDictionary(en, zh, frequencies).also { cached = it }
                } catch (e: java.io.IOException) {
                    android.util.Log.w("LearningDictionary", "Dictionary asset unavailable", e)
                    null
                }
            }
        }
    }
}
