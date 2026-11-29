package com.sandi.news.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

object Net {
    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    fun get(url: String): String {
        val req = Request.Builder().url(url).header("User-Agent", "SandiNews/1.0 (Android)").build()
        client.newCall(req).execute().use { r ->
            if (!r.isSuccessful) error("HTTP ${r.code}")
            return r.body?.string() ?: error("empty response")
        }
    }
}

data class Loaded(val data: NewsData, val origin: Origin, val via: String = "")

class NewsRepository(private val ctx: Context) {
    private val cacheFile = File(ctx.filesDir, "news.json")
    private val prefs = ctx.getSharedPreferences("net", Context.MODE_PRIVATE)

    fun parse(text: String): NewsData? = runCatching { AppJson.decodeFromString(NewsData.serializer(), text) }.getOrNull()

    suspend fun loadLocal(): Loaded? = withContext(Dispatchers.IO) {
        cacheFile.takeIf { it.exists() }?.readText()?.let { parse(it) }?.let { return@withContext Loaded(it, Origin.Cache) }
        runCatching { ctx.assets.open("snapshot.json").bufferedReader().use { it.readText() } }.getOrNull()
            ?.let { parse(it) }?.let { Loaded(it, Origin.Snapshot) }
    }

    /**
     * GitHub raw first (fast in Germany); jsDelivr second (reachable in mainland China).
     * Whichever worked last time is tried first next time.
     */
    suspend fun refresh(repo: String): Result<Loaded> = withContext(Dispatchers.IO) {
        val raw = "https://raw.githubusercontent.com/$repo/data/news.json?t=${System.currentTimeMillis() / 60000}"
        val cdn = "https://cdn.jsdelivr.net/gh/$repo@data/news.json"
        val preferCdn = prefs.getBoolean("preferCdn", false)
        val order = if (preferCdn) listOf("jsDelivr" to cdn, "GitHub" to raw) else listOf("GitHub" to raw, "jsDelivr" to cdn)
        var last: Throwable? = null
        for ((name, url) in order) {
            try {
                val body = Net.get(url)
                val data = parse(body) ?: error("数据格式不对")
                cacheFile.writeText(body)
                prefs.edit().putBoolean("preferCdn", name == "jsDelivr").apply()
                return@withContext Result.success(Loaded(data, Origin.Network, name))
            } catch (t: Throwable) {
                last = t
            }
        }
        Result.failure(last ?: IllegalStateException("无法连接"))
    }
}

/** Saved events are stored whole, so they stay readable after they drop out of the feed. */
class SavedStore(ctx: Context) {
    private val file = File(ctx.filesDir, "saved.json")
    private val ser = ListSerializer(Cluster.serializer())
    private val _items = MutableStateFlow(load())
    val items: StateFlow<List<Cluster>> = _items

    private fun load(): List<Cluster> =
        runCatching { AppJson.decodeFromString(ser, file.readText()) }.getOrDefault(emptyList())

    fun isSaved(id: String) = _items.value.any { it.id == id }

    fun toggle(c: Cluster): Boolean {
        val now = if (isSaved(c.id)) _items.value.filterNot { it.id == c.id } else listOf(c) + _items.value
        _items.value = now
        runCatching { file.writeText(AppJson.encodeToString(ser, now)) }
        return isSaved(c.id)
    }
}

object WidgetStore {
    fun file(ctx: Context) = File(ctx.filesDir, "widget.json")
    fun read(ctx: Context): WidgetData? =
        runCatching { AppJson.decodeFromString(WidgetData.serializer(), file(ctx).readText()) }.getOrNull()

    fun write(ctx: Context, d: WidgetData) {
        runCatching { file(ctx).writeText(AppJson.encodeToString(WidgetData.serializer(), d)) }
    }
}
