package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.AssistantMode
import com.example.model.VerityMood
import com.example.ui.theme.MoodAngryCrimson
import com.example.ui.theme.MoodAnnoyedAmber
import com.example.ui.theme.MoodFriendlyCyan
import com.example.ui.theme.MoodHappyEmerald
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.SimpleAiIndigo

fun moodAccentColor(mode: AssistantMode, mood: VerityMood): Color {
    if (mode == AssistantMode.SIMPLE_AI) return SimpleAiIndigo
    return when (mood) {
        VerityMood.HAPPY -> MoodHappyEmerald
        VerityMood.FRIENDLY -> MoodFriendlyCyan
        VerityMood.ANNOYED -> MoodAnnoyedAmber
        VerityMood.ANGRY -> MoodAngryCrimson
    }
}

@Composable
fun VerityFaceAvatar(
    mode: AssistantMode,
    mood: VerityMood,
    isThinking: Boolean,
    isListening: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    contentDesc: String = "Verity mood avatar"
) {
    val accent by animateColorAsState(
        targetValue = moodAccentColor(mode, mood),
        animationSpec = tween(durationMillis = 300),
        label = "avatarAccent"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "avatarPulse")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (isListening || isThinking) 550 else 1600,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    val jitter by infiniteTransition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 110, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "angryJitter"
    )

    val activeJitter = if (mode == AssistantMode.VERITY && mood == VerityMood.ANGRY) {
        jitter * 1.6f
    } else {
        0f
    }

    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = contentDesc }
    ) {
        val w = this.size.width
        val h = this.size.height
        val corner = w * 0.22f

        // Outer ambient glow ring
        drawRoundRect(
            color = accent.copy(alpha = if (isListening) 0.35f * pulse else 0.18f * pulse),
            topLeft = Offset(0f, 0f),
            size = Size(w, h),
            cornerRadius = CornerRadius(corner, corner)
        )

        val inset = w * 0.08f
        val headSize = w - inset * 2f
        val headCorner = headSize * 0.20f

        // Blocky voxel head surface
        drawRoundRect(
            color = ObsidianElevated,
            topLeft = Offset(inset + activeJitter, inset),
            size = Size(headSize, headSize),
            cornerRadius = CornerRadius(headCorner, headCorner)
        )
        drawRoundRect(
            color = accent.copy(alpha = 0.85f),
            topLeft = Offset(inset + activeJitter, inset),
            size = Size(headSize, headSize),
            cornerRadius = CornerRadius(headCorner, headCorner),
            style = Stroke(width = w * 0.045f)
        )

        if (mode == AssistantMode.SIMPLE_AI) {
            // Clean professional AI core: calm balanced diamond + steady horizontal bars
            val cx = w / 2f
            val cy = h / 2f
            val r = headSize * 0.24f
            drawCircle(
                color = accent.copy(alpha = 0.22f),
                radius = r * 1.35f,
                center = Offset(cx, cy)
            )
            drawRoundRect(
                color = accent,
                topLeft = Offset(cx - r * 0.85f, cy - r * 0.85f),
                size = Size(r * 1.7f, r * 1.7f),
                cornerRadius = CornerRadius(r * 0.35f, r * 0.35f)
            )
            drawCircle(
                color = ObsidianBg,
                radius = r * 0.35f,
                center = Offset(cx, cy)
            )
            return@Canvas
        }

        // Voxel Minecraft-inspired pixel grid (8x8 virtual coordinates inside head)
        val unit = headSize / 8f
        val ox = inset + activeJitter
        val oy = inset

        fun drawPixel(col: Float, row: Float, cols: Float = 1f, rows: Float = 1f, color: Color = accent) {
            drawRect(
                color = color,
                topLeft = Offset(ox + col * unit, oy + row * unit),
                size = Size(cols * unit, rows * unit)
            )
        }

        when (mood) {
            VerityMood.HAPPY -> {
                // Bright happy voxel eyes + smile
                drawPixel(1.5f, 2.2f, 1.5f, 1.6f)
                drawPixel(5.0f, 2.2f, 1.5f, 1.6f)
                // Eye sparkle
                drawPixel(1.7f, 2.4f, 0.5f, 0.5f, Color.White)
                drawPixel(5.2f, 2.4f, 0.5f, 0.5f, Color.White)
                // Cheerful pixel smile
                drawPixel(2.0f, 5.2f, 0.8f, 0.7f)
                drawPixel(2.8f, 5.7f, 2.4f, 0.7f)
                drawPixel(5.2f, 5.2f, 0.8f, 0.7f)
            }
            VerityMood.FRIENDLY -> {
                // Calm attentive square eyes + neutral gentle line
                drawPixel(1.6f, 2.5f, 1.4f, 1.4f)
                drawPixel(5.0f, 2.5f, 1.4f, 1.4f)
                drawPixel(2.5f, 5.5f, 3.0f, 0.65f)
            }
            VerityMood.ANNOYED -> {
                // Narrowed eyes with flat brow + tilted mouth
                drawPixel(1.4f, 2.4f, 1.8f, 0.45f)
                drawPixel(4.8f, 2.4f, 1.8f, 0.45f)
                drawPixel(1.6f, 3.0f, 1.4f, 0.9f)
                drawPixel(5.0f, 3.0f, 1.4f, 0.9f)
                drawPixel(2.4f, 5.6f, 1.6f, 0.6f)
                drawPixel(4.0f, 5.3f, 1.6f, 0.6f)
            }
            VerityMood.ANGRY -> {
                // Fierce slanted crimson brows + glowing sharp eyes + jagged frown
                drawPixel(1.3f, 1.9f, 1.0f, 0.55f)
                drawPixel(2.3f, 2.3f, 0.9f, 0.55f)
                drawPixel(5.7f, 1.9f, 1.0f, 0.55f)
                drawPixel(4.8f, 2.3f, 0.9f, 0.55f)

                drawPixel(1.6f, 3.0f, 1.4f, 1.2f)
                drawPixel(5.0f, 3.0f, 1.4f, 1.2f)
                drawPixel(2.0f, 3.3f, 0.5f, 0.5f, Color.White)
                drawPixel(5.4f, 3.3f, 0.5f, 0.5f, Color.White)

                // Jagged frown
                drawPixel(1.8f, 5.8f, 0.9f, 0.65f)
                drawPixel(2.7f, 5.2f, 2.6f, 0.65f)
                drawPixel(5.3f, 5.8f, 0.9f, 0.65f)
            }
        }
    }
}
