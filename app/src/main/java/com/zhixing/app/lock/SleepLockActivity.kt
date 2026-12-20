package com.zhixing.app.lock

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.zhixing.app.core.common.DateUtils
import com.zhixing.app.core.common.PrivacyPrefs
import com.zhixing.app.ui.alarm.AlarmViewModel
import com.zhixing.app.ui.components.Mascot
import com.zhixing.app.ui.components.MascotMood
import com.zhixing.app.ui.components.NightBackdrop
import com.zhixing.app.ui.components.PillButton
import com.zhixing.app.ui.components.TagChip
import com.zhixing.app.ui.theme.ZhiXingTheme
import dagger.hilt.android.AndroidEntryPoint
import java.text.SimpleDateFormat
import java.util.Locale
import kotlinx.coroutines.withTimeoutOrNull

/**
 * 睡眠锁屏：起床时间前只显示倒计时与来电提示；到点后出现起床/延后按钮。
 *
 * 退出通道（应用商店合规要求）：锁定期间长按底部提示 3 秒，在确认框中点「退出并解锁」
 * 即可解除锁定并停止服务；也可在系统设置 → 无障碍中关闭服务或直接卸载应用。
 */
@AndroidEntryPoint
class SleepLockActivity : ComponentActivity() {

    companion object {
        @JvmStatic var lockUiVisible: Boolean = false
        @JvmStatic var callInProgress: Boolean = false
        /** 长按退出触发时长：3 秒 */
        const val EXIT_HOLD_MS = 3000L
        private var instance: SleepLockActivity? = null

        fun bringToFront(context: Context) {
            val intent = Intent(context, SleepLockActivity::class.java)
            // 复用前台通知的全屏意图（requestCode 与通知一致），走后台启动豁免
            val pi = PendingIntent.getActivity(
                context, 9401, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val result = runCatching { pi.send() }
            if (result.isFailure) runCatching {
                context.startActivity(
                    Intent(context, SleepLockActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                )
            }
        }

        /** 来电时让出界面，系统通话页可以正常显示与接听（由 SleepLockService 检测音频模式后调用） */
        fun hideForCall() {
            callInProgress = true
            runCatching { instance?.moveTaskToBack(true) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 未同意隐私政策或已撤回同意时，锁定页不得展示
        if (!PrivacyPrefs.isAgreed(this)) {
            finish()
            return
        }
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
        setContent {
            ZhiXingTheme {
                val vm: AlarmViewModel = hiltViewModel()
                BackHandler(enabled = true) { /* 睡眠锁期间禁用返回 */ }
                NightBackdrop(Modifier.fillMaxSize()) {
                    SleepLockScreen(
                        vm = vm,
                        onUnlock = { finish() },
                        onSnoozed = { /* 延后后继续保持锁定 */ },
                        onExitLock = { finish() }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        lockUiVisible = true
        instance = this
    }

    override fun onPause() {
        lockUiVisible = false
        super.onPause()
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        lockUiVisible = false
        super.onDestroy()
    }
}

@Composable
private fun SleepLockScreen(
    vm: AlarmViewModel,
    onUnlock: () -> Unit,
    onSnoozed: () -> Unit,
    onExitLock: () -> Unit
) {
    val state by vm.uiState.collectAsState()
    val config = state.config
    val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
    val wakeAt = config?.effectiveWakeAt ?: 0L
    val unlocked = wakeAt > 0L && state.now >= wakeAt
    var showExitConfirm by remember { mutableStateOf(false) }
    var exiting by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { vm.refresh() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 26.dp, vertical = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Spacer(Modifier.weight(0.4f))
        TagChip(
            text = if (unlocked) "☀️ 早安" else "🔒 睡眠模式",
            textColor = Color.White.copy(alpha = 0.88f),
            bg = Color.White.copy(alpha = 0.14f)
        )
        Spacer(Modifier.height(16.dp))
        Box(
            Modifier.size(122.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.08f)),
            contentAlignment = Alignment.Center
        ) {
            Mascot(Modifier.size(98.dp), mood = if (unlocked) MascotMood.CHEER else MascotMood.SLEEPY)
        }
        Spacer(Modifier.height(12.dp))
        Text(
            timeFmt.format(state.now),
            fontSize = 56.sp,
            lineHeight = 62.sp,
            fontWeight = FontWeight.Light,
            color = Color.White
        )
        Spacer(Modifier.height(4.dp))
        Text(
            if (unlocked) "起床时间到啦，伸个懒腰吧" else "手机已锁定，好好睡一觉吧",
            fontSize = 14.sp,
            color = Color.White.copy(alpha = 0.65f)
        )
        Spacer(Modifier.height(22.dp))

        if (unlocked) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                TagChip(
                    text = "起床闹钟 ${DateUtils.timeOf(wakeAt)} · 已延后 ${config?.wakeSnoozeCount ?: 0} 次",
                    textColor = Color(0xFFFFC46B),
                    bg = Color(0xFFFFC46B).copy(alpha = 0.14f)
                )
                Spacer(Modifier.height(20.dp))
                PillButton(
                    text = "起床啦",
                    onClick = { vm.confirmWake(onUnlock) },
                    enabled = !state.busy,
                    modifier = Modifier.fillMaxWidth(),
                    color = Color(0xFFFFC46B),
                    contentColor = Color(0xFF1A1B33),
                    leading = "☀️",
                    height = 58.dp,
                    fontSize = 18
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .clip(RoundedCornerShape(50))
                        .border(1.5.dp, Color.White.copy(alpha = 0.30f), RoundedCornerShape(50))
                        .clickable(enabled = !state.busy) { vm.snoozeWake(onSnoozed) }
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
            }
        } else {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("距离起床还有", fontSize = 12.sp, color = Color.White.copy(alpha = 0.6f))
                Spacer(Modifier.height(4.dp))
                Text(
                    formatCountdown(maxOf(0L, wakeAt - state.now)),
                    fontSize = 38.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFB4B8FF)
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "起床闹钟 ${if (wakeAt > 0) DateUtils.timeOf(wakeAt) else "--:--"}",
                    fontSize = 13.sp,
                    color = Color.White.copy(alpha = 0.7f)
                )
                Spacer(Modifier.height(22.dp))
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("📞", fontSize = 15.sp)
                        Spacer(Modifier.size(8.dp))
                        Text("期间可以正常接听电话", fontSize = 13.sp, color = Color.White.copy(alpha = 0.84f))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("🌙", fontSize = 15.sp)
                        Spacer(Modifier.size(8.dp))
                        Text("挂断后会自动回到锁定界面", fontSize = 13.sp, color = Color.White.copy(alpha = 0.84f))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("🚪", fontSize = 15.sp)
                        Spacer(Modifier.size(8.dp))
                        Text("长按底部提示 3 秒可退出睡眠锁", fontSize = 13.sp, color = Color.White.copy(alpha = 0.84f))
                    }
                }
            }
        }
        Spacer(Modifier.weight(0.6f))
        if (unlocked) {
            Text(
                "点击「起床啦」即可解锁手机",
                fontSize = 11.sp,
                color = Color.White.copy(alpha = 0.38f)
            )
        } else {
            // 显式退出通道：长按 3 秒弹出确认框（应用商店合规要求，随时可退出锁定）
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            val up = withTimeoutOrNull(SleepLockActivity.EXIT_HOLD_MS) { waitForUpOrCancellation() }
                            if (up == null) showExitConfirm = true
                        }
                    }
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "到起床时间后才可以解锁手机",
                    fontSize = 11.sp,
                    color = Color.White.copy(alpha = 0.45f)
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    "长按这里 3 秒可退出睡眠锁",
                    fontSize = 11.sp,
                    color = Color.White.copy(alpha = 0.34f)
                )
            }
        }
    }

    if (showExitConfirm) {
        AlertDialog(
            onDismissRequest = { showExitConfirm = false },
            containerColor = Color(0xFF22264A),
            shape = RoundedCornerShape(28.dp),
            title = { Text("退出睡眠锁？", color = Color.White, fontWeight = FontWeight.ExtraBold) },
            text = {
                Text(
                    "退出后会立即解除锁定并停止睡眠锁服务，本晚不再自动锁定；作息闹钟与本次睡眠记录不受影响，到点仍会正常响铃。",
                    color = Color.White.copy(alpha = 0.84f)
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !exiting,
                    onClick = {
                        exiting = true
                        showExitConfirm = false
                        vm.exitSleepLock(onExitLock)
                    }
                ) { Text("退出并解锁", color = Color(0xFFFFC46B), fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showExitConfirm = false }) {
                    Text("继续锁定", color = Color.White.copy(alpha = 0.68f))
                }
            }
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
                    vm.confirmWake(onUnlock)
                }) { Text("现在起床", color = Color(0xFFFFC46B), fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = {
                    vm.dismissWarning()
                    onSnoozed()
                }) { Text("继续躺一会儿", color = Color.White.copy(alpha = 0.65f)) }
            }
        )
    }
}

private fun formatCountdown(ms: Long): String {
    val total = maxOf(0L, ms / 1000)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return "%02d:%02d:%02d".format(h, m, s)
}
