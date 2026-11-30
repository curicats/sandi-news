package com.sandi.news.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sandi.news.data.Cluster
import com.sandi.news.data.Labels
import com.sandi.news.data.LifeData
import com.sandi.news.data.Origin
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun todayLabel(): String = SimpleDateFormat("M月d日 EEEE", Locale.CHINA).format(Date())

/** One UI style: tall title area that collapses into a toolbar when scrolling. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BigTopBar(
    title: String,
    sub: String?,
    scroll: TopAppBarScrollBehavior,
    dot: androidx.compose.ui.graphics.Color? = null,
    actions: @Composable () -> Unit = {},
) {
    val p = LocalPalette.current
    val expanded = scroll.state.collapsedFraction < 0.5f
    LargeTopAppBar(
        title = {
            Column {
                if (expanded) Text(todayLabel(), fontSize = 13.sp, color = p.muted, fontWeight = FontWeight.Normal)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (dot != null) {
                        Box(Modifier.size(if (expanded) 12.dp else 9.dp).clip(CircleShape).background(dot))
                        Spacer(Modifier.width(10.dp))
                    }
                    Text(title, fontWeight = FontWeight.Bold, color = p.fg, maxLines = 1)
                }
                if (expanded && sub != null) Text(sub, fontSize = 13.sp, color = p.muted, fontWeight = FontWeight.Normal, maxLines = 1)
            }
        },
        actions = { actions() },
        expandedHeight = 196.dp,
        scrollBehavior = scroll,
        colors = TopAppBarDefaults.largeTopAppBarColors(containerColor = p.bg, scrolledContainerColor = p.bg),
    )
}

/** Double tap on this screen's bottom-bar tab: scroll the list to the top and expand the big title again. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScrollToTopOn(vm: MainViewModel, tab: String, list: LazyListState, bar: TopAppBarScrollBehavior) {
    LaunchedEffect(tab) {
        vm.toTop.collect { t ->
            if (t != tab) return@collect
            if (list.firstVisibleItemIndex > 12) list.scrollToItem(6)
            list.animateScrollToItem(0)
            bar.state.heightOffset = 0f
            bar.state.contentOffset = 0f
        }
    }
}

fun groupShape(first: Boolean, last: Boolean): Shape = RoundedCornerShape(
    topStart = if (first) 26.dp else 0.dp, topEnd = if (first) 26.dp else 0.dp,
    bottomStart = if (last) 26.dp else 0.dp, bottomEnd = if (last) 26.dp else 0.dp,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedScreen(vm: MainViewModel, region: String) {
    val p = LocalPalette.current
    val data by vm.data.collectAsStateWithLifecycle()
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
    val msg by vm.message.collectAsStateWithLifecycle()
    val origin by vm.origin.collectAsStateWithLifecycle()
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    var cat by rememberSaveable(region) { mutableStateOf("全部") }
    var sheet by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    ScrollToTopOn(vm, region, listState, scroll)

    val all = remember(data, prefs.disabled, region) { vm.clusters(region) }
    val news = all.filter { it.level != "factcheck" }
    val facts = all.filter { it.level == "factcheck" }
    val heroes = news.filter { it.level == "ok" || it.level == "multi" }.take(3)
    val cats = listOf("全部") + news.groupingBy { it.category }.eachCount().entries.sortedByDescending { it.value }.map { it.key }
    val list = if (cat == "全部") news - heroes.toSet() else news.filter { it.category == cat }
    val outlets = all.flatMap { c -> c.sources.map { it.id } }.toSet().size

    val sub = data?.let {
        val tag = when (origin) { Origin.Snapshot -> " · 内置快照"; Origin.Cache -> " · 离线缓存"; else -> "" }
        "${timeAgo(it.generated)}更新 · $outlets 个来源$tag"
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        containerColor = p.bg,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            BigTopBar(Labels.regionFull[region] ?: region, sub, scroll, dot = p.region(region)) {
                IconButton(onClick = { vm.open(Route.Brief) }) { Text("☀", fontSize = 20.sp, color = p.fg) }
                IconButton(onClick = { vm.refresh() }) { Icon(Icons.Filled.Refresh, "刷新", tint = p.fg) }
            }
        },
    ) { pad ->
        PullToRefreshBox(isRefreshing = refreshing, onRefresh = { vm.refresh() }, modifier = Modifier.padding(pad).fillMaxSize()) {
            LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(bottom = 24.dp)) {
                msg?.let { m -> item { Box(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) { OutlinedNote(m, p.warn) } } }
                if (region == "de") item { LifeRow(vm) }
                if (heroes.isNotEmpty() && cat == "全部") item { HeroPager(heroes, prefs.lang) { vm.open(Route.Detail(it)) } }
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(cats) { c -> Pill(c, c == cat, p.region(region), p.ink(region), { cat = c }) }
                    }
                }
                if (list.isEmpty()) item {
                    Text(
                        if (data == null) "正在加载…" else "这个分类暂时没有新闻", color = p.muted, fontSize = 13.sp,
                        modifier = Modifier.padding(24.dp),
                    )
                }
                itemsIndexed(list, key = { _, c -> c.id }) { i, c ->
                    NewsRow(c, prefs.lang, i == 0, i == list.lastIndex) { vm.open(Route.Detail(c.id)) }
                }
                if (facts.isNotEmpty() && cat == "全部") {
                    item { SectionLabel("事实核查 · 辟谣", p.bad) }
                    itemsIndexed(facts, key = { _, c -> "f" + c.id }) { i, c ->
                        NewsRow(c, prefs.lang, i == 0, i == facts.lastIndex) { vm.open(Route.Detail(c.id)) }
                    }
                }
                item {
                    Text(
                        "点徽章查看验证规则", color = p.accent, fontSize = 12.sp,
                        modifier = Modifier.fillMaxWidth().clickable { sheet = true }.padding(20.dp),
                    )
                }
            }
        }
    }
    if (sheet) VerifySheet { sheet = false }
}

@Composable
fun HeroPager(heroes: List<Cluster>, mode: String, open: (String) -> Unit) {
    val p = LocalPalette.current
    val state = rememberPagerState { heroes.size }
    Column {
        HorizontalPager(state, contentPadding = PaddingValues(horizontal = 12.dp), pageSpacing = 10.dp) { page ->
            val c = heroes[page]
            val (title, orig) = headline(c, mode)
            val summary = if (c.lang == "zh" || mode == "orig") c.summary else rememberZh(c.summary, c.lang) ?: c.summary
            Column(Modifier.fillMaxWidth().clip(CardShape).background(p.surface).clickable { open(c.id) }) {
                NewsImage(c.image, c.category, Modifier.fillMaxWidth().height(168.dp), big = true)
                Column(Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = rowArrangement) {
                        LevelBadge(c.level)
                        Text("今日要闻 ${page + 1}/${heroes.size}", fontSize = 11.5.sp, color = p.muted)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(title, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = p.fg, lineHeight = 26.sp, maxLines = 3, overflow = TextOverflow.Ellipsis, minLines = 2)
                    if (orig != null) Text(orig, fontSize = 12.sp, color = p.faint, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (summary.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(summary, fontSize = 13.sp, color = p.muted, lineHeight = 20.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { SourceAvatars(c.sources, c.owners) }
                        Text(timeAgo(c.latest), fontSize = 11.5.sp, color = p.muted)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.Center) {
            repeat(heroes.size) { i ->
                val on = state.currentPage == i
                Box(
                    Modifier.padding(horizontal = 2.5.dp).height(6.dp).width(if (on) 18.dp else 6.dp).clip(CircleShape)
                        .background(if (on) p.fg else p.faint.copy(alpha = 0.45f)),
                )
            }
        }
    }
}

@Composable
fun NewsRow(c: Cluster, mode: String, first: Boolean, last: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    val (title, orig) = headline(c, mode)
    Box(Modifier.padding(horizontal = 12.dp)) {
        Column(Modifier.fillMaxWidth().clip(groupShape(first, last)).background(p.surface).clickable(onClick = onClick)) {
            if (!first) Box(Modifier.padding(horizontal = 18.dp).fillMaxWidth().height(1.dp).background(p.line))
            Row(Modifier.padding(start = 18.dp, end = 16.dp, top = 16.dp, bottom = 16.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = rowArrangement) {
                        LevelBadge(c.level)
                        Text("${c.category} · ${timeAgo(c.latest)}", fontSize = 11.5.sp, color = p.muted)
                    }
                    Text(title, fontSize = 15.5.sp, fontWeight = FontWeight.Bold, color = p.fg, lineHeight = 22.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    if (orig != null) Text(orig, fontSize = 11.5.sp, color = p.faint, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    SourceAvatars(c.sources, c.owners)
                }
                if (c.image != null) {
                    Spacer(Modifier.width(14.dp))
                    Thumb(c, 88.dp)
                }
            }
        }
    }
}

@Composable
fun LifeRow(vm: MainViewModel) {
    val p = LocalPalette.current
    val data by vm.data.collectAsStateWithLifecycle()
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val w by vm.weather.collectAsStateWithLifecycle()
    val rail = data?.life?.railStrike
    val rate = data?.life?.rate
    Row(Modifier.padding(horizontal = 12.dp).padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LifeCell(
            "德铁", if (rail != null) "罢工提醒" else "无罢工消息",
            if (rail != null) "点开查看" else "来自新闻监测", alert = rail != null,
            onClick = rail?.let { r -> { vm.open(Route.Detail(r.cluster)) } },
        )
        val alert = w?.alert
        LifeCell(
            "${prefs.city} 天气",
            w?.temp?.let { "%.0f℃ %s".format(it, LifeData.describe(w?.code)) } ?: "—",
            if (alert != null) "DWD 预警：${LifeData.alertZh(alert)}" else "DWD 暂无预警",
            alert = alert != null,
        )
        LifeCell("EUR / CNY", rate?.let { "%.4f".format(it.eurCny) } ?: "—", rate?.let { "欧洲央行 ${it.date}" } ?: "")
    }
}

@Composable
fun androidx.compose.foundation.layout.RowScope.LifeCell(k: String, v: String, s: String, alert: Boolean = false, onClick: (() -> Unit)? = null) {
    val p = LocalPalette.current
    Column(
        Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).background(p.surface)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(12.dp),
    ) {
        Text(k, fontSize = 11.sp, color = p.muted, maxLines = 1)
        Text(v, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = if (alert) p.warn else p.fg, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
        Text(s, fontSize = 10.5.sp, color = p.muted, maxLines = 2, lineHeight = 14.sp, modifier = Modifier.padding(top = 3.dp))
    }
}
