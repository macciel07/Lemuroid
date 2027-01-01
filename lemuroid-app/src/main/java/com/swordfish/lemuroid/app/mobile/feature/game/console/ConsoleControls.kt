package com.swordfish.lemuroid.app.mobile.feature.game.console

import android.view.KeyEvent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.em
import com.swordfish.lemuroid.R
import com.swordfish.touchinput.radial.layouts.shared.ComposeTouchLayouts
import gg.padkit.PadKitScope
import gg.padkit.controls.ControlAnalog
import gg.padkit.controls.ControlButton
import gg.padkit.controls.ControlCross
import gg.padkit.controls.ControlFaceButtons
import gg.padkit.ids.Id
import kotlinx.collections.immutable.persistentListOf
import kotlin.math.roundToInt

private val KEY_A = Id.Key(KeyEvent.KEYCODE_BUTTON_A)
private val KEY_B = Id.Key(KeyEvent.KEYCODE_BUTTON_B)

/** Not a console button: held down, it runs the game backwards. */
val KEY_REWIND = Id.Key(KeyEvent.KEYCODE_MEDIA_REWIND)

private val KEY_X = Id.Key(KeyEvent.KEYCODE_BUTTON_X)
private val KEY_Y = Id.Key(KeyEvent.KEYCODE_BUTTON_Y)
private val FACE_KEYS = persistentListOf(KEY_A, KEY_B)
private val FOUR_KEYS = persistentListOf(KEY_A, KEY_B, KEY_Y, KEY_X)
private val FACE_LABELS = mapOf(KEY_A to "A", KEY_B to "B", KEY_X to "X", KEY_Y to "Y")

@Composable
fun PadKitScope.ConsoleControls(
    layout: ConsoleLayout,
    fastForward: Boolean,
    onMenu: () -> Unit,
    onFastForward: () -> Unit,
) {
    val u = layout.unit

    ControlCross(
        modifier = Modifier.place(layout.dpad),
        id = Id.DiscreteDirection(ComposeTouchLayouts.MOTION_SOURCE_DPAD),
        background = {},
        foreground = { DirectionalPad(it, u) },
    )
    ControlFaceButtons(
        modifier = Modifier.place(layout.face),
        rotationInDegrees = if (layout.fourButtons) 0f else -30f,
        ids = if (layout.fourButtons) FOUR_KEYS else FACE_KEYS,
        background = {},
        foreground = { id, pressed -> RoundKey(pressed, u, FACE_LABELS.getValue(id)) },
        foregroundComposite = { Spacer(Modifier.fillMaxSize()) },
    )
    layout.stick?.let { area ->
        ControlAnalog(
            modifier = Modifier.place(area),
            id = Id.ContinuousDirection(ComposeTouchLayouts.MOTION_SOURCE_LEFT_STICK),
            background = {},
            foreground = { StickCap(it, u) },
        )
    }
    layout.leftTrigger?.let { area ->
        ControlButton(
            modifier = Modifier.place(area),
            id = Id.Key(KeyEvent.KEYCODE_BUTTON_L2),
            background = {},
            foreground = { ShoulderKey(it, u, "ZL", isLeft = null) },
        )
    }
    layout.rightTrigger?.let { area ->
        ControlButton(
            modifier = Modifier.place(area),
            id = Id.Key(KeyEvent.KEYCODE_BUTTON_R2),
            background = {},
            foreground = { ShoulderKey(it, u, "ZR", isLeft = null) },
        )
    }
    layout.left?.let { area ->
        ControlButton(
            modifier = Modifier.place(area),
            id = Id.Key(KeyEvent.KEYCODE_BUTTON_L1),
            background = {},
            foreground = { ShoulderKey(it, u, "L", isLeft = true) },
        )
    }
    layout.right?.let { area ->
        ControlButton(
            modifier = Modifier.place(area),
            id = Id.Key(KeyEvent.KEYCODE_BUTTON_R1),
            background = {},
            foreground = { ShoulderKey(it, u, "R", isLeft = false) },
        )
    }
    ControlButton(
        modifier = Modifier.place(layout.select),
        id = Id.Key(KeyEvent.KEYCODE_BUTTON_SELECT),
        background = {},
        foreground = { SmallKey(it, u, "SELECT") },
    )
    ControlButton(
        modifier = Modifier.place(layout.start),
        id = Id.Key(KeyEvent.KEYCODE_BUTTON_START),
        background = {},
        foreground = { SmallKey(it, u, "START") },
    )
    SystemKey(layout.menu, u, Icons.Default.Menu, stringResource(R.string.game_menu_title), active = false, onClick = onMenu)
    layout.rewind?.let { area ->
        ControlButton(
            modifier = Modifier.place(area),
            id = KEY_REWIND,
            background = {},
            foreground = { RewindKey(it, u) },
        )
    }
    SystemKey(layout.fast, u, Icons.Default.FastForward, stringResource(R.string.game_menu_fast_forward), active = fastForward, onClick = onFastForward)
}

@Composable
fun ConsoleLed(
    layout: ConsoleLayout,
    color: Color,
) {
    val u = layout.unit
    val y = layout.badge.center.y
    val x = layout.badge.left + 24 * u
    Spacer(
        Modifier
            .fillMaxSize()
            .drawBehind {
                drawCircle(
                    Brush.radialGradient(listOf(color.copy(alpha = 0.55f), Color.Transparent), Offset(x, y), 12 * u),
                    12 * u,
                    Offset(x, y),
                )
                drawCircle(color, 3.6f * u, Offset(x, y))
                drawCircle(Color.White.copy(alpha = 0.6f), 1.1f * u, Offset(x - u, y - u))
            },
    )
}

@Composable
private fun DirectionalPad(
    direction: State<Offset>,
    u: Float,
) {
    Spacer(
        Modifier
            .fillMaxSize()
            .drawWithCache {
                val inset = 6 * u
                val arm = size.width * 0.33f
                val area = Rect(inset, inset, size.width - inset, size.height - inset)
                val corner = CornerRadius(8 * u)
                val horizontal =
                    Path().apply {
                        addRoundRect(
                            RoundRect(
                                Rect(area.left, area.center.y - arm / 2, area.right, area.center.y + arm / 2),
                                corner,
                            ),
                        )
                    }
                val vertical =
                    Path().apply {
                        addRoundRect(
                            RoundRect(
                                Rect(area.center.x - arm / 2, area.top, area.center.x + arm / 2, area.bottom),
                                corner,
                            ),
                        )
                    }
                val cross = Path.combine(PathOperation.Union, horizontal, vertical)
                val fill =
                    Brush.verticalGradient(
                        listOf(ConsoleColors.KeyLight, ConsoleColors.Key, ConsoleColors.KeyDark),
                        area.top,
                        area.bottom,
                    )

                onDrawBehind {
                    val current = direction.value
                    // PadKit reports up as positive.
                    val tilt = if (current.isSpecified) Offset(current.x, -current.y) else Offset.Zero

                    translate(0f, 5 * u) { drawPath(cross, ConsoleColors.Engraved.copy(alpha = 0.75f)) }
                    translate(tilt.x * 1.5f * u, tilt.y * 1.5f * u) {
                        drawPath(cross, fill)
                        drawPath(cross, Color.White.copy(alpha = 0.5f), style = Stroke(1.2f * u))
                        drawArrows(area, arm, u)
                        drawCircle(
                            Brush.verticalGradient(
                                listOf(ConsoleColors.KeyDark, ConsoleColors.KeyLight),
                                area.center.y - arm * 0.32f,
                                area.center.y + arm * 0.32f,
                            ),
                            arm * 0.32f,
                            area.center,
                        )
                        if (tilt != Offset.Zero) {
                            clipPath(cross) {
                                drawCircle(
                                    Brush.radialGradient(
                                        listOf(ConsoleColors.Engraved.copy(alpha = 0.55f), Color.Transparent),
                                        area.center + tilt * (area.width * 0.42f),
                                        area.width * 0.42f,
                                    ),
                                    area.width * 0.42f,
                                    area.center + tilt * (area.width * 0.42f),
                                )
                            }
                        }
                    }
                }
            },
    )
}

private fun DrawScope.drawArrows(
    area: Rect,
    arm: Float,
    u: Float,
) {
    val reach = area.width / 2 - arm * 0.42f
    val half = 6 * u
    for ((dx, dy) in listOf(0f to -1f, 0f to 1f, -1f to 0f, 1f to 0f)) {
        val tip = area.center + Offset(dx, dy) * (reach + half * 0.6f)
        val base = area.center + Offset(dx, dy) * (reach - half * 0.6f)
        val side = Offset(-dy, dx) * half
        val arrow =
            Path().apply {
                moveTo(tip.x, tip.y)
                lineTo(base.x + side.x, base.y + side.y)
                lineTo(base.x - side.x, base.y - side.y)
                close()
            }
        drawPath(arrow, ConsoleColors.KeyText.copy(alpha = 0.55f))
    }
}

@Composable
private fun RoundKey(
    pressed: State<Boolean>,
    u: Float,
    label: String,
) {
    val textMeasurer = rememberTextMeasurer()
    Spacer(
        Modifier
            .fillMaxSize()
            .drawWithCache {
                val radius = size.minDimension / 2 - 5 * u
                val text =
                    textMeasurer.measure(
                        label,
                        TextStyle(
                            color = ConsoleColors.FaceText,
                            fontSize = (radius * 0.78f).toSp(),
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                val up =
                    Brush.verticalGradient(
                        listOf(ConsoleColors.FaceLight, ConsoleColors.Face, ConsoleColors.FaceDark),
                        center(size).y - radius,
                        center(size).y + radius,
                    )
                val down =
                    Brush.verticalGradient(
                        listOf(ConsoleColors.FaceDark, ConsoleColors.Face),
                        center(size).y - radius,
                        center(size).y + radius,
                    )

                onDrawBehind {
                    val sunk = if (pressed.value) 3 * u else 0f
                    drawCircle(ConsoleColors.Engraved.copy(alpha = 0.8f), radius, center + Offset(0f, 5 * u))
                    translate(0f, sunk) {
                        drawCircle(if (pressed.value) down else up, radius)
                        drawCircle(Color.White.copy(alpha = 0.55f), radius - u, style = Stroke(1.2f * u))
                        drawText(
                            text,
                            topLeft = Offset(center.x - text.size.width / 2, center.y - text.size.height / 2),
                        )
                    }
                }
            },
    )
}

/** The cap of the circle pad: a rim, a shallow bowl and the finger in the middle. */
@Composable
private fun StickCap(
    pressed: State<Boolean>,
    u: Float,
) {
    Spacer(
        Modifier
            .fillMaxSize()
            .drawWithCache {
                val radius = size.minDimension / 2 - 3 * u
                val middle = center(size)

                fun shade(
                    first: Color,
                    second: Color,
                    reach: Float,
                ) = Brush.verticalGradient(listOf(first, second), middle.y - reach, middle.y + reach)

                val rim = shade(ConsoleColors.KeyLight, ConsoleColors.KeyDark, radius)
                val bowl = shade(ConsoleColors.KeyDark, ConsoleColors.KeyLight, radius * 0.72f)

                onDrawBehind {
                    drawCircle(ConsoleColors.Engraved.copy(alpha = 0.8f), radius, center + Offset(0f, 5 * u))
                    translate(0f, if (pressed.value) 2 * u else 0f) {
                        drawCircle(rim, radius)
                        drawCircle(Color.White.copy(alpha = 0.5f), radius - u, style = Stroke(1.2f * u))
                        drawCircle(bowl, radius * 0.72f)
                        if (pressed.value) drawCircle(ConsoleColors.Engraved.copy(alpha = 0.14f), radius)
                    }
                }
            },
    )
}

@Composable
private fun ShoulderKey(
    pressed: State<Boolean>,
    u: Float,
    label: String,
    isLeft: Boolean?,
) {
    val textMeasurer = rememberTextMeasurer()
    Spacer(
        Modifier
            .fillMaxSize()
            .drawWithCache {
                val outer = CornerRadius(size.height * 0.5f)
                val inner = CornerRadius(10 * u)
                val shape =
                    Path().apply {
                        val bounds = Rect(0f, 0f, size.width, size.height - 5 * u)
                        addRoundRect(
                            when (isLeft) {
                                true -> RoundRect(bounds, outer, inner, inner, inner)
                                false -> RoundRect(bounds, inner, outer, inner, inner)
                                null -> RoundRect(bounds, inner)
                            },
                        )
                    }
                val text =
                    textMeasurer.measure(
                        label,
                        TextStyle(
                            color = ConsoleColors.KeyText,
                            fontSize = ((if (label.length > 1) 15 else 20) * u).toSp(),
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                val fill = Brush.verticalGradient(listOf(ConsoleColors.KeyLight, ConsoleColors.Key, ConsoleColors.KeyDark))

                onDrawBehind {
                    translate(0f, 5 * u) { drawPath(shape, ConsoleColors.Engraved.copy(alpha = 0.75f)) }
                    translate(0f, if (pressed.value) 3.5f * u else 0f) {
                        drawPath(shape, fill)
                        if (pressed.value) drawPath(shape, ConsoleColors.Engraved.copy(alpha = 0.22f))
                        drawPath(shape, Color.White.copy(alpha = 0.5f), style = Stroke(1.2f * u))
                        drawText(
                            text,
                            topLeft =
                                Offset(
                                    (size.width - text.size.width) / 2,
                                    (size.height - 5 * u - text.size.height) / 2,
                                ),
                        )
                    }
                }
            },
    )
}

/** The touch target is much larger than the drawn pill. */
@Composable
private fun SmallKey(
    pressed: State<Boolean>,
    u: Float,
    label: String,
) {
    val textMeasurer = rememberTextMeasurer()
    Spacer(
        Modifier
            .fillMaxSize()
            .drawWithCache {
                val pill = Size(size.width * 0.68f, 18 * u)
                val topLeft = Offset((size.width - pill.width) / 2, size.height / 2 - pill.height)
                val corner = CornerRadius(pill.height / 2)
                val text =
                    textMeasurer.measure(
                        label,
                        TextStyle(
                            color = ConsoleColors.Label,
                            fontSize = (9.5f * u).toSp(),
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.12.em,
                        ),
                    )

                onDrawBehind {
                    val sunk = if (pressed.value) 2 * u else 0f
                    drawRoundRect(
                        ConsoleColors.Engraved.copy(alpha = 0.8f),
                        topLeft + Offset(0f, 3 * u),
                        pill,
                        corner,
                    )
                    drawRoundRect(
                        if (pressed.value) ConsoleColors.KeyDark else ConsoleColors.Key,
                        topLeft + Offset(0f, sunk),
                        pill,
                        corner,
                    )
                    drawRoundRect(
                        Color.White.copy(alpha = 0.45f),
                        topLeft + Offset(0f, sunk),
                        pill,
                        corner,
                        style = Stroke(u),
                    )
                    drawText(text, topLeft = Offset((size.width - text.size.width) / 2, size.height / 2 + 7 * u))
                }
            },
    )
}

@Composable
private fun RewindKey(
    pressed: State<Boolean>,
    u: Float,
) {
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .drawBehind { drawSystemKey(pressed.value, u) },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Default.FastRewind,
            contentDescription = stringResource(R.string.console_rewind),
            modifier = Modifier.fillMaxSize(0.44f),
            tint = if (pressed.value) ConsoleColors.LedRewind else ConsoleColors.Highlight,
        )
    }
}

private fun DrawScope.drawSystemKey(
    pressed: Boolean,
    u: Float,
) {
    val radius = size.minDimension / 2 - 4 * u
    drawCircle(ConsoleColors.Highlight.copy(alpha = 0.4f), radius, center + Offset(0f, 1.5f * u))
    drawCircle(if (pressed) ConsoleColors.Engraved else ConsoleColors.Groove, radius)
}

@Composable
private fun SystemKey(
    area: Rect,
    u: Float,
    icon: ImageVector,
    description: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    val iconSize = with(LocalDensity.current) { (area.width * 0.44f).toDp() }

    Box(
        modifier =
            Modifier
                .place(area)
                .clickable(interactionSource, indication = null) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onClick()
                }.drawBehind { drawSystemKey(pressed, u) },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            modifier = Modifier.size(iconSize),
            tint = if (active) ConsoleColors.LedFast else ConsoleColors.Highlight,
        )
    }
}

@Composable
internal fun Modifier.place(area: Rect): Modifier {
    val density = LocalDensity.current
    return this
        .absoluteOffset { IntOffset(area.left.roundToInt(), area.top.roundToInt()) }
        .size(with(density) { area.width.toDp() }, with(density) { area.height.toDp() })
}

private fun center(size: Size) = Offset(size.width / 2, size.height / 2)
