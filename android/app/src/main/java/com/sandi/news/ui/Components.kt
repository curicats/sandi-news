package com.sandi.news.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.sandi.news.data.Cluster
import com.sandi.news.data.Labels
import com.sandi.news.data.SourceRef
import com.sandi.news.data.Translate
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

val CardShape = RoundedCornerShape(26.dp)

fun timeAgo(ts: Long): String {
    val diff = System.currentTimeMillis() / 1000 - ts
    return when {
        diff < 60 -> "刚刚"
        diff < 3600 -> "${diff / 60} 分钟前"
        diff < 86400 -> "${diff / 3600} 小时前"
        else -> SimpleDateFormat("M月d日 HH:mm", Locale.CHINA).format(Date(ts * 1000))
    }
}

fun clock(ts: Long): String = SimpleDateFormat("M-d HH:mm", Locale.CHINA).format(Date(ts * 1000))

/** Chinese text for a headline: translated on device, or the original while that is not ready. */
@Composable
fun rememberZh(text: String, lang: String, ready: String? = null): String? {
    if (lang == "zh") return text
    if (ready != null) return ready
    var out by remember(text) { mutableStateOf(Translate.cached(text, lang)) }
    LaunchedEffect(text) { if (out == null) out = Translate.toZh(text, lang) }
    return out
}

/** Headline display per setting: zh = Chinese only, dual = Chinese + original, orig = original only. */
@Composable
fun headline(c: Cluster, mode: String): Pair<String, String?> {
    if (c.lang == "zh" || mode == "orig") return c.title to null
    val zh = rememberZh(c.title, c.lang, c.titleZh)
    return when {
        zh == null -> c.title to null
        mode == "dual" -> zh to c.title
        else -> zh to null
    }
}

@Composable
fun LevelBadge(level: String, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val color = p.level(level)
    Row(
        modifier.clip(CircleShape).background(color.copy(alpha = 0.13f)).padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val mark = when (level) { "ok" -> "✓"; "multi" -> "●"; "factcheck" -> "!"; else -> "○" }
        Text(mark, color = color, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(3.dp))
        Text(Labels.level[level] ?: level, color = color, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}

private val avatarColors = listOf(
    Color(0xFFF2847C), Color(0xFF8FB0FF), Color(0xFFF5C66B), Color(0xFF79D3C3),
    Color(0xFFB9A6F5), Color(0xFFFFB27A), Color(0xFF9CCEF5), Color(0xFF86D3A4),
)

fun avatarColor(id: String) = avatarColors[Math.floorMod(id.hashCode(), avatarColors.size)]
fun abbr(name: String): String {
    val caps = name.filter { it.isUpperCase() || it.code > 0x2E80 }
    return (caps.ifEmpty { name }).take(2)
}

@Composable
fun SourceAvatars(sources: List<SourceRef>, owners: Int) {
    val p = LocalPalette.current
    val distinct = sources.distinctBy { it.id }
    Row(verticalAlignment = Alignment.CenterVertically) {
        distinct.take(4).forEachIndexed { i, s ->
            Box(
                Modifier.offset(x = (-5 * i).dp).size(20.dp).clip(CircleShape).background(p.surface).padding(1.5.dp)
                    .clip(CircleShape).background(avatarColor(s.id)),
                contentAlignment = Alignment.Center,
            ) { Text(abbr(s.name).take(1), fontSize = 9.sp, lineHeight = 9.sp, fontWeight = FontWeight.Bold, color = Color(0xFF111111), maxLines = 1) }
        }
        Text(
            "$owners 家来源", fontSize = 11.5.sp, color = p.muted,
            modifier = Modifier.offset(x = (-5 * (distinct.take(4).size - 1)).dp + 6.dp),
        )
    }
}

private val categoryGradient = mapOf(
    "政治" to listOf(Color(0xFF2B3A67), Color(0xFF5B7BD5)),
    "经济" to listOf(Color(0xFF1F6F5C), Color(0xFF4FC1A0)),
    "科技" to listOf(Color(0xFF20236B), Color(0xFF3E8BF0)),
    "冲突" to listOf(Color(0xFF5A2A2A), Color(0xFFC7564B)),
    "环境" to listOf(Color(0xFF1E6F45), Color(0xFF7CC576)),
    "体育" to listOf(Color(0xFF7A3E9D), Color(0xFFE07BB5)),
    "社会" to listOf(Color(0xFF6B4A1E), Color(0xFFE0A24B)),
)

/** Placeholder when a feed gives no picture: category colour and its first character. */
@Composable
fun CategoryArt(category: String, modifier: Modifier, big: Boolean = false) {
    val g = categoryGradient[category] ?: categoryGradient.getValue("社会")
    Box(modifier.background(Brush.linearGradient(g)), contentAlignment = Alignment.Center) {
        Text(category.take(1), color = Color.White.copy(alpha = 0.9f), fontSize = if (big) 56.sp else 28.sp, fontWeight = FontWeight.Black)
    }
}

@Composable
fun NewsImage(url: String?, category: String, modifier: Modifier, big: Boolean = false) {
    if (url == null) {
        CategoryArt(category, modifier, big)
        return
    }
    SubcomposeAsyncImage(
        model = ImageRequest.Builder(LocalContext.current).data(url).crossfade(true).build(),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier,
        loading = { Box(Modifier.background(LocalPalette.current.surface2)) },
        error = { CategoryArt(category, Modifier, big) },
    )
}

@Composable
fun SectionLabel(text: String, color: Color = LocalPalette.current.accent) {
    Text(text, color = color, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 30.dp, top = 8.dp, bottom = 8.dp))
}

@Composable
fun Pill(text: String, selected: Boolean, tint: Color, ink: Color, onClick: () -> Unit, bg: Color = LocalPalette.current.surface) {
    val p = LocalPalette.current
    Box(
        Modifier.clip(CircleShape).background(if (selected) tint.copy(alpha = 0.16f).compositeOver(bg) else bg)
            .clickable(onClick = onClick).padding(horizontal = 15.dp, vertical = 7.dp),
    ) {
        Text(text, fontSize = 13.5.sp, color = if (selected) ink else p.muted, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}

fun Color.compositeOver(bg: Color): Color {
    val a = alpha
    return Color(red * a + bg.red * (1 - a), green * a + bg.green * (1 - a), blue * a + bg.blue * (1 - a), 1f)
}

@Composable
fun Thumb(c: Cluster, size: Dp) {
    NewsImage(c.image, c.category, Modifier.size(size).clip(RoundedCornerShape(16.dp)))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VerifySheet(onDismiss: () -> Unit) {
    val p = LocalPalette.current
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = p.surface) {
        Column(Modifier.padding(horizontal = 22.dp).padding(bottom = 24.dp)) {
            Text("新闻怎么验证", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = p.fg, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            Text(
                "后台每 30 分钟抓取一次各媒体的官方订阅源，把不同媒体对同一件事的报道归成一组（中英德三种语言可以互相匹配），再按独立来源分级。",
                fontSize = 13.sp, color = p.muted, lineHeight = 20.sp, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(12.dp))
            listOf(
                "ok" to "至少 3 家互不隶属的媒体报道，其中至少 1 家是通讯社（路透、美联、法新、dpa、新华社），并且来自至少两个不同阵营（比如中国官方媒体与国际媒体，或德国公共广播与私营报刊）",
                "multi" to "2 家或以上互不隶属的媒体报道，但还没达到“已证实”的条件",
                "single" to "目前只有 1 家媒体报道，不推送，也不进简报",
                "factcheck" to "事实核查机构发布的核查结论：中国互联网联合辟谣平台、Correctiv、dpa-Faktencheck、AFP Fact Check",
            ).forEach { (lvl, text) ->
                Row(Modifier.padding(vertical = 9.dp)) {
                    Box(Modifier.width(92.dp)) { LevelBadge(lvl) }
                    Text(text, fontSize = 13.sp, color = p.muted, lineHeight = 19.sp, modifier = Modifier.weight(1f))
                }
            }
            Text(
                "同一集团旗下的媒体（例如人民日报与人民网、ARD 与 rbb）只算一家。",
                fontSize = 12.sp, color = p.faint, modifier = Modifier.padding(top = 6.dp),
            )
            TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("知道了", color = p.accent, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
        }
    }
}

@Composable
fun OutlinedNote(text: String, color: Color) {
    Text(
        text, fontSize = 12.sp, color = color, lineHeight = 18.sp,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(color.copy(alpha = 0.09f))
            .border(0.dp, Color.Transparent, RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 9.dp),
    )
}

val rowArrangement = Arrangement.spacedBy(6.dp)
