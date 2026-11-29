package com.sandi.news.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.sandi.news.data.Labels
import com.sandi.news.data.WidgetData
import com.sandi.news.data.WidgetStore
import com.sandi.news.ui.MainActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class NewsWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = NewsWidget()
}

class NewsWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = WidgetStore.read(context)
        provideContent { GlanceTheme { Content(data) } }
    }

    @Composable
    private fun Content(data: WidgetData?) {
        val fg = GlanceTheme.colors.onSurface
        val muted = GlanceTheme.colors.onSurfaceVariant
        Column(
            GlanceModifier.fillMaxSize().cornerRadius(26.dp).background(GlanceTheme.colors.widgetBackground)
                .padding(horizontal = 16.dp, vertical = 14.dp).clickable(actionStartActivity<MainActivity>()),
        ) {
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("三地要闻", style = TextStyle(color = fg, fontSize = 14.sp, fontWeight = FontWeight.Bold), modifier = GlanceModifier.defaultWeight())
                Text(
                    data?.let { SimpleDateFormat("HH:mm", Locale.CHINA).format(Date(it.updated * 1000)) + " 更新" } ?: "",
                    style = TextStyle(color = muted, fontSize = 11.sp),
                )
            }
            Spacer(GlanceModifier.height(6.dp))
            if (data == null || data.items.isEmpty()) {
                Text("打开应用加载新闻", style = TextStyle(color = muted, fontSize = 13.sp))
            } else {
                data.items.forEach { item ->
                    Row(GlanceModifier.fillMaxWidth().padding(vertical = 6.dp)) {
                        Box(GlanceModifier.size(8.dp).cornerRadius(4.dp).background(ColorProvider(regionColor(item.region)))) {}
                        Spacer(GlanceModifier.width(10.dp))
                        Column {
                            Text(item.title, style = TextStyle(color = fg, fontSize = 13.5.sp, fontWeight = FontWeight.Medium), maxLines = 2)
                            Text(
                                "${Labels.regionName[item.region]} · ${Labels.level[item.level]}",
                                style = TextStyle(color = muted, fontSize = 11.sp),
                            )
                        }
                    }
                }
            }
        }
    }

    private fun regionColor(r: String) = when (r) {
        "cn" -> Color(0xFFE5483D)
        "de" -> Color(0xFFE8A200)
        else -> Color(0xFF2F6FEB)
    }
}
