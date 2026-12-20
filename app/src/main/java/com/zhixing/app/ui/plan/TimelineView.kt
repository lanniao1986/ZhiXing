package com.zhixing.app.ui.plan

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhixing.app.core.common.DateUtils
import com.zhixing.app.core.model.DailyTask
import com.zhixing.app.ui.components.TagChip
import com.zhixing.app.ui.components.categoryColor
import com.zhixing.app.ui.components.categorySoftColor
import com.zhixing.app.ui.theme.ZXTheme
import kotlin.math.roundToInt

val HOUR_HEIGHT: Dp = 64.dp

/**
 * 24 小时时间轴（清新版）。
 * - 点击空白处：回调 onEmptySlot(小时, 分钟)，吸附到最近的 15 分钟刻度（半点虚线 + 15/45 分小刻度可见）
 * - 拖动任务块：回调 onReschedule(task, deltaMinutes)，拖动中实时显示位移气泡
 * - 点击任务块：回调 onTaskClick(task)
 * - 打开时自动滚动到「现在」附近，减少手动翻找
 */
@Composable
fun TimelineView(
    modifier: Modifier = Modifier,
    tasks: List<DailyTask>,
    date: String,
    nowOffsetMinutes: Float?,
    onEmptySlot: (Int, Int) -> Unit,
    onReschedule: (DailyTask, Int) -> Unit,
    onTaskClick: (DailyTask) -> Unit
) {
    val colors = ZXTheme.colors
    val density = LocalDensity.current
    val hourPx = with(density) { HOUR_HEIGHT.toPx() }
    val totalHeight = HOUR_HEIGHT * 24
    val scrollState = rememberScrollState()

    var draggingId by remember { mutableStateOf<Long?>(null) }
    var dragOffsetPx by remember { mutableFloatStateOf(0f) }

    // 自动定位：今天定位到当前时间前 1.5 小时；其他日期定位到最早任务或早上 8 点
    val hasNow = nowOffsetMinutes != null
    val hasTasks = tasks.isNotEmpty()
    val focusHour = remember(date, hasNow, hasTasks) {
        when {
            nowOffsetMinutes != null -> nowOffsetMinutes / 60f - 1.5f
            hasTasks -> (tasks.minOf { it.plannedStart } - DateUtils.dayStart(date)) / 3_600_000f - 0.5f
            else -> 8f
        }.coerceIn(0f, 21f)
    }
    LaunchedEffect(date, hasNow, hasTasks) {
        scrollState.scrollTo((focusHour * hourPx).toInt())
    }

    val minBlockPx = with(density) { 44.dp.roundToPx() }
    val showTimeThresholdPx = with(density) { 50.dp.roundToPx() }

    Box(
        modifier
            .clip(RoundedCornerShape(24.dp))
            .background(colors.surface)
            .border(1.dp, colors.outline.copy(alpha = 0.75f), RoundedCornerShape(24.dp))
    ) {
        Box(Modifier.fillMaxSize().verticalScroll(scrollState)) {
            Box(Modifier.fillMaxWidth().height(totalHeight)) {
                // 背景层：小时刻度 + 点击创建
                Column(Modifier.fillMaxWidth()) {
                    for (hour in 0..23) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(HOUR_HEIGHT)
                                .background(
                                    if (hour % 2 == 0) colors.surfaceSoft.copy(alpha = 0.55f)
                                    else Color.Transparent
                                )
                                .pointerInput(hour) {
                                    detectTapGestures { offset ->
                                        // 手指落点 → 当天第几分钟，再吸附到最近的 15 分钟刻度。
                                        // 之前按 5 分钟向下取整、又没有刻度提示，同一位置稍微偏一点就差好几分钟，像随机一样
                                        val rawMinuteOfDay = hour * 60f + offset.y / hourPx * 60f
                                        val snapped = ((rawMinuteOfDay / 15f).roundToInt() * 15).coerceIn(0, 1440 - 15)
                                        onEmptySlot(snapped / 60, snapped % 60)
                                    }
                                }
                        ) {
                            Row(Modifier.matchParentSize(), verticalAlignment = Alignment.Top) {
                                Box(Modifier.width(54.dp), contentAlignment = Alignment.TopEnd) {
                                    Text(
                                        "%02d:00".format(hour),
                                        color = colors.textFaint,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.padding(end = 8.dp)
                                    )
                                }
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .height(1.dp)
                                        .background(colors.outline.copy(alpha = 0.8f))
                                )
                            }
                            // 吸附网格可视化：半点虚线 + 15/45 分小刻度，点哪里对应什么时间一目了然
                            Canvas(Modifier.matchParentSize()) {
                                val startX = 54.dp.toPx()
                                val halfY = size.height * 0.5f
                                drawLine(
                                    color = colors.outline.copy(alpha = 0.55f),
                                    start = Offset(startX, halfY),
                                    end = Offset(size.width, halfY),
                                    strokeWidth = 1.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(
                                        floatArrayOf(6.dp.toPx(), 6.dp.toPx()),
                                        0f
                                    )
                                )
                                val tickColor = colors.outline.copy(alpha = 0.75f)
                                listOf(0.25f, 0.75f).forEach { f ->
                                    val y = size.height * f
                                    drawLine(
                                        color = tickColor,
                                        start = Offset(startX - 8.dp.toPx(), y),
                                        end = Offset(startX, y),
                                        strokeWidth = 1.dp.toPx()
                                    )
                                }
                            }
                        }
                    }
                }

                // 任务块层
                tasks.forEach { task ->
                    val startMin = (task.plannedStart - DateUtils.dayStart(date)) / 60_000f
                    val durationMin = ((task.plannedEnd - task.plannedStart) / 60_000f).coerceAtLeast(15f)
                    val liveDeltaMin = if (draggingId == task.id) (dragOffsetPx / hourPx * 60).roundToInt() else 0
                    // 拖动/显示都限制在当天 00:00–24:00 内，避免任务块被拖出时间轴
                    val topPx = (((startMin + liveDeltaMin).coerceIn(0f, (1440f - durationMin).coerceAtLeast(0f))) / 60f * hourPx).roundToInt()
                    val heightPx = (durationMin / 60f * hourPx).roundToInt().coerceAtLeast(minBlockPx)

                    Box(
                        Modifier
                            .fillMaxWidth()
                            .offset { IntOffset(0, topPx) }
                            .height(with(density) { heightPx.toDp() })
                            .padding(start = 58.dp, end = 10.dp)
                            .pointerInput(task.id) {
                                detectDragGestures(
                                    onDragStart = {
                                        draggingId = task.id
                                        dragOffsetPx = 0f
                                    },
                                    onDrag = { change, amount ->
                                        change.consume()
                                        dragOffsetPx += amount.y
                                    },
                                    onDragEnd = {
                                        val delta = (dragOffsetPx / hourPx * 60).roundToInt()
                                        if (delta != 0) onReschedule(task, delta)
                                        draggingId = null
                                        dragOffsetPx = 0f
                                    },
                                    onDragCancel = {
                                        draggingId = null
                                        dragOffsetPx = 0f
                                    }
                                )
                            }
                            .pointerInput(task.id) {
                                detectTapGestures { onTaskClick(task) }
                            }
                    ) {
                        TaskBlock(
                            task = task,
                            dragging = draggingId == task.id,
                            deltaText = if (draggingId == task.id) {
                                "${if (liveDeltaMin >= 0) "+" else ""}$liveDeltaMin 分"
                            } else null,
                            showTime = heightPx >= showTimeThresholdPx
                        )
                    }
                }

                // 当前时间线（画在任务块上层，任何时刻都看得见）
                if (nowOffsetMinutes != null && nowOffsetMinutes in 0f..1440f) {
                    val y = (nowOffsetMinutes / 60f * hourPx).roundToInt()
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .offset { IntOffset(0, y) }
                            .padding(start = 52.dp, end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(9.dp).clip(CircleShape).background(colors.danger))
                        Box(
                            Modifier.weight(1f).height(2.dp)
                                .background(colors.danger.copy(alpha = 0.85f))
                        )
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(50))
                                .background(colors.danger)
                                .padding(horizontal = 6.dp, vertical = 1.dp)
                        ) {
                            Text("现在", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // 空白日子的引导：告诉用户可以点时间格新建
        if (tasks.isEmpty()) {
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                TagChip("点任意时间格，添加第一件事 ✨", colors.primary, colors.primarySoft)
            }
        }
    }
}

@Composable
private fun TaskBlock(
    task: DailyTask,
    dragging: Boolean,
    deltaText: String?,
    showTime: Boolean
) {
    val colors = ZXTheme.colors
    val tint = categoryColor(task.category)
    val soft = categorySoftColor(task.category)
    val done = task.completionStatus == "完成"
    val shape = RoundedCornerShape(14.dp)

    Row(
        modifier = Modifier
            .fillMaxSize()
            .clip(shape)
            .background(soft.copy(alpha = if (done) 0.55f else 0.95f))
            .border(if (dragging) 1.5.dp else 1.dp, if (dragging) tint else tint.copy(alpha = 0.30f), shape),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.width(5.dp).fillMaxHeight().background(tint.copy(alpha = if (done) 0.55f else 1f)))
        Column(Modifier.weight(1f).padding(horizontal = 9.dp, vertical = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    task.title + if (done) " ✓" else "",
                    color = if (done) colors.textSecondary else colors.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (task.priority == 1 && !done) {
                    Spacer(Modifier.width(3.dp))
                    Text("🔥", fontSize = 10.sp)
                }
                if (deltaText != null) {
                    Spacer(Modifier.width(6.dp))
                    TagChip(deltaText, Color.White, tint)
                }
            }
            if (showTime) {
                Text(
                    buildString {
                        append(DateUtils.timeOf(task.plannedStart))
                        append("-")
                        append(DateUtils.timeOf(task.plannedEnd))
                        append(" · 预计").append(task.estimatedMinutes).append("分")
                        if (task.actualMinutes > 0) append(" · 实际").append(task.actualMinutes).append("分")
                    },
                    color = colors.textSecondary,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
