package com.swordfish.libretrodroid.session

import java.util.Locale
import com.swordfish.libretrodroid.ImmersiveMode
import com.swordfish.libretrodroid.ShaderConfig
import com.swordfish.libretrodroid.Variable
import com.swordfish.libretrodroid.ViewportAlignment
import com.swordfish.libretrodroid.VirtualFile

data class SessionConfig(
    val coreFilePath: String,
    val game: GameSource,
    val systemDirectory: String,
    val savesDirectory: String,
    val variables: Array<Variable> = emptyArray(),
    val shader: ShaderConfig = ShaderConfig.Default,
    val viewportAlignment: ViewportAlignment = ViewportAlignment.CENTER,
    val rumbleEventsEnabled: Boolean = true,
    val preferLowLatencyAudio: Boolean = true,
    val enableMicrophone: Boolean = false,
    val immersiveMode: ImmersiveMode? = null,
    val glesVersion: GlesVersion,
    // TODO... Refresh rate can change in the lifecycle of a session and should be dynamic.
    val refreshRate: Float,
    val colorProfile: ColorProfile = ColorProfile.VIVID,
    /** Steps between two states worth remembering, 0 for no rewind. Big states need more room between them. */
    val rewindInterval: Int = 0,
    val language: String = Locale.getDefault().language,
) {
    enum class ColorProfile(internal val key: String) {
        /** The colors exactly as the game sends them. */
        VIVID("0"),

        /** GBA SP with the bright backlit screen. */
        BACKLIT("1"),

        /** The first GBA, without a light. */
        CLASSIC("2"),
    }

    enum class GlesVersion(val value: Int) {
        GLES_2(2),
        GLES_3(3),
    }

    sealed interface GameSource {
        data class Path(val path: String) : GameSource
        data class Bytes(val bytes: ByteArray) : GameSource
        data class VirtualFiles(val files: List<VirtualFile>) : GameSource
    }
}
