package com.swordfish.lemuroid.app.mobile.feature.game.console

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.em

/** What the little screen shows from power on until the game draws its first picture. */
@Composable
fun ConsoleBoot(
    layout: ConsoleLayout,
    visible: Boolean,
) {
    AnimatedVisibility(visible, enter = EnterTransition.None, exit = fadeOut(tween(450))) {
        val textMeasurer = rememberTextMeasurer()
        val time = remember { Animatable(0f) }
        LaunchedEffect(Unit) { time.animateTo(1f, tween(1100)) }

        Spacer(
            Modifier
                .fillMaxSize()
                .drawWithCache {
                    val game = layout.game
                    val word =
                        textMeasurer.measure(
                            "ÍNDIGO",
                            TextStyle(
                                fontSize = (game.width * 0.105f).toSp(),
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.2.em,
                            ),
                        )
                    val origin =
                        Offset(game.center.x - word.size.width / 2, game.center.y - word.size.height / 2)

                    onDrawBehind {
                        layout.screens.forEach { drawRect(Color.Black, it.topLeft, it.size) }
                        // A sweep of light uncovers the word from left to right.
                        val edge = word.size.width * (time.value * 1.5f)
                        val soft = word.size.width * 0.45f
                        drawText(
                            word,
                            brush =
                                Brush.horizontalGradient(
                                    0f to Color(0xFFBDB4FF),
                                    0.55f to Color(0xFF8076D6),
                                    0.85f to Color.White,
                                    1f to Color.Transparent,
                                    startX = edge - soft - word.size.width * 0.5f,
                                    endX = edge,
                                ),
                            topLeft = origin,
                        )
                    }
                },
        )
    }
}
