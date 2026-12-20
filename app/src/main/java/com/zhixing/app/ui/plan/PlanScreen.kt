package com.zhixing.app.ui.plan

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import com.zhixing.app.core.common.DateUtils
import com.zhixing.app.core.model.DailyTask
import com.zhixing.app.core.model.Goal
import com.zhixing.app.core.model.TaskTimeLog
import com.zhixing.app.ui.components.CuteCard
import com.zhixing.app.ui.components.CuteProgressBar
import com.zhixing.app.ui.components.EmojiBadge
import com.zhixing.app.ui.components.IconCircleButton
import com.zhixing.app.ui.components.PillButton
import com.zhixing.app.ui.components.ScreenHeader
import com.zhixing.app.ui.components.SegmentedToggle
import com.zhixing.app.ui.components.SelectChip
import com.zhixing.app.ui.components.SheetHandle
import com.zhixing.app.ui.components.SoftButton
import com.zhixing.app.ui.components.SoftDivider
import com.zhixing.app.ui.components.StepperButton
import com.zhixing.app.ui.components.StepperRow
import com.zhixing.app.ui.components.TagChip
import com.zhixing.app.ui.components.ToastPill
import com.zhixing.app.ui.components.categoryColor
import com.zhixing.app.ui.components.categoryEmoji
import com.zhixing.app.ui.components.categorySoftColor
import com.zhixing.app.ui.components.zxTextFieldColors
import com.zhixing.app.ui.theme.ZXTheme
import kotlinx.coroutines.delay
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanScreen(vm: PlanViewModel = hiltViewModel()) {
    val state by vm.uiState.collectAsState()
    val logs by vm.logs.collectAsState()
    val colors = ZXTheme.colors

    var createStartMin by remember { mutableStateOf<Int?>(null) } // 新建任务的开始时间（当天第几分钟，0..1435）；null 表示弹层关闭
    var createDate by remember { mutableStateOf<String?>(null) } // 新建任务归属日期：日视图为当前查看日，周视图为所点的某天
    var detailTaskId by remember { mutableStateOf<Long?>(null) } // 只存 ID，从最新列表读取，避免快照过期
    var showGoals by remember { mutableStateOf(false) }
    var showCopyConfirm by remember { mutableStateOf(false) }

    val today = DateUtils.today()
    val isToday = state.date == today
    val nowOffsetMin = if (isToday) {
        ((System.currentTimeMillis() - DateUtils.dayStart(state.date)) / 60_000f).coerceIn(0f, 1440f)
    } else null

    Box(Modifier.fillMaxSize().background(colors.background)) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp)
        ) {
            Spacer(Modifier.height(8.dp))
            ScreenHeader(
                title = "时间轴",
                subtitle = when {
                    state.weekMode -> "整周安排，一眼看清"
                    isToday -> "今天的时间，由你安排"
                    state.date > today -> "提前规划一下也不错"
                    else -> "回头看看那一天"
                },
                trailing = {
                    if (!isToday) {
                        SoftButton(
                            text = "回到今天",
                            onClick = { vm.backToToday() },
                            height = 36.dp,
                            fontSize = 12,
                            color = colors.primary,
                            bg = colors.primarySoft
                        )
                    }
                    SoftButton(
                        text = "🎯 目标 ${state.goals.size}",
                        onClick = { showGoals = true },
                        height = 36.dp,
                        fontSize = 12,
                        color = colors.lavender,
                        bg = colors.lavenderSoft
                    )
                }
            )
            Spacer(Modifier.height(12.dp))

            WeekStrip(selected = state.date, today = today, onSelect = { vm.selectDate(it) })
            Spacer(Modifier.height(10.dp))

            // 日 / 周视图切换；周视图右侧提供「沿用上周」快捷操作
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                SegmentedToggle(
                    options = listOf(false to "日视图", true to "周视图"),
                    selected = state.weekMode,
                    onSelect = { vm.setWeekMode(it) }
                )
                Spacer(Modifier.weight(1f))
                if (state.weekMode) {
                    SoftButton(
                        text = "沿用上周",
                        onClick = { showCopyConfirm = true },
                        leading = "📋",
                        height = 34.dp,
                        fontSize = 12,
                        color = colors.lavender,
                        bg = colors.lavenderSoft
                    )
                } else {
                    Text("点空白时间格新建任务", fontSize = 11.sp, color = colors.textFaint)
                }
            }
            Spacer(Modifier.height(10.dp))

            if (state.weekMode) {
                WeekPlanView(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    days = state.weekDays,
                    today = today,
                    onAddTask = { date ->
                        createDate = date
                        createStartMin = 9 * 60 // 周视图快速添加默认从 09:00 开始，弹层里可随时改
                    },
                    onOpenDay = { date ->
                        vm.selectDate(date)
                        vm.setWeekMode(false)
                    }
                )
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SummaryCard(
                        title = "任务完成",
                        progress = state.progress.taskRate,
                        sub = "${state.progress.doneTasks}/${state.progress.totalTasks} 项",
                        color = colors.mint,
                        soft = colors.mintSoft,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryCard(
                        title = "时间完成",
                        progress = state.progress.timeRate,
                        sub = "按预计时长",
                        color = colors.peach,
                        soft = colors.peachSoft,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(12.dp))

                TimelineView(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    tasks = state.tasks,
                    date = state.date,
                    nowOffsetMinutes = nowOffsetMin,
                    onEmptySlot = { h, m ->
                        createDate = state.date
                        createStartMin = h * 60 + m
                    },
                    onReschedule = { task, delta -> vm.reschedule(task, delta) },
                    onTaskClick = { task -> detailTaskId = task.id }
                )
            }
            Spacer(Modifier.height(12.dp))
        }

        // 轻提示（沿用上周的结果等），自动消失
        val msg = state.message
        if (msg.isNotBlank()) {
            LaunchedEffect(msg) {
                delay(2400)
                vm.clearMessage()
            }
            ToastPill(
                text = msg,
                modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 24.dp, vertical = 84.dp)
            )
        }
    }

    // 新建任务：底部弹层，与首页共用同一个 TaskCreateForm（日期、开始时间、时长都在表单里明确选择）
    createStartMin?.let { startMin ->
        val targetDate = createDate ?: state.date
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { createStartMin = null; createDate = null },
            sheetState = sheetState,
            containerColor = colors.surface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            dragHandle = { SheetHandle() }
        ) {
            TaskCreateForm(
                initialDate = targetDate,
                initialStartMinute = startMin,
                today = today,
                goals = state.goals,
                onDismiss = { createStartMin = null; createDate = null },
                onCreate = { title, cat, pri, date, start, end, goalId ->
                    vm.addTask(title, cat, pri, start, end, goalId, date)
                    createStartMin = null
                    createDate = null
                }
            )
        }
    }

    // 任务详情：底部弹层，按 ID 从最新列表取任务，开始/完成后状态即时刷新
    detailTaskId?.let { id ->
        state.tasks.firstOrNull { it.id == id }?.let { task ->
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = {
                    vm.clearLogs()
                    detailTaskId = null
                },
                sheetState = sheetState,
                containerColor = colors.surface,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                dragHandle = { SheetHandle() }
            ) {
                TaskDetailSheet(
                    task = task,
                    logs = logs,
                    onStart = { vm.startTask(task.id) },
                    onComplete = { note -> vm.completeTask(task.id, note) },
                    onPostpone = {
                        vm.postponeToTomorrow(task.id)
                        vm.clearLogs()
                        detailTaskId = null
                    },
                    onDelete = {
                        vm.deleteTask(task.id)
                        vm.clearLogs()
                        detailTaskId = null
                    },
                    onSaveEdit = { updated -> vm.updateTask(updated) },
                    onRequestLogs = { vm.observeTaskLogs(task.id) },
                    onClose = {
                        vm.clearLogs()
                        detailTaskId = null
                    }
                )
            }
        }
    }

    // 沿用上周：先确认，再复制
    if (showCopyConfirm) {
        AlertDialog(
            onDismissRequest = { showCopyConfirm = false },
            containerColor = colors.surface,
            shape = RoundedCornerShape(28.dp),
            title = {
                Text("沿用上周的计划？", color = colors.textPrimary, fontWeight = FontWeight.ExtraBold)
            },
            text = {
                Text(
                    "会把上周同一天的任务复制到本周还空着的日子（时间不变，状态重置为待开始）；本周已经排了任务的日子不会被改动。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showCopyConfirm = false
                    vm.copyLastWeek()
                }) {
                    Text("沿用", color = colors.primary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCopyConfirm = false }) {
                    Text("取消", color = colors.textSecondary)
                }
            }
        )
    }

    if (showGoals) {
        GoalsDialog(
            goals = state.goals,
            onDismiss = { showGoals = false },
            onAdd = { title, cat, target -> vm.addGoal(title, cat, target) },
            onDelete = { id -> vm.deleteGoal(id) }
        )
    }
}

// ============ 顶部周历条 ============

@Composable
private fun WeekStrip(selected: String, today: String, onSelect: (String) -> Unit) {
    val colors = ZXTheme.colors
    val weekDates = remember(selected) { DateUtils.weekDatesOf(selected) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconCircleButton(
            icon = Icons.Rounded.ChevronLeft,
            contentDescription = "上一周",
            onClick = { onSelect(DateUtils.shiftDate(weekDates.first(), -7)) },
            bg = colors.surface,
            tint = colors.textSecondary,
            size = 32.dp,
            iconSize = 18.dp
        )
        weekDates.forEach { date ->
            val cal = remember(date) {
                Calendar.getInstance().apply { timeInMillis = DateUtils.dayStart(date) }
            }
            val isSelected = date == selected
            val isToday = date == today
            val isFuture = date > today
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 2.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (isSelected) colors.primary else Color.Transparent)
                    .clickable { onSelect(date) }
                    .padding(vertical = 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    DateUtils.weekdayShort(cal.get(Calendar.DAY_OF_WEEK)),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (isSelected) Color.White.copy(alpha = 0.85f) else colors.textFaint
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    "${cal.get(Calendar.DAY_OF_MONTH)}",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = when {
                        isSelected -> Color.White
                        isToday -> colors.primary
                        isFuture -> colors.textSecondary
                        else -> colors.textPrimary
                    }
                )
                Spacer(Modifier.height(2.dp))
                Box(
                    Modifier
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                isSelected -> Color.White
                                isToday -> colors.primary
                                else -> Color.Transparent
                            }
                        )
                )
            }
        }
        IconCircleButton(
            icon = Icons.Rounded.ChevronRight,
            contentDescription = "下一周",
            onClick = { onSelect(DateUtils.shiftDate(weekDates.first(), 7)) },
            bg = colors.surface,
            tint = colors.textSecondary,
            size = 32.dp,
            iconSize = 18.dp
        )
    }
}

@Composable
private fun SummaryCard(
    title: String,
    progress: Float,
    sub: String,
    color: Color,
    soft: Color,
    modifier: Modifier = Modifier
) {
    val colors = ZXTheme.colors
    CuteCard(modifier = modifier, color = soft, bordered = false, contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, modifier = Modifier.weight(1f))
            Text("${(progress * 100).toInt()}%", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
        }
        Spacer(Modifier.height(6.dp))
        CuteProgressBar(progress = progress, color = color, track = colors.surface.copy(alpha = 0.7f), height = 7.dp)
        Spacer(Modifier.height(5.dp))
        Text(sub, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
    }
}

// ============ 任务详情 ============

@Composable
private fun TaskDetailSheet(
    task: DailyTask,
    logs: List<TaskTimeLog>,
    onStart: () -> Unit,
    onComplete: (String) -> Unit,
    onPostpone: () -> Unit,
    onDelete: () -> Unit,
    onSaveEdit: (DailyTask) -> Unit,
    onRequestLogs: () -> Unit,
    onClose: () -> Unit
) {
    val colors = ZXTheme.colors
    val dayStartMs = DateUtils.dayStart(DateUtils.dateOf(task.plannedStart))
    var note by remember(task.id) { mutableStateOf(task.completionNote) }
    var editing by remember(task.id) { mutableStateOf(false) }
    var editTitle by remember(task.id) { mutableStateOf(task.title) }
    var editCategory by remember(task.id) { mutableStateOf(task.category) }
    var editStartMinute by remember(task.id) {
        mutableIntStateOf(((task.plannedStart - dayStartMs) / 60_000L).toInt().coerceIn(0, MAX_START_MINUTE))
    }
    var editDuration by remember(task.id) {
        mutableIntStateOf(((task.plannedEnd - task.plannedStart) / 60_000L).toInt().coerceAtLeast(5))
    }

    LaunchedEffect(task.id) { onRequestLogs() }
    val actualSec = logs.filter { it.durationSeconds > 0 }.sumOf { it.durationSeconds }
    val done = task.completionStatus == "完成"
    val inProgress = task.completionStatus == "进行中"
    val tint = categoryColor(task.category)

    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp)
            .imePadding()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(task.title, style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    TagChip("${categoryEmoji(task.category)} ${task.category}", tint, categorySoftColor(task.category))
                    TagChip(
                        if (done) "已完成 ✓" else task.completionStatus,
                        if (done) colors.primary else colors.textSecondary,
                        if (done) colors.primarySoft else colors.surfaceSoft
                    )
                    if (task.priority == 1) TagChip("重要 🔥", colors.peach, colors.peachSoft)
                }
            }
            IconCircleButton(
                icon = Icons.Rounded.Close,
                contentDescription = "关闭",
                onClick = onClose,
                bg = colors.surfaceSoft,
                tint = colors.textSecondary,
                size = 34.dp,
                iconSize = 18.dp
            )
        }

        if (editing) {
            OutlinedTextField(
                value = editTitle,
                onValueChange = { editTitle = it },
                placeholder = { Text("任务名称") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = zxTextFieldColors(),
                singleLine = true
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("学习", "工作", "健康", "生活").forEach { c ->
                    SelectChip(
                        text = "${categoryEmoji(c)} $c",
                        selected = editCategory == c,
                        onClick = { editCategory = c },
                        color = categoryColor(c),
                        modifier = Modifier.weight(1f),
                        center = true
                    )
                }
            }
            StartTimeRow(
                label = "开始时间",
                startMinute = editStartMinute,
                maxMinute = MAX_START_MINUTE,
                onChange = { editStartMinute = it }
            )
            Text("预计时长", style = MaterialTheme.typography.labelLarge, color = colors.textSecondary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(15, 30, 45, 60, 90).forEach { d ->
                    SelectChip(
                        text = "$d 分",
                        selected = editDuration == d,
                        onClick = { editDuration = d },
                        modifier = Modifier.weight(1f),
                        center = true
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SoftButton(
                    text = "取消",
                    onClick = { editing = false },
                    modifier = Modifier.weight(1f),
                    color = colors.textSecondary,
                    bg = colors.surfaceSoft,
                    height = 46.dp
                )
                PillButton(
                    text = "保存修改",
                    onClick = {
                        // 结束时间不超过当天末尾，并同步修正预计时长
                        val dayEnd = DateUtils.dayEnd(DateUtils.dateOf(task.plannedStart))
                        val newStart = dayStartMs + editStartMinute * 60_000L
                        val newEnd = (newStart + editDuration * 60_000L).coerceAtMost(dayEnd)
                        val realMinutes = ((newEnd - newStart) / 60_000L).toInt().coerceAtLeast(1)
                        onSaveEdit(
                            task.copy(
                                title = editTitle.trim(),
                                category = editCategory,
                                estimatedMinutes = realMinutes,
                                plannedStart = newStart,
                                plannedEnd = newEnd
                            )
                        )
                        editing = false
                    },
                    modifier = Modifier.weight(1f),
                    enabled = editTitle.isNotBlank(),
                    height = 46.dp
                )
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                InfoTile(
                    label = "计划时间",
                    value = "${DateUtils.timeOf(task.plannedStart)}-${DateUtils.timeOf(task.plannedEnd)}",
                    sub = "预计 ${task.estimatedMinutes} 分钟",
                    bg = colors.skySoft,
                    modifier = Modifier.weight(1f)
                )
                InfoTile(
                    label = "实际投入",
                    value = when {
                        actualSec > 0 -> "${actualSec / 60} 分钟"
                        inProgress -> "计时中…"
                        else -> "还没开始"
                    },
                    sub = when {
                        actualSec > 0 -> "${logs.count { it.durationSeconds > 0 }} 段记录"
                        inProgress -> "正在进行中"
                        else -> "点「开始专注」计时"
                    },
                    bg = colors.mintSoft,
                    modifier = Modifier.weight(1f)
                )
            }

            if (done) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.primarySoft)
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Text(
                        "🎉 这件事已经完成啦，做得很好！" +
                            if (task.actualMinutes > 0) "实际用时 ${task.actualMinutes} 分钟。" else "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                placeholder = { Text(if (done) "写下完成心得，或夸夸自己～" else "完成说明 / 自评（可选）") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = zxTextFieldColors(),
                maxLines = 2
            )

            if (!done) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SoftButton(
                        text = if (inProgress) "进行中…" else "开始专注",
                        onClick = onStart,
                        modifier = Modifier.weight(1f),
                        enabled = !inProgress,
                        leading = "▶",
                        color = colors.sky,
                        bg = colors.skySoft
                    )
                    PillButton(
                        text = "完成",
                        onClick = { onComplete(note) },
                        modifier = Modifier.weight(1f),
                        leading = "✓"
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                SoftButton(
                    text = "顺延到明天",
                    onClick = onPostpone,
                    leading = "⏭",
                    color = colors.lavender,
                    bg = colors.lavenderSoft,
                    height = 40.dp,
                    fontSize = 12
                )
                SoftButton(
                    text = "编辑",
                    onClick = {
                        // 每次进入编辑都从最新任务数据重新填充，取消后不留上次的改动
                        editTitle = task.title
                        editCategory = task.category
                        editDuration = ((task.plannedEnd - task.plannedStart) / 60_000L).toInt().coerceAtLeast(5)
                        editStartMinute = ((task.plannedStart - dayStartMs) / 60_000L).toInt().coerceIn(0, MAX_START_MINUTE)
                        editing = true
                    },
                    leading = "✏️",
                    color = colors.sky,
                    bg = colors.skySoft,
                    height = 40.dp,
                    fontSize = 12
                )
                Spacer(Modifier.weight(1f))
                Text(
                    "删除",
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onDelete)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    color = colors.danger,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun InfoTile(label: String, value: String, sub: String, bg: Color, modifier: Modifier = Modifier) {
    val colors = ZXTheme.colors
    CuteCard(modifier = modifier, color = bg, bordered = false, contentPadding = PaddingValues(14.dp)) {
        Text(label, fontSize = 11.sp, color = colors.textSecondary)
        Spacer(Modifier.height(4.dp))
        Text(value, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary)
        Spacer(Modifier.height(2.dp))
        Text(sub, fontSize = 11.sp, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

// ============ 目标管理 ============

@Composable
private fun GoalsDialog(
    goals: List<Goal>,
    onDismiss: () -> Unit,
    onAdd: (String, String, Int) -> Unit,
    onDelete: (Long) -> Unit
) {
    val colors = ZXTheme.colors
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("学习") }
    var target by remember { mutableIntStateOf(60) }
    val cats = listOf("学习", "工作", "健康", "生活")

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        shape = RoundedCornerShape(28.dp),
        title = {
            Column {
                Text("我的小目标 🎯", color = colors.textPrimary, fontWeight = FontWeight.ExtraBold)
                Text("把长期方向拆成每天能做的小事", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
            }
        },
        text = {
            Column(
                Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (goals.isEmpty()) {
                    Text("还没有目标，下面添加第一个吧～", style = MaterialTheme.typography.bodySmall, color = colors.textFaint)
                }
                goals.forEach { g ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        EmojiBadge(categoryEmoji(g.category), bg = categorySoftColor(g.category), size = 34.dp, emojiSize = 15)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(g.title, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${g.category} · 每天 ${g.targetValue.toInt()} ${g.unit}", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                        }
                        Text(
                            "删除",
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { onDelete(g.id) }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            color = colors.danger,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                SoftDivider()
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = { Text("新目标名称，比如：每天阅读") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = zxTextFieldColors(),
                    singleLine = true
                )
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    cats.forEach { c ->
                        SelectChip(
                            text = "${categoryEmoji(c)} $c",
                            selected = category == c,
                            onClick = { category = c },
                            color = categoryColor(c)
                        )
                    }
                }
                StepperRow(
                    label = "每日目标",
                    value = target,
                    onChange = { target = it },
                    min = 10,
                    max = 240,
                    step = 10,
                    emoji = "⏱️",
                    valueText = "$target 分钟"
                )
                PillButton(
                    text = "＋ 添加目标",
                    onClick = {
                        if (title.isNotBlank()) {
                            onAdd(title, category, target)
                            title = ""
                        }
                    },
                    enabled = title.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                    height = 46.dp
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("关闭", color = colors.primary, fontWeight = FontWeight.Bold) }
        }
    )
}
