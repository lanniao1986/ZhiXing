package com.zhixing.app.ui.growth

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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.zhixing.app.core.common.DateUtils
import com.zhixing.app.core.model.Achievement
import com.zhixing.app.core.model.DailyReview
import com.zhixing.app.core.model.RewardRecord
import com.zhixing.app.data.repository.GrowthSnapshot
import com.zhixing.app.ui.components.CuteCard
import com.zhixing.app.ui.components.CuteProgressBar
import com.zhixing.app.ui.components.EmojiBadge
import com.zhixing.app.ui.components.EmptyState
import com.zhixing.app.ui.components.Mascot
import com.zhixing.app.ui.components.MascotMood
import com.zhixing.app.ui.components.PillButton
import com.zhixing.app.ui.components.ScreenHeader
import com.zhixing.app.ui.components.SectionTitle
import com.zhixing.app.ui.components.SoftDivider
import com.zhixing.app.ui.components.TagChip
import com.zhixing.app.ui.components.zxTextFieldColors
import com.zhixing.app.ui.theme.ZXTheme

private data class LevelInfo(val title: String, val emoji: String, val floor: Int)

private val LEVELS = listOf(
    LevelInfo("新芽", "🌱", 0),
    LevelInfo("小树苗", "🌿", 50),
    LevelInfo("小树", "🌳", 150),
    LevelInfo("小森林", "🌲", 300)
)

private val RATING_FACES = listOf("😞", "😕", "😐", "🙂", "🤩")
private val RATING_LABELS = listOf("有点糟", "一般般", "还行", "不错", "超棒")

@Composable
fun GrowthScreen(vm: GrowthViewModel = hiltViewModel()) {
    val state by vm.uiState.collectAsState()
    val colors = ZXTheme.colors

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(colors.background),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item { ScreenHeader("成长花园", "每一点坚持，都在悄悄发芽") }

        // 等级与积分主卡
        item { GrowthHeroCard(state.snapshot) }

        // 成就徽章
        item {
            SectionTitle(
                title = "成就徽章",
                emoji = "🏅",
                trailing = {
                    val unlocked = state.snapshot.achievements.count { it.unlocked }
                    TagChip("$unlocked/${state.snapshot.achievements.size}", colors.primary, colors.primarySoft)
                }
            )
        }
        itemsIndexed(state.snapshot.achievements.chunked(2)) { rowIndex, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEachIndexed { colIndex, ach ->
                    AchievementCard(
                        ach = ach,
                        soft = achievementSoft(rowIndex * 2 + colIndex),
                        modifier = Modifier.weight(1f)
                    )
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }

        // 每日复盘
        item {
            SectionTitle(
                title = "每日复盘",
                emoji = "🌤️",
                trailing = {
                    if (state.todayReview != null) {
                        TagChip("今日已复盘 ✓", colors.primary, colors.primarySoft)
                    }
                }
            )
        }
        item {
            CuteCard {
                ReviewCard(
                    existing = state.todayReview,
                    justSaved = state.justSaved,
                    onSave = { vm.saveReview(it) }
                )
            }
        }

        // 积分流水
        item { SectionTitle("积分流水", emoji = "✨") }
        if (state.rewards.isEmpty()) {
            item { EmptyState("还没有积分记录", "完成任务或写复盘，就能收获第一颗小星星") }
        } else {
            item {
                CuteCard {
                    val list = state.rewards.take(10)
                    list.forEachIndexed { index, reward ->
                        RewardRow(reward)
                        if (index < list.size - 1) SoftDivider(Modifier.padding(vertical = 8.dp))
                    }
                }
            }
        }

        // 历史复盘
        item { SectionTitle("历史复盘", emoji = "📚") }
        if (state.reviews.isEmpty()) {
            item {
                Text(
                    "还没有历史复盘，从今天开始记录吧～",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textFaint,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        } else {
            items(state.reviews.take(6), key = { it.id }) { review -> ReviewHistoryCard(review) }
        }
    }
}

@Composable
private fun achievementSoft(index: Int): Color {
    val c = ZXTheme.colors
    val list = listOf(c.mintSoft, c.peachSoft, c.yellowSoft, c.lavenderSoft, c.pinkSoft, c.skySoft)
    return list[index % list.size]
}

@Composable
private fun GrowthHeroCard(snapshot: GrowthSnapshot) {
    val current = LEVELS.lastOrNull { snapshot.points >= it.floor } ?: LEVELS.first()
    val next = LEVELS.firstOrNull { it.floor > snapshot.points }
    val progress = if (next != null) {
        (snapshot.points - current.floor).toFloat() / (next.floor - current.floor)
    } else 1f

    // 主卡始终是浅色粉彩渐变，文字固定用深色墨色，避免深色主题下对比度不足
    val ink = Color(0xFF20343A)
    val inkSoft = Color(0xFF5F7378)

    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(listOf(Color(0xFFFFF0B5), Color(0xFFCDF3E3))))
    ) {
        Canvas(Modifier.matchParentSize()) {
            drawCircle(Color.White.copy(alpha = 0.35f), radius = size.width * 0.22f, center = Offset(size.width * 0.92f, size.height * 0.12f))
            drawCircle(Color.White.copy(alpha = 0.25f), radius = size.width * 0.14f, center = Offset(size.width * 0.05f, size.height * 0.92f))
        }
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("成长积分", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = inkSoft)
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            "${snapshot.points}",
                            fontSize = 38.sp,
                            lineHeight = 42.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = ink
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("分", fontSize = 14.sp, color = inkSoft, modifier = Modifier.padding(bottom = 6.dp))
                    }
                    Spacer(Modifier.height(4.dp))
                    TagChip("${current.emoji} ${current.title}", ink, Color.White.copy(alpha = 0.72f))
                }
                Box(
                    Modifier.size(98.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.38f)),
                    contentAlignment = Alignment.Center
                ) {
                    Mascot(Modifier.size(84.dp), mood = MascotMood.CHEER)
                }
            }
            Spacer(Modifier.height(14.dp))
            CuteProgressBar(
                progress = progress,
                color = Color(0xFF2FB39F),
                track = Color.White.copy(alpha = 0.62f),
                height = 9.dp
            )
            Spacer(Modifier.height(6.dp))
            Text(
                if (next != null) "距离「${next.emoji} ${next.title}」还差 ${next.floor - snapshot.points} 分"
                else "已经满级小森林啦，真厉害！",
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = inkSoft
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HeroMini("完成任务", "${snapshot.completedTasks}", Modifier.weight(1f))
                HeroMini("专注分钟", "${snapshot.focusMinutes}", Modifier.weight(1f))
                HeroMini("复盘天数", "${snapshot.reviewCount}", Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun HeroMini(label: String, value: String, modifier: Modifier = Modifier) {
    val ink = Color(0xFF20343A)
    val inkSoft = Color(0xFF5F7378)
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.55f))
            .padding(vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = ink)
        Text(label, fontSize = 10.sp, color = inkSoft)
    }
}

@Composable
private fun AchievementCard(ach: Achievement, soft: Color, modifier: Modifier = Modifier) {
    val colors = ZXTheme.colors
    CuteCard(
        modifier = modifier,
        color = if (ach.unlocked) soft else colors.surface,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            EmojiBadge(
                emoji = if (ach.unlocked) ach.icon else "🔒",
                bg = if (ach.unlocked) colors.surface.copy(alpha = 0.72f) else colors.surfaceSoft,
                size = 40.dp,
                emojiSize = 18
            )
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    ach.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (ach.unlocked) colors.textPrimary else colors.textFaint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    if (ach.unlocked) "已点亮 ✨" else "未点亮",
                    fontSize = 10.sp,
                    color = if (ach.unlocked) colors.primary else colors.textFaint
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            ach.description,
            style = MaterialTheme.typography.bodySmall,
            color = if (ach.unlocked) colors.textSecondary else colors.textFaint,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(6.dp))
        Text(
            ach.progress,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = if (ach.unlocked) colors.primary else colors.textFaint
        )
    }
}

@Composable
private fun ReviewCard(existing: DailyReview?, justSaved: Boolean, onSave: (DailyReview) -> Unit) {
    val colors = ZXTheme.colors
    val key = existing?.id to existing?.createdAt
    var achievement by remember(key) { mutableStateOf(existing?.achievement ?: "") }
    var waste by remember(key) { mutableStateOf(existing?.timeWaste ?: "") }
    var improvement by remember(key) { mutableStateOf(existing?.improvement ?: "") }
    var priority by remember(key) { mutableStateOf(existing?.tomorrowPriority ?: "") }
    var rating by remember(key) {
        mutableIntStateOf(existing?.overallRating?.takeIf { it in 1..5 } ?: 3)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ReviewField("🌟", "今天最有成就感的一件事", achievement, "哪怕只是好好吃了一顿饭", { achievement = it })
        ReviewField("🌀", "今天浪费时间最多的地方", waste, "比如：刷短视频停不下来", { waste = it })
        ReviewField("💡", "明天想改进的一点", improvement, "只改一点点就好", { improvement = it })
        ReviewField("🎯", "明天最重要的一件事", priority, "明天醒来第一件想完成的事", { priority = it })

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("🌈", fontSize = 13.sp)
                Spacer(Modifier.width(5.dp))
                Text("给今天的状态打个分", style = MaterialTheme.typography.labelLarge, color = colors.textSecondary)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                RATING_FACES.forEachIndexed { index, face ->
                    val selected = rating == index + 1
                    Box(
                        Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(if (selected) colors.yellowSoft else colors.surfaceSoft)
                            .border(if (selected) 1.5.dp else 0.dp, if (selected) colors.yellow else Color.Transparent, CircleShape)
                            .clickable { rating = index + 1 },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(face, fontSize = if (selected) 24.sp else 20.sp)
                    }
                }
            }
            Text(
                "${rating} 分 · ${RATING_LABELS[rating - 1]}",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = colors.yellow
            )
        }

        if (justSaved) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.primarySoft)
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("已保存，+5 积分 🌟", color = colors.primary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }

        PillButton(
            text = if (existing != null) "更新今日复盘" else "保存今日复盘",
            onClick = {
                onSave(
                    DailyReview(
                        id = existing?.id ?: 0,
                        planDate = DateUtils.today(),
                        achievement = achievement.trim(),
                        timeWaste = waste.trim(),
                        improvement = improvement.trim(),
                        tomorrowPriority = priority.trim(),
                        overallRating = rating,
                        createdAt = existing?.createdAt ?: System.currentTimeMillis()
                    )
                )
            },
            modifier = Modifier.fillMaxWidth(),
            height = 50.dp,
            leading = "💾"
        )
    }
}

@Composable
private fun ReviewField(
    emoji: String,
    label: String,
    value: String,
    placeholder: String,
    onChange: (String) -> Unit
) {
    val colors = ZXTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(emoji, fontSize = 13.sp)
            Spacer(Modifier.width(5.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = colors.textSecondary)
        }
        OutlinedTextField(
            value = value,
            onValueChange = onChange,
            placeholder = { Text(placeholder, fontSize = 13.sp) },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = zxTextFieldColors(),
            maxLines = 2
        )
    }
}

@Composable
private fun RewardRow(reward: RewardRecord) {
    val colors = ZXTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        EmojiBadge("⭐", colors.yellowSoft, 32.dp, 14)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(reward.title, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(DateUtils.timeOf(reward.createdAt), style = MaterialTheme.typography.bodySmall, color = colors.textFaint)
        }
        Text("+${reward.points}", color = colors.yellow, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
    }
}

@Composable
private fun ReviewHistoryCard(review: DailyReview) {
    val colors = ZXTheme.colors
    val face = RATING_FACES[(review.overallRating.coerceIn(1, 5)) - 1]
    CuteCard(contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(review.planDate, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary, modifier = Modifier.weight(1f))
            Text("$face ${review.overallRating}/5", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.yellow)
        }
        if (review.achievement.isNotBlank()) {
            Text("🌟 ${review.achievement}", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
        }
        if (review.improvement.isNotBlank()) {
            Text("💡 ${review.improvement}", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp))
        }
        if (review.tomorrowPriority.isNotBlank()) {
            Text("🎯 ${review.tomorrowPriority}", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp))
        }
    }
}
