package com.swordfish.lemuroid.app.mobile.feature.game.console

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.swordfish.lemuroid.app.mobile.feature.look.ConsoleKind
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round

/** The four ways a book-style foldable can be held, each with its own hand-placed layout. */
enum class ConsolePosture {
    /** Folded, upright: screen on top, controls under the thumbs. */
    COVER,

    /** Folded, sideways: the classic handheld, screen between the controls. */
    CLASSIC,

    /** Unfolded, upright: the biggest picture. */
    OPEN,

    /** Unfolded, sideways: the hinge splits screen and controls, so it also works half-folded on a table. */
    CLAMSHELL,
}

/**
 * Every rectangle is in window pixels. [unit] is the design unit: the short side of the window is always
 * 369 units folded and 707 units unfolded, so the result does not depend on the display-size setting.
 */
data class ConsoleLayout(
    val posture: ConsolePosture,
    val unit: Float,
    val window: Size,
    val game: Rect,
    val lens: Rect,
    val dpad: Rect,
    val face: Rect,
    val left: Rect?,
    val right: Rect?,
    val select: Rect,
    val start: Rect,
    val menu: Rect,
    val rewind: Rect?,
    val fast: Rect,
    val speakers: List<Rect>,
    val hingeY: Float?,
    /** The touch screen, on consoles that have one. */
    val second: Rect? = null,
    /** Null when both screens share [lens]. */
    val secondLens: Rect? = null,
    val stick: Rect? = null,
    val leftTrigger: Rect? = null,
    val rightTrigger: Rect? = null,
    val fourButtons: Boolean = false,
) {
    val screens: List<Rect> get() = listOfNotNull(game, second)
    /** The pictures are rounded like the glass around them. */
    val screenCorner: Float get() = 12 * unit
    val lenses: List<Rect> get() = listOfNotNull(lens, secondLens)

    /** The strip of glass with the name and the power light. */
    val badge: Rect
        get() {
            val glass = secondLens ?: lens
            val above = if (posture == ConsolePosture.CLASSIC) game else screens.last()
            return Rect(above.left, above.bottom, above.right, glass.bottom)
        }

    companion object {
        private const val UNFOLDED_MIN_DP = 560f

        /** Whole multiples only, so that every console pixel is exactly the same size on screen. */
        private fun gameSize(
            screen: Size,
            availableWidth: Float,
            availableHeight: Float,
        ): Size {
            val exact = min(availableWidth / screen.width, availableHeight / screen.height)
            val scale = if (exact >= 1f) floor(exact) else max(exact, 0.1f)
            return Size(screen.width * scale, screen.height * scale)
        }

        /** Only the screens, for when a gamepad is connected. */
        fun screensOnly(
            kind: ConsoleKind,
            window: Size,
        ): List<Rect> {
            if (kind.screens.size > 1) return TwoScreenLayouts(kind, window).screensOnly()
            val size = gameSize(kind.screens.first(), window.width, window.height)
            return listOf(rect(round((window.width - size.width) / 2), round((window.height - size.height) / 2), size))
        }

        fun compute(
            kind: ConsoleKind,
            window: Size,
            density: Float,
            cutoutLeft: Float,
            cutoutTop: Float,
            cutoutRight: Float,
        ): ConsoleLayout {
            val shortSide = min(window.width, window.height)
            val unfolded = shortSide / density >= UNFOLDED_MIN_DP
            val upright = window.height >= window.width
            if (kind.screens.size > 1) {
                val layouts = TwoScreenLayouts(kind, window)
                return when {
                    unfolded && upright -> layouts.open()
                    unfolded -> layouts.clamshell(cutoutTop)
                    upright -> layouts.cover(cutoutTop)
                    else -> layouts.classic(cutoutLeft, cutoutRight)
                }
            }
            return when {
                unfolded && upright -> open(kind, window, cutoutTop)
                unfolded -> clamshell(kind, window, cutoutTop)
                upright -> cover(kind, window, cutoutTop)
                else -> classic(kind, window, cutoutLeft, cutoutRight)
            }
        }

        private fun cover(
            kind: ConsoleKind,
            window: Size,
            cutoutTop: Float,
        ): ConsoleLayout {
            val u = window.width / 369f
            val (w, h) = window
            val size = gameSize(kind.screens.first(), w, h * 0.5f)
            val top = round(max(18 * u, cutoutTop + 8 * u))
            val game = rect(round((w - size.width) / 2), top, size)
            val lens = Rect(0f, -40 * u, w, game.bottom + 34 * u)

            val bodyTop = lens.bottom
            val shoulderY = bodyTop + 18 * u
            val controlsTop = if (kind.hasShoulders) bodyTop + 62 * u else bodyTop + 16 * u
            val centerY = controlsTop + (h - controlsTop) * 0.40f
            val bottomY = h - 52 * u
            return ConsoleLayout(
                posture = ConsolePosture.COVER,
                unit = u,
                window = window,
                game = game,
                lens = lens,
                dpad = square(94 * u, centerY, 152 * u),
                face = square(w - 92 * u, centerY - 6 * u, 164 * u),
                left = Rect(16 * u, shoulderY, 124 * u, shoulderY + 46 * u).takeIf { kind.hasShoulders },
                right = Rect(w - 124 * u, shoulderY, w - 16 * u, shoulderY + 46 * u).takeIf { kind.hasShoulders },
                select = centered(w / 2 - 47 * u, centerY + 134 * u, 88 * u, 58 * u),
                start = centered(w / 2 + 47 * u, centerY + 134 * u, 88 * u, 58 * u),
                menu = square(46 * u, bottomY, 48 * u),
                rewind = square(102 * u, bottomY, 48 * u),
                fast = square(158 * u, bottomY, 48 * u),
                speakers = listOf(centered(w - 62 * u, h - 62 * u, 76 * u, 64 * u)),
                hingeY = null,
            )
        }

        private fun open(
            kind: ConsoleKind,
            window: Size,
            cutoutTop: Float,
        ): ConsoleLayout {
            val u = window.width / 707f
            val (w, h) = window
            val top = round(max(26 * u, cutoutTop + 6 * u))
            val size = gameSize(kind.screens.first(), w - 40 * u, h - top - 34 * u - 318 * u)
            val game = rect(round((w - size.width) / 2), top, size)
            val lens = Rect(game.left - 22 * u, 10 * u, game.right + 22 * u, game.bottom + 34 * u)

            val bodyTop = lens.bottom
            val shoulderY = bodyTop + 14 * u
            val controlsTop = if (kind.hasShoulders) shoulderY + 46 * u else shoulderY
            val centerY = controlsTop + (h - controlsTop) * 0.49f
            return ConsoleLayout(
                posture = ConsolePosture.OPEN,
                unit = u,
                window = window,
                game = game,
                lens = lens,
                dpad = square(128 * u, centerY, 180 * u),
                face = square(w - 128 * u, centerY - 4 * u, 192 * u),
                left = Rect(22 * u, shoulderY, 172 * u, shoulderY + 46 * u).takeIf { kind.hasShoulders },
                right = Rect(w - 172 * u, shoulderY, w - 22 * u, shoulderY + 46 * u).takeIf { kind.hasShoulders },
                select = centered(w / 2 - 58 * u, centerY + 48 * u, 98 * u, 62 * u),
                start = centered(w / 2 + 58 * u, centerY + 48 * u, 98 * u, 62 * u),
                menu = square(w / 2, centerY - 38 * u, 54 * u),
                rewind = square(w / 2 - 64 * u, centerY - 38 * u, 54 * u),
                fast = square(w / 2 + 64 * u, centerY - 38 * u, 54 * u),
                speakers = emptyList(),
                hingeY = null,
            )
        }

        private fun clamshell(
            kind: ConsoleKind,
            window: Size,
            cutoutTop: Float,
        ): ConsoleLayout {
            val u = window.height / 707f
            val (w, h) = window
            val hinge = round(h / 2)
            val top = round(max(13 * u, cutoutTop + 4 * u))
            val size = gameSize(kind.screens.first(), w - 56 * u, hinge - top - 32 * u)
            val game = rect(round((w - size.width) / 2), top, size)
            val lens = Rect(game.left - 24 * u, 4 * u, game.right + 24 * u, game.bottom + 24 * u)

            val shoulderY = hinge + 16 * u
            val controlsTop = if (kind.hasShoulders) shoulderY + 46 * u else shoulderY
            val centerY = controlsTop + (h - controlsTop) * 0.48f
            val speakerX = lens.left / 2
            return ConsoleLayout(
                posture = ConsolePosture.CLAMSHELL,
                unit = u,
                window = window,
                game = game,
                lens = lens,
                dpad = square(142 * u, centerY, 188 * u),
                face = square(w - 142 * u, centerY - 4 * u, 200 * u),
                left = Rect(22 * u, shoulderY, 190 * u, shoulderY + 46 * u).takeIf { kind.hasShoulders },
                right = Rect(w - 190 * u, shoulderY, w - 22 * u, shoulderY + 46 * u).takeIf { kind.hasShoulders },
                select = centered(w / 2 - 62 * u, centerY + 54 * u, 104 * u, 62 * u),
                start = centered(w / 2 + 62 * u, centerY + 54 * u, 104 * u, 62 * u),
                menu = square(w / 2, centerY - 36 * u, 54 * u),
                rewind = square(w / 2 - 70 * u, centerY - 36 * u, 54 * u),
                fast = square(w / 2 + 70 * u, centerY - 36 * u, 54 * u),
                speakers =
                    listOf(
                        centered(speakerX, hinge * 0.52f, 74 * u, 92 * u),
                        centered(w - speakerX, hinge * 0.52f, 74 * u, 92 * u),
                    ),
                hingeY = hinge,
            )
        }

        private fun classic(
            kind: ConsoleKind,
            window: Size,
            cutoutLeft: Float,
            cutoutRight: Float,
        ): ConsoleLayout {
            val u = window.height / 369f
            val (w, h) = window
            val size = gameSize(kind.screens.first(), w - 2 * 180 * u, h - 44 * u)
            val game = rect(round((w - size.width) / 2), round((h - size.height) / 2 - 6 * u), size)
            val lens = Rect(game.left - 24 * u, game.top - 13 * u, game.right + 24 * u, game.bottom + 25 * u)

            val leftX = (cutoutLeft + lens.left) / 2
            val rightX = (lens.right + w - cutoutRight) / 2
            val padSize = min(144 * u, lens.left - cutoutLeft - 12 * u)
            val faceSize = min(158 * u, w - cutoutRight - lens.right - 6 * u)
            val bottomY = h - 44 * u
            val shoulderHalf = min(76 * u, (lens.left - cutoutLeft) / 2 - 8 * u)
            return ConsoleLayout(
                posture = ConsolePosture.CLASSIC,
                unit = u,
                window = window,
                game = game,
                lens = lens,
                dpad = square(leftX, h * 0.505f, padSize),
                face = square(rightX, h * 0.49f, faceSize),
                left = Rect(leftX - shoulderHalf, 14 * u, leftX + shoulderHalf, 60 * u).takeIf { kind.hasShoulders },
                right = Rect(rightX - shoulderHalf, 14 * u, rightX + shoulderHalf, 60 * u).takeIf { kind.hasShoulders },
                select = centered(leftX - 28 * u, bottomY, 84 * u, 58 * u),
                menu = square(leftX + 46 * u, bottomY, 48 * u),
                rewind = square(rightX - 61 * u, bottomY, 42 * u),
                fast = square(rightX - 18 * u, bottomY, 42 * u),
                start = centered(rightX + 40 * u, bottomY, 72 * u, 58 * u),
                speakers = emptyList(),
                hingeY = null,
            )
        }

        private fun rect(
            left: Float,
            top: Float,
            size: Size,
        ) = Rect(Offset(left, top), size)

        private fun centered(
            x: Float,
            y: Float,
            width: Float,
            height: Float,
        ) = Rect(x - width / 2, y - height / 2, x + width / 2, y + height / 2)

        private fun square(
            x: Float,
            y: Float,
            size: Float,
        ) = centered(x, y, size, size)
    }
}
