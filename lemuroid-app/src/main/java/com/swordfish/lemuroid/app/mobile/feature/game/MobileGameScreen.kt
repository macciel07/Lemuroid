package com.swordfish.lemuroid.app.mobile.feature.game

import android.graphics.RectF
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.LayoutDirection
import com.swordfish.lemuroid.app.mobile.feature.game.console.ConsoleBoot
import com.swordfish.lemuroid.app.mobile.feature.game.console.ConsoleColors
import com.swordfish.lemuroid.app.mobile.feature.game.console.ConsoleControls
import com.swordfish.lemuroid.app.mobile.feature.game.console.ConsoleLayout
import com.swordfish.lemuroid.app.mobile.feature.game.console.ConsoleLed
import com.swordfish.lemuroid.app.mobile.feature.game.console.ConsoleShell
import com.swordfish.lemuroid.app.mobile.feature.game.console.TouchScreen
import com.swordfish.lemuroid.app.mobile.feature.look.Look
import com.swordfish.lemuroid.app.shared.game.BaseGameScreenViewModel
import com.swordfish.lemuroid.app.shared.game.GameSurface
import com.swordfish.lemuroid.app.shared.settings.HapticFeedbackMode
import com.swordfish.libretrodroid.session.LibretroDroidSession
import com.swordfish.libretrodroid.session.ScreenRegion
import com.swordfish.libretrodroid.session.SessionState
import com.swordfish.touchinput.radial.sensors.TiltConfiguration
import gg.padkit.PadKit
import gg.padkit.config.HapticFeedbackType
import gg.padkit.inputstate.InputState
import kotlinx.coroutines.delay

private const val SPEED_POLL_MILLIS = 100L

@Composable
fun MobileGameScreen(viewModel: BaseGameScreenViewModel) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val cutout = WindowInsets.displayCutout
        val window = Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
        val cutoutLeft = cutout.getLeft(density, LayoutDirection.Ltr).toFloat()
        val cutoutTop = cutout.getTop(density).toFloat()
        val cutoutRight = cutout.getRight(density, LayoutDirection.Ltr).toFloat()

        val kind = Look.kind
        val layout =
            remember(kind, window, density.density, cutoutLeft, cutoutTop, cutoutRight) {
                ConsoleLayout.compute(kind, window, density.density, cutoutLeft, cutoutTop, cutoutRight)
            }

        // Until the input devices are known we assume touch, so the console never pops in late.
        val touchControlsVisible by
            remember(viewModel) { viewModel.isTouchControllerVisible() }.collectAsState(true)

        val screens = if (touchControlsVisible) layout.screens else ConsoleLayout.screensOnly(kind, window)
        LaunchedEffect(screens, window) {
            if (kind.parts.isEmpty()) {
                LibretroDroidSession.viewport = screens.first().toFractions(window)
            } else {
                LibretroDroidSession.screens =
                    kind.parts.zip(screens) { part, screen ->
                        ScreenRegion(part.toFractions(Size(1f, 1f)), screen.toFractions(window))
                    }
            }
        }

        LaunchedEffect(Look.pictureColors) {
            LibretroDroidSession.colorProfile = Look.pictureColors
        }

        val tiltConfiguration =
            remember(viewModel) { viewModel.getTiltConfiguration() }.collectAsState(TiltConfiguration.Disabled)
        val tiltSimulatedStates =
            remember(viewModel) { viewModel.getSimulatedTiltEvents() }.collectAsState(InputState())
        val tiltSimulatedControls = remember { derivedStateOf { tiltConfiguration.value.controlIds() } }

        val hapticFeedbackMode by
            remember(viewModel) { viewModel.getTouchHapticFeedbackMode() }.collectAsState(HapticFeedbackMode.NONE)

        val padHapticFeedback =
            when (hapticFeedbackMode) {
                HapticFeedbackMode.NONE -> HapticFeedbackType.NONE
                HapticFeedbackMode.PRESS -> HapticFeedbackType.PRESS
                HapticFeedbackMode.PRESS_RELEASE -> HapticFeedbackType.PRESS_RELEASE
            }

        PadKit(
            modifier = Modifier.fillMaxSize(),
            onInputEvents = { viewModel.handleVirtualInputEvent(it) },
            hapticFeedbackType = padHapticFeedback,
            simulatedState = tiltSimulatedStates,
            simulatedControlIds = tiltSimulatedControls,
        ) {
            val gameState by viewModel.state.collectAsState()
            val booted by viewModel.booted.collectAsState()
            val running = booted && gameState.session == SessionState.Ready

            GameSurface(
                modifier = Modifier.fillMaxSize(),
                sessionState = gameState.session,
                hasTouchScreen = false,
            )

            if (touchControlsVisible) {
                var fastForward by remember { mutableStateOf(false) }
                var rewinding by remember { mutableStateOf(false) }

                // The speed can also be changed from the menu or from a gamepad shortcut.
                LaunchedEffect(Unit) {
                    while (true) {
                        fastForward = LibretroDroidSession.frameSpeed > 1
                        rewinding = LibretroDroidSession.rewinding
                        delay(SPEED_POLL_MILLIS)
                    }
                }

                val ledColor by
                    animateColorAsState(
                        targetValue =
                            when {
                                !running -> ConsoleColors.LedOff
                                rewinding -> ConsoleColors.LedRewind
                                fastForward -> ConsoleColors.LedFast
                                else -> ConsoleColors.LedOn
                            },
                        animationSpec = tween(400),
                        label = "led",
                    )

                ConsoleShell(layout)
                ConsoleLed(layout, ledColor)
                ConsoleControls(
                    layout = layout,
                    fastForward = fastForward,
                    onMenu = { viewModel.openMenu() },
                    onFastForward = {
                        viewModel.toggleFastForward()
                        fastForward = LibretroDroidSession.frameSpeed > 1
                    },
                )
            }

            val corner = if (touchControlsVisible) layout.screenCorner else 0f
            ConsoleBoot(screens, corner, visible = !running, onFinished = viewModel::onBooted)

            if (kind.parts.isNotEmpty() && running) {
                TouchScreen(screens.last(), window)
            }
        }
    }
}

private fun Rect.toFractions(window: Size) =
    RectF(left / window.width, top / window.height, right / window.width, bottom / window.height)
