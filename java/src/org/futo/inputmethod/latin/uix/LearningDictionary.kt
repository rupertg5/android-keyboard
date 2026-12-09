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
    private val chinese: Map<String, List<DictionaryWord>>
) {
    fun lookup(word: String, zh: Boolean): List<DictionaryWord> =
        if (zh) chinese[word].orEmpty() else english[word.trim().lowercase(Locale.ROOT)].orEmpty()
            .distinctBy { it.hanzi to it.pinyin }
            .sortedWith(compareBy<DictionaryWord> { if (it.english.equals(word, true)) 0 else if (it.english.length <= word.length + 12) 1 else 2 }.thenBy { it.english.length }.thenBy { it.hanzi.length })
            .take(30)

    companion object {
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
                                        .replace(Regex("""\([^()]*\)"""), " ")
                                        .replace(Regex("""\s+"""), " ").trim()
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
                    LearningDictionary(en, zh).also { cached = it }
                } catch (e: java.io.IOException) {
                    android.util.Log.w("LearningDictionary", "Dictionary asset unavailable", e)
                    null
                }
            }
        }
    }
}
