package com.sandi.news.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sandi.news.data.CITIES
import com.sandi.news.data.Cluster
import com.sandi.news.data.Labels
import com.sandi.news.data.Translate
import kotlinx.coroutines.launch

/* ------------------------------------------------------------------ brief */

@Composable
fun BriefScreen(vm: MainViewModel) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val data by vm.data.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var playing by remember { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { Speaker.stop() } }
    val picks = remember(data) {
        listOf("cn", "gl", "de").associateWith { r -> vm.clusters(r).filter { it.level == "ok" || it.level == "multi" }.take(3) }
    }
    val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)

    Column(Modifier.fillMaxSize().background(p.bg).statusBarsPadding()) {
        IconButton(onClick = { vm.back() }, modifier = Modifier.padding(4.dp)) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回", tint = p.fg) }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).navigationBarsPadding()) {
            Column(Modifier.padding(horizontal = 24.dp).padding(top = 20.dp, bottom = 22.dp)) {
                Text("${todayLabel()} · ${if (hour < 15) "早间版" else "晚间版"}", fontSize = 13.sp, color = p.muted)
                Text("今日简报", fontSize = 34.sp, fontWeight = FontWeight.Bold, color = p.fg)
                Text("三个地区各 3 条，只收录已证实和多源报道", fontSize = 13.sp, color = p.muted)
            }
            Row(
                Modifier.padding(horizontal = 12.dp).fillMaxWidth().clip(CardShape).background(p.surface).padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(50.dp).clip(CircleShape).background(p.accent).clickable {
                        if (playing) { Speaker.stop(); playing = false; return@clickable }
                        playing = true
                        scope.launch {
                            val parts = mutableListOf<String>()
                            for ((r, list) in picks) {
                                if (list.isEmpty()) continue
                                parts += "${Labels.regionFull[r]}。"
                                list.forEachIndexed { i, c -> parts += "第${i + 1}条，" + (c.titleZh ?: Translate.toZh(c.title, c.lang) ?: c.title) + "。" }
                            }
                            Speaker.speak(ctx, parts.joinToString(" "))
                        }
                    },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.PlayArrow, "播放", tint = p.onAccent) }
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(if (playing) "正在朗读… 点按钮停止" else "听简报", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = p.fg)
                    Text("使用手机自带的语音引擎", fontSize = 12.sp, color = p.muted)
                }
            }
            for ((r, list) in picks) {
                if (list.isEmpty()) continue
                Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp).fillMaxWidth().clip(CardShape).background(p.surface).padding(horizontal = 18.dp, vertical = 14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(p.region(r)))
                        Spacer(Modifier.width(8.dp))
                        Text(Labels.regionFull[r] ?: r, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = p.fg)
                    }
                    list.forEachIndexed { i, c ->
                        if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(p.line))
                        val (t, _) = headline(c, if (prefs.lang == "orig") "orig" else "zh")
                        Row(Modifier.fillMaxWidth().clickable { vm.open(Route.Detail(c.id)) }.padding(vertical = 11.dp)) {
                            Text("${i + 1}", fontSize = 13.sp, color = p.muted, modifier = Modifier.width(22.dp))
                            Column(Modifier.weight(1f)) {
                                Text(t, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = p.fg, lineHeight = 21.sp)
                                Row(Modifier.padding(top = 4.dp), horizontalArrangement = rowArrangement, verticalAlignment = Alignment.CenterVertically) {
                                    LevelBadge(c.level)
                                    Text("${c.owners} 家来源", fontSize = 11.5.sp, color = p.muted)
                                }
                            }
                        }
                    }
                }
            }
            Text(
                "单一来源的消息不会进入简报，也不会推送。",
                fontSize = 11.5.sp, color = p.faint, modifier = Modifier.padding(24.dp),
            )
        }
    }
}

/* ------------------------------------------------------------------ saved */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavedScreen(vm: MainViewModel) {
    val p = LocalPalette.current
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val items by vm.saved.items.collectAsState()
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val listState = rememberLazyListState()
    ScrollToTopOn(vm, "saved", listState, scroll)
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection), containerColor = p.bg,
        contentWindowInsets = WindowInsets(0),
        topBar = { BigTopBar("收藏", "离线可读 · 已保存 ${items.size} 条", scroll) },
    ) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), state = listState, contentPadding = PaddingValues(bottom = 24.dp)) {
            if (items.isEmpty()) item {
                Text(
                    "还没有收藏的新闻。\n在新闻详情页点“收藏”就会保存到这里，断网也能看。",
                    color = p.muted, fontSize = 13.sp, lineHeight = 21.sp,
                    modifier = Modifier.padding(12.dp).fillMaxWidth().clip(CardShape).background(p.surface).padding(32.dp),
                )
            }
            itemsIndexed(items, key = { _, c -> c.id }) { i, c ->
                NewsRow(c, prefs.lang, i == 0, i == items.lastIndex) { vm.open(Route.Detail(c.id)) }
            }
        }
    }
}

/* ------------------------------------------------------------------ settings */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: MainViewModel) {
    val p = LocalPalette.current
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val data by vm.data.collectAsStateWithLifecycle()
    val via by vm.via.collectAsStateWithLifecycle()
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val listState = rememberLazyListState()
    ScrollToTopOn(vm, "settings", listState, scroll)
    val scope = rememberCoroutineScope()
    var models by remember { mutableStateOf<Map<String, Boolean>>(emptyMap()) }
    var downloading by remember { mutableStateOf<String?>(null) }
    var sheet by remember { mutableStateOf(false) }
    var repoText by remember(prefs.repo) { mutableStateOf(prefs.repo) }
    LaunchedEffect(downloading) { if (downloading == null) models = Translate.downloaded() }

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection), containerColor = p.bg,
        contentWindowInsets = WindowInsets(0),
        topBar = { BigTopBar("设置", "三地新闻 1.0", scroll) },
    ) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), state = listState, contentPadding = PaddingValues(bottom = 32.dp)) {
            item {
                SectionLabel("阅读")
                Group {
                    SettingRow("外观") { Seg(listOf("auto" to "自动", "light" to "浅色", "dark" to "深色"), prefs.theme) { v -> vm.set { setTheme(v) } } }
                    SettingRow("字号") { Seg(listOf("S" to "小", "M" to "中", "L" to "大"), prefs.font) { v -> vm.set { setFont(v) } } }
                    SettingRow("外文新闻", "德语和英语标题的显示方式") { Seg(listOf("zh" to "中文", "dual" to "双语", "orig" to "原文"), prefs.lang) { v -> vm.set { setLang(v) } } }
                }
            }
            item {
                SectionLabel("通知")
                Group {
                    SettingRow("突发新闻推送", "只推送“已证实”级别的新闻") { Toggle(prefs.push) { v -> vm.set { setPush(v) } } }
                    SettingRow("每日简报", "每天 7 点和 19 点各一次") { Toggle(prefs.brief) { v -> vm.set { setBrief(v) } } }
                }
            }
            item {
                SectionLabel("德国本地")
                Group {
                    var open by remember { mutableStateOf(false) }
                    SettingRow("所在城市", "天气和德国气象局（DWD）预警") {
                        Box {
                            Text(prefs.city, color = p.accent, fontSize = 14.sp, modifier = Modifier.clickable { open = true }.padding(8.dp))
                            DropdownMenu(open, { open = false }) {
                                CITIES.forEach { c -> DropdownMenuItem(text = { Text(c.name) }, onClick = { open = false; vm.set { setCity(c.name) } }) }
                            }
                        }
                    }
                }
            }
            item {
                SectionLabel("离线翻译")
                Group {
                    listOf("de" to "德语 → 中文", "en" to "英语 → 中文").forEach { (lang, label) ->
                        val ok = models[lang] == true
                        SettingRow(label, if (ok) "已下载，断网可用" else if (downloading == lang) "下载中，约 30 MB…" else "未下载，第一次翻译时会自动下载") {
                            if (!ok && downloading == null) Text("下载", color = p.accent, fontSize = 14.sp, modifier = Modifier.clickable {
                                downloading = lang
                                scope.launch { Translate.download(lang); downloading = null }
                            }.padding(8.dp))
                        }
                    }
                }
            }
            item {
                SectionLabel("数据")
                Group {
                    SettingRow("最近更新", data?.let { "${timeAgo(it.generated)} · 经由 ${via.ifEmpty { "本地" }}" + if (data?.method == "ngram") " · 简易分组" else "" } ?: "暂无数据") {
                        Text("立即刷新", color = p.accent, fontSize = 14.sp, modifier = Modifier.clickable { vm.refresh() }.padding(8.dp))
                    }
                    Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                        Text("GitHub 数据仓库", fontSize = 15.sp, color = p.fg)
                        Text("格式：用户名/仓库名。德国网络走 GitHub，国内网络自动改走 jsDelivr 镜像。", fontSize = 12.5.sp, color = p.muted, lineHeight = 18.sp)
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                            OutlinedTextField(
                                repoText, { repoText = it }, singleLine = true, modifier = Modifier.weight(1f),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            )
                            TextButton(onClick = { vm.set { setRepo(repoText) }; vm.refresh() }) { Text("保存") }
                        }
                    }
                    SettingRow("验证规则说明") { Text("查看", color = p.accent, fontSize = 14.sp, modifier = Modifier.clickable { sheet = true }.padding(8.dp)) }
                }
            }
            val sources = data?.sources.orEmpty()
            if (sources.isNotEmpty()) {
                item { SectionLabel("新闻来源 · ${sources.count { it.count > 0 }}/${sources.size} 个正常") }
                listOf("cn", "gl", "de").forEach { r ->
                    val list = sources.filter { it.region == r }
                    if (list.isNotEmpty()) item(key = "src-$r") {
                        Text(Labels.regionFull[r] ?: r, fontSize = 12.sp, color = p.muted, modifier = Modifier.padding(start = 30.dp, top = 6.dp, bottom = 6.dp))
                        Group {
                            list.forEach { s ->
                                val on = s.id !in prefs.disabled
                                SettingRow(
                                    s.name,
                                    (Labels.tier[s.tier] ?: s.tier) + " · " + if (s.count > 0) "本次 ${s.count} 条" else "暂时无法获取",
                                    lead = { Box(Modifier.size(30.dp).clip(RoundedCornerShape(10.dp)).background(avatarColor(s.id)), contentAlignment = Alignment.Center) { Text(abbr(s.name), fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = androidx.compose.ui.graphics.Color(0xFF111111)) } },
                                ) { Toggle(on) { vm.set { toggleSource(s.id) } } }
                            }
                        }
                    }
                }
            }
            item {
                Text(
                    "本应用只显示标题、导语、配图和原文链接，正文请到原媒体网站阅读。关闭某个来源只会隐藏完全来自它的新闻，验证等级仍按全部来源计算。",
                    fontSize = 11.5.sp, color = p.faint, lineHeight = 18.sp, modifier = Modifier.padding(24.dp),
                )
            }
        }
    }
    if (sheet) VerifySheet { sheet = false }
}

@Composable
fun Group(content: @Composable ColumnScope.() -> Unit) {
    val p = LocalPalette.current
    Column(Modifier.padding(horizontal = 12.dp).padding(bottom = 10.dp).fillMaxWidth().clip(CardShape).background(p.surface), content = content)
}

@Composable
fun SettingRow(title: String, sub: String? = null, lead: (@Composable () -> Unit)? = null, trailing: @Composable () -> Unit = {}) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        if (lead != null) { lead(); Spacer(Modifier.width(12.dp)) }
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp, color = p.fg)
            if (sub != null) Text(sub, fontSize = 12.5.sp, color = p.muted, lineHeight = 18.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        trailing()
    }
}

@Composable
fun Toggle(on: Boolean, onChange: (Boolean) -> Unit) {
    val p = LocalPalette.current
    Switch(
        checked = on, onCheckedChange = onChange,
        colors = SwitchDefaults.colors(checkedTrackColor = p.accent, checkedThumbColor = p.onAccent, uncheckedTrackColor = p.surface2, uncheckedBorderColor = p.line),
    )
}

@Composable
fun Seg(options: List<Pair<String, String>>, value: String, onPick: (String) -> Unit) {
    val p = LocalPalette.current
    Row(Modifier.clip(RoundedCornerShape(12.dp)).background(p.surface2).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        options.forEach { (v, label) ->
            val on = v == value
            Text(
                label, fontSize = 12.5.sp, color = if (on) p.fg else p.muted, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                modifier = Modifier.clip(RoundedCornerShape(9.dp)).background(if (on) p.surface else p.surface2).clickable { onPick(v) }.padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }
    }
}
