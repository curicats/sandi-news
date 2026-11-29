package com.sandi.news.data

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.sandi.news.BuildConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore("settings")

data class City(val name: String, val lat: Double, val lon: Double)

val CITIES = listOf(
    City("柏林", 52.52, 13.405), City("汉堡", 53.551, 9.994), City("慕尼黑", 48.137, 11.575),
    City("科隆", 50.938, 6.96), City("法兰克福", 50.11, 8.682), City("斯图加特", 48.776, 9.183),
    City("杜塞尔多夫", 51.227, 6.774), City("莱比锡", 51.34, 12.375), City("德累斯顿", 51.05, 13.738),
    City("汉诺威", 52.376, 9.732), City("纽伦堡", 49.452, 11.077), City("不来梅", 53.079, 8.802),
    City("亚琛", 50.776, 6.084), City("海德堡", 49.398, 8.672), City("卡尔斯鲁厄", 49.007, 8.404),
)

data class Prefs(
    val theme: String = "auto",        // auto / light / dark
    val font: String = "M",            // S / M / L
    val lang: String = "zh",           // zh / dual / orig : how foreign headlines are shown
    val push: Boolean = true,
    val brief: Boolean = true,
    val repo: String = BuildConfig.NEWS_REPO,
    val city: String = "柏林",
    val disabled: Set<String> = emptySet(),
) {
    val cityObj: City get() = CITIES.firstOrNull { it.name == city } ?: CITIES.first()
    val fontScale: Float get() = when (font) { "S" -> 0.92f; "L" -> 1.12f; else -> 1f }
}

class SettingsStore(private val ctx: Context) {
    private object K {
        val theme = stringPreferencesKey("theme")
        val font = stringPreferencesKey("font")
        val lang = stringPreferencesKey("lang")
        val push = booleanPreferencesKey("push")
        val brief = booleanPreferencesKey("brief")
        val repo = stringPreferencesKey("repo")
        val city = stringPreferencesKey("city")
        val disabled = stringSetPreferencesKey("disabled")
    }

    val flow: Flow<Prefs> = ctx.dataStore.data.map { p ->
        Prefs(
            theme = p[K.theme] ?: "auto",
            font = p[K.font] ?: "M",
            lang = p[K.lang] ?: "zh",
            push = p[K.push] ?: true,
            brief = p[K.brief] ?: true,
            repo = p[K.repo]?.takeIf { it.isNotBlank() } ?: BuildConfig.NEWS_REPO,
            city = p[K.city] ?: "柏林",
            disabled = p[K.disabled] ?: emptySet(),
        )
    }

    suspend fun current(): Prefs = flow.first()

    private suspend fun edit(block: (MutablePreferences) -> Unit) { ctx.dataStore.edit { block(it) } }
    suspend fun setTheme(v: String) = edit { it[K.theme] = v }
    suspend fun setFont(v: String) = edit { it[K.font] = v }
    suspend fun setLang(v: String) = edit { it[K.lang] = v }
    suspend fun setPush(v: Boolean) = edit { it[K.push] = v }
    suspend fun setBrief(v: Boolean) = edit { it[K.brief] = v }
    suspend fun setRepo(v: String) = edit { it[K.repo] = v.trim() }
    suspend fun setCity(v: String) = edit { it[K.city] = v }
    suspend fun toggleSource(id: String) = edit {
        val cur = it[K.disabled] ?: emptySet()
        it[K.disabled] = if (id in cur) cur - id else cur + id
    }
}
