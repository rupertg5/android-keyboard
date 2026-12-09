package org.futo.inputmethod.latin
import com.google.mlkit.nl.translate.*
import org.futo.inputmethod.latin.uix.SentenceTranslator
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import com.google.android.gms.tasks.Task

class ExperimentalSentenceTranslator(reverse: Boolean) : SentenceTranslator {
    private val client = Translation.getClient(TranslatorOptions.Builder()
        .setSourceLanguage(if (reverse) TranslateLanguage.CHINESE else TranslateLanguage.ENGLISH)
        .setTargetLanguage(if (reverse) TranslateLanguage.ENGLISH else TranslateLanguage.CHINESE).build())
    private var ready = false
    private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { c ->
        addOnSuccessListener { if (c.isActive) c.resume(it) }
        addOnFailureListener { if (c.isActive) c.resumeWithException(it) }
        addOnCanceledListener { c.cancel() }
    }
    override suspend fun translate(text: String): String {
        if (!ready) { client.downloadModelIfNeeded().awaitResult(); ready = true }
        return client.translate(text).awaitResult()
    }
    override fun close() { client.close() }
}
