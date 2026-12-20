package com.zhixing.app.monitor

import android.content.Context
import android.graphics.PixelFormat
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.zhixing.app.ui.components.CuteCard
import com.zhixing.app.ui.components.Mascot
import com.zhixing.app.ui.components.PillButton
import com.zhixing.app.ui.components.SoftButton
import com.zhixing.app.ui.components.TagChip
import com.zhixing.app.ui.components.MascotMood
import com.zhixing.app.ui.theme.ZXTheme
import com.zhixing.app.ui.theme.ZhiXingTheme

/**
 * 干预悬浮提醒：在娱乐应用（抖音等）上方直接弹出「关掉去学习 / 再刷 N 分钟」的卡片。
 * 需要「显示在其他应用的上层」权限（SYSTEM_ALERT_WINDOW）；未授权时由引擎降级为高优先级通知。
 * 仅可在主线程调用 show / hide。
 */
object InterventionOverlay {

    data class Prompt(
        val appLabel: String,
        val elapsedText: String,
        val message: String,
        val postponeMinutes: Int,
        val learnTargetLabel: String? = null
    )

    private var composeView: ComposeView? = null
    private var owner: OverlayOwner? = null

    fun isShowing(): Boolean = composeView != null

    fun show(
        context: Context,
        prompt: Prompt,
        onLearn: () -> Unit,
        onPostpone: () -> Unit
    ): Boolean {
        if (!Settings.canDrawOverlays(context)) return false
        val app = context.applicationContext
        hide()
        return runCatching {
            val wm = app.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            val lifecycleOwner = OverlayOwner()
            val view = ComposeView(app).apply {
                setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
                setViewTreeLifecycleOwner(lifecycleOwner)
                setViewTreeSavedStateRegistryOwner(lifecycleOwner)
                setViewTreeViewModelStoreOwner(lifecycleOwner)
                setContent {
                    ZhiXingTheme {
                        PromptCard(prompt = prompt, onLearn = onLearn, onPostpone = onPostpone)
                    }
                }
            }
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.CENTER
            }
            lifecycleOwner.onCreate()
            wm.addView(view, params)
            composeView = view
            owner = lifecycleOwner
            true
        }.getOrElse {
            runCatching { owner?.onDestroy() }
            owner = null
            composeView = null
            false
        }
    }

    fun hide() {
        val view = composeView ?: return
        composeView = null
        val wm = view.context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        runCatching { wm.removeViewImmediate(view) }
        runCatching { owner?.onDestroy() }
        owner = null
    }

    /** ComposeView 挂在 WindowManager 上时没有 Activity，需要自备 Lifecycle / SavedState / ViewModelStore。 */
    private class OverlayOwner : LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {
        private val lifecycleRegistry = LifecycleRegistry(this)
        private val savedStateController = SavedStateRegistryController.create(this)
        private val store = ViewModelStore()

        override val lifecycle: Lifecycle get() = lifecycleRegistry
        override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry
        override val viewModelStore: ViewModelStore get() = store

        fun onCreate() {
            savedStateController.performAttach()
            savedStateController.performRestore(null)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }

        fun onDestroy() {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
            store.clear()
        }
    }
}

@Composable
private fun PromptCard(
    prompt: InterventionOverlay.Prompt,
    onLearn: () -> Unit,
    onPostpone: () -> Unit
) {
    val colors = ZXTheme.colors
    val interaction = remember { MutableInteractionSource() }
    // 全屏遮罩：吞掉所有点击，避免用户在提示展示期间继续操作下方的娱乐应用
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xB3141A2E))
            .clickable(interactionSource = interaction, indication = null, onClick = {}),
        contentAlignment = Alignment.Center
    ) {
        CuteCard(
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 24.dp),
            corner = 30.dp
        ) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(92.dp)
                        .clip(CircleShape)
                        .background(colors.primarySoft),
                    contentAlignment = Alignment.Center
                ) {
                    Mascot(modifier = Modifier.size(78.dp), mood = MascotMood.CHEER)
                }
                Spacer(Modifier.height(12.dp))
                TagChip("⏰ 专注小提醒", colors.yellow, colors.yellowSoft)
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "已经刷了 ${prompt.elapsedText}${prompt.appLabel}啦",
                    fontSize = 21.sp,
                    lineHeight = 28.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.textPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = prompt.message,
                    fontSize = 13.sp,
                    lineHeight = 20.sp,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(18.dp))
                PillButton(
                    text = "关掉${prompt.appLabel}，去学习",
                    leading = "📚",
                    onClick = onLearn,
                    modifier = Modifier.fillMaxWidth(),
                    height = 52.dp,
                    fontSize = 15
                )
                Spacer(Modifier.height(10.dp))
                SoftButton(
                    text = "再刷 ${prompt.postponeMinutes} 分钟",
                    leading = "💤",
                    onClick = onPostpone,
                    modifier = Modifier.fillMaxWidth(),
                    height = 48.dp,
                    fontSize = 14
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = if (prompt.learnTargetLabel != null) {
                        "去学习会收起${prompt.appLabel}，打开${prompt.learnTargetLabel}"
                    } else {
                        "去学习会收起${prompt.appLabel}，打开知行的今日计划"
                    },
                    fontSize = 11.sp,
                    color = colors.textFaint,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
