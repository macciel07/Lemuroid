package com.swordfish.lemuroid.app.shared.pokemon

import java.io.InputStream

/** What happens to a Pokémon the moment it is traded. [item] is the one it must hold, 0 for none. */
class TradeEvolution(
    val from: Int,
    val item: Int,
    val into: Int,
    val base: BaseStats,
    val abilities: List<Int>,
    val types: List<Int>,
    /** These two only evolve when traded for each other. */
    val needsPartner: Boolean,
)

class BaseStats(
    val hp: Int,
    val attack: Int,
    val defense: Int,
    val speed: Int,
    val specialAttack: Int,
    val specialDefense: Int,
)

/** Names and tables the saves do not carry themselves. Made from PKHeX, see assets/pokemon/data.txt. */
class PokemonData(
    input: InputStream,
) {
    private val lines: List<Pair<String, String>> =
        input.bufferedReader().useLines { all ->
            all.filter { '=' in it }.map { it.substringBefore('=') to it.substringAfter('=') }.toList()
        }

    private val species = value("species").split('|')
    private val nationalGen1 = value("gen1").split(',').map { it.toInt() }
    private val nationalGen3 = value("gen3").split(',').map { it.toInt() }
    private val evolutions: Map<Int, List<TradeEvolution>> =
        lines
            .filter { it.first == "evolve" }
            .map { it.second.split(',') }
            .groupBy({ it[0].toInt() }) { row ->
                val numbers = row.subList(1, 15).map { it.toInt() }
                TradeEvolution(
                    from = numbers[0],
                    item = numbers[1],
                    into = numbers[2],
                    base = BaseStats(numbers[3], numbers[4], numbers[5], numbers[6], numbers[7], numbers[8]),
                    abilities = numbers.subList(9, 12),
                    types = numbers.subList(12, 14),
                    needsPartner = row[15] == "TradeShelmetKarrablast",
                )
            }

    val text1 = TextTable(value("text1"))
    val text2 = TextTable(value("text2"))
    val text3 = TextTable(value("text3"))
    val text4 = TextTable(value("text4"))

    fun name(national: Int): String = species.getOrElse(national) { "?" }

    /** 0 when the number means nothing, like MissingNo. */
    fun fromGen1(internal: Int): Int = nationalGen1.getOrElse(internal) { 0 }

    fun toGen1(national: Int): Int = nationalGen1.indexOf(national)

    fun fromGen3(internal: Int): Int = nationalGen3.getOrElse(internal) { 0 }

    fun toGen3(national: Int): Int = nationalGen3.indexOf(national)

    fun evolutionsOf(
        generation: Int,
        national: Int,
    ): List<TradeEvolution> = evolutions[generation].orEmpty().filter { it.from == national }

    private fun value(key: String) = lines.first { it.first == key }.second
}

/** The characters of the older games, which had their own. */
class TextTable(
    source: String,
) {
    private val characters: List<Char?> = source.split(',').map { if (it.isEmpty()) null else it.toInt(16).toChar() }
    private val codes: Map<Char, Int> =
        characters
            .withIndex()
            .filter { it.value != null }
            .reversed()
            .associate { it.value!! to it.index }

    fun character(code: Int): Char? = characters.getOrNull(code)

    /** Null when some character does not exist there. */
    fun encode(text: String): List<Int>? = text.map { codes[it] ?: return null }
}
