package com.zhixing.app.ui.monitor

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.zhixing.app.core.common.DateUtils
import com.zhixing.app.core.model.AppUsageSession
import com.zhixing.app.ui.components.BackHeader
import com.zhixing.app.ui.components.CuteCard
import com.zhixing.app.ui.components.CuteProgressBar
import com.zhixing.app.ui.components.EmojiBadge
import com.zhixing.app.ui.components.EmptyState
import com.zhixing.app.ui.components.IconCircleButton
import com.zhixing.app.ui.components.PillButton
import com.zhixing.app.ui.components.SectionTitle
import com.zhixing.app.ui.components.SoftButton
import com.zhixing.app.ui.components.SoftDivider
import com.zhixing.app.ui.components.TagChip
import com.zhixing.app.ui.components.categoryEmoji
import com.zhixing.app.ui.components.categorySoftColor
import com.zhixing.app.ui.theme.ZXTheme

@Composable
fun MonitorScreen(
    onBack: () -> Unit,
    vm: MonitorViewModel = hiltViewModel()
) {
    val state by vm.uiState.collectAsState()
    val context = LocalContext.current
    val colors = ZXTheme.colors

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.refresh() }

    // 从系统设置返回时刷新权限与服务状态
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) vm.refresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val readyCount = listOf(
        state.usagePermission, state.notificationPermission, state.overlayPermission,
        state.batteryIgnored, state.serviceRunning
    ).count { it }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(colors.background),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            BackHeader(
                title = "行为守护",
                subtitle = "识别真实使用，在当下温柔提醒",
                onBack = onBack,
                trailing = {
                    IconCircleButton(
                        icon = Icons.Rounded.Refresh,
                        contentDescription = "刷新状态",
                        onClick = { vm.refresh() },
                        bg = colors.surface,
                        tint = colors.textSecondary
                    )
                }
            )
        }

        item { GuardHeroCard(state) }

        item {
            SectionTitle(
                title = "守护条件",
                emoji = "🧩",
                trailing = {
                    TagChip(
                        "$readyCount/5 就绪",
                        if (readyCount == 5) colors.primary else colors.peach,
                        if (readyCount == 5) colors.primarySoft else colors.peachSoft
                    )
                }
            )
        }
        item {
            CuteCard(contentPadding = PaddingValues(16.dp)) {
                GuardStatusRow(
                    emoji = "📊", title = "使用统计权限", desc = "读取应用使用情况，用于识别会话",
                    ok = state.usagePermission, okText = "已授权", actionText = "去授权"
                ) { openSystemPage(context, vm.openUsageSettings()) }
                Spacer(Modifier.height(4.dp))
                GuardStatusRow(
                    emoji = "🔔", title = "通知权限", desc = "发送干预提醒与常驻通知",
                    ok = state.notificationPermission, okText = "已授权", actionText = "去开启"
                ) {
                    if (Build.VERSION.SDK_INT >= 33) {
                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        openSystemPage(context, vm.openNotificationSettings())
                    }
                }
                Spacer(Modifier.height(4.dp))
                GuardStatusRow(
                    emoji = "💬", title = "悬浮提醒权限", desc = "娱乐超时后直接在应用上方弹出「关掉去学习」卡片",
                    ok = state.overlayPermission, okText = "已开启", actionText = "去开启"
                ) { openSystemPage(context, vm.openOverlaySettings()) }
                Spacer(Modifier.height(4.dp))
                GuardStatusRow(
                    emoji = "🔋", title = "电池优化", desc = "在系统列表里把知行设为「不限制」，避免服务被冻结",
                    ok = state.batteryIgnored, okText = "已白名单", actionText = "去设置"
                ) { openSystemPage(context, vm.openBatterySettings()) }
                Spacer(Modifier.height(4.dp))
                GuardStatusRow(
                    emoji = "⚙️", title = "前台监控服务", desc = "常驻识别前台应用并写入会话",
                    ok = state.serviceRunning, okText = "运行中", actionText = "启动"
                ) { vm.startService() }
            }
        }
        // 国产 ROM（vivo / OPPO / 小米等）会在切到其他应用几秒后冻结后台进程，
        // 即便有前台服务也可能收不到轮询；必须把知行加入「允许后台耗电」白名单
        item {
            CuteCard(
                color = colors.yellowSoft,
                contentPadding = PaddingValues(14.dp)
            ) {
                Row(verticalAlignment = Alignment.Top) {
                    Text("💡", fontSize = 17.sp)
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "让守护在后台一直醒着",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.textPrimary
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            "切到抖音等应用后，若系统把知行冻结，到点就不会弹出提醒。请到「设置 → 电池 → 后台耗电管理」把知行设为「允许后台耗电」，并允许自启动。",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            lineHeight = 18.sp
                        )
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton(
                    text = if (state.serviceRunning) "重启监控" else "启动监控",
                    onClick = { vm.startService() },
                    modifier = Modifier.weight(1f),
                    height = 46.dp,
                    fontSize = 13,
                    leading = "▶"
                )
                if (state.serviceRunning) {
                    SoftButton(
                        text = "停止监控",
                        onClick = { vm.stopService() },
                        modifier = Modifier.weight(1f),
                        color = colors.danger,
                        bg = colors.dangerSoft,
                        height = 46.dp,
                        fontSize = 13,
                        leading = "⏸"
                    )
                }
            }
        }

        // 今日真实会话
        item {
            SectionTitle(
                title = "今日使用会话",
                emoji = "📱",
                trailing = { TagChip("${state.sessions.size} 段", colors.textSecondary, colors.surfaceSoft) }
            )
        }
        if (state.sessions.isEmpty()) {
            item { EmptyState("今天还没有会话记录", "授权并启动守护后，切换到其他应用就会生成记录") }
        } else {
            item {
                val list = state.sessions.takeLast(20).reversed()
                CuteCard {
                    list.forEachIndexed { index, session ->
                        val app = state.apps[session.appId]
                        SessionRow(
                            session = session,
                            appName = app?.appName ?: "应用#${session.appId}",
                            category = app?.category ?: "其他"
                        )
                        if (index < list.size - 1) SoftDivider(Modifier.padding(vertical = 8.dp))
                    }
                }
            }
        }

        // 系统侧对照
        if (state.systemTop.isNotEmpty()) {
            item { SectionTitle("系统侧今日 Top", emoji = "📈") }
            item {
                CuteCard {
                    val maxMinutes = state.systemTop.first().minutes.coerceAtLeast(1L)
                    state.systemTop.forEachIndexed { index, usage ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(24.dp).clip(CircleShape).background(colors.surfaceSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("${index + 1}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = colors.textFaint)
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        usage.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text("${usage.minutes} 分", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.textSecondary)
                                }
                                Spacer(Modifier.height(4.dp))
                                CuteProgressBar(
                                    progress = usage.minutes.toFloat() / maxMinutes,
                                    color = colors.sky,
                                    height = 6.dp
                                )
                            }
                        }
                        if (index < state.systemTop.size - 1) SoftDivider(Modifier.padding(vertical = 8.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun GuardHeroCard(state: MonitorUiState) {
    val active = state.usagePermission && state.serviceRunning
    val bg = if (active) {
        Brush.linearGradient(listOf(Color(0xFF43C7B1), Color(0xFF8CE2CB)))
    } else {
        Brush.linearGradient(listOf(Color(0xFFFFE9B0), Color(0xFFFFD7B8)))
    }
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(bg)) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(72.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.40f)),
                contentAlignment = Alignment.Center
            ) {
                Text(if (active) "🛡️" else "🌤️", fontSize = 32.sp)
            }
            Spacer(Modifier.width(14.dp))
            // 未激活主卡是浅色暖黄渐变，文字固定深色，深色主题下也能看清
            val ink = Color(0xFF20343A)
            val inkSoft = Color(0xFF5F7378)
            Column(Modifier.weight(1f)) {
                Text(
                    if (active) "守护进行中" else "守护还没开启",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (active) Color.White else ink
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    when {
                        active && state.overlayPermission -> "娱乐超时会弹出小知提醒，陪你放下手机去学习"
                        active -> "守护已开启；开启「悬浮提醒」可在应用上方直接弹窗"
                        !state.usagePermission -> "第一步：先授予「使用统计」权限"
                        !state.serviceRunning -> "权限已就绪，点下面启动监控服务"
                        else -> "还差一点就绪，看看下面的条件吧"
                    },
                    fontSize = 12.sp,
                    color = if (active) Color.White.copy(alpha = 0.92f) else inkSoft
                )
            }
        }
    }
}

@Composable
private fun GuardStatusRow(
    emoji: String,
    title: String,
    desc: String,
    ok: Boolean,
    okText: String,
    actionText: String,
    onAction: () -> Unit
) {
    val colors = ZXTheme.colors
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        EmojiBadge(emoji, if (ok) colors.primarySoft else colors.yellowSoft, 38.dp, 17)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
            Text(desc, style = MaterialTheme.typography.bodySmall, color = colors.textFaint, maxLines = 2)
        }
        Spacer(Modifier.width(8.dp))
        if (ok) {
            TagChip("$okText ✓", colors.primary, colors.primarySoft)
        } else {
            TagChip(
                "$actionText ›",
                colors.peach,
                colors.peachSoft,
                modifier = Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onAction)
            )
        }
    }
}

@Composable
private fun SessionRow(session: AppUsageSession, appName: String, category: String) {
    val colors = ZXTheme.colors
    val sec = session.durationSeconds
    Row(verticalAlignment = Alignment.CenterVertically) {
        EmojiBadge(categoryEmoji(category), categorySoftColor(category), 34.dp, 15)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(appName, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "${DateUtils.timeOf(session.startTime)} - ${DateUtils.timeOf(session.endTime)}",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textFaint
            )
        }
        TagChip(
            if (sec >= 60) "${sec / 60} 分钟" else "$sec 秒",
            colors.textSecondary,
            colors.surfaceSoft
        )
    }
}

private fun openSystemPage(context: Context, intent: Intent) {
    runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}
