package com.swordfish.lemuroid.app.shared.game

import android.content.Context
import android.os.SystemClock
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.swordfish.lemuroid.lib.library.db.entity.Game
import java.io.File
import java.util.Properties

/** How long each game has been on screen. Only the process of the games writes, the library just reads. */
object PlayTime {
    data class Record(
        val totalMillis: Long,
        val firstPlayedAt: Long,
    )

    fun read(
        context: Context,
        gameId: Int,
    ): Record? {
        val file = file(context, gameId)
        if (!file.isFile) return null
        val stored = Properties()
        runCatching { file.inputStream().use(stored::load) }
        return Record(
            totalMillis = stored.getProperty(TOTAL)?.toLongOrNull() ?: return null,
            firstPlayedAt = stored.getProperty(FIRST)?.toLongOrNull() ?: return null,
        )
    }

    private fun add(
        context: Context,
        game: Game,
        millis: Long,
    ) {
        runCatching {
            val before = read(context, game.id)
            val stored = Properties()
            stored[TOTAL] = ((before?.totalMillis ?: 0L) + millis).toString()
            // Games from before we started counting were at least already there the last time they were played.
            val first = before?.firstPlayedAt ?: game.lastPlayedAt ?: (System.currentTimeMillis() - millis)
            stored[FIRST] = first.toString()
            val target = file(context, game.id)
            target.parentFile?.mkdirs()
            val partial = File(target.path + ".part")
            partial.outputStream().use { stored.store(it, null) }
            partial.renameTo(target)
        }
    }

    /** Counts while the game is in front, and also what the menu covers only for a moment. */
    class Counter(
        private val context: Context,
        private val game: Game,
    ) : DefaultLifecycleObserver {
        private var since = 0L

        override fun onStart(owner: LifecycleOwner) {
            since = SystemClock.elapsedRealtime()
        }

        override fun onStop(owner: LifecycleOwner) {
            add(context, game, SystemClock.elapsedRealtime() - since)
        }
    }

    private fun file(
        context: Context,
        gameId: Int,
    ) = File(File(context.filesDir, "play-time"), "$gameId.properties")

    private const val TOTAL = "total"
    private const val FIRST = "first"
}
