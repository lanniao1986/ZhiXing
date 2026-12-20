package com.zhixing.app.ui.plan

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhixing.app.core.common.DateUtils
import com.zhixing.app.core.model.DailyTask
import com.zhixing.app.ui.components.CuteCard
import com.zhixing.app.ui.components.SoftButton
import com.zhixing.app.ui.components.TagChip
import com.zhixing.app.ui.components.categoryColor
import com.zhixing.app.ui.theme.ZXTheme
import java.util.Calendar

/**
 * 计划页 · 周视图：一眼看清周一到周日每天排了什么。
 * - 每张日期卡显示当天任务清单、数量与预计总时长（今天有高亮）
 * - 右上角「＋ 添加」直接给那一天新建任务（默认 09:00 开始，可在弹层里改）
 * - 点卡片任意位置切到那一天的日视图（时间轴）细看或拖动
 */
@Composable
fun WeekPlanView(
    modifier: Modifier = Modifier,
    days: List<PlanDay>,
    today: String,
    onAddTask: (String) -> Unit,
    onOpenDay: (String) -> Unit
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(bottom = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(days, key = { it.date }) { day ->
            DayPlanCard(
                day = day,
                isToday = day.date == today,
                onAdd = { onAddTask(day.date) },
                onOpen = { onOpenDay(day.date) }
            )
        }
    }
}

@Composable
private fun DayPlanCard(
    day: PlanDay,
    isToday: Boolean,
    onAdd: () -> Unit,
    onOpen: () -> Unit
) {
    val colors = ZXTheme.colors
    val cal = remember(day.date) {
        Calendar.getInstance().apply { timeInMillis = DateUtils.dayStart(day.date) }
    }
    val valid = day.validTasks
    val done = day.doneCount
    val week = "周${DateUtils.weekdayShort(cal.get(Calendar.DAY_OF_WEEK))}"

    CuteCard(
        modifier = Modifier.fillMaxWidth(),
        color = if (isToday) colors.primarySoft.copy(alpha = 0.55f) else colors.surface,
        onClick = onOpen,
        corner = 22.dp,
        contentPadding = PaddingValues(start = 14.dp, end = 12.dp, top = 10.dp, bottom = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // 日期块：周X + 日
            Column(
                Modifier.width(42.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    week,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isToday) colors.primary else colors.textSecondary
                )
                Text(
                    "${cal.get(Calendar.DAY_OF_MONTH)}",
                    fontSize = 21.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isToday) colors.primary else colors.textPrimary,
                    lineHeight = 25.sp
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                if (isToday) {
                    TagChip("今天", colors.primary, colors.primarySoft)
                    Spacer(Modifier.height(3.dp))
                }
                Text(
                    if (valid.isEmpty()) "还没安排" else {
                        val base = "${valid.size} 项 · 预计 ${DateUtils.formatMinutes(day.plannedMinutes.toLong())}"
                        if (done > 0) "$base · 已完成 $done" else base
                    },
                    fontSize = 12.sp,
                    fontWeight = if (valid.isEmpty()) FontWeight.Normal else FontWeight.Medium,
                    color = if (valid.isEmpty()) colors.textFaint else colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            SoftButton(
                text = "添加",
                onClick = onAdd,
                leading = "＋",
                height = 34.dp,
                fontSize = 12,
                color = colors.primary,
                bg = colors.primarySoft
            )
        }

        if (valid.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(colors.outline.copy(alpha = 0.7f))
            )
            Spacer(Modifier.height(4.dp))
            valid.forEach { task -> WeekTaskRow(task) }
        }
    }
}

@Composable
private fun WeekTaskRow(task: DailyTask) {
    val colors = ZXTheme.colors
    val done = task.completionStatus == "完成"
    val inProgress = task.completionStatus == "进行中"
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(if (done) colors.textFaint else categoryColor(task.category))
        )
        Spacer(Modifier.width(7.dp))
        Text(
            DateUtils.timeOf(task.plannedStart),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (done) colors.textFaint else colors.textSecondary,
            modifier = Modifier.width(38.dp)
        )
        Text(
            task.title + if (done) " ✓" else "",
            fontSize = 12.sp,
            fontWeight = if (done) FontWeight.Normal else FontWeight.Medium,
            color = if (done) colors.textFaint else colors.textPrimary,
            textDecoration = if (done) TextDecoration.LineThrough else null,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (inProgress) {
            Spacer(Modifier.width(4.dp))
            Text("进行中", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = colors.sky)
        }
        Spacer(Modifier.width(6.dp))
        Text(
            "${task.estimatedMinutes}分",
            fontSize = 10.sp,
            color = colors.textFaint
        )
    }
}
