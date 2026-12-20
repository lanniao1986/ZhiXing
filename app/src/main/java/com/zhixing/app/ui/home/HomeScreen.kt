package com.zhixing.app.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.zhixing.app.core.common.DateUtils
import com.zhixing.app.core.model.DailyTask
import com.zhixing.app.ui.components.CuteCard
import com.zhixing.app.ui.components.CuteProgressBar
import com.zhixing.app.ui.components.EmojiBadge
import com.zhixing.app.ui.components.EmptyState
import com.zhixing.app.ui.components.IconCircleButton
import com.zhixing.app.ui.components.Mascot
import com.zhixing.app.ui.components.MascotMood
import com.zhixing.app.ui.components.PillButton
import com.zhixing.app.ui.components.SectionTitle
import com.zhixing.app.ui.components.SheetHandle
import com.zhixing.app.ui.components.SoftButton
import com.zhixing.app.ui.components.TagChip
import com.zhixing.app.ui.components.ToastPill
import com.zhixing.app.ui.components.categoryColor
import com.zhixing.app.ui.components.categoryEmoji
import com.zhixing.app.ui.components.categorySoftColor
import com.zhixing.app.ui.plan.TaskCreateForm
import com.zhixing.app.ui.plan.defaultStartMinuteNow
import com.zhixing.app.ui.theme.ZXTheme
import kotlinx.coroutines.delay
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onNavigate: (String) -> Unit,
    vm: HomeViewModel = hiltViewModel()
) {
    val state by vm.uiState.collectAsState()
    val colors = ZXTheme.colors
    var showAdd by remember { mutableStateOf(false) }
    var toast by remember { mutableStateOf<String?>(null) }

    // 从系统设置/二级页面返回时刷新状态（监控、跨天计划等）
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) vm.onResume()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val dateLabel = remember(state.date) {
        val cal = Calendar.getInstance().apply { timeInMillis = DateUtils.dayStart(state.date) }
        "${cal.get(Calendar.MONTH) + 1}月${cal.get(Calendar.DAY_OF_MONTH)}日 · ${weekdayLabel(cal.get(Calendar.DAY_OF_WEEK))}"
    }
    val done = state.progress.doneTasks
    val total = state.progress.totalTasks
    val allDone = total > 0 && done >= total

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().background(colors.background),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
        item {
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${state.greeting} 👋", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
                    Spacer(Modifier.height(2.dp))
                    Text("$dateLabel · 清醒地度过今天", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                }
                IconCircleButton(
                    icon = Icons.Rounded.Settings,
                    contentDescription = "设置",
                    onClick = { onNavigate("settings") },
                    bg = colors.surface,
                    tint = colors.textSecondary
                )
            }
        }

        // 今日小目标：渐变主卡 + 吉祥物
        item {
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF43C7B1), Color(0xFF8CE2CB))))
            ) {
                Canvas(Modifier.matchParentSize()) {
                    drawCircle(Color.White.copy(alpha = 0.12f), radius = size.width * 0.30f, center = Offset(size.width * 0.94f, size.height * 0.04f))
                    drawCircle(Color.White.copy(alpha = 0.08f), radius = size.width * 0.20f, center = Offset(size.width * 0.02f, size.height * 0.96f))
                }
                Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("今日小目标", color = Color.White.copy(alpha = 0.88f), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(5.dp))
                        Text(
                            when {
                                total == 0 -> "先定一件小事，\n慢慢来就很好～"
                                allDone -> "今天的小目标全部完成啦！"
                                else -> "还有 ${total - done} 件小事，\n等你来点亮"
                            },
                            color = Color.White,
                            fontSize = 19.sp,
                            lineHeight = 26.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Spacer(Modifier.height(14.dp))
                        ProgressLine("任务进度 $done/$total", state.progress.taskRate)
                        Spacer(Modifier.height(8.dp))
                        ProgressLine("时间进度", state.progress.timeRate, barColor = Color(0xFFFFF1A8))
                    }
                    Spacer(Modifier.width(6.dp))
                    Mascot(
                        modifier = Modifier.size(88.dp),
                        mood = if (allDone) MascotMood.CHEER else MascotMood.HAPPY
                    )
                }
            }
        }

        // 四宫格数据
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MiniStat("📖", "今日学习", "${state.studyMinutes}", "分钟", colors.mintSoft, Modifier.weight(1f))
                    MiniStat("🎮", "娱乐时间", "${state.entertainmentMinutes}", "分钟", colors.peachSoft, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MiniStat("⭐", "成长积分", "${state.points}", "分", colors.yellowSoft, Modifier.weight(1f))
                    MiniStat("🔥", "连续打卡", "${state.streak}", "天", colors.pinkSoft, Modifier.weight(1f))
                }
            }
        }

        // 快捷操作
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PillButton(
                    text = "新建任务",
                    onClick = { showAdd = true },
                    modifier = Modifier.weight(1f),
                    leading = "＋",
                    color = colors.primary
                )
                SoftButton(
                    text = "时间轴",
                    onClick = { onNavigate("plan") },
                    modifier = Modifier.weight(1f),
                    leading = "🗓️",
                    color = colors.primary,
                    bg = colors.primarySoft
                )
            }
        }

        // 行为守护入口
        item {
            CuteCard(onClick = { onNavigate("monitor") }, contentPadding = PaddingValues(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    EmojiBadge(
                        emoji = if (state.monitorActive) "🛡️" else "🌤️",
                        bg = if (state.monitorActive) colors.primarySoft else colors.yellowSoft,
                        size = 40.dp
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (state.monitorActive) "行为守护进行中" else "行为守护还没开启",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.textPrimary
                        )
                        Text(
                            if (state.monitorActive) "刷太久会及时提醒你休息一下"
                            else "点这里开启监控，帮你及时踩刹车",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                    Text("›", fontSize = 22.sp, color = colors.textFaint)
                }
            }
        }

        item {
            SectionTitle(
                title = "今日任务",
                emoji = "📝",
                trailing = {
                    if (state.tasks.isNotEmpty()) {
                        TagChip("$done/$total 完成", colors.primary, colors.primarySoft)
                    }
                }
            )
        }

        if (state.tasks.isEmpty()) {
            item { EmptyState("今天还没有安排任务", "点上面的「新建任务」，给今天定一件小事吧") }
        }

        items(state.tasks, key = { it.id }) { task ->
            HomeTaskCard(
                task = task,
                onToggle = { vm.completeTask(task) },
                onClick = { onNavigate("plan") }
            )
        }
        }

        // 轻提示：任务添加成功后的去向（今天 / 其他日期）
        toast?.let { msg ->
            LaunchedEffect(msg) {
                delay(2200)
                toast = null
            }
            ToastPill(
                text = msg,
                modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 24.dp, vertical = 84.dp)
            )
        }
    }

    if (showAdd) {
        val today = DateUtils.today()
        val defaultStart = remember { defaultStartMinuteNow() }
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showAdd = false },
            sheetState = sheetState,
            containerColor = colors.surface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            dragHandle = { SheetHandle() }
        ) {
            // 与计划页共用同一个新建表单：日期可改、开始时间可改（时钟选择器 + 5 分钟步进）
            TaskCreateForm(
                initialDate = today,
                initialStartMinute = defaultStart,
                today = today,
                goals = state.goals,
                onDismiss = { showAdd = false },
                onCreate = { title, cat, pri, date, start, end, goalId ->
                    vm.addTask(title, cat, pri, date, start, end, goalId)
                    showAdd = false
                    toast = if (date == DateUtils.today()) "已添加到今天的计划～" else "已安排到 ${DateUtils.dayLabel(date)}"
                }
            )
        }
    }
}

@Composable
private fun ProgressLine(label: String, progress: Float, barColor: Color = Color.White) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            modifier = Modifier.weight(1f),
            color = Color.White.copy(alpha = 0.9f),
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        )
        Text("${(progress * 100).toInt()}%", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
    Spacer(Modifier.height(4.dp))
    CuteProgressBar(
        progress = progress,
        color = barColor,
        track = Color.White.copy(alpha = 0.28f),
        height = 8.dp
    )
}

@Composable
private fun MiniStat(
    emoji: String,
    label: String,
    value: String,
    unit: String,
    softBg: Color,
    modifier: Modifier = Modifier
) {
    val colors = ZXTheme.colors
    CuteCard(modifier = modifier, color = softBg, bordered = false, contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            EmojiBadge(emoji, bg = colors.surface.copy(alpha = 0.72f), size = 38.dp, emojiSize = 17)
            Spacer(Modifier.width(9.dp))
            Column {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(value, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary, lineHeight = 24.sp)
                    Spacer(Modifier.width(3.dp))
                    Text(unit, fontSize = 11.sp, color = colors.textSecondary, modifier = Modifier.padding(bottom = 2.dp))
                }
                Text(label, fontSize = 11.sp, color = colors.textSecondary)
            }
        }
    }
}

@Composable
private fun HomeTaskCard(task: DailyTask, onToggle: () -> Unit, onClick: () -> Unit) {
    val colors = ZXTheme.colors
    val done = task.completionStatus == "完成"
    val tint = categoryColor(task.category)
    CuteCard(onClick = onClick, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(if (done) colors.primary else Color.Transparent)
                    .border(2.dp, if (done) colors.primary else colors.outline, CircleShape)
                    .clickable(enabled = !done, onClick = onToggle),
                contentAlignment = Alignment.Center
            ) {
                if (done) {
                    Icon(Icons.Rounded.Check, contentDescription = "已完成", tint = Color.White, modifier = Modifier.size(17.dp))
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    task.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (done) colors.textFaint else colors.textPrimary,
                    textDecoration = if (done) TextDecoration.LineThrough else null,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TagChip("${categoryEmoji(task.category)} ${task.category}", tint, categorySoftColor(task.category))
                    Spacer(Modifier.width(7.dp))
                    Text(
                        "${DateUtils.timeOf(task.plannedStart)}-${DateUtils.timeOf(task.plannedEnd)} · ${task.estimatedMinutes}分钟",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textFaint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (task.priority == 1 && !done) {
                Spacer(Modifier.width(6.dp))
                Text("🔥", fontSize = 14.sp)
            }
        }
    }
}

private fun weekdayLabel(dayOfWeek: Int): String = when (dayOfWeek) {
    Calendar.MONDAY -> "周一"
    Calendar.TUESDAY -> "周二"
    Calendar.WEDNESDAY -> "周三"
    Calendar.THURSDAY -> "周四"
    Calendar.FRIDAY -> "周五"
    Calendar.SATURDAY -> "周六"
    else -> "周日"
}
