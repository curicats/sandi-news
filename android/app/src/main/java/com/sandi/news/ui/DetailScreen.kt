package com.sandi.news.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sandi.news.data.Cluster
import com.sandi.news.data.Labels
import com.sandi.news.data.SourceRef
import com.sandi.news.data.Translate
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DetailScreen(vm: MainViewModel, id: String) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val savedList by vm.saved.items.collectAsState()
    val c = remember(id) { vm.find(id) }
    var sheet by remember { mutableStateOf(false) }
    var group by remember { mutableStateOf("全部") }
    val scope = rememberCoroutineScope()
    DisposableEffect(Unit) { onDispose { Speaker.stop() } }

    Column(Modifier.fillMaxSize().background(p.bg).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回", tint = p.fg) }
            Text(c?.let { Labels.regionFull[it.region] } ?: "", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = p.fg, modifier = Modifier.weight(1f))
            if (c != null) IconButton(onClick = {
                val first = c.sources.first()
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "${c.titleZh ?: c.title}\n${first.name}：${first.url}")
                ctx.startActivity(Intent.createChooser(send, "分享"))
            }) { Icon(Icons.Filled.Share, "分享", tint = p.fg) }
        }
        if (c == null) {
            Text("这条新闻已经不在最新数据里了。", color = p.muted, modifier = Modifier.padding(24.dp))
            return@Column
        }
        val (title, orig) = headline(c, prefs.lang)
        val summaryZh = if (c.lang == "zh" || prefs.lang == "orig") c.summary else rememberZh(c.summary, c.lang) ?: c.summary

        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            NewsImage(c.image, c.category, Modifier.padding(horizontal = 12.dp).padding(top = 4.dp).fillMaxWidth().height(200.dp).clip(CardShape), big = true)
            Text(
                if (c.image != null) "图片来自 ${c.sources.firstOrNull()?.name ?: "原媒体"}" else "此新闻没有配图",
                fontSize = 11.sp, color = p.faint, modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp),
            )
            Column(Modifier.padding(horizontal = 24.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = rowArrangement) {
                    Box(Modifier.clickable { sheet = true }) { LevelBadge(c.level) }
                    Text("${c.category} · ${c.owners} 家来源 · ${timeAgo(c.latest)}", fontSize = 12.sp, color = p.muted)
                }
                Spacer(Modifier.height(10.dp))
                Text(title, fontSize = 23.sp, fontWeight = FontWeight.Bold, color = p.fg, lineHeight = 32.sp)
                if (orig != null || (c.lang != "zh" && prefs.lang == "zh")) {
                    Text(orig ?: c.title, fontSize = 13.sp, fontStyle = FontStyle.Italic, color = p.faint, modifier = Modifier.padding(top = 4.dp))
                }
            }
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (summaryZh.isNotBlank()) Card("要点", p.ink(c.region)) {
                    Text(summaryZh, fontSize = 14.5.sp, lineHeight = 24.sp, color = p.fg)
                    Text("摘自 ${c.sources.firstOrNull { it.lang == c.lang }?.name ?: "原报道"} 的导语" + if (c.lang != "zh" && prefs.lang != "orig") "，手机端离线翻译" else "",
                        fontSize = 11.sp, color = p.faint, modifier = Modifier.padding(top = 8.dp))
                }
                Card("报道时间线", p.ink(c.region)) {
                    val tl = c.sources.sortedBy { it.ts }.distinctBy { it.id }
                    tl.forEachIndexed { i, s ->
                        Row {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(Modifier.padding(top = 4.dp).size(10.dp).clip(CircleShape).background(if (i == 0) p.region(c.region) else p.line))
                                if (i != tl.lastIndex) Box(Modifier.width(2.dp).height(30.dp).background(p.line))
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(clock(s.ts), fontSize = 11.5.sp, color = p.muted)
                                Text(if (i == 0) "${s.name} 首先报道" else "${s.name} 跟进报道", fontSize = 13.5.sp, color = p.fg)
                            }
                        }
                    }
                }
                val groups = listOf("全部") + c.sources.map { Labels.group(it.bloc) }.distinct()
                Card("各方如何报道", p.ink(c.region)) {
                    if (groups.size > 2) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        groups.forEach { g -> Pill(g, g == group, p.region(c.region), p.ink(c.region), { group = g }, bg = p.surface2) }
                    }
                    c.sources.filter { group == "全部" || Labels.group(it.bloc) == group }.forEachIndexed { i, s ->
                        if (i > 0 || groups.size > 2) Box(Modifier.padding(vertical = 2.dp).fillMaxWidth().height(if (i > 0) 1.dp else 6.dp).background(if (i > 0) p.line else Color.Transparent))
                        SourceRow(s, prefs.lang) { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(s.url))) }
                    }
                }
                Text(
                    "本应用只显示标题和导语。完整报道请点“打开原文”到媒体网站阅读。",
                    fontSize = 11.5.sp, color = p.faint, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }

        val saved = savedList.any { it.id == c.id }
        Row(Modifier.fillMaxWidth().background(p.bg).navigationBarsPadding().padding(vertical = 6.dp)) {
            DockButton(if (saved) Icons.Filled.Star else Icons.Outlined.Star, if (saved) "已收藏" else "收藏", if (saved) p.accent else p.fg) { vm.toggleSave(c) }
            DockButton(Icons.Filled.PlayArrow, "朗读", p.fg) {
                scope.launch {
                    val t = Translate.toZh(c.title, c.lang).takeIf { c.lang != "zh" } ?: c.titleZh ?: c.title
                    val s = if (c.summary.isNotBlank()) Translate.toZh(c.summary, c.lang) ?: "" else ""
                    Speaker.speak(ctx, "$t。$s")
                }
            }
            DockButton(Icons.AutoMirrored.Filled.ArrowBack, "打开原文", p.fg, mirror = true) {
                ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(c.sources.first().url)))
            }
        }
    }
    if (sheet) VerifySheet { sheet = false }
}

@Composable
private fun Card(title: String, ink: Color, content: @Composable ColumnScope.() -> Unit) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxWidth().clip(CardShape).background(p.surface).padding(horizontal = 18.dp, vertical = 16.dp)) {
        Text(title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = ink, modifier = Modifier.padding(bottom = 10.dp))
        content()
    }
}

@Composable
private fun SourceRow(s: SourceRef, mode: String, open: () -> Unit) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().clickable(onClick = open).padding(vertical = 10.dp)) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(avatarColor(s.id)), contentAlignment = Alignment.Center) {
            Text(abbr(s.name), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF111111))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = rowArrangement) {
                Text(s.name, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = p.fg)
                Text(Labels.tier[s.tier] ?: s.tier, fontSize = 10.sp, color = p.muted,
                    modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(p.surface2).padding(horizontal = 6.dp, vertical = 1.dp))
                Text(timeAgo(s.ts), fontSize = 11.sp, color = p.faint)
            }
            Text(s.title, fontSize = 14.sp, lineHeight = 21.sp, color = p.fg, modifier = Modifier.padding(top = 3.dp))
            if (s.lang != "zh" && mode != "orig") {
                val zh = rememberZh(s.title, s.lang)
                if (zh != null) Text("译：$zh", fontSize = 12.5.sp, lineHeight = 19.sp, color = p.muted, modifier = Modifier.padding(top = 3.dp))
            }
            Text("打开原文", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = p.accent, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.DockButton(icon: ImageVector, label: String, tint: Color, mirror: Boolean = false, onClick: () -> Unit) {
    Column(
        Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp).then(if (mirror) Modifier.rotate(180f) else Modifier))
        Text(label, fontSize = 11.5.sp, color = tint)
    }
}
