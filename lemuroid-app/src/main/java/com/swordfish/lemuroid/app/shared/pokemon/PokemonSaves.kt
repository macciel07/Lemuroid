package com.swordfish.lemuroid.app.shared.pokemon

import android.content.Context
import com.swordfish.lemuroid.app.shared.game.GameProcessLock
import com.swordfish.lemuroid.common.kotlin.writeBytesAtomic
import com.swordfish.lemuroid.lib.library.SystemID
import com.swordfish.lemuroid.lib.library.db.entity.Game
import com.swordfish.lemuroid.lib.storage.DirectoriesManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import java.util.Properties

/** Finds the save each game keeps inside itself, and trades between two of them. */
object PokemonSaves {
    class Found(
        val game: Game,
        val file: File,
        val save: PokemonSave,
    )

    private val SYSTEMS =
        listOf(SystemID.GB, SystemID.GBC, SystemID.GBA, SystemID.NDS, SystemID.NINTENDO_3DS).map { it.dbname }

    // The save of a 3DS game is in a folder with the number of the game.
    private val TITLES_3DS =
        listOf(
            "ultrasun" to "001b5000",
            "ultramoon" to "001b5100",
            "omegaruby" to "0011c400",
            "alphasapphire" to "0011c500",
            "sun" to "00164800",
            "moon" to "00175e00",
            "x" to "00055d00",
            "y" to "00055e00",
        )
    private const val MAX_SAVE_BYTES = 4L * 1024 * 1024

    private val mutex = Mutex()

    @Volatile
    private var cachedTables: PokemonData? = null

    fun tables(context: Context): PokemonData =
        cachedTables ?: context.assets
            .open("pokemon/data.txt")
            .use { PokemonData(it) }
            .also { cachedTables = it }

    /** Null for other games, and for games that were never saved from their own menu. */
    suspend fun find(
        context: Context,
        game: Game,
    ): Found? =
        withContext(Dispatchers.IO) {
            if (game.systemId !in SYSTEMS) return@withContext null
            candidates(context, game)
                .filter { it.isFile && it.length() in 1..MAX_SAVE_BYTES }
                .firstNotNullOfOrNull { file ->
                    runCatching { PokemonSave.open(file.readBytes(), tables(context)) }
                        .onFailure { Timber.w(it, "Could not read $file") }
                        .getOrNull()
                        ?.let { Found(game, file, it) }
                }
        }

    private fun candidates(
        context: Context,
        game: Game,
    ): List<File> {
        val saves = DirectoriesManager(context).getSavesDirectory()
        if (game.systemId == SystemID.NINTENDO_3DS.dbname) return saves3ds(saves, game)
        val name = game.fileName.substringBeforeLast(".")
        // The first one is what the app gives to the game when it starts.
        return listOf(File(saves, "$name.srm"), File(saves, "$name.sav"))
    }

    private fun saves3ds(
        saves: File,
        game: Game,
    ): List<File> {
        val title = game.titleWithoutTags.lowercase().filter { it.isLetterOrDigit() }
        val key = title.substringAfter("mon", "").ifEmpty { return emptyList() }
        val number = TITLES_3DS.firstOrNull { key.startsWith(it.first) }?.second ?: return emptyList()
        return File(saves, "Azahar/sdmc/Nintendo 3DS")
            .walkTopDown()
            .maxDepth(5)
            .filter { it.isDirectory && it.name.equals(number, ignoreCase = true) }
            .map { File(it, "data/00000001/main") }
            .toList()
    }

    /** While a game is open it owns its saves, and would write over ours when it closes. */
    fun isGameOpen(context: Context): Boolean =
        runCatching { GameProcessLock.isHeldByAnotherProcess(context) }.getOrDefault(true)

    /**
     * Both games are read again, so what gets traded is what is on the disk right now. Throws without having changed
     * anything when something is not as expected.
     */
    suspend fun trade(
        context: Context,
        first: Game,
        firstSlot: Int,
        second: Game,
        secondSlot: Int,
    ): Pair<Arrival, Arrival> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                check(first.id != second.id && !isGameOpen(context)) { "The saves are in use" }
                val one = checkNotNull(find(context, first))
                val two = checkNotNull(find(context, second))
                val before = listOf(one, two).map { it.file.readBytes() }
                val arrivals = Trade.run(one.save, firstSlot, two.save, secondSlot, tables(context))
                val after = listOf(one, two).map { it.save.export().copyOf() }

                // Nothing is written if what we are about to write can not be read again.
                listOf(one, two).zip(after).forEach { (found, bytes) ->
                    val again = checkNotNull(PokemonSave.open(bytes, tables(context)))
                    check(again.game == found.save.game && again.party.size == found.save.party.size)
                }

                val states = listOf(first, second).flatMap { autoStates(context, it) }
                remember(context, listOf(one.file, two.file).zip(before), states, listOf(first, second))
                try {
                    one.file.writeBytesAtomic(after[0])
                    two.file.writeBytesAtomic(after[1])
                    // They hold the game as it was before the trade, and would bring it back.
                    states.forEach { check(it.delete()) { "Could not remove $it" } }
                } catch (e: Throwable) {
                    putBack(context)
                    throw e
                }
                storeResult(context, listOf(one.file, two.file))
                arrivals
            }
        }

    /** Where the app remembers the exact moment the player left. */
    private fun autoStates(
        context: Context,
        game: Game,
    ): List<File> =
        DirectoriesManager(context)
            .getStatesDirectory()
            .listFiles { file -> file.isDirectory }
            .orEmpty()
            .flatMap { core -> listOf("", ".metadata").map { File(core, "${game.fileName}.state$it") } }
            .filter { it.isFile }

    // The last trade can be undone for as long as nobody played with its results.

    private fun journal(context: Context) = File(context.filesDir, "last-trade")

    private fun remember(
        context: Context,
        saves: List<Pair<File, ByteArray>>,
        states: List<File>,
        games: List<Game>,
    ) {
        val folder = journal(context).apply { deleteRecursively() }
        check(folder.mkdirs())
        val index = Properties()
        saves.forEachIndexed { number, (file, bytes) ->
            File(folder, "file$number").writeBytes(bytes)
            index["file$number"] = file.path
        }
        states.forEachIndexed { number, file ->
            file.copyTo(File(folder, "file${number + saves.size}"))
            index["file${number + saves.size}"] = file.path
        }
        index["saves"] = saves.size.toString()
        index["games"] = games.joinToString(",") { it.id.toString() }
        File(folder, "index").outputStream().use { index.store(it, null) }
    }

    private fun storeResult(
        context: Context,
        files: List<File>,
    ) {
        files.forEachIndexed { number, file -> file.copyTo(File(journal(context), "after$number"), overwrite = true) }
    }

    private fun readIndex(context: Context): Properties? {
        val file = File(journal(context), "index")
        if (!file.isFile) return null
        return runCatching { Properties().apply { file.inputStream().use(::load) } }.getOrNull()
    }

    private fun putBack(context: Context) {
        val index = readIndex(context) ?: return
        index.stringPropertyNames().filter { it.startsWith("file") }.forEach { name ->
            val target = File(index.getProperty(name))
            target.parentFile?.mkdirs()
            target.writeBytesAtomic(File(journal(context), name).readBytes())
        }
        journal(context).deleteRecursively()
    }

    suspend fun canUndo(
        context: Context,
        game: Game,
    ): Boolean =
        withContext(Dispatchers.IO) {
            val index = readIndex(context) ?: return@withContext false
            game.id.toString() in index.getProperty("games").orEmpty().split(',') &&
                (0 until (index.getProperty("saves")?.toIntOrNull() ?: 0)).all { number ->
                    val now = File(index.getProperty("file$number"))
                    val then = File(journal(context), "after$number")
                    now.isFile && then.isFile && now.readBytes().contentEquals(then.readBytes())
                }
        }

    suspend fun undo(
        context: Context,
        game: Game,
    ): Boolean =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                if (isGameOpen(context) || !canUndo(context, game)) return@withLock false
                runCatching { putBack(context) }.onFailure { Timber.e(it, "Could not undo the trade") }.isSuccess
            }
        }
}
