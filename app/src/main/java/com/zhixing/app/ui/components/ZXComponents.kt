package com.zhixing.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhixing.app.ui.theme.ZXTheme

// ============ 卡片 ============

@Composable
fun CuteCard(
    modifier: Modifier = Modifier,
    color: Color = ZXTheme.colors.surface,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    corner: Dp = 24.dp,
    bordered: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = ZXTheme.colors
    val shape = RoundedCornerShape(corner)
    val base = modifier
        .clip(shape)
        .background(color)
        .then(
            if (bordered && color == colors.surface) {
                Modifier.border(1.dp, colors.outline.copy(alpha = 0.75f), shape)
            } else Modifier
        )
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    Column(modifier = base.padding(contentPadding), content = content)
}

@Composable
fun SoftDivider(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(ZXTheme.colors.outline.copy(alpha = 0.7f)))
}

// ============ 按钮 ============

@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = ZXTheme.colors.primary,
    contentColor: Color = Color.White,
    enabled: Boolean = true,
    leading: String? = null,
    height: Dp = 52.dp,
    fontSize: Int = 15
) {
    Row(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(50))
            .background(if (enabled) color else color.copy(alpha = 0.38f))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leading != null) {
            Text(leading, fontSize = (fontSize + 1).sp)
            Spacer(Modifier.width(6.dp))
        }
        Text(text, color = contentColor, fontWeight = FontWeight.Bold, fontSize = fontSize.sp, maxLines = 1)
    }
}

@Composable
fun SoftButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = ZXTheme.colors.primary,
    enabled: Boolean = true,
    leading: String? = null,
    height: Dp = 52.dp,
    fontSize: Int = 14,
    bg: Color = color.copy(alpha = if (ZXTheme.colors.isDark) 0.22f else 0.14f)
) {
    Row(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(50))
            .background(if (enabled) bg else bg.copy(alpha = 0.05f))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leading != null) {
            Text(leading, fontSize = (fontSize + 1).sp)
            Spacer(Modifier.width(5.dp))
        }
        Text(
            text,
            color = if (enabled) color else ZXTheme.colors.textFaint,
            fontWeight = FontWeight.SemiBold,
            fontSize = fontSize.sp,
            maxLines = 1
        )
    }
}

@Composable
fun IconCircleButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    bg: Color = ZXTheme.colors.surface,
    tint: Color = ZXTheme.colors.textSecondary,
    size: Dp = 40.dp,
    iconSize: Dp = 20.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(bg)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(iconSize))
    }
}

// ============ 文本 / 标题 ============

@Composable
fun ScreenHeader(
    title: String,
    subtitle: String? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null
) {
    val colors = ZXTheme.colors
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
            if (subtitle != null) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
            }
        }
        if (trailing != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                content = trailing
            )
        }
    }
}

@Composable
fun BackHeader(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    trailing: (@Composable RowScope.() -> Unit)? = null
) {
    val colors = ZXTheme.colors
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconCircleButton(
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "返回",
            onClick = onBack,
            bg = colors.surface,
            tint = colors.textPrimary,
            size = 40.dp
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, maxLines = 1)
            }
        }
        if (trailing != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                content = trailing
            )
        }
    }
}

@Composable
fun SectionTitle(
    title: String,
    emoji: String? = null,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    val colors = ZXTheme.colors
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (emoji != null) {
            Text(emoji, fontSize = 16.sp)
            Spacer(Modifier.width(6.dp))
        }
        Text(
            title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
            fontWeight = FontWeight.ExtraBold
        )
        if (trailing != null) trailing()
    }
}

@Composable
fun EmojiBadge(
    emoji: String,
    bg: Color = ZXTheme.colors.surfaceSoft,
    size: Dp = 40.dp,
    emojiSize: Int = 18
) {
    Box(
        modifier = Modifier.size(size).clip(CircleShape).background(bg),
        contentAlignment = Alignment.Center
    ) {
        Text(emoji, fontSize = emojiSize.sp, lineHeight = (emojiSize + 2).sp)
    }
}

@Composable
fun TagChip(
    text: String,
    textColor: Color,
    bg: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .padding(horizontal = 9.dp, vertical = 3.dp)
    ) {
        Text(
            text,
            fontSize = 11.sp,
            lineHeight = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = textColor,
            maxLines = 1
        )
    }
}

// ============ 进度 / 控件 ============

@Composable
fun CuteProgressBar(
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier,
    track: Color = color.copy(alpha = 0.16f),
    height: Dp = 10.dp,
    endColor: Color? = null
) {
    val target = progress.coerceIn(0f, 1f)
    val animated by animateFloatAsState(targetValue = target, animationSpec = tween(500), label = "progress")
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(50))
            .background(track)
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(animated)
                .clip(RoundedCornerShape(50))
                .background(Brush.horizontalGradient(listOf(color, endColor ?: color)))
        )
    }
}

@Composable
fun CuteSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true
) {
    val c = ZXTheme.colors
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color.White,
            checkedTrackColor = c.primary,
            checkedBorderColor = c.primary,
            uncheckedThumbColor = Color.White,
            uncheckedTrackColor = c.outline,
            uncheckedBorderColor = c.outline
        )
    )
}

@Composable
fun StepperRow(
    label: String,
    value: Int,
    onChange: (Int) -> Unit,
    min: Int,
    max: Int,
    step: Int = 1,
    emoji: String? = null,
    valueText: String? = null,
    modifier: Modifier = Modifier
) {
    val colors = ZXTheme.colors
    Row(
        modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (emoji != null) {
            Text(emoji, fontSize = 16.sp)
            Spacer(Modifier.width(8.dp))
        }
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
        Row(verticalAlignment = Alignment.CenterVertically) {
            StepperButton("−", enabled = value > min) { onChange((value - step).coerceIn(min, max)) }
            Text(
                valueText ?: "$value",
                modifier = Modifier.widthIn(min = 48.dp).padding(horizontal = 4.dp),
                textAlign = TextAlign.Center,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = colors.textPrimary,
                maxLines = 1
            )
            StepperButton("+", enabled = value < max) { onChange((value + step).coerceIn(min, max)) }
        }
    }
}

@Composable
fun StepperButton(symbol: String, enabled: Boolean, onClick: () -> Unit) {
    val colors = ZXTheme.colors
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(if (enabled) colors.primarySoft else colors.surfaceSoft)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            symbol,
            fontSize = 18.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.Bold,
            color = if (enabled) colors.primary else colors.textFaint
        )
    }
}

@Composable
fun <T> SegmentedToggle(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ZXTheme.colors
    Row(
        modifier
            .clip(RoundedCornerShape(50))
            .background(colors.surfaceSoft)
            .padding(3.dp)
    ) {
        options.forEach { (value, label) ->
            val active = value == selected
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (active) colors.surface else Color.Transparent)
                    .clickable { onSelect(value) }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    label,
                    fontSize = 12.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    color = if (active) colors.primary else colors.textSecondary
                )
            }
        }
    }
}

/** 夜晚渐变背景：闹钟响铃页与睡眠锁页共用，点缀几颗小星星。 */
@Composable
fun NightBackdrop(modifier: Modifier = Modifier, content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit) {
    Box(
        modifier.background(
            Brush.verticalGradient(
                listOf(Color(0xFF232A5C), Color(0xFF3B3577), Color(0xFF11142B))
            )
        )
    ) {
        androidx.compose.foundation.Canvas(Modifier.matchParentSize()) {
            val stars = listOf(
                Offset(0.12f, 0.10f) to 0.006f, Offset(0.82f, 0.07f) to 0.008f,
                Offset(0.28f, 0.22f) to 0.004f, Offset(0.90f, 0.30f) to 0.005f,
                Offset(0.08f, 0.42f) to 0.004f, Offset(0.72f, 0.17f) to 0.003f,
                Offset(0.55f, 0.05f) to 0.004f, Offset(0.94f, 0.52f) to 0.003f,
                Offset(0.15f, 0.68f) to 0.005f, Offset(0.86f, 0.78f) to 0.004f,
                Offset(0.35f, 0.88f) to 0.004f, Offset(0.65f, 0.94f) to 0.005f
            )
            stars.forEach { (pos, r) ->
                drawCircle(
                    color = Color.White.copy(alpha = 0.55f),
                    radius = size.minDimension * r,
                    center = Offset(size.width * pos.x, size.height * pos.y)
                )
            }
            drawCircle(
                color = Color(0xFF9BA0FF).copy(alpha = 0.16f),
                radius = size.width * 0.42f,
                center = Offset(size.width * 0.86f, size.height * 0.12f)
            )
            drawCircle(
                color = Color(0xFFFFC46B).copy(alpha = 0.10f),
                radius = size.width * 0.36f,
                center = Offset(size.width * 0.10f, size.height * 0.86f)
            )
        }
        content()
    }
}

// ============ 空状态 / 浮层提示 ============

@Composable
fun EmptyState(
    title: String,
    hint: String? = null,
    modifier: Modifier = Modifier,
    mood: MascotMood = MascotMood.HAPPY,
    showMascot: Boolean = true
) {
    val colors = ZXTheme.colors
    Column(
        modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = if (showMascot) 18.dp else 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (showMascot) {
            Mascot(modifier = Modifier.size(78.dp), mood = mood)
            Spacer(Modifier.height(10.dp))
        }
        Text(title, style = MaterialTheme.typography.titleSmall, color = colors.textSecondary, textAlign = TextAlign.Center)
        if (hint != null) {
            Spacer(Modifier.height(4.dp))
            Text(hint, style = MaterialTheme.typography.bodySmall, color = colors.textFaint, textAlign = TextAlign.Center)
        }
    }
}

@Composable
fun ToastPill(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0xE620343A))
            .padding(horizontal = 18.dp, vertical = 10.dp)
    ) {
        Text(text, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
    }
}

// ============ 分类配色 / 图标 ============

fun categoryEmoji(category: String): String = when (category) {
    "学习" -> "📖"
    "工作" -> "💼"
    "健康" -> "🏃"
    "生活" -> "🌿"
    "娱乐" -> "🎮"
    "游戏" -> "🕹️"
    "社交" -> "💬"
    else -> "✨"
}

@Composable
fun categoryColor(category: String): Color {
    val c = ZXTheme.colors
    return when (category) {
        "学习" -> c.mint
        "工作" -> c.sky
        "健康" -> c.lavender
        "生活" -> c.peach
        "娱乐" -> c.peach
        "游戏" -> c.pink
        "社交" -> c.sky
        else -> c.textFaint
    }
}

@Composable
fun categorySoftColor(category: String): Color {
    val c = ZXTheme.colors
    return when (category) {
        "学习" -> c.mintSoft
        "工作" -> c.skySoft
        "健康" -> c.lavenderSoft
        "生活" -> c.peachSoft
        "娱乐" -> c.peachSoft
        "游戏" -> c.pinkSoft
        "社交" -> c.skySoft
        else -> c.surfaceSoft
    }
}

// ============ 输入框统一配色 ============

@Composable
fun zxTextFieldColors(): TextFieldColors {
    val c = ZXTheme.colors
    return OutlinedTextFieldDefaults.colors(
        focusedTextColor = c.textPrimary,
        unfocusedTextColor = c.textPrimary,
        focusedContainerColor = c.surfaceSoft,
        unfocusedContainerColor = c.surfaceSoft,
        disabledContainerColor = c.surfaceSoft,
        cursorColor = c.primary,
        focusedBorderColor = c.primary,
        unfocusedBorderColor = c.outline,
        focusedLabelColor = c.primary,
        unfocusedLabelColor = c.textFaint,
        focusedPlaceholderColor = c.textFaint,
        unfocusedPlaceholderColor = c.textFaint
    )
}

/** 底部弹层顶部的小横条。 */
@Composable
fun SheetHandle() {
    Box(
        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .width(40.dp)
                .height(5.dp)
                .clip(RoundedCornerShape(50))
                .background(ZXTheme.colors.outline)
        )
    }
}

/** 可点击的分类/选项小胶囊；在有固定宽度（weight）的行内传入 center = true 让文字居中。 */
@Composable
fun SelectChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    color: Color = ZXTheme.colors.primary,
    soft: Color = ZXTheme.colors.primarySoft,
    modifier: Modifier = Modifier,
    center: Boolean = false
) {
    val bg by animateColorAsState(if (selected) color else soft, label = "chipBg")
    val fg by animateColorAsState(if (selected) Color.White else ZXTheme.colors.textSecondary, label = "chipFg")
    Box(
        modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = if (center) 6.dp else 13.dp, vertical = 7.dp),
        contentAlignment = if (center) Alignment.Center else Alignment.CenterStart
    ) {
        Text(
            text,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = fg,
            maxLines = 1,
            textAlign = if (center) TextAlign.Center else TextAlign.Start
        )
    }
}
