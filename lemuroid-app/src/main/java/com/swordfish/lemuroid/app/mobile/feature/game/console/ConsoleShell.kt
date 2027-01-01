package com.swordfish.lemuroid.app.mobile.feature.game.console

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.em
import com.swordfish.lemuroid.app.mobile.feature.look.Look

/** The colors of the console the player chose. Reading them while drawing is enough to follow a change. */
object ConsoleColors {
    val ShellLight get() = Look.shell.light
    val Shell get() = Look.shell.shell
    val ShellDark get() = Look.shell.dark
    val Engraved get() = Look.shell.engraved
    val Groove get() = Look.shell.groove
    val Highlight get() = Look.shell.highlight
    val Label get() = Look.shell.label
    val KeyLight get() = Look.shell.keyLight
    val Key get() = Look.shell.key
    val KeyDark get() = Look.shell.keyDark
    val KeyText get() = Look.shell.keyText
    val FaceLight get() = Look.shell.faceLight
    val Face get() = Look.shell.face
    val FaceDark get() = Look.shell.faceDark
    val FaceText get() = Look.shell.faceText

    /** Text on top of the shell itself. */
    val OnShell get() = if (Look.shell.shell.luminance() > 0.4f) Color(0xFF23232E) else Color.White

    val Lens = Color(0xFF14121C)
    val LensEdge = Color(0xFF2B2838)
    val LensText = Color(0xFF8E88B8)
    val LedOn = Color(0xFF6BF28A)
    val LedFast = Color(0xFFFFB84D)
    val LedRewind = Color(0xFF6CC8FF)
    val LedOff = Color(0xFF4A2530)
}

/** The plastic body: everything that never changes while playing. It leaves a hole where the game shows through. */
@Composable
fun ConsoleShell(layout: ConsoleLayout) {
    val textMeasurer = rememberTextMeasurer()
    val brand = remember { "ÍNDIGO" }

    Spacer(
        modifier =
            Modifier
                .fillMaxSize()
                .drawWithCache {
                    val u = layout.unit
                    val brandText =
                        textMeasurer.measure(
                            text = brand,
                            style =
                                TextStyle(
                                    color = ConsoleColors.LensText,
                                    fontSize = (11 * u).toSp(),
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.42.em,
                                ),
                        )
                    val body =
                        Brush.verticalGradient(
                            0f to ConsoleColors.ShellLight,
                            0.45f to ConsoleColors.Shell,
                            1f to ConsoleColors.ShellDark,
                        )
                    val sheen =
                        Brush.radialGradient(
                            colors = listOf(Color.White.copy(alpha = 0.16f), Color.Transparent),
                            center = Offset(size.width * 0.12f, layout.dpad.top),
                            radius = size.maxDimension * 0.55f,
                        )
                    val wide = CornerRadius(if (layout.posture == ConsolePosture.COVER) 34 * u else 44 * u)
                    val corner = CornerRadius(26 * u)
                    val bottomCorner = if (layout.second == null) wide else corner
                    val lensPaths =
                        layout.lenses.map { lens ->
                            Path().apply { addRoundRect(RoundRect(lens, corner, corner, bottomCorner, bottomCorner)) }
                        }

                    // Everything is drawn around the screens, the game shows through what is left open.
                    val solid =
                        Path().apply {
                            fillType = PathFillType.EvenOdd
                            addRect(Rect(Offset.Zero, size))
                            layout.screens.forEach { addRoundRect(RoundRect(it, CornerRadius(layout.screenCorner))) }
                        }

                    onDrawBehind {
                        clipPath(solid) {
                            drawRect(body)
                            drawRect(sheen)
                            layout.hingeY?.let { drawHinge(it, u) }
                            drawControlSeats(layout)
                            layout.speakers.forEach { drawSpeaker(it, u) }
                            lensPaths.forEachIndexed { index, path -> drawLens(layout.lenses[index], path, u) }
                            layout.screens.forEach { screen ->
                                val frame = screen.inflate(1.5f * u)
                                val round = CornerRadius(layout.screenCorner + 1.5f * u)
                                drawRoundRect(Color.Black, frame.topLeft, frame.size, round)
                            }
                            drawText(
                                textLayoutResult = brandText,
                                topLeft =
                                    layout.badge.center - Offset(brandText.size.width / 2f, brandText.size.height / 2f),
                            )
                        }
                        // Clipping can leave steps on a curve, this thin line covers them.
                        layout.screens.forEach {
                            drawRoundRect(
                                Color.Black,
                                it.topLeft,
                                it.size,
                                CornerRadius(layout.screenCorner),
                                style = Stroke(1.2f * u),
                            )
                        }
                    }
                },
    )
}

private fun DrawScope.drawLens(
    lens: Rect,
    lensPath: Path,
    u: Float,
) {
    // Light catches the lower lip of the recess, shadow falls on the upper one.
    drawPath(lensPath, ConsoleColors.Highlight.copy(alpha = 0.55f), style = Stroke(4 * u))
    drawPath(lensPath, ConsoleColors.Lens)
    drawPath(lensPath, ConsoleColors.LensEdge, style = Stroke(1.5f * u))
    clipPath(lensPath) {
        val glare =
            Path().apply {
                moveTo(lens.left + lens.width * 0.62f, lens.top)
                lineTo(lens.left + lens.width * 0.86f, lens.top)
                lineTo(lens.left + lens.width * 0.58f, lens.bottom)
                lineTo(lens.left + lens.width * 0.34f, lens.bottom)
                close()
            }
        drawPath(glare, Color.White.copy(alpha = 0.035f))
    }
}

private fun DrawScope.drawHinge(
    y: Float,
    u: Float,
) {
    drawRect(
        Brush.verticalGradient(
            0f to Color.Transparent,
            0.42f to ConsoleColors.Engraved.copy(alpha = 0.55f),
            0.5f to ConsoleColors.Engraved,
            0.58f to ConsoleColors.Highlight.copy(alpha = 0.35f),
            1f to Color.Transparent,
            startY = y - 9 * u,
            endY = y + 9 * u,
        ),
        Offset(0f, y - 9 * u),
        Size(size.width, 18 * u),
    )
}

private fun DrawScope.drawControlSeats(layout: ConsoleLayout) {
    val u = layout.unit

    // Shallow dish around the directional pad.
    // With more controls around there is no room for the seats to spill over their own area.
    drawDish(layout.dpad, if (layout.fourButtons) 0f else 5 * u)
    layout.stick?.let { drawDish(it, 0f) }

    if (layout.fourButtons) {
        drawDish(layout.face, 0f)
        return
    }

    // One slanted seat shared by the two main buttons.
    val seatWidth = layout.face.width + 8 * u
    val seatHeight = layout.face.width / 2 + 10 * u
    rotate(-30f, layout.face.center) {
        drawRoundRect(
            Brush.verticalGradient(
                listOf(ConsoleColors.Groove.copy(alpha = 0.55f), ConsoleColors.ShellLight.copy(alpha = 0.30f)),
                layout.face.center.y - seatHeight / 2,
                layout.face.center.y + seatHeight / 2,
            ),
            Offset(layout.face.center.x - seatWidth / 2, layout.face.center.y - seatHeight / 2),
            Size(seatWidth, seatHeight),
            CornerRadius(seatHeight / 2),
        )
    }
}

private fun DrawScope.drawDish(
    area: Rect,
    margin: Float,
) {
    val radius = area.width / 2 + margin
    drawCircle(
        Brush.verticalGradient(
            listOf(ConsoleColors.Groove.copy(alpha = 0.55f), ConsoleColors.ShellLight.copy(alpha = 0.30f)),
            area.center.y - radius,
            area.center.y + radius,
        ),
        radius,
        area.center,
    )
}

private fun DrawScope.drawSpeaker(
    area: Rect,
    u: Float,
) {
    val slots = 6
    val gap = area.width / slots
    rotate(-18f, area.center) {
        repeat(slots) { index ->
            val x = area.left + gap * (index + 0.5f)
            val size = Size(5 * u, area.height)
            drawRoundRect(
                ConsoleColors.Highlight.copy(alpha = 0.35f),
                Offset(x - size.width / 2 + u, area.top + u),
                size,
                CornerRadius(size.width),
            )
            drawRoundRect(
                ConsoleColors.Engraved,
                Offset(x - size.width / 2, area.top),
                size,
                CornerRadius(size.width),
            )
        }
    }
}
