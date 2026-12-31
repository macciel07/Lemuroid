package com.swordfish.lemuroid.app.shared.game

import android.content.Context
import android.graphics.Bitmap
import java.io.File

/** The picture that was on screen when each game was last left. */
object LastScreens {
    const val WIDTH = 480
    const val HEIGHT = 480

    fun file(
        context: Context,
        gameId: Int,
    ): File = File(File(context.filesDir, "last-screens"), "$gameId.jpg")

    fun store(
        context: Context,
        gameId: Int,
        bitmap: Bitmap,
    ) {
        runCatching {
            val target = file(context, gameId)
            target.parentFile?.mkdirs()
            val partial = File(target.path + ".part")
            partial.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            partial.renameTo(target)
        }
    }
}
