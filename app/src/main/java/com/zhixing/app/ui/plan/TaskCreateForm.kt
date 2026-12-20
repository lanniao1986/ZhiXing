package com.zhixing.app.ui.plan

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.zhixing.app.core.common.DateUtils
import com.zhixing.app.core.model.Goal
import com.zhixing.app.ui.components.IconCircleButton
import com.zhixing.app.ui.components.PillButton
import com.zhixing.app.ui.components.SegmentedToggle
import com.zhixing.app.ui.components.SelectChip
import com.zhixing.app.ui.components.SoftButton
import com.zhixing.app.ui.components.StepperButton
import com.zhixing.app.ui.components.TagChip
import com.zhixing.app.ui.components.categoryColor
import com.zhixing.app.ui.components.categoryEmoji
import com.zhixing.app.ui.components.zxTextFieldColors
import com.zhixing.app.ui.theme.ZXTheme
import java.util.Calendar

internal const val DAY_MINUTES = 24 * 60
internal const val MAX_START_MINUTE = DAY_MINUTES - 5 // 最晚 23:55，至少留 5 分钟

internal fun minuteOfDayText(minute: Int): String = "%02d:%02d".format(minute / 60, minute % 60)

/** 首页新建任务默认的开始时间：对齐到下一个 5 分钟刻度（当天 23:55 封顶），并明确显示在表单里可修改 */
fun defaultStartMinuteNow(): Int {
    val cal = Calendar.getInstance()
    val raw = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    return ((raw + 4) / 5 * 5).coerceAtMost(MAX_START_MINUTE)
}

/**
 * 新建任务共用表单（首页 & 计划页共用，保持一致）：
 * - 安排日期：今天 / 明天 / 后天 / 之后几天，点一下就能改（也可保留传入的任意初始日期）
 * - 开始时间：点时间胶囊弹时钟选择器，两侧 − ＋ 每次 ±5 分钟
 * - 预计时长、分类、优先级、关联目标
 * 用户不点保存就不会创建，不再自动取「当前时间」当作任务时间。
 */
@Composable
fun TaskCreateForm(
    initialDate: String,
    initialStartMinute: Int,
    today: String,
    goals: List<Goal>,
    onDismiss: () -> Unit,
    onCreate: (title: String, category: String, priority: Int, date: String, start: Long, end: Long, goalId: Long) -> Unit
) {
    val colors = ZXTheme.colors
    var title by remember { mutableStateOf("") }
    var date by remember(initialDate) { mutableStateOf(initialDate) }
    var startMinute by remember(initialDate, initialStartMinute) { mutableIntStateOf(initialStartMinute) }
    var category by remember { mutableStateOf("学习") }
    var duration by remember { mutableIntStateOf(30) }
    var priority by remember { mutableIntStateOf(2) }
    var goalId by remember { mutableLongStateOf(0L) }
    val cats = listOf("学习", "工作", "健康", "生活")
    val durations = listOf(15, 30, 45, 60, 90)

    // 日期选项：今天起 7 天；若初始日期不在这 7 天内（比如在周视图里点了下周某天），把它放在最前面
    val dateOptions = remember(initialDate, today) {
        val base = (0..6).map { DateUtils.shiftDate(today, it) }
        if (initialDate in base) base else listOf(initialDate) + base
    }

    val dayStartMs = DateUtils.dayStart(date)
    val dayEndMs = DateUtils.dayEnd(date)
    val startMs = dayStartMs + startMinute * 60_000L
    val endMs = (startMs + duration * 60_000L).coerceAtMost(dayEndMs)
    val realMinutes = ((endMs - startMs) / 60_000L).toInt().coerceAtLeast(1)
    val dateTitle = when (date) {
        today -> "今天"
        DateUtils.shiftDate(today, 1) -> "明天"
        else -> DateUtils.dayLabel(date)
    }

    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp)
            .imePadding()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("新建任务 ✏️", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
                Spacer(Modifier.height(6.dp))
                TagChip(
                    "$dateTitle ${minuteOfDayText(startMinute)} - ${DateUtils.timeOf(endMs)} · $realMinutes 分钟",
                    colors.primary,
                    colors.primarySoft
                )
            }
            IconCircleButton(
                icon = Icons.Rounded.Close,
                contentDescription = "关闭",
                onClick = onDismiss,
                bg = colors.surfaceSoft,
                tint = colors.textSecondary,
                size = 34.dp,
                iconSize = 18.dp
            )
        }

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            placeholder = { Text("想完成什么？比如：读 20 页书") },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = zxTextFieldColors(),
            singleLine = true
        )

        // 安排日期：不止时间可选，日期也可以选
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("安排日期", style = MaterialTheme.typography.labelLarge, color = colors.textSecondary)
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                dateOptions.forEach { d ->
                    SelectChip(
                        text = dateChipText(d, today),
                        selected = date == d,
                        onClick = { date = d }
                    )
                }
            }
        }

        // 开始时间：点时间胶囊弹时钟选择器，两侧 − ＋ 每次 ±5 分钟
        StartTimeRow(
            label = "开始时间",
            startMinute = startMinute,
            maxMinute = MAX_START_MINUTE,
            onChange = { startMinute = it }
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("预计时长", style = MaterialTheme.typography.labelLarge, color = colors.textSecondary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                durations.forEach { d ->
                    SelectChip(
                        text = "$d 分",
                        selected = duration == d,
                        onClick = { duration = d },
                        modifier = Modifier.weight(1f),
                        center = true
                    )
                }
            }
            if (realMinutes < duration) {
                Text(
                    "当天快到末尾啦，结束时间会自动收在 23:59（实际 $realMinutes 分钟）",
                    fontSize = 11.sp,
                    color = colors.textFaint
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("分类", style = MaterialTheme.typography.labelLarge, color = colors.textSecondary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                cats.forEach { c ->
                    SelectChip(
                        text = "${categoryEmoji(c)} $c",
                        selected = category == c,
                        onClick = { category = c },
                        color = categoryColor(c),
                        modifier = Modifier.weight(1f),
                        center = true
                    )
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("优先级", modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = colors.textSecondary)
            SegmentedToggle(
                options = listOf(2 to "普通", 1 to "重要 🔥"),
                selected = priority,
                onSelect = { priority = it }
            )
        }

        if (goals.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("关联目标（可选）", style = MaterialTheme.typography.labelLarge, color = colors.textSecondary)
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SelectChip("不关联", selected = goalId == 0L, onClick = { goalId = 0L })
                    goals.forEach { g ->
                        SelectChip(
                            text = g.title,
                            selected = goalId == g.id,
                            onClick = { goalId = g.id },
                            color = colors.lavender
                        )
                    }
                }
            }
        }

        PillButton(
            text = if (date == today) "添加到今天" else "添加到 ${DateUtils.dayLabel(date)}",
            onClick = {
                if (title.isNotBlank()) {
                    onCreate(title.trim(), category, priority, date, startMs, endMs, goalId)
                }
            },
            enabled = title.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
            height = 54.dp,
            leading = "＋"
        )
    }
}

/** 日期胶囊文案：今天 12/20、明天 12/21、后天 12/22、周三 12/23… */
private fun dateChipText(date: String, today: String): String {
    val cal = Calendar.getInstance().apply { timeInMillis = DateUtils.dayStart(date) }
    val md = "${cal.get(Calendar.MONTH) + 1}/${cal.get(Calendar.DAY_OF_MONTH)}"
    val name = when (date) {
        today -> "今天"
        DateUtils.shiftDate(today, 1) -> "明天"
        DateUtils.shiftDate(today, 2) -> "后天"
        else -> "周${DateUtils.weekdayShort(cal.get(Calendar.DAY_OF_WEEK))}"
    }
    return "$name $md"
}

/**
 * 开始时间编辑行：点中间的时间胶囊弹出时钟选择器，两侧 − ＋ 每次 ±5 分钟。
 * 新建任务（首页/计划页共用）与编辑已有任务共用。
 */
@Composable
internal fun StartTimeRow(
    label: String,
    startMinute: Int,
    maxMinute: Int,
    onChange: (Int) -> Unit
) {
    val colors = ZXTheme.colors
    var showPicker by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = colors.textSecondary)
            Spacer(Modifier.height(2.dp))
            Text("点时间直接选，− ＋ 每次 5 分钟", fontSize = 11.sp, color = colors.textFaint)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            StepperButton("−", enabled = startMinute > 0) {
                onChange((startMinute - 5).coerceAtLeast(0))
            }
            Box(
                Modifier
                    .padding(horizontal = 2.dp)
                    .clip(RoundedCornerShape(50))
                    .background(colors.primarySoft)
                    .clickable { showPicker = true }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    minuteOfDayText(startMinute),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.primary,
                    maxLines = 1
                )
            }
            StepperButton("+", enabled = startMinute < maxMinute) {
                onChange((startMinute + 5).coerceAtMost(maxMinute))
            }
        }
    }
    if (showPicker) {
        StartTimePickerDialog(
            initialMinute = startMinute,
            onDismiss = { showPicker = false },
            onConfirm = { picked ->
                onChange(picked.coerceIn(0, maxMinute))
                showPicker = false
            }
        )
    }
}

/** Material3 24 小时时钟选择器，精确到分钟 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StartTimePickerDialog(
    initialMinute: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    val colors = ZXTheme.colors
    val state = rememberTimePickerState(
        initialHour = (initialMinute / 60).coerceIn(0, 23),
        initialMinute = (initialMinute % 60).coerceIn(0, 59),
        is24Hour = true
    )
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(28.dp), color = colors.surface) {
            Column(
                Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "选择开始时间",
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
                Spacer(Modifier.height(10.dp))
                TimePicker(
                    state = state,
                    colors = TimePickerDefaults.colors(
                        clockDialColor = colors.surfaceSoft,
                        clockDialSelectedContentColor = Color.White,
                        clockDialUnselectedContentColor = colors.textPrimary,
                        selectorColor = colors.primary,
                        containerColor = colors.primary,
                        timeSelectorSelectedContainerColor = colors.primarySoft,
                        timeSelectorUnselectedContainerColor = colors.surfaceSoft,
                        timeSelectorSelectedContentColor = colors.primary,
                        timeSelectorUnselectedContentColor = colors.textSecondary
                    )
                )
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SoftButton(
                        text = "取消",
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        color = colors.textSecondary,
                        bg = colors.surfaceSoft,
                        height = 46.dp
                    )
                    PillButton(
                        text = "确定",
                        onClick = { onConfirm(state.hour * 60 + state.minute) },
                        modifier = Modifier.weight(1f),
                        height = 46.dp
                    )
                }
            }
        }
    }
}
