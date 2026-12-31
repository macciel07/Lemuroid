package com.swordfish.lemuroid.app.mobile.feature.game.console

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import com.swordfish.libretrodroid.session.LibretroDroidSession

private const val EDGE = 1f
private const val RELEASED = -10f

/** The lower screen of a two-screen console. Follows one finger or pen, whatever the thumbs are doing meanwhile. */
@Composable
fun TouchScreen(
    area: Rect,
    window: Size,
) {
    Spacer(
        Modifier
            .place(area)
            .pointerInput(area, window) {
                fun send(position: Offset) {
                    // Sliding off the edge keeps drawing along it, like a stylus against the frame.
                    val x = area.left + position.x.coerceIn(EDGE, area.width - EDGE)
                    val y = area.top + position.y.coerceIn(EDGE, area.height - EDGE)
                    LibretroDroidSession.sendTouchEvent(x / window.width * 2 - 1, y / window.height * 2 - 1)
                }

                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    try {
                        send(down.position)
                        while (true) {
                            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            send(change.position)
                        }
                    } finally {
                        LibretroDroidSession.sendTouchEvent(RELEASED, RELEASED)
                    }
                }
            },
    )
}
