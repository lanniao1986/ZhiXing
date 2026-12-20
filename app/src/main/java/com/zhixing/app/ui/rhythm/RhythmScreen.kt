package com.zhixing.app.ui.rhythm

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.zhixing.app.alarm.AlarmScheduler
import com.zhixing.app.core.common.DateUtils
import com.zhixing.app.core.model.SleepAlarmConfig
import com.zhixing.app.core.model.SleepSession
import com.zhixing.app.lock.SleepLockAccessibilityService
import com.zhixing.app.ui.components.CuteCard
import com.zhixing.app.ui.components.CuteSwitch
import com.zhixing.app.ui.components.EmojiBadge
import com.zhixing.app.ui.components.EmptyState
import com.zhixing.app.ui.components.MascotMood
import com.zhixing.app.ui.components.ScreenHeader
import com.zhixing.app.ui.components.SectionTitle
import com.zhixing.app.ui.components.SoftButton
import com.zhixing.app.ui.components.SoftDivider
import com.zhixing.app.ui.components.StepperRow
import com.zhixing.app.ui.components.TagChip
import com.zhixing.app.ui.components.ToastPill
import com.zhixing.app.ui.theme.ZXTheme
import kotlinx.coroutines.delay

/** 作息页：闹钟设定、睡眠锁、权限引导、快速验收与历史记录。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RhythmScreen(vm: RhythmViewModel = hiltViewModel()) {
    val state by vm.uiState.collectAsState()
    val context = LocalContext.current
    val colors = ZXTheme.colors
    val config = state.config
    var editing by remember { mutableStateOf<String?>(null) }
    var permTick by remember { mutableIntStateOf(0) }

    // 从系统设置页返回后重新检查权限状态（避免一直显示「去开启」）
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) permTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationGranted = remember(permTick) {
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    }
    val exactAlarm = remember(permTick) {
        if (Build.VERSION.SDK_INT >= 31) {
            (context.getSystemService(AlarmManager::class.java) as AlarmManager).canScheduleExactAlarms()
        } else true
    }
    val ignoringBattery = remember(permTick) {
        context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)
    }
    val a11yEnabled = remember(permTick) { isAccessibilityEnabled(context) }
    // 来电放行改为读取系统音频模式，无需 READ_PHONE_STATE，权限项由 5 项精简为 4 项
    val readyCount = listOf(notificationGranted, exactAlarm, ignoringBattery, a11yEnabled).count { it }

    val requestNotification = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permTick++ }

    Box(Modifier.fillMaxSize().background(colors.background)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item { ScreenHeader("作息小窝", "闹钟、睡觉和起床，都有人陪着你") }

            // 夜空渐变主卡：下一次闹钟 + 倒计时
            item { RhythmHeroCard(config = config, now = state.now) }

            // 闹钟设定
            item {
                CuteCard {
                    Text("闹钟设置", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.height(8.dp))
                    AlarmTimeRow(
                        emoji = "☀️",
                        label = "起床闹钟",
                        time = config?.let { "%02d:%02d".format(it.wakeHour, it.wakeMinute) } ?: "07:00",
                        soft = colors.yellowSoft
                    ) { editing = AlarmScheduler.TYPE_WAKE }
                    SoftDivider(Modifier.padding(vertical = 10.dp))
                    AlarmTimeRow(
                        emoji = "🌙",
                        label = "睡觉闹钟",
                        time = config?.let { "%02d:%02d".format(it.sleepHour, it.sleepMinute) } ?: "23:00",
                        soft = colors.lavenderSoft
                    ) { editing = AlarmScheduler.TYPE_SLEEP }
                    SoftDivider(Modifier.padding(vertical = 10.dp))
                    SettingSwitchRow(
                        title = "启用闹钟",
                        subtitle = "到点全屏响铃提醒",
                        checked = config?.alarmsEnabled ?: true
                    ) { checked -> vm.update { it.copy(alarmsEnabled = checked) } }
                    Spacer(Modifier.height(6.dp))
                    SettingSwitchRow(
                        title = "睡觉后自动锁机",
                        subtitle = "只保留来电，到点解锁；锁屏页长按 3 秒可退出",
                        checked = config?.lockEnabled ?: true
                    ) { checked -> vm.update { it.copy(lockEnabled = checked) } }
                }
            }

            // 赖床规则（自动保存）
            item {
                val cfg = config ?: SleepAlarmConfig()
                CuteCard {
                    Text("赖床小规则", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary, fontWeight = FontWeight.ExtraBold)
                    Text("改动会自动保存并重新排程", style = MaterialTheme.typography.bodySmall, color = colors.textFaint)
                    Spacer(Modifier.height(6.dp))
                    StepperRow(
                        label = "延后时长",
                        value = cfg.snoozeMinutes,
                        onChange = { v -> vm.update { it.copy(snoozeMinutes = v.coerceIn(1, 120)) } },
                        min = 5, max = 60, step = 5, emoji = "💤",
                        valueText = "${cfg.snoozeMinutes} 分钟"
                    )
                    StepperRow(
                        label = "起床延后上限",
                        value = cfg.maxWakeSnoozes,
                        onChange = { v -> vm.update { it.copy(maxWakeSnoozes = v) } },
                        min = 1, max = 10, emoji = "☀️",
                        valueText = "${cfg.maxWakeSnoozes} 次后警告"
                    )
                    StepperRow(
                        label = "睡觉延后上限",
                        value = cfg.maxSleepSnoozes,
                        onChange = { v -> vm.update { it.copy(maxSleepSnoozes = v) } },
                        min = 1, max = 10, emoji = "🌙",
                        valueText = "${cfg.maxSleepSnoozes} 次后警告"
                    )
                }
            }

            // 快速体验
            item {
                CuteCard {
                    Text("快速体验", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary, fontWeight = FontWeight.ExtraBold)
                    Text("测试闹钟 10 秒后响铃，不影响真实计划", style = MaterialTheme.typography.bodySmall, color = colors.textFaint)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SoftButton(
                            text = "起床闹钟",
                            onClick = { vm.testAlarm(AlarmScheduler.TYPE_WAKE) },
                            modifier = Modifier.weight(1f),
                            leading = "☀️",
                            color = colors.yellow,
                            bg = colors.yellowSoft,
                            height = 44.dp,
                            fontSize = 12
                        )
                        SoftButton(
                            text = "睡觉闹钟",
                            onClick = { vm.testAlarm(AlarmScheduler.TYPE_SLEEP) },
                            modifier = Modifier.weight(1f),
                            leading = "🌙",
                            color = colors.lavender,
                            bg = colors.lavenderSoft,
                            height = 44.dp,
                            fontSize = 12
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    SoftButton(
                        text = "立即体验睡眠锁",
                        onClick = { vm.testSleepLock() },
                        modifier = Modifier.fillMaxWidth(),
                        leading = "🔒",
                        color = colors.primary,
                        bg = colors.primarySoft,
                        height = 44.dp,
                        fontSize = 13
                    )
                }
            }

            // 权限小助手
            item {
                SectionTitle(
                    title = "权限小助手",
                    emoji = "🛠️",
                    trailing = {
                        TagChip(
                            "$readyCount/4 就绪",
                            if (readyCount == 4) colors.primary else colors.peach,
                            if (readyCount == 4) colors.primarySoft else colors.peachSoft
                        )
                    }
                )
            }
            item {
                CuteCard(contentPadding = PaddingValues(16.dp)) {
                    PermissionItem("🔔", "通知权限", "闹钟全屏提醒", notificationGranted) {
                        if (Build.VERSION.SDK_INT >= 33) {
                            requestNotification.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    PermissionItem("⏰", "精确闹钟", "保证准点响铃", exactAlarm) {
                        if (Build.VERSION.SDK_INT >= 31) {
                            openSystemPage(
                                context,
                                Intent(
                                    Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                    Uri.parse("package:${context.packageName}")
                                )
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    PermissionItem("🔋", "电池优化", "在系统列表里设为「不限制」，避免后台被冻结", ignoringBattery) {
                        openSystemPage(context, Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                    }
                    Spacer(Modifier.height(4.dp))
                    PermissionItem("🛡️", "锁屏按键拦截", "无障碍服务，仅睡眠锁期间拦截 HOME/返回/最近任务", a11yEnabled) {
                        openSystemPage(context, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    }
                }
            }
            item {
                Text(
                    "小提示：非设备管理员应用无法实现系统级锁屏，这里是应用级全屏锁定，通话与系统紧急功能仍然可用（来电识别读取系统音频模式，无需电话权限）；锁定期间长按锁屏页底部提示 3 秒并确认即可退出睡眠锁，也可随时在系统设置中关闭无障碍服务。",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textFaint
                )
            }

            // 睡眠记录
            item {
                SectionTitle(
                    title = "睡眠记录",
                    emoji = "🌙",
                    trailing = {
                        if (state.sessions.isNotEmpty()) {
                            TagChip("最近 ${state.sessions.size} 晚", colors.textSecondary, colors.surfaceSoft)
                        }
                    }
                )
            }
            if (state.sessions.isEmpty()) {
                item {
                    EmptyState(
                        title = "还没有睡眠记录",
                        hint = "今晚试试闹钟里的「去睡觉」，明早的记录会出现在这里",
                        mood = MascotMood.SLEEPY
                    )
                }
            } else {
                items(state.sessions, key = { it.id }) { session -> SleepRecordCard(session) }
            }
        }

        // 轻提示（自动消失）
        val msg = state.message
        if (msg.isNotBlank()) {
            LaunchedEffect(msg) {
                delay(2400)
                vm.clearMessage()
            }
            ToastPill(
                text = msg,
                modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 24.dp, vertical = 18.dp)
            )
        }
    }

    editing?.let { type ->
        val initial = if (type == AlarmScheduler.TYPE_WAKE) {
            Pair(config?.wakeHour ?: 7, config?.wakeMinute ?: 0)
        } else {
            Pair(config?.sleepHour ?: 23, config?.sleepMinute ?: 0)
        }
        TimeEditDialog(
            title = if (type == AlarmScheduler.TYPE_WAKE) "起床时间 ☀️" else "睡觉时间 🌙",
            initialHour = initial.first,
            initialMinute = initial.second,
            onDismiss = { editing = null },
            onSave = { hour, minute ->
                val base = config ?: SleepAlarmConfig()
                vm.save(
                    if (type == AlarmScheduler.TYPE_WAKE) base.copy(wakeHour = hour, wakeMinute = minute)
                    else base.copy(sleepHour = hour, sleepMinute = minute)
                )
                editing = null
            }
        )
    }
}

// ============ 主卡 ============

@Composable
private fun RhythmHeroCard(config: SleepAlarmConfig?, now: Long) {
    val wakeAt = config?.effectiveWakeAt ?: 0L
    val sleepAt = config?.effectiveSleepAt ?: 0L
    val upcoming = listOf("WAKE" to wakeAt, "SLEEP" to sleepAt)
        .filter { it.second > now }
        .minByOrNull { it.second }
    val isWake = upcoming?.first != "SLEEP"
    val target = upcoming?.second ?: wakeAt
    val emoji = if (isWake) "☀️" else "🌙"

    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF8E86F5), Color(0xFFB9A3F8))))
    ) {
        Canvas(Modifier.matchParentSize()) {
            drawCircle(Color.White.copy(alpha = 0.10f), radius = size.width * 0.30f, center = Offset(size.width * 0.96f, size.height * 0.02f))
            drawCircle(Color.White.copy(alpha = 0.55f), radius = size.minDimension * 0.016f, center = Offset(size.width * 0.80f, size.height * 0.22f))
            drawCircle(Color.White.copy(alpha = 0.38f), radius = size.minDimension * 0.024f, center = Offset(size.width * 0.90f, size.height * 0.62f))
            drawCircle(Color.White.copy(alpha = 0.28f), radius = size.minDimension * 0.018f, center = Offset(size.width * 0.68f, size.height * 0.82f))
        }
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                EmojiBadge(emoji, bg = Color.White.copy(alpha = 0.22f), size = 48.dp, emojiSize = 22)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        if (isWake) "下一次 · 起床" else "下一次 · 睡觉",
                        color = Color.White.copy(alpha = 0.86f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        if (target > 0) DateUtils.timeOf(target) else "--:--",
                        color = Color.White,
                        fontSize = 36.sp,
                        lineHeight = 42.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                if (config?.locked == true) {
                    TagChip("🔒 锁机中", Color.White, Color.White.copy(alpha = 0.26f))
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    when {
                        target > now -> "还有 ${formatDuration(target - now)}"
                        config == null -> "正在准备闹钟…"
                        else -> "闹钟时间已到"
                    },
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                if (config != null) {
                    Text(
                        "起床 %02d:%02d · 睡觉 %02d:%02d".format(config.wakeHour, config.wakeMinute, config.sleepHour, config.sleepMinute),
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}

// ============ 行组件 ============

@Composable
private fun AlarmTimeRow(emoji: String, label: String, time: String, soft: Color, onClick: () -> Unit) {
    val colors = ZXTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        EmojiBadge(emoji, soft, 42.dp, 19)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
            Text("点这里改时间", style = MaterialTheme.typography.bodySmall, color = colors.textFaint)
        }
        Text(time, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
        Spacer(Modifier.width(6.dp))
        Text("›", fontSize = 20.sp, color = colors.textFaint)
    }
}

@Composable
private fun SettingSwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val colors = ZXTheme.colors
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.textFaint)
        }
        CuteSwitch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun PermissionItem(emoji: String, title: String, desc: String, granted: Boolean, onClick: () -> Unit) {
    val colors = ZXTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = !granted, onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        EmojiBadge(emoji, if (granted) colors.primarySoft else colors.yellowSoft, 36.dp, 16)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
            Text(desc, style = MaterialTheme.typography.bodySmall, color = colors.textFaint)
        }
        if (granted) TagChip("已开启 ✓", colors.primary, colors.primarySoft)
        else TagChip("去开启 ›", colors.peach, colors.peachSoft)
    }
}

@Composable
private fun SleepRecordCard(session: SleepSession) {
    val colors = ZXTheme.colors
    CuteCard(contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            EmojiBadge("🌙", colors.lavenderSoft, 36.dp, 16)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("${session.sleepDate} 这一晚", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                Text(
                    "入睡 ${if (session.actualBedtime > 0) DateUtils.timeOf(session.actualBedtime) else "--"} · 起床 ${if (session.actualWake > 0) DateUtils.timeOf(session.actualWake) else "--"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
            TagChip(
                session.status,
                if (session.status == "已完成") colors.primary else colors.lavender,
                if (session.status == "已完成") colors.primarySoft else colors.lavenderSoft
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TagChip("睡觉延后 ${session.bedSnoozeCount} 次", colors.textSecondary, colors.surfaceSoft)
            TagChip("起床延后 ${session.wakeSnoozeCount} 次", colors.textSecondary, colors.surfaceSoft)
            if (session.warningIssued) TagChip("触发警告", colors.peach, colors.peachSoft)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeEditDialog(
    title: String,
    initialHour: Int,
    initialMinute: Int,
    onDismiss: () -> Unit,
    onSave: (Int, Int) -> Unit
) {
    val colors = ZXTheme.colors
    val timeState = rememberTimePickerState(
        initialHour = initialHour,
        initialMinute = initialMinute,
        is24Hour = true
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        shape = RoundedCornerShape(28.dp),
        title = { Text(title, color = colors.textPrimary, fontWeight = FontWeight.ExtraBold) },
        text = { TimePicker(state = timeState) },
        confirmButton = {
            TextButton(onClick = { onSave(timeState.hour, timeState.minute) }) {
                Text("保存", color = colors.primary, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", color = colors.textSecondary) }
        }
    )
}

// ============ 工具 ============

private fun formatDuration(ms: Long): String {
    val totalMinutes = ms / 60_000L
    val h = totalMinutes / 60
    val m = totalMinutes % 60
    return when {
        totalMinutes < 1 -> "不到 1 分钟"
        h > 0 -> "$h 小时 $m 分"
        else -> "$m 分钟"
    }
}

private fun isAccessibilityEnabled(context: Context): Boolean {
    val enabled = runCatching {
        Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
    }.getOrNull() ?: return false
    val name = SleepLockAccessibilityService::class.java.name
    return enabled.split(':').any { it.contains(name, ignoreCase = true) }
}

private fun openSystemPage(context: Context, intent: Intent) {
    runCatching {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
