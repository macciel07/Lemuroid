package com.swordfish.lemuroid.app.mobile.feature.library

import android.content.Context
import com.swordfish.lemuroid.lib.library.SystemID
import com.swordfish.lemuroid.lib.library.db.entity.Game
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import timber.log.Timber
import java.text.Normalizer
import java.util.concurrent.ConcurrentHashMap

/**
 * When each game came out, from the tables that tools/release-dates.py builds. What the player typed in wins.
 * Dates are yyyymm, with month 00 when only the year is known.
 */
object ReleaseDates {
    private const val PREFERENCES = "release_years"
    private const val MIN_PARTIAL_LENGTH = 8
    private val NOTES = Regex("\\([^()]*\\)|\\[[^\\[\\]]*\\]")
    private val MARKS = Regex("[\\u0300-\\u036f'\\u2019]")
    private val SEPARATORS = Regex("[^\\p{L}\\p{N}]+")
    private val SKIPPED_WORDS = setOf("the", "a", "an", "version")
    private val AMERICA = setOf("USA", "World", "Canada")
    private val ASIA = setOf("Japan", "Korea", "China", "Taiwan")

    /** Games released on the same day, the one players see as the main one first. Other pairs are already in order. */
    private val PAIRS =
        listOf(
            listOf("pokemonred", "pokemonblue", "pokemongreen"),
            listOf("pokemongold", "pokemonsilver"),
            listOf("pokemonheartgold", "pokemonsoulsilver"),
            listOf("pokemonomegaruby", "pokemonalphasapphire"),
            listOf("pokemonsun", "pokemonmoon"),
            listOf("pokemonultrasun", "pokemonultramoon"),
        )

    private val tables = ConcurrentHashMap<String, Map<String, String>>()
    private val typed = MutableStateFlow<Map<String, Int>?>(null)

    /** The years typed in by the player, by file name. */
    fun typedYears(context: Context): Flow<Map<String, Int>?> {
        if (typed.value == null) {
            typed.value =
                preferences(context).all.mapNotNull { (name, year) -> (year as? Int)?.let { name to it } }.toMap()
        }
        return typed
    }

    /** Null goes back to the year from the table. */
    fun setYear(
        context: Context,
        game: Game,
        year: Int?,
    ) {
        preferences(context)
            .edit()
            .apply { if (year == null) remove(game.fileName) else putInt(game.fileName, year) }
            .apply()
        val current = typed.value.orEmpty()
        typed.value = if (year == null) current - game.fileName else current + (game.fileName to year)
    }

    fun find(
        context: Context,
        game: Game,
        typedYears: Map<String, Int>?,
    ): Int? {
        typedYears?.get(game.fileName)?.let { return it * 100 }
        val table = tables.getOrPut(game.systemId) { load(context, game.systemId) }
        val title = simplify(game.title)
        if (title.isEmpty()) return null

        // Translations and hacks carry extra words, and file names often leave some out.
        val dates =
            table[title]
                ?: (title.length downTo MIN_PARTIAL_LENGTH).firstNotNullOfOrNull { table[title.take(it)] }
                ?: title.takeIf { it.length >= MIN_PARTIAL_LENGTH }?.let { start ->
                    table.keys.filter { it.startsWith(start) }.minByOrNull { it.length }?.let(table::get)
                }
                ?: return null

        val regions =
            when {
                game.tags.any { it in AMERICA } -> "UEJ"
                game.tags.any { it in ASIA } -> "JUE"
                "Europe" in game.tags -> "EUJ"
                else -> "UEJ"
            }
        val byRegion = dates.split(',').associate { it.first() to it.drop(1).toInt() }
        return regions.firstNotNullOfOrNull(byRegion::get)
    }

    /** What decides the order of games from the same month. */
    fun orderName(game: Game): String {
        val title = simplify(game.title)
        PAIRS.forEach { pair ->
            val place = pair.indexOfFirst(title::startsWith)
            if (place >= 0) return "pokemon - ${pair.first()} $place"
        }
        return game.title.lowercase()
    }

    /** Has to give the same result as simplify in tools/release-dates.py. */
    private fun simplify(title: String): String {
        val plain = Normalizer.normalize(NOTES.replace(title, " "), Normalizer.Form.NFD).lowercase().replace("&", " and ")
        return MARKS.replace(plain, "").split(SEPARATORS).filter { it !in SKIPPED_WORDS }.joinToString("")
    }

    private fun load(
        context: Context,
        systemId: String,
    ): Map<String, String> =
        // Many cartridges run on both of the first consoles, and their files come with either extension.
        when (systemId) {
            SystemID.GB.dbname -> read(context, SystemID.GBC) + read(context, SystemID.GB)
            SystemID.GBC.dbname -> read(context, SystemID.GB) + read(context, SystemID.GBC)
            else -> SystemID.entries.firstOrNull { it.dbname == systemId }?.let { read(context, it) }.orEmpty()
        }

    private fun read(
        context: Context,
        system: SystemID,
    ): Map<String, String> =
        runCatching {
            context.assets.open("release-dates/${system.dbname}.tsv").bufferedReader().useLines { lines ->
                lines.filter { '\t' in it }.associate { it.substringBefore('\t') to it.substringAfter('\t') }
            }
        }.onFailure { Timber.w("No release dates for ${system.dbname}") }.getOrDefault(emptyMap())

    private fun preferences(context: Context) = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
}
