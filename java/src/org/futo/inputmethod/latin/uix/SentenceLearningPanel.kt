package org.futo.inputmethod.latin.uix

import android.content.Context
import android.os.PowerManager
import android.text.InputType
import android.view.inputmethod.EditorInfo
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.CancellationException

interface SentenceTranslator : AutoCloseable {
    suspend fun translate(text: String): String
}

@Composable
internal fun SentenceLearningPanel(context: Context, editor: EditorInfo?, session: Int, language: String, readText: () -> String) {
    val type = editor?.inputType ?: 0
    if (type and InputType.TYPE_MASK_CLASS != InputType.TYPE_CLASS_TEXT ||
        type and InputType.TYPE_MASK_VARIATION !in listOf(InputType.TYPE_TEXT_VARIATION_NORMAL, InputType.TYPE_TEXT_VARIATION_SHORT_MESSAGE, InputType.TYPE_TEXT_VARIATION_LONG_MESSAGE, InputType.TYPE_TEXT_VARIATION_WEB_EDIT_TEXT) ||
        (editor?.imeOptions ?: 0) and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING != 0 ||
        language !in listOf("en", "zh")) {
        LaunchedEffect(session, type, language) { android.util.Log.i("SentenceLearning", "Panel excluded: inputType=0x" + type.toString(16) + ", imeOptions=0x" + (editor?.imeOptions ?: 0).toString(16) + ", language=" + language) }
        return
    }
    val factory = remember { runCatching { Class.forName("org.futo.inputmethod.latin.ExperimentalSentenceTranslator").getConstructor(Boolean::class.javaPrimitiveType!!) }.onFailure { android.util.Log.w("SentenceLearning", "Translator adapter unavailable", it) }.getOrNull() } ?: return
    var expanded by remember(session) { mutableStateOf(false) }
    var mode by remember { mutableIntStateOf(1) }
    var request by remember(session) { mutableIntStateOf(0) }
    var source by remember(session, language) { mutableStateOf("") }
    var result by remember(session, language) { mutableStateOf("") }
    var reading by remember(session, language) { mutableStateOf("") }
    val color = LocalKeyboardScheme.current.onSurface
    val latestRead by rememberUpdatedState(readText)
    Row {
        TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Sentence −" else "Sentence +", color = color) }
        if (expanded) {
            TextButton(onClick = { mode = (mode + 1) % 3 }) { Text(listOf("Eco", "Adaptive", "Live")[mode], color = color) }
            TextButton(onClick = { request++ }) { Text("Translate", color = color) }
        }
    }
    if (!expanded) return
    LaunchedEffect(session, language, mode, request) {
        var engine: SentenceTranslator? = null
        var previous = ""
        var pending = ""
        var changedAt = 0L
        var lastRun = 0L
        var manual = request > 0
        val power = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        try {
            while (true) {
                val now = android.os.SystemClock.elapsedRealtime()
                val text = latestRead().takeLast(500).substringAfterLast('\n').trim()
                if (text != pending) { pending = text; changedAt = now; source = text; result = ""; reading = "" }
                if (text.isNotBlank() && (manual || (mode != 0 && !power.isPowerSaveMode && text != previous && now - changedAt >= (if (mode == 1) 1000L else 300L) && now - lastRun >= 1000L))) {
                    manual = false
                    previous = text
                    lastRun = now
                    try {
                        if (engine == null) engine = factory.newInstance(language == "zh") as SentenceTranslator
                        val translated = engine!!.translate(text)
                        val dictionary = LearningDictionary.load(context.applicationContext)
                        if (latestRead().takeLast(500).substringAfterLast('\n').trim() == text) {
                            result = translated
                            reading = dictionary?.sentencePinyin(if (language == "zh") text else translated).orEmpty()
                        }
                    } catch (e: CancellationException) { throw e }
                    catch (e: Exception) { result = "Translation unavailable: " + (e.message ?: "model error") }
                }
                delay(if (mode == 2) 150L else 300L)
            }
        } finally { engine?.close() }
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
        Text(source, color = color, fontSize = 12.sp, maxLines = 2)
        Text(result, color = color, fontSize = 17.sp, maxLines = 3)
        Text(reading, color = color, fontSize = 12.sp, maxLines = 2)
    }
}
