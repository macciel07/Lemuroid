package com.swordfish.lemuroid.common.kotlin

import org.apache.commons.compress.archivers.sevenz.SevenZArchiveEntry
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import org.apache.commons.compress.archivers.sevenz.SevenZFileOptions
import java.io.File
import java.io.FileNotFoundException
import java.io.InputStream
import java.nio.channels.SeekableByteChannel

/** Reads games out of 7z archives. The list of files and their checksums come without unpacking anything. */
object SevenZip {
    const val EXTENSION = "7z"

    data class Entry(
        val name: String,
        val size: Long,
        val crc: Long?,
    )

    /**
     * The one game of the archive, next to which there may be texts and pictures. Null when there is none, or when
     * there are several and nobody can tell which one is meant. [inspect] gets to read its contents.
     */
    fun <T> findGame(
        channel: SeekableByteChannel,
        gameExtensions: Set<String>,
        inspect: (Entry, () -> InputStream) -> T,
    ): T? =
        open(channel).use { archive ->
            val game =
                archive.entries
                    .filter { it.hasContents() && it.fileName().substringAfterLast('.', "").lowercase() in gameExtensions }
                    .singleOrNull() ?: return null
            val entry = Entry(game.fileName(), game.size, if (game.hasCrc) game.crcValue else null)
            inspect(entry) { archive.getInputStream(game) }
        }

    /** [fileName] as given by [findGame]. */
    fun extract(
        channel: SeekableByteChannel,
        fileName: String,
        destination: File,
    ) {
        open(channel).use { archive ->
            val entry =
                archive.entries.firstOrNull { it.hasContents() && it.fileName() == fileName }
                    ?: throw FileNotFoundException("$fileName is not in the archive")
            archive.getInputStream(entry).writeToFile(destination)
        }
    }

    // Some archives ask for more memory than an app has. Better an ordinary error than a crash.
    private fun open(channel: SeekableByteChannel): SevenZFile {
        val limit = (Runtime.getRuntime().maxMemory() / 4 * 3 / 1024).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        return SevenZFile(channel, SevenZFileOptions.builder().withMaxMemoryLimitInKb(limit).build())
    }

    private fun SevenZArchiveEntry.hasContents() = hasStream() && !isDirectory && !isAntiItem

    private fun SevenZArchiveEntry.fileName() = name.orEmpty().substringAfterLast('/').substringAfterLast('\\')
}
