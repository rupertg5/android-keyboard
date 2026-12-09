package org.futo.inputmethod.latin.uix

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.futo.inputmethod.latin.SuggestedWords
import java.util.Locale

private data class LearningWord(val english: String, val hanzi: String, val pinyin: String)
private val learningWords = listOf(
    LearningWord("hello", "你好", "nǐ hǎo"),
    LearningWord("thanks", "谢谢", "xièxie"),
    LearningWord("water", "水", "shuǐ"),
    LearningWord("tea", "茶", "chá"),
    LearningWord("coffee", "咖啡", "kāfēi"),
    LearningWord("city", "城市", "chéngshì"),
    LearningWord("architecture", "建筑", "jiànzhù"),
    LearningWord("landscape", "景观", "jǐngguān"),
    LearningWord("today", "今天", "jīntiān"),
    LearningWord("tomorrow", "明天", "míngtiān"),
    LearningWord("good", "好", "hǎo"),
    LearningWord("friend", "朋友", "péngyou"),
    LearningWord("book", "书", "shū"),
    LearningWord("light", "光", "guāng"),
    LearningWord("sound", "声音", "shēngyīn"),
    LearningWord("time", "时间", "shíjiān"),
    LearningWord("China", "中国", "Zhōngguó"),
    LearningWord("I", "我", "wǒ"),
    LearningWord("you", "你", "nǐ"),
    LearningWord("love", "爱", "ài")
)
private val byEnglish = learningWords.associateBy { it.english.lowercase(Locale.ROOT) }
private val byChinese = learningWords.associateBy { it.hanzi }

@Composable
internal fun MandarinLearningPanel(words: SuggestedWords?, language: String) {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("keyboard_lab_learning", 0) }
    var enabled by remember { mutableStateOf(prefs.getBoolean("enabled", true)) }
    var dictionary by remember { mutableStateOf<LearningDictionary?>(null) }
    var loaded by remember { mutableStateOf(false) }
    LaunchedEffect(enabled) {
        if (enabled && !loaded) {
            dictionary = LearningDictionary.load(context.applicationContext)
            loaded = true
        }
    }
    val chinese = language == "zh"
    if (!chinese && language != "en") return
    val candidates = remember(words) {
        words?.mSuggestedWordInfoList?.map { it.mWord }?.distinct()?.take(12).orEmpty()
    }
    val color = LocalKeyboardScheme.current.onSurface
    Row(
        Modifier.fillMaxWidth().background(LocalKeyboardScheme.current.keyboardSurfaceDim)
            .height(if (enabled) 76.dp else 32.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextButton(onClick = { enabled = !enabled; prefs.edit().putBoolean("enabled", enabled).apply() }, contentPadding = PaddingValues(4.dp)) {
            Text(if (enabled) "中 −" else "中 +", color = color, fontSize = 12.sp)
        }
        if (enabled) {
            Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically) {
                candidates.forEach { word ->
                    val fallback = if (chinese) byChinese[word] else byEnglish[word.lowercase(Locale.ROOT)]
                    val options = remember(dictionary, word, chinese) {
                        val matches = dictionary?.lookup(word, chinese).orEmpty()
                        (listOfNotNull(fallback?.let { DictionaryWord(it.english, it.hanzi, it.pinyin) }) + matches).distinct()
                    }
                    var selected by remember(word, chinese, options) { mutableIntStateOf(0) }
                    val entry = options.getOrNull(selected)
                    Column(Modifier.widthIn(min = 72.dp).clickable(enabled = options.size > 1) { selected = (selected + 1) % options.size }.padding(horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (chinese) entry?.english ?: "—" else entry?.hanzi ?: "—",
                            color = color, fontSize = if (chinese) 14.sp else 21.sp, maxLines = 1, textAlign = TextAlign.Center)
                        Text((entry?.pinyin ?: "—") + if (options.size > 1) " · ${selected + 1}/${options.size}" else "", color = color.copy(alpha = 0.75f),
                            fontSize = 12.sp, maxLines = 1)
                        Text(word, color = color, fontSize = if (chinese) 21.sp else 15.sp, maxLines = 1)
                    }
                }
            }
        }
    }
}
