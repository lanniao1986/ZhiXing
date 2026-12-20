package com.zhixing.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate

enum class MascotMood { HAPPY, CHEER, SLEEPY }

/**
 * 「小知」——知行的奶油团子吉祥物。
 * 纯 Canvas 绘制：奶油色团子 + 头顶小芽 + 腮红 + 表情（开心 / 欢呼 / 困困）。
 */
@Composable
fun Mascot(
    modifier: Modifier = Modifier,
    mood: MascotMood = MascotMood.HAPPY,
    bob: Boolean = true
) {
    val transition = rememberInfiniteTransition(label = "mascot")
    val breath by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breath"
    )

    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f

        // 地面小影子
        drawOval(
            color = Color(0x223A4A4F),
            topLeft = Offset(w * 0.22f, h * 0.905f),
            size = Size(w * 0.56f, h * 0.07f)
        )
        val lift = if (bob) -h * 0.018f * breath else 0f

        // 小脚
        drawOval(
            color = Color(0xFFFFE7C4),
            topLeft = Offset(w * 0.23f, h * 0.79f + lift),
            size = Size(w * 0.17f, h * 0.095f)
        )
        drawOval(
            color = Color(0xFFFFE7C4),
            topLeft = Offset(w * 0.60f, h * 0.79f + lift),
            size = Size(w * 0.17f, h * 0.095f)
        )

        // 奶油团子身体
        val bodyTop = h * 0.15f + lift
        val bodyHeight = h * 0.73f
        drawOval(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFFFFFEF9), Color(0xFFFFEFD8)),
                startY = bodyTop,
                endY = bodyTop + bodyHeight
            ),
            topLeft = Offset(w * 0.13f, bodyTop),
            size = Size(w * 0.74f, bodyHeight)
        )

        // 头顶小芽
        val sprout = Offset(cx, bodyTop + h * 0.045f)
        val leaf = Color(0xFF4CC9A8)
        rotate(degrees = -30f, pivot = sprout) {
            drawOval(
                color = leaf,
                topLeft = Offset(sprout.x - w * 0.115f, sprout.y - h * 0.12f),
                size = Size(w * 0.11f, h * 0.14f)
            )
        }
        rotate(degrees = 26f, pivot = sprout) {
            drawOval(
                color = Color(0xFF72DDC0),
                topLeft = Offset(sprout.x + w * 0.005f, sprout.y - h * 0.105f),
                size = Size(w * 0.10f, h * 0.125f)
            )
        }
        drawLine(
            color = leaf,
            start = Offset(cx, bodyTop + h * 0.06f),
            end = Offset(cx, bodyTop - h * 0.02f),
            strokeWidth = w * 0.024f,
            cap = StrokeCap.Round
        )

        // 腮红
        val blushTop = bodyTop + bodyHeight * 0.58f
        drawOval(
            color = Color(0x66FFA8BA),
            topLeft = Offset(w * 0.20f, blushTop),
            size = Size(w * 0.15f, h * 0.07f)
        )
        drawOval(
            color = Color(0x66FFA8BA),
            topLeft = Offset(w * 0.65f, blushTop),
            size = Size(w * 0.15f, h * 0.07f)
        )

        // 眼睛
        val eyeY = bodyTop + bodyHeight * 0.45f
        val eyeL = Offset(w * 0.37f, eyeY)
        val eyeR = Offset(w * 0.63f, eyeY)
        val ink = Color(0xFF33454A)
        when (mood) {
            MascotMood.SLEEPY -> {
                drawArc(ink, 20f, 140f, false, Offset(eyeL.x - w * 0.06f, eyeL.y - h * 0.04f), Size(w * 0.12f, h * 0.09f), style = Stroke(w * 0.028f, cap = StrokeCap.Round))
                drawArc(ink, 20f, 140f, false, Offset(eyeR.x - w * 0.06f, eyeR.y - h * 0.04f), Size(w * 0.12f, h * 0.09f), style = Stroke(w * 0.028f, cap = StrokeCap.Round))
            }
            MascotMood.CHEER -> {
                drawArc(ink, 200f, 140f, false, Offset(eyeL.x - w * 0.06f, eyeL.y - h * 0.045f), Size(w * 0.12f, h * 0.095f), style = Stroke(w * 0.03f, cap = StrokeCap.Round))
                drawArc(ink, 200f, 140f, false, Offset(eyeR.x - w * 0.06f, eyeR.y - h * 0.045f), Size(w * 0.12f, h * 0.095f), style = Stroke(w * 0.03f, cap = StrokeCap.Round))
            }
            MascotMood.HAPPY -> {
                drawCircle(ink, w * 0.043f, eyeL)
                drawCircle(ink, w * 0.043f, eyeR)
                drawCircle(Color.White, w * 0.015f, Offset(eyeL.x + w * 0.015f, eyeL.y - h * 0.016f))
                drawCircle(Color.White, w * 0.015f, Offset(eyeR.x + w * 0.015f, eyeR.y - h * 0.016f))
            }
        }

        // 嘴巴
        val mouthY = eyeY + h * 0.115f
        when (mood) {
            MascotMood.CHEER -> drawArc(ink, 10f, 160f, false, Offset(cx - w * 0.08f, mouthY - h * 0.05f), Size(w * 0.16f, h * 0.11f), style = Stroke(w * 0.028f, cap = StrokeCap.Round))
            MascotMood.SLEEPY -> drawCircle(ink, w * 0.024f, Offset(cx, mouthY))
            MascotMood.HAPPY -> drawArc(ink, 20f, 140f, false, Offset(cx - w * 0.065f, mouthY - h * 0.04f), Size(w * 0.13f, h * 0.08f), style = Stroke(w * 0.028f, cap = StrokeCap.Round))
        }
    }
}
