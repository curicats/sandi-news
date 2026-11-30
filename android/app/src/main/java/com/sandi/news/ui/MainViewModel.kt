package com.sandi.news.ui

import android.app.Application
import android.os.SystemClock
import kotlinx.coroutines.flow.MutableSharedFlow
import androidx.compose.runtime.mutableStateListOf
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sandi.news.data.Cluster
import com.sandi.news.data.LifeData
import com.sandi.news.data.NewsData
import com.sandi.news.data.NewsRepository
import com.sandi.news.data.Origin
import com.sandi.news.data.Prefs
import com.sandi.news.data.SavedStore
import com.sandi.news.data.SettingsStore
import com.sandi.news.data.Weather
import com.sandi.news.work.Jobs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface Route {
    data class Detail(val id: String) : Route
    data object Brief : Route
}

class MainViewModel(app: Application) : AndroidViewModel(app) {
    val settings = SettingsStore(app)
    private val repo = NewsRepository(app)
    val saved = SavedStore(app)

    val prefs: StateFlow<Prefs> = settings.flow.stateIn(viewModelScope, SharingStarted.Eagerly, Prefs())

    private val _data = MutableStateFlow<NewsData?>(null)
    val data: StateFlow<NewsData?> = _data.asStateFlow()
    val origin = MutableStateFlow(Origin.None)
    val via = MutableStateFlow("")
    val refreshing = MutableStateFlow(false)
    val message = MutableStateFlow<String?>(null)
    val weather = MutableStateFlow<Weather?>(null)

    val tab = MutableStateFlow("cn")
    val stack = mutableStateListOf<Route>()

    /** Emits a tab name when that tab should jump back to the top (double tap in the bottom bar). */
    val toTop = MutableSharedFlow<String>(extraBufferCapacity = 1)
    private var lastTap = 0L
    private var lastTapTab = ""

    /** Bottom bar tap. Returns true when it was a double tap: list goes to the top and news refreshes. */
    fun tapTab(k: String): Boolean {
        val now = SystemClock.uptimeMillis()
        val double = k == tab.value && k == lastTapTab && now - lastTap < 400
        tab.value = k
        lastTapTab = k
        lastTap = if (double) 0L else now
        if (double) {
            toTop.tryEmit(k)
            if (k != "settings") refresh()
        }
        return double
    }

    init {
        viewModelScope.launch {
            repo.loadLocal()?.let { _data.value = it.data; origin.value = it.origin }
            refresh()
        }
        viewModelScope.launch {
            prefs.map { it.city }.distinctUntilChanged().collect { loadWeather() }
        }
    }

    fun refresh() {
        if (refreshing.value) return
        viewModelScope.launch {
            refreshing.value = true
            val res = repo.refresh(prefs.value.repo)
            res.onSuccess {
                _data.value = it.data
                origin.value = Origin.Network
                via.value = it.via
                message.value = null
                Jobs.afterRefresh(getApplication(), it.data)
            }.onFailure {
                message.value = if (prefs.value.repo.startsWith("OWNER/"))
                    "还没有设置数据仓库，当前显示内置快照。到 设置 > 数据 填写 GitHub 仓库。"
                else "无法更新：${it.message ?: "网络错误"}。显示的是上次保存的新闻。"
            }
            refreshing.value = false
        }
    }

    fun loadWeather() {
        viewModelScope.launch { weather.value = LifeData.load(prefs.value.cityObj) }
    }

    fun find(id: String): Cluster? =
        _data.value?.regions?.values?.asSequence()?.flatten()?.firstOrNull { it.id == id }
            ?: saved.items.value.firstOrNull { it.id == id }

    /** Events in a tab, hiding ones whose every source the user switched off. */
    fun clusters(region: String): List<Cluster> {
        val off = prefs.value.disabled
        return _data.value?.regions?.get(region).orEmpty().filter { c -> c.sources.any { it.id !in off } }
    }

    fun open(r: Route) { stack.add(r) }
    fun back(): Boolean = if (stack.isNotEmpty()) { stack.removeAt(stack.lastIndex); true } else false

    fun toggleSave(c: Cluster): Boolean = saved.toggle(c)
    fun set(block: suspend SettingsStore.() -> Unit) { viewModelScope.launch { settings.block() } }
}
