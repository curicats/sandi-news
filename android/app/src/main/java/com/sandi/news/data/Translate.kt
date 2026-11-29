package com.sandi.news.data

import android.util.LruCache
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await

/**
 * On-device translation (Google ML Kit). Each language model is about 30 MB, downloaded once,
 * then works offline and costs nothing.
 */
object Translate {
    private val cache = LruCache<String, String>(800)
    private val clients = mutableMapOf<String, Translator>()
    private val lock = Mutex()

    private fun source(lang: String) = when (lang) {
        "en" -> TranslateLanguage.ENGLISH
        "de" -> TranslateLanguage.GERMAN
        else -> null
    }

    fun cached(text: String, lang: String): String? = if (lang == "zh") text else cache.get("$lang|$text")

    suspend fun toZh(text: String, lang: String): String? {
        if (lang == "zh" || text.isBlank()) return text
        cache.get("$lang|$text")?.let { return it }
        val src = source(lang) ?: return null
        return try {
            val client = lock.withLock {
                clients.getOrPut(lang) {
                    Translation.getClient(
                        TranslatorOptions.Builder().setSourceLanguage(src).setTargetLanguage(TranslateLanguage.CHINESE).build()
                    )
                }
            }
            client.downloadModelIfNeeded(DownloadConditions.Builder().build()).await()
            val out = client.translate(text).await()
            cache.put("$lang|$text", out)
            out
        } catch (t: Throwable) {
            null
        }
    }

    /** Which models are on the phone: e.g. {"en": true, "de": false}. */
    suspend fun downloaded(): Map<String, Boolean> = try {
        val have = RemoteModelManager.getInstance().getDownloadedModels(TranslateRemoteModel::class.java).await()
            .map { it.language }.toSet()
        // English is the pivot language and ships with ML Kit; Chinese and German are downloaded
        val zh = TranslateLanguage.CHINESE in have
        mapOf("de" to (zh && TranslateLanguage.GERMAN in have), "en" to zh)
    } catch (t: Throwable) {
        mapOf("de" to false, "en" to false)
    }

    suspend fun download(lang: String): Boolean = toZh(if (lang == "de") "Guten Morgen" else "Good morning", lang) != null
}
