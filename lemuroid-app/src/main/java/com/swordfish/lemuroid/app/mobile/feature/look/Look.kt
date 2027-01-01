package com.swordfish.lemuroid.app.mobile.feature.look

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.swordfish.lemuroid.R
import com.swordfish.libretrodroid.session.SessionConfig.ColorProfile
import java.io.File
import java.util.Properties
import kotlin.math.pow

/**
 * One plastic. [label] is what gets printed on it, [keyLight], [key] and [keyDark] are the buttons. The round
 * ones can have a color of their own, [face].
 */
enum class ShellPalette(
    @StringRes val nameId: Int,
    val light: Color,
    val shell: Color,
    val dark: Color,
    val engraved: Color,
    val groove: Color,
    val highlight: Color,
    val label: Color = highlight,
    val keyLight: Color = Color(0xFFE9E6F3),
    val key: Color = Color(0xFFCBC6DC),
    val keyDark: Color = Color(0xFFA49DBD),
    val keyText: Color = Color(0xFF6A6290),
    val faceLight: Color = keyLight,
    val face: Color = key,
    val faceDark: Color = keyDark,
    val faceText: Color = keyText,
) {
    INDIGO(
        R.string.shell_indigo,
        light = Color(0xFF8076D6),
        shell = Color(0xFF6156B8),
        dark = Color(0xFF453B93),
        engraved = Color(0xFF2E2670),
        groove = Color(0xFF372E7E),
        highlight = Color(0xFFA9A1F0),
    ),
    ARCTIC(
        R.string.shell_arctic,
        light = Color(0xFFFAFAFD),
        shell = Color(0xFFE6E6EF),
        dark = Color(0xFFC9C9D8),
        engraved = Color(0xFF77778C),
        groove = Color(0xFF8E8EA4),
        highlight = Color(0xFFFFFFFF),
        label = Color(0xFF77778C),
        keyLight = Color(0xFFB9B9CB),
        key = Color(0xFF9C9CB2),
        keyDark = Color(0xFF7F7F97),
        keyText = Color(0xFF3E3E50),
    ),
    ONYX(
        R.string.shell_onyx,
        light = Color(0xFF4A4A54),
        shell = Color(0xFF2F2F37),
        dark = Color(0xFF1C1C22),
        engraved = Color(0xFF08080B),
        groove = Color(0xFF121217),
        highlight = Color(0xFF8D8D9C),
        keyLight = Color(0xFFB8B8C4),
        key = Color(0xFF9494A3),
        keyDark = Color(0xFF6F6F7F),
        keyText = Color(0xFF34343E),
    ),
    SILVER(
        R.string.shell_silver,
        light = Color(0xFFD3D7DE),
        shell = Color(0xFFAEB4BF),
        dark = Color(0xFF868D9A),
        engraved = Color(0xFF4B515D),
        groove = Color(0xFF5C6370),
        highlight = Color(0xFFF1F4F8),
        label = Color(0xFF3F4550),
        keyText = Color(0xFF626878),
    ),
    EMERALD(
        R.string.shell_emerald,
        light = Color(0xFF45C79A),
        shell = Color(0xFF1E9A70),
        dark = Color(0xFF0F6B4F),
        engraved = Color(0xFF064232),
        groove = Color(0xFF0A5340),
        highlight = Color(0xFF93EBCB),
        keyText = Color(0xFF3E7564),
    ),
    OCEAN(
        R.string.shell_ocean,
        light = Color(0xFF6FC3EA),
        shell = Color(0xFF3895CB),
        dark = Color(0xFF1F6A9C),
        engraved = Color(0xFF0D4166),
        groove = Color(0xFF15517C),
        highlight = Color(0xFFB4E4FA),
        keyText = Color(0xFF4A7593),
    ),
    ROSE(
        R.string.shell_rose,
        light = Color(0xFFF28FB5),
        shell = Color(0xFFD9608F),
        dark = Color(0xFFAC3D6A),
        engraved = Color(0xFF6B1B3D),
        groove = Color(0xFF82274D),
        highlight = Color(0xFFFFC5DA),
        keyText = Color(0xFF985873),
    ),
    SUNSET(
        R.string.shell_sunset,
        light = Color(0xFFFFA765),
        shell = Color(0xFFEE7A34),
        dark = Color(0xFFC05618),
        engraved = Color(0xFF73300A),
        groove = Color(0xFF8D3D0F),
        highlight = Color(0xFFFFD6B4),
        keyText = Color(0xFF9A6646),
    ),
    RETRO(
        R.string.shell_retro,
        light = Color(0xFFDAD6CC),
        shell = Color(0xFFC3BEB2),
        dark = Color(0xFFA19C8F),
        engraved = Color(0xFF5A564C),
        groove = Color(0xFF6F6A5E),
        highlight = Color(0xFFF4F1E8),
        label = Color(0xFF474C85),
        keyLight = Color(0xFF56565F),
        key = Color(0xFF3D3D45),
        keyDark = Color(0xFF27272D),
        keyText = Color(0xFFB4B4C0),
        faceLight = Color(0xFFBE4F7E),
        face = Color(0xFF9A2D60),
        faceDark = Color(0xFF731D47),
        faceText = Color(0xFFF4CBDB),
    ),
    GRAPE(
        R.string.shell_grape,
        light = Color(0xFFB277DA),
        shell = Color(0xFF8D47B6),
        dark = Color(0xFF66298A),
        engraved = Color(0xFF3B1157),
        groove = Color(0xFF4C1A6B),
        highlight = Color(0xFFDEB5F6),
        label = Color(0xFFDEB5F6),
        keyLight = Color(0xFF56565F),
        key = Color(0xFF3D3D45),
        keyDark = Color(0xFF27272D),
        keyText = Color(0xFFB4B4C0),
    ),
    LEMON(
        R.string.shell_lemon,
        light = Color(0xFFFFE168),
        shell = Color(0xFFF4C630),
        dark = Color(0xFFC99B14),
        engraved = Color(0xFF6B5005),
        groove = Color(0xFF88670B),
        highlight = Color(0xFFFFF3BE),
        label = Color(0xFF6B5005),
        keyLight = Color(0xFF56565F),
        key = Color(0xFF3D3D45),
        keyDark = Color(0xFF27272D),
        keyText = Color(0xFFB4B4C0),
    ),
    KIWI(
        R.string.shell_kiwi,
        light = Color(0xFFB9E452),
        shell = Color(0xFF92C828),
        dark = Color(0xFF6A9815),
        engraved = Color(0xFF37530A),
        groove = Color(0xFF486A10),
        highlight = Color(0xFFE4F8AC),
        label = Color(0xFF37530A),
        keyLight = Color(0xFF56565F),
        key = Color(0xFF3D3D45),
        keyDark = Color(0xFF27272D),
        keyText = Color(0xFFB4B4C0),
    ),
}

/**
 * How the player likes the console to look. Games run in their own process, so this lives in a tiny file that each
 * side reads again when it comes to the front.
 */
object Look {
    /** The console on screen right now. The library is always the first one. */
    var kind by mutableStateOf(ConsoleKind.GBA)

    private var shells by mutableStateOf(ConsoleKind.entries.associateWith { it.defaultShell })

    var colors by mutableStateOf(ColorProfile.BACKLIT)
        private set

    /** How fast the console goes while fast forward is on. */
    var fastSpeed by mutableIntStateOf(DEFAULT_SPEED)
        private set

    val shell: ShellPalette get() = shellOf(kind)

    /** What the current console should really use. */
    val pictureColors: ColorProfile get() = if (kind.hasColorProfiles) colors else ColorProfile.VIVID

    fun shellOf(kind: ConsoleKind): ShellPalette = shells.getValue(kind)

    fun load(
        context: Context,
        kind: ConsoleKind = ConsoleKind.GBA,
    ) {
        val stored = Properties()
        runCatching { file(context).inputStream().use(stored::load) }
        this.kind = kind
        shells =
            ConsoleKind.entries.associateWith { console ->
                ShellPalette.entries.firstOrNull { it.name == stored[keyOf(console)] } ?: console.defaultShell
            }
        colors = ColorProfile.entries.firstOrNull { it.name == stored[KEY_COLORS] } ?: ColorProfile.BACKLIT
        fastSpeed = stored.getProperty(KEY_SPEED)?.toIntOrNull()?.coerceIn(2, MAX_SPEED) ?: DEFAULT_SPEED
    }

    fun chooseFastSpeed(
        context: Context,
        speed: Int,
    ) {
        fastSpeed = speed
        store(context)
    }

    fun chooseShell(
        context: Context,
        kind: ConsoleKind,
        shell: ShellPalette,
    ) {
        shells = shells + (kind to shell)
        store(context)
    }

    fun chooseColors(
        context: Context,
        colors: ColorProfile,
    ) {
        this.colors = colors
        store(context)
    }

    private fun store(context: Context) {
        runCatching {
            val values = Properties()
            shells.forEach { (kind, shell) -> values[keyOf(kind)] = shell.name }
            values[KEY_COLORS] = colors.name
            values[KEY_SPEED] = fastSpeed.toString()
            file(context).outputStream().use { values.store(it, null) }
        }
    }

    private fun file(context: Context) = File(context.filesDir, "look.properties")

    // The first console keeps the key it had when it was the only one.
    private fun keyOf(kind: ConsoleKind) = if (kind == ConsoleKind.GBA) "shell" else "shell.${kind.name}"

    const val MAX_SPEED = 4
    private const val DEFAULT_SPEED = 3
    private const val KEY_COLORS = "colors"
    private const val KEY_SPEED = "speed"
}

/** The same math the game picture goes through (ShaderManager::withColorProfile), for the samples in the panel. */
fun ColorProfile.preview(color: Color): Color {
    val (matrix, luminance) =
        when (this) {
            ColorProfile.VIVID -> return color
            ColorProfile.BACKLIT ->
                floatArrayOf(0.96f, 0.0325f, 0.001f, 0.11f, 0.89f, -0.03f, -0.07f, 0.0775f, 1.029f) to 0.935f
            ColorProfile.CLASSIC ->
                floatArrayOf(0.905f, 0.10f, 0.1575f, 0.195f, 0.65f, 0.1425f, -0.10f, 0.25f, 0.70f) to 0.91f
        }
    val r = color.red.pow(2.2f)
    val g = color.green.pow(2.2f)
    val b = color.blue.pow(2.2f)

    fun channel(index: Int): Float =
        ((matrix[index] * r + matrix[index + 3] * g + matrix[index + 6] * b) * luminance)
            .coerceIn(0f, 1f)
            .pow(1 / 2.2f)
    return Color(channel(0), channel(1), channel(2))
}
