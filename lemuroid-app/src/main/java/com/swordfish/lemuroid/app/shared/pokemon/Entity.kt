package com.swordfish.lemuroid.app.shared.pokemon

import java.util.Locale
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.sqrt

/** One Pokémon taken out of a save, already readable. Changing it does not touch the save. */
abstract class Entity(
    val generation: Int,
    protected val tables: PokemonData,
) {
    abstract val national: Int
    abstract val level: Int
    abstract val nickname: String
    abstract val trainer: String
    abstract val item: Int
    abstract val isEgg: Boolean
    abstract val isShiny: Boolean
    open val form: Int = 0
    open val hasMail: Boolean = false

    /** False when the data is broken, or comes from a modified game that uses other numbers. */
    abstract val isIntact: Boolean

    /** What the games do to everyone who changes hands. */
    abstract fun settle()

    /** [evolution] has to be one of this Pokémon's. Its item is used up. */
    abstract fun evolve(evolution: TradeEvolution)

    /** How the game writes the name of a species when there is no nickname. */
    protected fun defaultName(national: Int): String =
        tables.name(national).let { if (generation <= 4) it.uppercase(Locale.ROOT) else it }
}

/** Game Boy and Game Boy Color: nothing is encrypted, and both names live outside of the body. */
class GameBoyEntity(
    generation: Int,
    tables: PokemonData,
    val body: ByteArray,
    val trainerBytes: ByteArray,
    val nicknameBytes: ByteArray,
    override val isEgg: Boolean,
) : Entity(generation, tables) {
    private val first = generation == 1
    private val text = if (first) tables.text1 else tables.text2
    private val genes get() = body.big16(if (first) 0x1B else 0x15)

    /** The number this game uses in its lists. */
    val internal: Int get() = body.u8(0)
    override val national get() = if (first) tables.fromGen1(internal) else internal
    override val level get() = body.u8(if (first) 0x21 else 0x1F)
    override val nickname get() = read(nicknameBytes)
    override val trainer get() = read(trainerBytes)
    override val item get() = if (first) 0 else body.u8(1)
    override val hasMail get() = !first && (item == 0x9E || item in 0xB5..0xBD)
    override val isShiny: Boolean
        get() = !first && genes and 0xFFF == 0xAAA && (genes shr 12) and 2 != 0
    override val isIntact get() = national in 1..(if (first) 151 else 251) && level in 1..100

    override fun settle() {
        if (!first && !isEgg) body.put8(0x1B, STARTING_FRIENDSHIP)
    }

    override fun evolve(evolution: TradeEvolution) {
        val named = nickname == defaultName(national)
        body.put8(0, if (first) tables.toGen1(evolution.into) else evolution.into)
        if (first) {
            body.put8(5, evolution.types[0])
            body.put8(6, evolution.types[1])
        } else if (evolution.item != 0) {
            body.put8(1, 0)
        }
        if (named) {
            text.encode(defaultName(evolution.into))?.let { codes ->
                nicknameBytes.fill(END.toByte())
                codes.forEachIndexed { index, code -> nicknameBytes.put8(index, code) }
            }
        }

        val base = evolution.base
        val attack = genes shr 12 and 15
        val defense = genes shr 8 and 15
        val speed = genes shr 4 and 15
        val special = genes and 15
        val health = (attack and 1 shl 3) or (defense and 1 shl 2) or (speed and 1 shl 1) or (special and 1)
        val effort = if (first) 0x11 else 0x0B

        fun stat(
            base: Int,
            gene: Int,
            index: Int,
        ): Int {
            val bonus = min(255, ceil(sqrt(body.big16(effort + index * 2).toDouble())).toInt()) shr 2
            return (2 * (base + gene) + bonus) * level / 100 + 5
        }

        val current = if (first) 0x01 else 0x22
        val stats = if (first) 0x22 else 0x24
        val most = stat(base.hp, health, 0) + level + 5
        body.putBig16(current, (body.big16(current) + most - body.big16(stats)).coerceIn(0, most))
        body.putBig16(stats, most)
        body.putBig16(stats + 2, stat(base.attack, attack, 1))
        body.putBig16(stats + 4, stat(base.defense, defense, 2))
        body.putBig16(stats + 6, stat(base.speed, speed, 3))
        body.putBig16(stats + 8, stat(base.specialAttack, special, 4))
        if (!first) body.putBig16(stats + 10, stat(base.specialDefense, special, 4))
    }

    private fun read(bytes: ByteArray): String =
        bytes
            .map { it.toInt() and 0xFF }
            .takeWhile { it != END }
            .mapNotNull { text.character(it) }
            .joinToString("")

    private companion object {
        const val END = 0x50
    }
}

/** From the GBA on: shuffled and encrypted at rest, [data] is the plain version with the blocks in order. */
abstract class ModernEntity(
    generation: Int,
    tables: PokemonData,
    val data: ByteArray,
) : Entity(generation, tables) {
    protected abstract val stats: Int
    protected abstract val genesAt: Int
    protected abstract val effort: Int
    protected abstract val shinyOdds: Int
    protected abstract val owner: Long
    protected open val nature: Int get() = (personality % 25).toInt()
    val personality: Long get() = data.u32(if (generation >= 6) 0x18 else 0)
    override val isEgg get() = data.u32(genesAt) shr 30 and 1 == 1L
    override val isShiny: Boolean
        get() {
            val mixed = personality xor owner
            return ((mixed shr 16) xor mixed) and 0xFFFF < shinyOdds
        }

    protected fun recalculate(base: BaseStats) {
        val genes = data.u32(genesAt)

        // Everything is stored in the order health, attack, defense, speed, special attack and defense.
        fun stat(
            base: Int,
            index: Int,
        ): Int {
            val gene = (genes shr (index * 5) and 31).toInt()
            val raw = (gene + 2 * base + data.u8(effort + index) / 4) * level / 100 + 5
            val up = nature / 5 == index - 1
            val down = nature % 5 == index - 1
            return if (up == down) raw else raw * (if (up) 110 else 90) / 100
        }

        val most = ((genes and 31).toInt() + 2 * base.hp + data.u8(effort) / 4 + 100) * level / 100 + 10
        data.put16(stats, (data.u16(stats) + most - data.u16(stats + 2)).coerceIn(0, most))
        data.put16(stats + 2, most)
        data.put16(stats + 4, stat(base.attack, 1))
        data.put16(stats + 6, stat(base.defense, 2))
        data.put16(stats + 8, stat(base.speed, 3))
        data.put16(stats + 10, stat(base.specialAttack, 4))
        data.put16(stats + 12, stat(base.specialDefense, 5))
    }

    protected fun readWide(
        offset: Int,
        characters: Int,
        decode: (Int) -> Char?,
    ): String =
        (0 until characters)
            .map { data.u16(offset + it * 2) }
            .takeWhile { it != 0xFFFF && it != 0 }
            .mapNotNull(decode)
            .joinToString("")
}

class Gen3Entity(
    tables: PokemonData,
    data: ByteArray,
) : ModernEntity(3, tables, data) {
    override val stats = 0x56
    override val genesAt = 0x48
    override val effort = 0x38
    override val shinyOdds = 8
    override val owner get() = data.u32(4)
    override val national get() = tables.fromGen3(data.u16(0x20))
    override val level get() = data.u8(0x54)
    override val item get() = data.u16(0x22)
    override val hasMail get() = item in 121..132
    override val nickname get() = read(0x08, 10)
    override val trainer get() = read(0x14, 7)
    override val isIntact
        get() = data.sumOfWords(0x20 until STORED) == data.u16(0x1C) && national in 1..386 && level in 1..100

    override fun settle() {
        if (!isEgg) data.put8(0x29, STARTING_FRIENDSHIP)
        data.put8(0x55, 0xFF)
        seal()
    }

    override fun evolve(evolution: TradeEvolution) {
        val named = nickname == defaultName(national)
        data.put16(0x20, tables.toGen3(evolution.into))
        if (evolution.item != 0) data.put16(0x22, 0)
        if (named) {
            tables.text3.encode(defaultName(evolution.into))?.let { codes ->
                data.fill(0xFF.toByte(), 0x08, 0x08 + 10)
                codes.forEachIndexed { index, code -> data.put8(0x08 + index, code) }
            }
        }
        recalculate(evolution.base)
        seal()
    }

    private fun seal() = data.put16(0x1C, data.sumOfWords(0x20 until STORED))

    private fun read(
        offset: Int,
        length: Int,
    ): String =
        (offset until offset + length)
            .map { data.u8(it) }
            .takeWhile { it != 0xFF }
            .mapNotNull { tables.text3.character(it) }
            .joinToString("")

    fun encrypted(): ByteArray = data.copyOf().also { Scramble.encryptGba(it) }

    companion object {
        const val SIZE = 100
        private const val STORED = 80

        fun read(
            tables: PokemonData,
            save: ByteArray,
            offset: Int,
        ) = Gen3Entity(tables, save.copyOfRange(offset, offset + SIZE).also { Scramble.decryptGba(it) })
    }
}

class DsEntity(
    generation: Int,
    tables: PokemonData,
    data: ByteArray,
) : ModernEntity(generation, tables, data) {
    override val stats = 0x8E
    override val genesAt = 0x38
    override val effort = 0x18
    override val shinyOdds = 8
    override val owner get() = data.u32(0x0C)
    override val national get() = data.u16(0x08)
    override val level get() = data.u8(0x8C)
    override val item get() = data.u16(0x0A)
    override val form get() = data.u8(0x40) shr 3
    override val hasMail get() = item in 137..148
    override val nickname get() = readWide(0x48, 11, ::decode)
    override val trainer get() = readWide(0x68, 8, ::decode)
    override val nature get() = if (generation == 5) data.u8(0x41) else super.nature
    val isFemale get() = data.u8(0x40) and 2 != 0
    override val isIntact
        get() =
            data.sumOfWords(8 until STORED) == data.u16(6) &&
                national in 1..(if (generation == 4) 493 else 649) &&
                level in 1..100

    override fun settle() {
        if (!isEgg) data.put8(0x14, STARTING_FRIENDSHIP)
        // The decorations of its ball belong to the album of the other game.
        if (generation == 4) data.put8(0x8D, 0)
        seal()
    }

    override fun evolve(evolution: TradeEvolution) {
        val nicknamed = data.u32(genesAt) shr 31 and 1 == 1L
        val named = !nicknamed && nickname == defaultName(national)
        data.put16(0x08, evolution.into)
        if (evolution.item != 0) data.put16(0x0A, 0)
        val hidden = generation == 5 && data.u8(0x42) and 1 == 1 && evolution.abilities[2] != 0
        val second = (if (generation == 5) personality shr 16 else personality) and 1 == 1L
        val ability = evolution.abilities[if (hidden) 2 else if (second && evolution.abilities[1] != 0) 1 else 0]
        data.put8(0x15, ability)
        if (named) {
            val name = defaultName(evolution.into)
            val codes = if (generation == 4) tables.text4.encode(name) else name.map { it.code }
            codes?.let {
                data.fill(0xFF.toByte(), 0x48, 0x48 + 22)
                it.forEachIndexed { index, code -> data.put16(0x48 + index * 2, code) }
            }
        }
        recalculate(evolution.base)
        seal()
    }

    private fun decode(code: Int): Char? = if (generation == 4) tables.text4.character(code) else code.toChar()

    private fun seal() = data.put16(6, data.sumOfWords(8 until STORED))

    fun encrypted(): ByteArray = data.copyOf().also { Scramble.encryptDs(it) }

    companion object {
        const val STORED = 136

        fun read(
            generation: Int,
            tables: PokemonData,
            save: ByteArray,
            offset: Int,
        ): DsEntity {
            val size = if (generation == 4) 236 else 220
            return DsEntity(
                generation,
                tables,
                save.copyOfRange(offset, offset + size).also { Scramble.decryptDs(it) },
            )
        }
    }
}

/** 3DS. Only for looking at. */
class N3dsEntity(
    generation: Int,
    tables: PokemonData,
    data: ByteArray,
) : ModernEntity(generation, tables, data) {
    override val stats = 0xF0
    override val genesAt = 0x74
    override val effort = 0x1E
    override val shinyOdds = 16
    override val owner get() = data.u32(0x0C)
    override val national get() = data.u16(0x08)
    override val level get() = data.u8(0xEC)
    override val item get() = data.u16(0x0A)
    override val form get() = data.u8(0x1D) shr 3
    override val nickname get() = readWide(0x40, 12) { it.toChar() }
    override val trainer get() = readWide(0xB0, 12) { it.toChar() }
    override val isIntact
        get() = data.sumOfWords(8 until 232) == data.u16(6) && national in 1..807 && level in 1..100

    override fun settle() = error("Read only")

    override fun evolve(evolution: TradeEvolution) = error("Read only")

    companion object {
        const val SIZE = 260

        fun read(
            generation: Int,
            tables: PokemonData,
            save: ByteArray,
            offset: Int,
        ) = N3dsEntity(
            generation,
            tables,
            save.copyOfRange(offset, offset + SIZE).also { Scramble.decrypt3ds(it) },
        )
    }
}

private const val STARTING_FRIENDSHIP = 70
