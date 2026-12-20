package com.zhixing.app.ui.alarm

import android.app.KeyguardManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.zhixing.app.alarm.AlarmScheduler
import com.zhixing.app.core.common.DateUtils
import com.zhixing.app.ui.components.Mascot
import com.zhixing.app.ui.components.MascotMood
import com.zhixing.app.ui.components.NightBackdrop
import com.zhixing.app.ui.components.PillButton
import com.zhixing.app.ui.components.TagChip
import com.zhixing.app.ui.theme.ZhiXingTheme
import dagger.hilt.android.AndroidEntryPoint
import java.text.SimpleDateFormat
import java.util.Locale

/** 闹钟响铃页：起床/延后、睡觉/延后，延后达到阈值时弹警告。 */
@AndroidEntryPoint
class AlarmRingActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val type = intent.getStringExtra(AlarmScheduler.EXTRA_TYPE) ?: AlarmScheduler.TYPE_WAKE

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        runCatching {
            (getSystemService(KeyguardManager::class.java) as KeyguardManager)
                .requestDismissKeyguard(this, null)
        }

        setContent {
            ZhiXingTheme {
                val vm: AlarmViewModel = hiltViewModel()
                BackHandler(enabled = true) { /* 闹钟不允许返回键跳过 */ }
                NightBackdrop(Modifier.fillMaxSize()) {
                    AlarmRingScreen(type = type, vm = vm, onClose = { finish() })
                }
            }
        }
    }
}

@Composable
private fun AlarmRingScreen(type: String, vm: AlarmViewModel, onClose: () -> Unit) {
    val state by vm.uiState.collectAsState()
    val config = state.config
    val isWake = type == AlarmScheduler.TYPE_WAKE
    val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    LaunchedEffect(Unit) { vm.refresh() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 26.dp, vertical = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            Modifier.size(132.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.10f)),
            contentAlignment = Alignment.Center
        ) {
            Mascot(Modifier.size(104.dp), mood = if (isWake) MascotMood.CHEER else MascotMood.SLEEPY)
        }
        Spacer(Modifier.height(18.dp))
        Text(
            if (isWake) "起床时间到啦" else "该睡觉啦",
            fontSize = 26.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White
        )
        Spacer(Modifier.height(6.dp))
        Text(
            if (isWake) "小知来叫你起床咯，伸个懒腰吧～" else "把手机放下，小知陪你去睡觉",
            fontSize = 13.sp,
            color = Color.White.copy(alpha = 0.68f),
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(18.dp))
        Text(
            timeFmt.format(state.now),
            fontSize = 68.sp,
            lineHeight = 74.sp,
            fontWeight = FontWeight.Light,
            color = if (isWake) Color(0xFFFFC46B) else Color(0xFFA9ADFF)
        )
        Spacer(Modifier.height(10.dp))
        TagChip(
            text = config?.let {
                val at = if (isWake) it.effectiveWakeAt else it.effectiveSleepAt
                "闹钟 ${DateUtils.timeOf(at)} · 已延后 ${if (isWake) it.wakeSnoozeCount else it.bedSnoozeCount} 次"
            } ?: "正在读取闹钟配置…",
            textColor = Color.White.copy(alpha = 0.88f),
            bg = Color.White.copy(alpha = 0.14f)
        )
        if (isWake && config?.locked == true) {
            Spacer(Modifier.height(10.dp))
            Text(
                "🔒 确认起床后手机才会解锁",
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = Color(0xFFFFC46B)
            )
        }
        Spacer(Modifier.height(36.dp))

        PillButton(
            text = if (isWake) "起床啦" else "去睡觉",
            onClick = { if (isWake) vm.confirmWake(onClose) else vm.confirmSleep(onClose) },
            enabled = !state.busy,
            modifier = Modifier.fillMaxWidth(),
            color = if (isWake) Color(0xFFFFC46B) else Color(0xFF9BA0FF),
            contentColor = Color(0xFF1A1B33),
            leading = if (isWake) "☀️" else "🌙",
            height = 58.dp,
            fontSize = 18
        )
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(RoundedCornerShape(50))
                .border(1.5.dp, Color.White.copy(alpha = 0.32f), RoundedCornerShape(50))
                .clickable(enabled = !state.busy) {
                    if (isWake) vm.snoozeWake(onClose) else vm.snoozeSleep(onClose)
                }
                .padding(horizontal = 18.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "再缓 ${config?.snoozeMinutes ?: 5} 分钟 💤",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        Spacer(Modifier.height(22.dp))
        Text(
            if (isWake) "延后达到 ${config?.maxWakeSnoozes ?: 3} 次会弹出小知的警告哦"
            else "确认睡觉后手机将锁定，仅保留来电",
            fontSize = 12.sp,
            color = Color.White.copy(alpha = 0.45f),
            textAlign = TextAlign.Center
        )
    }

    state.warning?.let { warning ->
        AlertDialog(
            onDismissRequest = vm::dismissWarning,
            containerColor = Color(0xFF22264A),
            shape = RoundedCornerShape(28.dp),
            title = { Text("🥺 小知提醒你", color = Color.White, fontWeight = FontWeight.ExtraBold) },
            text = { Text(warning, color = Color.White.copy(alpha = 0.84f)) },
            confirmButton = {
                TextButton(onClick = {
                    vm.dismissWarning()
                    if (isWake) vm.confirmWake(onClose) else vm.confirmSleep(onClose)
                }) {
                    Text(if (isWake) "现在就起来" else "这就去睡", color = Color(0xFFFFC46B), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    vm.dismissWarning()
                    onClose()
                }) { Text("知道了", color = Color.White.copy(alpha = 0.65f)) }
            }
        )
    }
}
