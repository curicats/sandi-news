package com.sandi.news.work

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.glance.appwidget.updateAll
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.sandi.news.R
import com.sandi.news.data.Labels
import com.sandi.news.data.NewsData
import com.sandi.news.data.NewsRepository
import com.sandi.news.data.SettingsStore
import com.sandi.news.data.Translate
import com.sandi.news.data.WidgetData
import com.sandi.news.data.WidgetItem
import com.sandi.news.data.WidgetStore
import com.sandi.news.ui.MainActivity
import com.sandi.news.widget.NewsWidget
import java.util.Calendar
import java.util.concurrent.TimeUnit

object Jobs {
    fun schedule(ctx: Context) {
        val req = PeriodicWorkRequestBuilder<NewsWorker>(30, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("news-refresh", ExistingPeriodicWorkPolicy.KEEP, req)
    }

    /** Called after every successful download, from the app or the background job. */
    suspend fun afterRefresh(ctx: Context, data: NewsData) {
        val items = listOf("cn", "gl", "de").mapNotNull { r ->
            data.regions[r].orEmpty().firstOrNull { it.level == "ok" || it.level == "multi" }?.let { c ->
                val title = if (c.lang == "zh") c.title else c.titleZh ?: Translate.toZh(c.title, c.lang) ?: c.title
                WidgetItem(r, title, c.level, c.id)
            }
        }
        WidgetStore.write(ctx, WidgetData(data.generated, items))
        runCatching { NewsWidget().updateAll(ctx) }
    }

    fun channels(ctx: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = ctx.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel("breaking", "突发新闻（已证实）", NotificationManager.IMPORTANCE_HIGH))
            nm.createNotificationChannel(NotificationChannel("brief", "每日简报", NotificationManager.IMPORTANCE_DEFAULT))
        }
    }

    fun notify(ctx: Context, id: Int, channel: String, title: String, text: String, extra: Intent.() -> Unit) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        channels(ctx)
        val intent = Intent(ctx, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP; extra() }
        val pi = PendingIntent.getActivity(ctx, id, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(ctx, channel)
            .setSmallIcon(R.drawable.ic_stat_news)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(ctx).notify(id, n) }
    }
}

class NewsWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    private val state = ctx.getSharedPreferences("notify", Context.MODE_PRIVATE)

    override suspend fun doWork(): Result {
        val prefs = SettingsStore(applicationContext).current()
        val loaded = NewsRepository(applicationContext).refresh(prefs.repo).getOrNull() ?: return Result.retry()
        val data = loaded.data
        Jobs.afterRefresh(applicationContext, data)
        if (prefs.push) breaking(data)
        if (prefs.brief) brief(data)
        return Result.success()
    }

    /** At most two notifications per run, only for confirmed, fresh, widely reported events. */
    private suspend fun breaking(data: NewsData) {
        val seen = state.getStringSet("seen", emptySet())!!.toMutableSet()
        val now = System.currentTimeMillis() / 1000
        val fresh = data.regions.values.flatten()
            .filter { it.level == "ok" && it.owners >= 4 && now - it.first < 3 * 3600 && it.id !in seen }
            .sortedByDescending { it.score }
            .take(2)
        for (c in fresh) {
            val title = if (c.lang == "zh") c.title else c.titleZh ?: Translate.toZh(c.title, c.lang) ?: c.title
            Jobs.notify(applicationContext, c.id.hashCode(), "breaking", "${Labels.regionName[c.region]} · 已证实 · ${c.owners} 家来源", title) {
                putExtra("open", c.id)
            }
            seen += c.id
        }
        state.edit().putStringSet("seen", seen.toList().takeLast(300).toSet()).apply()
    }

    private suspend fun brief(data: NewsData) {
        val cal = Calendar.getInstance()
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val slot = when (hour) { 7 -> "am"; 19 -> "pm"; else -> return }
        val key = "%d-%d-%s".format(cal.get(Calendar.YEAR), cal.get(Calendar.DAY_OF_YEAR), slot)
        if (state.getString("brief", "") == key) return
        val lines = listOf("cn", "gl", "de").mapNotNull { r ->
            data.regions[r].orEmpty().firstOrNull { it.level == "ok" || it.level == "multi" }?.let { c ->
                val t = if (c.lang == "zh") c.title else c.titleZh ?: Translate.toZh(c.title, c.lang) ?: c.title
                "【${Labels.regionName[r]}】$t"
            }
        }
        if (lines.isEmpty()) return
        Jobs.notify(applicationContext, 7001, "brief", if (slot == "am") "早间简报" else "晚间简报", lines.joinToString("\n")) {
            putExtra("brief", true)
        }
        state.edit().putString("brief", key).apply()
    }
}
