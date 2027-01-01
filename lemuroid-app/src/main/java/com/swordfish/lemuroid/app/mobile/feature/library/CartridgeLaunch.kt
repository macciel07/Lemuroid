package com.swordfish.lemuroid.app.mobile.feature.library

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.swordfish.lemuroid.app.mobile.feature.game.console.ConsoleColors
import com.swordfish.lemuroid.app.mobile.feature.look.ConsoleKind
import com.swordfish.lemuroid.lib.library.db.entity.Game

private const val APPEAR = 0.32f
private const val DROP = 0.50f
private const val SEATED = 0.80f
private const val DURATION_MILLIS = 1250

/** The game becomes a cartridge and goes into the console. Tapping anywhere skips straight to the game. */
@Composable
fun CartridgeLaunch(
    game: Game,
    onFinished: () -> Unit,
) {
    val time = remember { Animatable(0f) }
    val finished = remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current

    fun finish() {
        if (!finished.value) {
            finished.value = true
            onFinished()
        }
    }

    LaunchedEffect(game.id) {
        time.animateTo(SEATED, tween((DURATION_MILLIS * SEATED).toInt(), easing = LinearEasing))
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        time.animateTo(1f, tween((DURATION_MILLIS * (1 - SEATED)).toInt(), easing = LinearEasing))
        finish()
    }

    BoxWithConstraints(
        modifier =
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = progress(time.value, 0f, 0.14f) }
                .background(Color(0xF20F0C1F))
                .clickable(remember { MutableInteractionSource() }, indication = null) { finish() },
    ) {
        val kind = ConsoleKind.of(game.systemId)
        val isCard = kind.screens.size > 1
        val isWide = kind == ConsoleKind.GBA
        val cartridgeWidth = min(maxWidth, maxHeight) * (if (isWide) 0.62f else 0.42f)
        val cartridgeHeight = cartridgeWidth * (if (isWide) 0.66f else if (isCard) 1.06f else 1.14f)
        val consoleHeight = maxHeight * 0.30f

        Cartridge(
            game = game,
            isCard = isCard,
            modifier =
                Modifier
                    .align(Alignment.TopCenter)
                    .size(cartridgeWidth, cartridgeHeight)
                    .graphicsLayer {
                        val appear = FastOutSlowInEasing.transform(progress(time.value, 0f, APPEAR))
                        val drop = progress(time.value, DROP, SEATED).let { it * it * it }
                        val hover = this@BoxWithConstraints.maxHeight.toPx() * 0.22f
                        val slot = (this@BoxWithConstraints.maxHeight - consoleHeight).toPx()
                        val seated = slot - size.height * 0.24f
                        translationY = hover + (1 - appear) * size.height * 0.35f + (seated - hover) * drop
                        val scale = 0.72f + 0.28f * appear
                        scaleX = scale
                        scaleY = scale
                        cameraDistance = 16f
                        rotationY = (1 - appear) * -70f
                        alpha = appear
                    },
        )

        // The console rises to meet the cartridge and swallows its lower half.
        Spacer(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(consoleHeight)
                .graphicsLayer {
                    val rise = FastOutSlowInEasing.transform(progress(time.value, 0.12f, DROP))
                    val bump = progress(time.value, SEATED - 0.02f, SEATED) - progress(time.value, SEATED, 0.92f)
                    translationY = (1 - rise) * size.height + bump * 7.dp.toPx()
                }.drawWithCache {
                    val body =
                        Brush.verticalGradient(
                            listOf(ConsoleColors.ShellLight, ConsoleColors.Shell, ConsoleColors.ShellDark),
                        )
                    val slotWidth = cartridgeWidth.toPx() * 1.1f
                    val slotHeight = 12.dp.toPx()
                    onDrawBehind {
                        drawRoundRect(
                            body,
                            size = Size(size.width, size.height * 1.3f),
                            cornerRadius = CornerRadius(34.dp.toPx()),
                        )
                        drawRoundRect(
                            Color.White.copy(alpha = 0.28f),
                            size = Size(size.width, size.height * 1.3f),
                            cornerRadius = CornerRadius(34.dp.toPx()),
                            style = Stroke(2.dp.toPx()),
                        )
                        drawRoundRect(
                            ConsoleColors.Engraved,
                            topLeft = Offset((size.width - slotWidth) / 2, 0f),
                            size = Size(slotWidth, slotHeight),
                            cornerRadius = CornerRadius(4.dp.toPx()),
                        )
                        val led = Offset(size.width / 2, size.height * 0.46f)
                        val lit = progress(time.value, SEATED, 0.88f)
                        drawCircle(ConsoleColors.LedOff, 5.dp.toPx(), led)
                        drawCircle(
                            Brush.radialGradient(
                                listOf(ConsoleColors.LedOn.copy(alpha = 0.6f * lit), Color.Transparent),
                                led,
                                34.dp.toPx(),
                            ),
                            34.dp.toPx(),
                            led,
                        )
                        drawCircle(ConsoleColors.LedOn.copy(alpha = lit), 5.dp.toPx(), led)
                    }
                },
        )

        // Lights out, the game takes over from black.
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = progress(time.value, 0.90f, 1f) }
                .background(Color.Black),
        )
    }
}

@Composable
private fun Cartridge(
    game: Game,
    isCard: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier.drawWithCache {
                val plastic = Brush.verticalGradient(listOf(Color(0xFF6E6985), Color(0xFF4A4660), Color(0xFF37334B)))
                val corner = CornerRadius(size.width * 0.05f)
                onDrawBehind {
                    drawRoundRect(plastic, cornerRadius = corner)
                    drawRoundRect(
                        Color.White.copy(alpha = 0.25f),
                        cornerRadius = corner,
                        style = Stroke(size.width * 0.006f),
                    )
                    // Grip ridges on both sides.
                    repeat(if (isCard) 0 else 6) { index ->
                        val y = size.height * (0.16f + index * 0.085f)
                        val ridge = Size(size.width * 0.045f, size.height * 0.035f)
                        for (x in listOf(size.width * 0.018f, size.width * 0.937f)) {
                            drawRoundRect(
                                Color.Black.copy(alpha = 0.38f),
                                Offset(x, y),
                                ridge,
                                CornerRadius(ridge.height / 2),
                            )
                        }
                    }
                }
            },
        contentAlignment = Alignment.TopCenter,
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            GameCover(
                game = game,
                corner = 6.dp,
                modifier =
                    Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = maxHeight * 0.11f)
                        .size(maxWidth * (if (isCard) 0.86f else 0.80f), maxHeight * 0.66f)
                        .clip(RoundedCornerShape(6.dp)),
            )
        }
    }
}

private fun progress(
    value: Float,
    from: Float,
    to: Float,
): Float = ((value - from) / (to - from)).coerceIn(0f, 1f)
