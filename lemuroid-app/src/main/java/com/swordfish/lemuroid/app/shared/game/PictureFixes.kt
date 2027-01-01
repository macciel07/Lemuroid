package com.swordfish.lemuroid.app.shared.game

import java.io.File

/**
 * The 3DS Pokémon games trace every model with an outline meant for a tiny screen. Enlarged, it turns into thick
 * black lines cutting through the picture. The engine reads these codes by itself when the game starts.
 *
 * The known codes write two zeros over the outline's settings. Here they first check that the two values look like
 * those settings, so the code for one version of a game does nothing on another.
 */
internal object PictureFixes {
    private class Outline(
        val address: Int,
        val version: String,
    )

    private val xy = listOf(Outline(0x361D34, "1.0"), Outline(0x362ED8, "1.5"))
    private val oras = listOf(Outline(0x379EB4, "1.0"), Outline(0x37A140, "1.4"))

    private val outlines =
        mapOf(
            "0004000000055D00" to xy,
            "0004000000055E00" to xy,
            "000400000011C400" to oras,
            "000400000011C500" to oras,
        )

    /** Files that are already there are left alone. */
    fun install(savesDirectory: File) {
        runCatching {
            val folder = File(savesDirectory, "Azahar/cheats").apply { mkdirs() }
            outlines.forEach { (title, versions) ->
                val file = File(folder, "$title.txt")
                if (!file.exists()) file.writeText(versions.joinToString("\n") { code(it) })
            }
        }
    }

    private fun code(outline: Outline): String {
        val first = "%07X".format(outline.address)
        val second = "%07X".format(outline.address + 4)
        return listOf(
            "[No outlines ${outline.version}]",
            "*citra_enabled",
            "4$first B8000000",
            "3$first C8000000",
            "4$second 38000000",
            "3$second 48000000",
            "0$first 00000000",
            "0$second 00000000",
            "D2000000 00000000",
        ).joinToString("\n", postfix = "\n")
    }
}
