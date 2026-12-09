package org.futo.inputmethod.latin

import android.app.Activity
import android.os.Bundle
import android.os.SystemClock
import android.widget.*
import com.google.mlkit.nl.translate.*

class TranslationBenchmarkActivity : Activity() {
    private var translator: Translator? = null
    private var busy = false
    private var generation = 0
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 48, 24, 24)
        }
        val direction = Switch(this).apply { text = "Chinese → English (off: English → Chinese)" }
        val input = EditText(this).apply { setText("This issue requires further consideration."); minLines = 3 }
        val output = TextView(this).apply { textSize = 18f; setTextIsSelectable(true) }
        val button = Button(this).apply { text = "Download model / translate" }
        var lastDirection: Boolean? = null
        var ready = false
        button.setOnClickListener {
            if (busy) return@setOnClickListener
            val source = input.text.toString().trim()
            if (source.isEmpty()) return@setOnClickListener
            val reverse = direction.isChecked
            if (translator == null || lastDirection != reverse) {
                translator?.close()
                translator = Translation.getClient(TranslatorOptions.Builder()
                    .setSourceLanguage(if (reverse) TranslateLanguage.CHINESE else TranslateLanguage.ENGLISH)
                    .setTargetLanguage(if (reverse) TranslateLanguage.ENGLISH else TranslateLanguage.CHINESE).build())
                lastDirection = reverse
                ready = false
            }
            val client = translator ?: return@setOnClickListener
            val id = ++generation
            busy = true
            button.isEnabled = false
            val start = SystemClock.elapsedRealtime()
            output.text = "Preparing model..."
            fun finish(message: String) {
                if (id != generation || isDestroyed) return
                output.text = message
                busy = false
                button.isEnabled = true
            }
            fun translate(preparation: Long) {
                if (id != generation || isDestroyed) return
                val t = SystemClock.elapsedRealtime()
                client.translate(source).addOnSuccessListener { result ->
                    finish(result + "\n\nModel preparation: " + preparation + " ms\nTranslation: " + (SystemClock.elapsedRealtime() - t) + " ms")
                }.addOnFailureListener { finish("Translation failed: " + it.message) }
            }
            if (ready) translate(0) else client.downloadModelIfNeeded()
                .addOnSuccessListener {
                    if (id == generation && !isDestroyed) {
                        ready = true
                        translate(SystemClock.elapsedRealtime() - start)
                    }
                }.addOnFailureListener { finish("Model download failed: " + it.message) }
        }
        layout.addView(direction)
        layout.addView(input)
        layout.addView(button)
        layout.addView(output)
        setContentView(ScrollView(this).apply { addView(layout) })
    }
    override fun onDestroy() {
        generation++
        translator?.close()
        super.onDestroy()
    }
}
