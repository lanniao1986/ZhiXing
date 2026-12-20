package com.zhixing.app.ui.statistics

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.zhixing.app.core.common.DateUtils
import com.zhixing.app.core.model.AppUsageRank
import com.zhixing.app.core.model.DayTrend
import com.zhixing.app.core.model.TimeLedger
import com.zhixing.app.ui.components.CuteCard
import com.zhixing.app.ui.components.CuteProgressBar
import com.zhixing.app.ui.components.EmojiBadge
import com.zhixing.app.ui.components.EmptyState
import com.zhixing.app.ui.components.ScreenHeader
import com.zhixing.app.ui.components.SectionTitle
import com.zhixing.app.ui.components.SegmentedToggle
import com.zhixing.app.ui.components.SoftDivider
import com.zhixing.app.ui.components.TagChip
import com.zhixing.app.ui.components.categoryColor
import com.zhixing.app.ui.components.categoryEmoji
import com.zhixing.app.ui.components.categorySoftColor
import com.zhixing.app.ui.theme.ZXTheme
import kotlin.math.roundToInt

@Composable
fun StatisticsScreen(vm: StatisticsViewModel = hiltViewModel()) {
    val state by vm.uiState.collectAsState()
    val colors = ZXTheme.colors

    LaunchedEffect(Unit) { vm.load() }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(colors.background),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item { ScreenHeader("数据小报告", "看看今天的时间都去哪儿了") }

        // 今日概览：不只看手机——睡眠、没玩手机的时间（闲置）同样算数
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OverviewTile("🛏️", "睡眠", DateUtils.formatMinutes(state.sleepMinutes), colors.lavenderSoft, Modifier.weight(1f))
                    OverviewTile("🌿", "闲置（未用手机）", DateUtils.formatMinutes(state.idleMinutes), colors.yellowSoft, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OverviewTile("📖", "学习", DateUtils.formatMinutes(state.studyMinutes), colors.mintSoft, Modifier.weight(1f))
                    OverviewTile("🎮", "娱乐", DateUtils.formatMinutes(state.entertainMinutes), colors.peachSoft, Modifier.weight(1f))
                }
            }
        }

        // 时间分布环形图：今天已过时间 = 睡眠 + 应用分类 + 专注 + 闲置
        item { SectionTitle("今日时间分布", emoji = "🍩") }
        item {
            CuteCard(contentPadding = PaddingValues(16.dp)) {
                DonutSection(state.ledger)
            }
        }

        // 趋势
        item {
            SectionTitle(
                title = "学习 / 娱乐趋势",
                emoji = "📈",
                trailing = {
                    SegmentedToggle(
                        options = listOf(7 to "7 天", 14 to "14 天"),
                        selected = state.days,
                        onSelect = { vm.load(it) }
                    )
                }
            )
        }
        item {
            CuteCard {
                TrendChart(state.trend, state.days)
            }
        }

        // 应用排行
        item {
            SectionTitle(
                title = "应用使用排行",
                emoji = "🏆",
                trailing = {
                    if (state.appRank.isNotEmpty()) {
                        TagChip("Top ${minOf(10, state.appRank.size)}", colors.textSecondary, colors.surfaceSoft)
                    }
                }
            )
        }
        if (state.appRank.isEmpty()) {
            item { EmptyState("今天还没有应用记录", "开启行为守护后，用过的应用会按使用时长排在这里") }
        } else {
            item {
                CuteCard {
                    val top = state.appRank.take(10)
                    val maxSeconds = state.appRank.first().seconds
                    top.forEachIndexed { i, rank ->
                        AppRankRow(index = i, rank = rank, maxSeconds = maxSeconds)
                        if (i < top.size - 1) SoftDivider(Modifier.padding(vertical = 8.dp))
                    }
                }
            }
        }

        // 干预行为
        item { SectionTitle("今日干预行为", emoji = "🛎️") }
        item { InterventionGrid(state.eventCounts) }
    }
}

@Composable
private fun OverviewTile(emoji: String, label: String, value: String, bg: Color, modifier: Modifier = Modifier) {
    val colors = ZXTheme.colors
    CuteCard(modifier = modifier, color = bg, bordered = false, contentPadding = PaddingValues(12.dp)) {
        EmojiBadge(emoji, bg = colors.surface.copy(alpha = 0.72f), size = 32.dp, emojiSize = 14)
        Spacer(Modifier.height(8.dp))
        Text(value, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary, maxLines = 1)
        Text(label, fontSize = 11.sp, color = colors.textSecondary)
    }
}

@Composable
private fun DonutSection(ledger: TimeLedger) {
    val colors = ZXTheme.colors
    // 顺序：睡眠 → 各应用分类 → 专注 → 闲置；只画大于 0 的片段
    val byCat = ledger.categories.filter { it.seconds > 0 }.associate { it.category to it.seconds }
    val knownOrder = listOf("学习", "工作", "健康", "生活", "娱乐", "游戏", "社交", "其他")
    val slices = buildList {
        if (ledger.sleepSeconds > 0) add(TimeSlice("睡眠", ledger.sleepSeconds, colors.lavender))
        knownOrder.forEach { c -> byCat[c]?.let { add(TimeSlice(c, it, categoryColor(c))) } }
        byCat.keys.filter { it !in knownOrder }.forEach { c -> add(TimeSlice(c, byCat.getValue(c), categoryColor(c))) }
        if (ledger.focusSeconds > 0) add(TimeSlice("专注", ledger.focusSeconds, colors.sky))
        if (ledger.idleSeconds > 0) add(TimeSlice("闲置", ledger.idleSeconds, colors.yellow))
    }
    val rawTotalSec = slices.sumOf { it.seconds }
    val totalSec = rawTotalSec.coerceAtLeast(1L)
    // 不足 1 分钟时显示「不足 1 分钟」，避免出现「0 分钟 100%」的迷惑文案
    val totalLabel = when {
        rawTotalSec == 0L -> "0 分钟"
        rawTotalSec < 60L -> "不足 1 分钟"
        else -> DateUtils.formatMinutes(rawTotalSec / 60)
    }

    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(118.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val stroke = 20.dp.toPx()
                    val inset = stroke / 2f
                    val arcSize = Size(size.width - stroke, size.height - stroke)
                    if (slices.isEmpty()) {
                        drawArc(
                            color = colors.outline.copy(alpha = 0.6f),
                            startAngle = 0f,
                            sweepAngle = 359.9f,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(stroke, cap = StrokeCap.Round)
                        )
                    } else if (slices.size == 1) {
                        drawArc(
                            color = slices.first().color,
                            startAngle = 0f,
                            sweepAngle = 359.9f,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(stroke, cap = StrokeCap.Round)
                        )
                    } else {
                        var start = -90f
                        val gap = 8f
                        slices.forEach { slice ->
                            val sweep = slice.seconds.toFloat() / totalSec * 360f
                            val drawSweep = (sweep - gap).coerceAtLeast(1f)
                            drawArc(
                                color = slice.color,
                                startAngle = start + gap / 2f,
                                sweepAngle = drawSweep,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(stroke, cap = StrokeCap.Round)
                            )
                            start += sweep
                        }
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("今日已过", fontSize = 10.sp, color = colors.textSecondary)
                    Text(
                        totalLabel,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.textPrimary,
                        maxLines = 1
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                if (slices.isEmpty()) {
                    Text(
                        "今天才刚刚开始\n过一会儿再来看时间账本",
                        fontSize = 11.sp,
                        color = colors.textFaint,
                        lineHeight = 17.sp
                    )
                }
                slices.forEach { slice ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(slice.color))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            slice.name,
                            fontSize = 12.sp,
                            color = colors.textSecondary,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            if (slice.seconds in 1..59) "不足1分" else DateUtils.formatMinutes(slice.seconds / 60),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                            maxLines = 1,
                            softWrap = false
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "${(slice.seconds * 100.0 / totalSec).roundToInt()}%",
                            fontSize = 10.sp,
                            color = colors.textFaint,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.width(30.dp),
                            textAlign = TextAlign.End
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(colors.surfaceSoft)
                .padding(horizontal = 12.dp, vertical = 9.dp)
        ) {
            Text(
                if (ledger.sleepSeconds <= 0L) {
                    "今天已过的时间 = 应用使用 + 专注 + 闲置（没玩手机的时间），睡眠也一起算进来。在「作息」页按睡觉、起床闹钟记录后，睡眠会出现在这里～"
                } else {
                    "今天已过的时间 = 睡眠 + 应用使用 + 专注 + 闲置（没玩手机的时间），生活不只用手机来计量。"
                },
                fontSize = 11.sp,
                color = colors.textSecondary,
                lineHeight = 16.sp
            )
        }
    }
}

private data class TimeSlice(val name: String, val seconds: Long, val color: Color)

@Composable
private fun TrendChart(trend: List<DayTrend>, days: Int) {
    val colors = ZXTheme.colors
    if (trend.isEmpty()) {
        EmptyState("还没有趋势数据", "用几天知行，这里就会长出小柱子啦")
        return
    }
    val rawMax = trend.maxOf { maxOf(it.studyMinutes, it.entertainmentMinutes) }
    val maxMin = rawMax.coerceAtLeast(1L)

    Column {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            LegendDot(colors.mint, "学习")
            LegendDot(colors.peach, "娱乐")
            Spacer(Modifier.weight(1f))
            if (days > 7) {
                Text(
                    "${trend.first().date.take(5)} ~ ${trend.last().date.take(5)}",
                    fontSize = 10.sp,
                    color = colors.textFaint
                )
            } else if (rawMax > 0L) {
                Text("单日最高 $rawMax 分钟", fontSize = 11.sp, color = colors.textFaint)
            } else {
                Text("这 $days 天还没有记录", fontSize = 11.sp, color = colors.textFaint)
            }
        }
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Row(
            Modifier.fillMaxWidth().height(150.dp),
            horizontalArrangement = Arrangement.spacedBy(if (days > 7) 1.dp else 4.dp)
        ) {
            trend.forEachIndexed { index, day ->
                val barWidth = if (days > 7) 5.dp else 9.dp
                Column(
                    Modifier.weight(1f).fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    Box(Modifier.height(112.dp), contentAlignment = Alignment.BottomCenter) {
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Bar(day.studyMinutes, maxMin, colors.mint, colors.primary, barWidth)
                            Bar(day.entertainmentMinutes, maxMin, colors.peach, colors.pink, barWidth)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    val isToday = index == trend.lastIndex
                    Text(
                        // 7 天显示「MM-DD」；14 天列宽较窄，隔天显示「日」，避免日期被截断
                        if (days <= 7) day.date.takeLast(5)
                        else if (index % 2 == 0) day.date.takeLast(2)
                        else "",
                        fontSize = 9.sp,
                        color = if (isToday) colors.primary else colors.textFaint,
                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1
                    )
                }
            }
        }
        if (rawMax == 0L) {
            // 全空的时候给一句温柔的引导，避免看到一片空白
            Column(
                Modifier.padding(bottom = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("🌱", fontSize = 22.sp)
                Spacer(Modifier.height(4.dp))
                Text(
                    "完成任务或开启行为守护后，这里会长出小柱子",
                    fontSize = 11.sp,
                    color = colors.textFaint,
                    textAlign = TextAlign.Center
                )
            }
        }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(5.dp))
        Text(label, fontSize = 11.sp, color = ZXTheme.colors.textSecondary)
    }
}

@Composable
private fun Bar(minutes: Long, max: Long, color: Color, endColor: Color, width: Dp) {
    val ratio = (minutes.toFloat() / max).coerceIn(0f, 1f)
    val targetH = if (minutes > 0) (106 * ratio).dp.coerceAtLeast(5.dp) else 3.dp
    val h by animateDpAsState(targetValue = targetH, animationSpec = tween(500), label = "bar")
    Box(
        Modifier
            .width(width)
            .height(h)
            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 2.dp, bottomEnd = 2.dp))
            .background(
                if (minutes > 0) Brush.verticalGradient(listOf(endColor, color))
                else SolidColor(ZXTheme.colors.outline.copy(alpha = 0.55f))
            )
    )
}

@Composable
private fun AppRankRow(index: Int, rank: AppUsageRank, maxSeconds: Long) {
    val colors = ZXTheme.colors
    val tint = categoryColor(rank.category)
    val medalBg = when (index) {
        0 -> colors.yellowSoft
        1 -> colors.skySoft
        2 -> colors.peachSoft
        else -> colors.surfaceSoft
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(28.dp).clip(CircleShape).background(medalBg),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "${index + 1}",
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (index < 3) colors.textPrimary else colors.textFaint
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    rank.appName,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(Modifier.width(6.dp))
                TagChip("${categoryEmoji(rank.category)} ${rank.category}", tint, categorySoftColor(rank.category))
            }
            Spacer(Modifier.height(6.dp))
            CuteProgressBar(
                progress = (rank.seconds.toFloat() / maxSeconds.coerceAtLeast(1L)).coerceIn(0f, 1f),
                color = tint,
                height = 6.dp
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            DateUtils.formatSeconds(rank.seconds),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = colors.textSecondary
        )
    }
}

@Composable
private fun InterventionGrid(counts: Map<String, Int>) {
    val colors = ZXTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            EventTile("🔔", "提醒", counts["提醒"] ?: 0, colors.yellowSoft, Modifier.weight(1f))
            EventTile("⏰", "延后", counts["延后"] ?: 0, colors.lavenderSoft, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            EventTile("🙌", "放下手机", counts["放下"] ?: 0, colors.mintSoft, Modifier.weight(1f))
            EventTile("📚", "转学习", counts["转学习"] ?: 0, colors.skySoft, Modifier.weight(1f))
        }
    }
}

@Composable
private fun EventTile(emoji: String, label: String, count: Int, bg: Color, modifier: Modifier = Modifier) {
    val colors = ZXTheme.colors
    CuteCard(modifier = modifier, color = bg, bordered = false, contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            EmojiBadge(emoji, bg = colors.surface.copy(alpha = 0.72f), size = 36.dp, emojiSize = 16)
            Spacer(Modifier.width(10.dp))
            Column {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("$count", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = colors.textPrimary, lineHeight = 24.sp)
                    Spacer(Modifier.width(3.dp))
                    Text("次", fontSize = 11.sp, color = colors.textSecondary, modifier = Modifier.padding(bottom = 2.dp))
                }
                Text(label, fontSize = 11.sp, color = colors.textSecondary)
            }
        }
    }
}
