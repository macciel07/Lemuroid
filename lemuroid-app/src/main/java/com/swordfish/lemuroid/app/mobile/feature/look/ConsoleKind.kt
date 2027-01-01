package com.swordfish.lemuroid.app.mobile.feature.look

import androidx.annotation.StringRes
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.swordfish.lemuroid.R
import com.swordfish.lemuroid.lib.library.SystemID

/** A console this app can become. Two-screen consoles draw both screens in one tall picture, [parts] cuts it. */
enum class ConsoleKind(
    val systemId: SystemID,
    @StringRes val nameId: Int,
    val defaultShell: ShellPalette,
    val screens: List<Size>,
    val parts: List<Rect>,
    /** Pixel art needs whole multiples; 3D pictures are drawn at a higher resolution and fit any size. */
    val wholePixels: Boolean,
    /** Steps between two states that rewind remembers. */
    val rewindInterval: Int,
    val hasStick: Boolean = false,
    /** Off where the game has no colors of its own, or already expects a screen like this phone's. */
    val hasColorProfiles: Boolean = true,
    val hasShoulders: Boolean = true,
) {
    GB(
        systemId = SystemID.GB,
        nameId = R.string.console_gb,
        defaultShell = ShellPalette.RETRO,
        screens = listOf(Size(160f, 144f)),
        parts = emptyList(),
        wholePixels = true,
        rewindInterval = 2,
        hasColorProfiles = false,
        hasShoulders = false,
    ),
    GBC(
        systemId = SystemID.GBC,
        nameId = R.string.console_gbc,
        defaultShell = ShellPalette.GRAPE,
        screens = listOf(Size(160f, 144f)),
        parts = emptyList(),
        wholePixels = true,
        rewindInterval = 2,
        hasShoulders = false,
    ),
    GBA(
        systemId = SystemID.GBA,
        nameId = R.string.console_gba,
        defaultShell = ShellPalette.INDIGO,
        screens = listOf(Size(240f, 160f)),
        parts = emptyList(),
        wholePixels = true,
        rewindInterval = 2,
    ),
    DS(
        systemId = SystemID.NDS,
        nameId = R.string.console_ds,
        defaultShell = ShellPalette.SILVER,
        screens = listOf(Size(256f, 192f), Size(256f, 192f)),
        parts = listOf(Rect(0f, 0f, 1f, 0.5f), Rect(0f, 0.5f, 1f, 1f)),
        wholePixels = true,
        rewindInterval = 6,
    ),
    N3DS(
        systemId = SystemID.NINTENDO_3DS,
        nameId = R.string.console_3ds,
        defaultShell = ShellPalette.OCEAN,
        screens = listOf(Size(400f, 240f), Size(320f, 240f)),
        parts = listOf(Rect(0f, 0f, 1f, 0.5f), Rect(0.1f, 0.5f, 0.9f, 1f)),
        wholePixels = false,
        rewindInterval = 0,
        hasStick = true,
        hasColorProfiles = false,
    ),
    ;

    companion object {
        fun of(systemId: SystemID): ConsoleKind = entries.firstOrNull { it.systemId == systemId } ?: GBA

        fun of(systemDbName: String): ConsoleKind = entries.firstOrNull { it.systemId.dbname == systemDbName } ?: GBA
    }
}
