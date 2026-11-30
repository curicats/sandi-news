package com.sandi.news.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sandi.news.work.Jobs

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Jobs.schedule(this)
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)

        intent?.getStringExtra("open")?.let { vm.open(Route.Detail(it)) }
        if (intent?.getBooleanExtra("brief", false) == true) vm.open(Route.Brief)
        setContent { AppRoot(vm) }
    }
}

@Composable
fun AppRoot(vm: MainViewModel) {
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    SandiTheme(prefs.theme, prefs.fontScale) {
        val p = LocalPalette.current
        val tab by vm.tab.collectAsStateWithLifecycle()
        BackHandler(enabled = vm.stack.isNotEmpty()) { vm.back() }
        Box(Modifier.fillMaxSize().background(p.bg)) {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).statusBarsPadding()) {
                    when (tab) {
                        // key(): each region keeps its own scroll position
                        "cn", "gl", "de" -> key(tab) { FeedScreen(vm, tab) }
                        "saved" -> SavedScreen(vm)
                        else -> SettingsScreen(vm)
                    }
                }
                val haptic = LocalHapticFeedback.current
                BottomBar(tab) { if (vm.tapTab(it)) haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
            }
            val top = vm.stack.lastOrNull()
            AnimatedContent(
                targetState = top,
                transitionSpec = { (slideInHorizontally { it / 8 } + fadeIn()) togetherWith fadeOut() },
                label = "route",
            ) { r ->
                if (r != null) Box(
                    Modifier.fillMaxSize().background(p.bg)
                        .clickable(remember { MutableInteractionSource() }, indication = null) {},
                ) {
                    when (r) {
                        is Route.Detail -> DetailScreen(vm, r.id)
                        Route.Brief -> BriefScreen(vm)
                    }
                }
            }
        }
    }
}

@Composable
fun BottomBar(tab: String, pick: (String) -> Unit) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().background(p.bg).navigationBarsPadding().padding(horizontal = 6.dp, vertical = 4.dp)) {
        listOf("cn" to "中国", "gl" to "全球", "de" to "德国", "saved" to "收藏", "settings" to "设置").forEach { (k, label) ->
            val on = tab == k
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable { pick(k) }.padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier.width(54.dp).height(30.dp).clip(RoundedCornerShape(15.dp)).background(if (on) p.surface2 else p.bg),
                    contentAlignment = Alignment.Center,
                ) {
                    when (k) {
                        "saved" -> Icon(if (on) Icons.Filled.Star else Icons.Outlined.Star, label, tint = if (on) p.fg else p.muted)
                        "settings" -> Icon(if (on) Icons.Filled.Settings else Icons.Outlined.Settings, label, tint = if (on) p.fg else p.muted)
                        else -> Text(
                            mapOf("cn" to "中", "gl" to "球", "de" to "德")[k]!!, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                            color = if (on) p.region(k) else p.muted,
                        )
                    }
                }
                Text(label, fontSize = 11.sp, color = if (on) p.fg else p.muted, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal)
            }
        }
    }
}
