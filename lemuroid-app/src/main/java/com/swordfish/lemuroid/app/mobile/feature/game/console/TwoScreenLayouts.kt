package com.swordfish.lemuroid.app.mobile.feature.game.console

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.swordfish.lemuroid.app.mobile.feature.look.ConsoleKind
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round

/** The same four postures as [ConsoleLayout], for consoles with a touch screen below the main one. */
internal class TwoScreenLayouts(
    private val kind: ConsoleKind,
    private val window: Size,
) {
    private val w = window.width
    private val h = window.height
    private val top = kind.screens[0]
    private val bottom = kind.screens[1]

    private fun fit(
        screen: Size,
        availableWidth: Float,
        availableHeight: Float,
        wholePixels: Boolean = kind.wholePixels,
    ): Size {
        val exact = max(min(availableWidth / screen.width, availableHeight / screen.height), 0.1f)
        val scale = if (wholePixels && exact >= 1f) floor(exact) else exact
        return Size(round(screen.width * scale), round(screen.height * scale))
    }

    private fun placed(
        centerX: Float,
        y: Float,
        size: Size,
    ) = Rect(Offset(round(centerX - size.width / 2), round(y)), size)

    /** Folded, upright. Both screens on top, everything else for the thumbs. */
    fun cover(cutoutTop: Float): ConsoleLayout {
        val u = w / 369f
        val firstY = max(18 * u, cutoutTop + 8 * u)
        val screenHeight = (h - firstY - 14 * u - 24 * u - 380 * u) / 2
        val first = placed(w / 2, firstY, fit(top, w - 6 * u, screenHeight))
        val second = placed(w / 2, first.bottom + 14 * u, fit(bottom, w - 6 * u, screenHeight))
        val lens = Rect(0f, -40 * u, w, second.bottom + 24 * u)

        val body = lens.bottom
        val shoulderY = body + 12 * u
        val keysY = h - 42 * u
        return if (kind.hasStick) {
            base(ConsolePosture.COVER, u, first, second, lens).copy(
                stick = square(84 * u, body + 126 * u, 132 * u),
                dpad = square(84 * u, body + 254 * u, 112 * u),
                face = square(w - 90 * u, body + 142 * u, 158 * u),
                left = Rect(14 * u, shoulderY, 98 * u, shoulderY + 42 * u),
                leftTrigger = Rect(104 * u, shoulderY, 158 * u, shoulderY + 42 * u),
                right = Rect(w - 98 * u, shoulderY, w - 14 * u, shoulderY + 42 * u),
                rightTrigger = Rect(w - 158 * u, shoulderY, w - 104 * u, shoulderY + 42 * u),
                select = centered(w - 134 * u, body + 262 * u, 80 * u, 58 * u),
                start = centered(w - 50 * u, body + 262 * u, 80 * u, 58 * u),
                menu = square(46 * u, keysY, 46 * u),
                fast = square(102 * u, keysY, 46 * u),
            )
        } else {
            base(ConsolePosture.COVER, u, first, second, lens).copy(
                dpad = square(92 * u, body + 142 * u, 150 * u),
                face = square(w - 90 * u, body + 142 * u, 158 * u),
                left = Rect(16 * u, shoulderY, 124 * u, shoulderY + 42 * u),
                right = Rect(w - 124 * u, shoulderY, w - 16 * u, shoulderY + 42 * u),
                select = centered(w / 2 - 47 * u, body + 262 * u, 88 * u, 58 * u),
                start = centered(w / 2 + 47 * u, body + 262 * u, 88 * u, 58 * u),
                menu = square(46 * u, keysY, 46 * u),
                rewind = square(102 * u, keysY, 46 * u),
                fast = square(158 * u, keysY, 46 * u),
            )
        }
    }

    /** Unfolded, upright. */
    fun open(): ConsoleLayout = if (kind.hasStick) openWithStick() else openWithoutStick()

    /** A big main screen. The smaller touch screen leaves both sides to the thumbs, down to the lower corners. */
    private fun openWithStick(): ConsoleLayout {
        val u = w / 707f
        val first = placed(w / 2, 22 * u, fit(top, w - 116 * u, h * 0.43f))
        val secondHeight = h - first.bottom - 18 * u - 20 * u - 140 * u
        val second = placed(w / 2, first.bottom + 18 * u, fit(bottom, w - 370 * u, secondHeight))
        val upper = Rect(first.left - 14 * u, 10 * u, first.right + 14 * u, first.bottom + 6 * u)
        val lower = Rect(second.left - 14 * u, second.top - 6 * u, second.right + 14 * u, second.bottom + 20 * u)

        val sideX = 86 * u
        val dpadY = h - 105 * u
        val shoulderY = lower.top + 4 * u
        val deckY = (lower.bottom + h) / 2
        return base(ConsolePosture.OPEN, u, first, second, upper).copy(
            secondLens = lower,
            stick = square(sideX, dpadY - 160 * u, 150 * u),
            dpad = square(sideX, dpadY, 150 * u),
            face = square(w - sideX, dpadY - 80 * u, 164 * u),
            left = Rect(12 * u, shoulderY, 97 * u, shoulderY + 44 * u),
            leftTrigger = Rect(103 * u, shoulderY, 160 * u, shoulderY + 44 * u),
            right = Rect(w - 97 * u, shoulderY, w - 12 * u, shoulderY + 44 * u),
            rightTrigger = Rect(w - 160 * u, shoulderY, w - 103 * u, shoulderY + 44 * u),
            menu = square(w / 2 - 54 * u, deckY - 30 * u, 54 * u),
            fast = square(w / 2 + 54 * u, deckY - 30 * u, 54 * u),
            select = centered(w / 2 - 54 * u, deckY + 36 * u, 98 * u, 58 * u),
            start = centered(w / 2 + 54 * u, deckY + 36 * u, 98 * u, 58 * u),
        )
    }

    /** Two equally tall screens and a low row of controls. */
    private fun openWithoutStick(): ConsoleLayout {
        val u = w / 707f
        val firstY = 22 * u
        val screenHeight = (h - firstY - 18 * u - 20 * u - 176 * u) / 2
        val first = placed(w / 2, firstY, fit(top, w - 60 * u, screenHeight))
        val second = placed(w / 2, first.bottom + 18 * u, fit(bottom, w - 316 * u, screenHeight))
        val upper = Rect(first.left - 14 * u, 10 * u, first.right + 14 * u, first.bottom + 6 * u)
        val lower = Rect(second.left - 14 * u, second.top - 6 * u, second.right + 14 * u, second.bottom + 20 * u)

        val centerY = lower.bottom + (h - lower.bottom) * 0.5f
        val sideWidth = lower.left - 24 * u
        val shoulderY = lower.bottom - 52 * u
        return base(ConsolePosture.OPEN, u, first, second, upper).copy(
            secondLens = lower,
            dpad = square(96 * u, centerY, 158 * u),
            rewind = square(w / 2 - 64 * u, centerY - 32 * u, 52 * u),
            face = square(w - 98 * u, centerY, 166 * u),
            left = Rect(12 * u, shoulderY, 12 * u + sideWidth, shoulderY + 44 * u),
            right = Rect(w - 12 * u - sideWidth, shoulderY, w - 12 * u, shoulderY + 44 * u),
            select = centered(w / 2 - 54 * u, centerY + 46 * u, 98 * u, 58 * u),
            start = centered(w / 2 + 54 * u, centerY + 46 * u, 98 * u, 58 * u),
            menu = square(w / 2, centerY - 32 * u, 52 * u),
            fast = square(w / 2 + 64 * u, centerY - 32 * u, 52 * u),
        )
    }

    /** Unfolded, sideways. The hinge falls between the screens, exactly like on the original. */
    fun clamshell(cutoutTop: Float): ConsoleLayout {
        val u = h / 707f
        val hinge = round(h / 2)
        val firstY = max(13 * u, cutoutTop + 4 * u)
        val upperSpace = hinge - firstY - 14 * u
        val firstSize = fit(top, w - 60 * u, upperSpace)
        val first = placed(w / 2, firstY + (upperSpace - firstSize.height) / 2, firstSize)
        // With a stick the thumbs need more room at the sides.
        val sides = if (kind.hasStick) 430 * u else 392 * u
        val second = placed(w / 2, hinge + 14 * u, fit(bottom, w - sides, h - hinge - 40 * u))
        val upper = Rect(first.left - 24 * u, first.top - 9 * u, first.right + 24 * u, first.bottom + 11 * u)
        val lower = Rect(second.left - 12 * u, hinge + 5 * u, second.right + 12 * u, second.bottom + 23 * u)

        val leftX = lower.left / 2
        val rightX = w - leftX
        val half = leftX - 12 * u
        val shoulderY = hinge + 14 * u
        val pillsY = h - 31 * u
        val common =
            base(ConsolePosture.CLAMSHELL, u, first, second, upper).copy(
                secondLens = lower,
                left = Rect(leftX - half, shoulderY, leftX + half, shoulderY + 42 * u),
                right = Rect(rightX - half, shoulderY, rightX + half, shoulderY + 42 * u),
                speakers =
                    listOf(
                        centered(upper.left / 2, hinge * 0.52f, 70 * u, 92 * u),
                        centered(w - upper.left / 2, hinge * 0.52f, 70 * u, 92 * u),
                    ),
                hingeY = hinge,
            )
        return if (kind.hasStick) {
            common.copy(
                left = Rect(leftX - half, shoulderY, leftX + half - 72 * u, shoulderY + 42 * u),
                leftTrigger = Rect(leftX + half - 66 * u, shoulderY, leftX + half, shoulderY + 42 * u),
                right = Rect(rightX - half + 72 * u, shoulderY, rightX + half, shoulderY + 42 * u),
                rightTrigger = Rect(rightX - half, shoulderY, rightX - half + 66 * u, shoulderY + 42 * u),
                stick = square(leftX, hinge + 132 * u, 136 * u),
                dpad = square(leftX, hinge + 277 * u, 138 * u),
                face = square(rightX, hinge + 168 * u, 194 * u),
                // Hardly used while playing, so these stay out of the way of the touch screen.
                select = centered(rightX - 48 * u, hinge + 312 * u, 90 * u, 56 * u),
                start = centered(rightX + 48 * u, hinge + 312 * u, 90 * u, 56 * u),
                menu = square(upper.left / 2, hinge - 52 * u, 50 * u),
                fast = square(w - upper.left / 2, hinge - 52 * u, 50 * u),
                speakers =
                    listOf(
                        centered(upper.left / 2, hinge * 0.42f, 70 * u, 92 * u),
                        centered(w - upper.left / 2, hinge * 0.42f, 70 * u, 92 * u),
                    ),
            )
        } else {
            common.copy(
                dpad = square(leftX, hinge + 152 * u, 174 * u),
                face = square(rightX, hinge + 152 * u, 178 * u),
                menu = square(leftX, hinge + 268 * u, 46 * u),
                select = centered(leftX, pillsY, 98 * u, 56 * u),
                rewind = square(rightX - 34 * u, hinge + 268 * u, 46 * u),
                fast = square(rightX + 34 * u, hinge + 268 * u, 46 * u),
                start = centered(rightX, pillsY, 98 * u, 56 * u),
            )
        }
    }

    /** Folded, sideways. There is only room for the screens next to each other. */
    fun classic(
        cutoutLeft: Float,
        cutoutRight: Float,
    ): ConsoleLayout {
        val u = h / 369f
        val side = 156 * u
        val available = w - cutoutLeft - cutoutRight - 2 * side - 36 * u
        val both = Size(top.width + bottom.width, top.height)
        val size = fit(both, available, h - 60 * u, wholePixels = false)
        val scale = size.height / top.height
        val y = round((h - size.height) / 2 - 5 * u)
        val x = cutoutLeft + side + 12 * u + (available - size.width) / 2
        val first = Rect(Offset(round(x), y), Size(round(top.width * scale), size.height))
        val second = Rect(Offset(first.right + round(12 * u), y), Size(round(bottom.width * scale), size.height))
        val lens = Rect(first.left - 12 * u, y - 12 * u, second.right + 12 * u, first.bottom + 24 * u)

        val leftX = cutoutLeft + side / 2
        val rightX = w - cutoutRight - side / 2
        val bottomY = h - 42 * u
        val common =
            base(ConsolePosture.CLASSIC, u, first, second, lens).copy(
                left = Rect(leftX - 66 * u, 14 * u, leftX + 66 * u, 56 * u),
                right = Rect(rightX - 66 * u, 14 * u, rightX + 66 * u, 56 * u),
                face = square(rightX, h * 0.47f, 148 * u),
                select = centered(leftX - 26 * u, bottomY, 80 * u, 56 * u),
                menu = square(leftX + 44 * u, bottomY, 46 * u),
            )
        return if (kind.hasStick) {
            common.copy(
                left = Rect(leftX - 66 * u, 12 * u, leftX + 12 * u, 50 * u),
                leftTrigger = Rect(leftX + 18 * u, 12 * u, leftX + 66 * u, 50 * u),
                right = Rect(rightX - 12 * u, 12 * u, rightX + 66 * u, 50 * u),
                rightTrigger = Rect(rightX - 66 * u, 12 * u, rightX - 18 * u, 50 * u),
                stick = square(leftX, 110 * u, 108 * u),
                dpad = square(leftX, 218 * u, 98 * u),
                fast = square(rightX - 44 * u, bottomY, 46 * u),
                start = centered(rightX + 26 * u, bottomY, 80 * u, 56 * u),
            )
        } else {
            common.copy(
                dpad = square(leftX, h * 0.47f, 142 * u),
                rewind = square(rightX - 55 * u, bottomY, 42 * u),
                fast = square(rightX - 12 * u, bottomY, 42 * u),
                start = centered(rightX + 43 * u, bottomY, 66 * u, 56 * u),
            )
        }
    }

    /** With a gamepad connected there is no console, only its screens as big as they get. */
    fun screensOnly(): List<Rect> {
        val gap = h * 0.012f
        return if (w > h * 1.4f) {
            val both = fit(Size(top.width + bottom.width, top.height), w - gap, h, wholePixels = false)
            val scale = both.height / top.height
            val y = round((h - both.height) / 2)
            val first = Rect(Offset(round((w - gap - both.width) / 2), y), Size(top.width * scale, both.height))
            listOf(first, Rect(Offset(first.right + gap, y), Size(bottom.width * scale, both.height)))
        } else {
            val first = placed(w / 2, 0f, fit(top, w, (h - gap) / 2, wholePixels = false))
            val second = placed(w / 2, 0f, fit(bottom, w, (h - gap) / 2, wholePixels = false))
            val y = (h - first.height - gap - second.height) / 2
            listOf(first.translate(0f, y), second.translate(0f, y + first.height + gap))
        }
    }

    private fun base(
        posture: ConsolePosture,
        unit: Float,
        first: Rect,
        second: Rect,
        lens: Rect,
    ) = ConsoleLayout(
        posture = posture,
        unit = unit,
        window = window,
        game = first,
        lens = lens,
        dpad = Rect.Zero,
        face = Rect.Zero,
        left = Rect.Zero,
        right = Rect.Zero,
        select = Rect.Zero,
        start = Rect.Zero,
        menu = Rect.Zero,
        rewind = null,
        fast = Rect.Zero,
        speakers = emptyList(),
        hingeY = null,
        second = second,
        fourButtons = true,
    )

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
