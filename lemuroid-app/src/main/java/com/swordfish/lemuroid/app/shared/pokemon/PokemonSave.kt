package com.swordfish.lemuroid.app.shared.pokemon

enum class PokemonGame(
    val generation: Int,
    val badgeCount: Int,
    val dexSize: Int,
    /** Items above this number do not exist in this game. */
    val lastItem: Int = Int.MAX_VALUE,
) {
    RED_BLUE_YELLOW(1, 8, 151),
    GOLD_SILVER(2, 16, 251),
    CRYSTAL(2, 16, 251),
    RUBY_SAPPHIRE(3, 8, 386, 346),
    EMERALD(3, 8, 386, 376),
    FIRERED_LEAFGREEN(3, 8, 386, 374),
    DIAMOND_PEARL(4, 8, 493, 464),
    PLATINUM(4, 8, 493, 467),
    HEARTGOLD_SOULSILVER(4, 16, 493, 536),
    BLACK_WHITE(5, 8, 649, 632),
    BLACK2_WHITE2(5, 8, 649, 638),
    X_Y(6, 8, 721),
    OMEGA_RUBY_ALPHA_SAPPHIRE(6, 8, 721),

    /** These count the stamps of the trials. */
    SUN_MOON(7, 15, 802),
    ULTRA_SUN_ULTRA_MOON(7, 15, 807),
}

/** What a save inside the game says, as of the last time the player saved there. */
abstract class PokemonSave(
    val game: PokemonGame,
    protected val bytes: ByteArray,
    protected val tables: PokemonData,
) {
    abstract val trainer: String
    abstract val hours: Int
    abstract val minutes: Int
    abstract val badges: Int
    abstract val caught: Int
    abstract val seen: Int
    abstract val party: List<Entity>

    open val canTrade: Boolean = true

    /** Replaces a member of the party. */
    abstract fun put(
        slot: Int,
        entity: Entity,
    )

    abstract fun hasSeen(national: Int): Boolean

    /** Writes it down in the Pokédex. */
    abstract fun register(entity: Entity)

    /** The whole file again, with its checksums right. */
    abstract fun export(): ByteArray

    companion object {
        /** Null when this is not the save of a Pokémon game we know, or it is damaged. */
        fun open(
            bytes: ByteArray,
            tables: PokemonData,
        ): PokemonSave? {
            val copy = bytes.copyOf()
            val save =
                when {
                    bytes.size in GameBoySave.SIZE until GbaSave.SIZE -> GameBoySave.open(copy, tables)
                    bytes.size in GbaSave.SIZE..GbaSave.SIZE + GbaSave.MAX_EXTRA -> GbaSave.open(copy, tables)
                    N3dsSave.isSize(bytes.size) -> N3dsSave.open(copy, tables)
                    bytes.size >= DsSave.SIZE -> Gen4Save.open(copy, tables) ?: Gen5Save.open(copy, tables)
                    else -> null
                } ?: return null
            return save.takeIf { runCatching { it.party.all(Entity::isIntact) }.getOrDefault(false) }
        }
    }
}

/** Red, Blue, Yellow, Gold, Silver and Crystal, the western versions. */
class GameBoySave private constructor(
    game: PokemonGame,
    bytes: ByteArray,
    tables: PokemonData,
    private val at: Places,
) : PokemonSave(game, bytes, tables) {
    private class Places(
        val trainer: Int,
        val time: Int,
        val badges: Int,
        val badgeBits: Int,
        val caught: Int,
        val seen: Int,
        val party: Int,
        val body: Int,
    )

    private val first = game.generation == 1
    private val text = if (first) tables.text1 else tables.text2
    private val count get() = bytes.u8(at.party)
    private val bodies = at.party + 8
    private val trainers = bodies + 6 * at.body
    private val nicknames = trainers + 6 * NAME

    override val trainer: String
        get() =
            (at.trainer until at.trainer + 7)
                .map { bytes.u8(it) }
                .takeWhile { it != 0x50 }
                .mapNotNull { text.character(it) }
                .joinToString("")

    // The first games keep a flag for "more than 255 hours" in the middle, the second ones a longer number.
    override val hours get() = if (first) bytes.u8(at.time) else bytes.big16(at.time)
    override val minutes get() = bytes.u8(at.time + 2)
    override val badges get() = bytes.countBits(at.badges, at.badgeBits)
    override val caught get() = bytes.countBits(at.caught, game.dexSize)
    override val seen get() = bytes.countBits(at.seen, game.dexSize)

    override val party
        get() =
            (0 until count).map { slot ->
                GameBoyEntity(
                    game.generation,
                    tables,
                    body = bytes.copyOfRange(bodies + slot * at.body, bodies + (slot + 1) * at.body),
                    trainerBytes = bytes.copyOfRange(trainers + slot * NAME, trainers + (slot + 1) * NAME),
                    nicknameBytes = bytes.copyOfRange(nicknames + slot * NAME, nicknames + (slot + 1) * NAME),
                    isEgg = !first && bytes.u8(at.party + 1 + slot) == EGG,
                )
            }

    override fun put(
        slot: Int,
        entity: Entity,
    ) {
        entity as GameBoyEntity
        bytes.put8(at.party + 1 + slot, if (entity.isEgg) EGG else entity.internal)
        entity.body.copyInto(bytes, bodies + slot * at.body)
        entity.trainerBytes.copyInto(bytes, trainers + slot * NAME)
        entity.nicknameBytes.copyInto(bytes, nicknames + slot * NAME)
    }

    override fun hasSeen(national: Int) = bytes.bit(at.seen, national - 1)

    override fun register(entity: Entity) {
        bytes.setBit(at.caught, entity.national - 1)
        bytes.setBit(at.seen, entity.national - 1)
    }

    override fun export(): ByteArray {
        when (game) {
            PokemonGame.RED_BLUE_YELLOW -> bytes.put8(FIRST_CHECKSUM, firstChecksum(bytes))
            PokemonGame.CRYSTAL -> {
                listOf(0x2D0D, 0x1F0D).forEach { bytes.put16(it, secondChecksum(bytes, CRYSTAL_END)) }
                bytes.copyInto(bytes, 0x1209, 0x2009, 0x2009 + 0xB7A)
            }
            else -> {
                listOf(0x2D69, 0x7E6D).forEach { bytes.put16(it, secondChecksum(bytes, GOLD_END)) }
                // The second copy is spread over the free corners of the cartridge.
                bytes.copyInto(bytes, 0x15C7, 0x2009, 0x222F)
                bytes.copyInto(bytes, 0x3D69, 0x222F, 0x23D9)
                bytes.copyInto(bytes, 0x0C6B, 0x23D9, 0x2856)
                bytes.copyInto(bytes, 0x7E39, 0x2856, 0x288A)
                bytes.copyInto(bytes, 0x10E8, 0x288A, 0x2D69)
            }
        }
        return bytes
    }

    companion object {
        const val SIZE = 0x8000
        private const val NAME = 11
        private const val EGG = 0xFD
        private const val FIRST_CHECKSUM = 0x3523
        private const val GOLD_END = 0x2D68
        private const val CRYSTAL_END = 0x2B82

        private val RED = Places(0x2598, 0x2CED, 0x2602, 8, 0x25A3, 0x25B6, 0x2F2C, 44)
        private val GOLD = Places(0x200B, 0x2053, 0x23E4, 16, 0x2A4C, 0x2A6C, 0x288A, 48)
        private val CRYSTAL = Places(0x200B, 0x2052, 0x23E5, 16, 0x2A27, 0x2A47, 0x2865, 48)

        fun open(
            bytes: ByteArray,
            tables: PokemonData,
        ): GameBoySave? {
            val (game, places) =
                when {
                    isList(bytes, RED) && bytes.u8(FIRST_CHECKSUM) == firstChecksum(bytes) ->
                        PokemonGame.RED_BLUE_YELLOW to RED
                    isList(bytes, GOLD) && bytes.u16(0x2D69) == secondChecksum(bytes, GOLD_END) ->
                        PokemonGame.GOLD_SILVER to GOLD
                    isList(bytes, CRYSTAL) && bytes.u16(0x2D0D) == secondChecksum(bytes, CRYSTAL_END) ->
                        PokemonGame.CRYSTAL to CRYSTAL
                    else -> return null
                }
            return GameBoySave(game, bytes, tables, places)
        }

        private fun isList(
            bytes: ByteArray,
            places: Places,
        ): Boolean {
            val count = bytes.u8(places.party)
            return count in 1..6 && bytes.u8(places.party + 1 + count) == 0xFF
        }

        private fun firstChecksum(bytes: ByteArray) = (0x2598 until FIRST_CHECKSUM).sumOf { bytes.u8(it) }.inv() and 0xFF

        private fun secondChecksum(
            bytes: ByteArray,
            end: Int,
        ) = (0x2009..end).sumOf { bytes.u8(it) } and 0xFFFF
    }
}

/** Ruby, Sapphire, Emerald, FireRed and LeafGreen. The save is cut in sectors that change places every time. */
class GbaSave private constructor(
    game: PokemonGame,
    bytes: ByteArray,
    tables: PokemonData,
    private val at: Places,
    /** Where each sector of the newest save is, by its number. */
    private val sectors: List<Int>,
) : PokemonSave(game, bytes, tables) {
    private class Places(
        val party: Int,
        val flags: Int,
        val firstBadge: Int,
        val seenAgain: List<Int>,
    )

    private fun small(offset: Int) = sectors[0] + offset

    /** The second part of the save, in four sectors. */
    private fun large(offset: Int) = sectors[1 + offset / USED] + offset % USED

    override val trainer: String
        get() =
            (0 until 7)
                .map { bytes.u8(small(it)) }
                .takeWhile { it != 0xFF }
                .mapNotNull { tables.text3.character(it) }
                .joinToString("")
    override val hours get() = bytes.u16(small(0x0E))
    override val minutes get() = bytes.u8(small(0x10))
    override val badges
        get() =
            (at.firstBadge until at.firstBadge + 8).count { flag ->
                bytes.u8(large(at.flags + flag / 8)) shr (flag % 8) and 1 == 1
            }
    override val caught get() = bytes.countBits(small(CAUGHT), game.dexSize)
    override val seen get() = bytes.countBits(small(SEEN), game.dexSize)

    override val party: List<Gen3Entity>
        get() =
            (0 until bytes.u8(large(at.party))).map { slot ->
                // A Pokémon can lie across two sectors.
                val raw = ByteArray(Gen3Entity.SIZE) { bytes[large(memberAt(slot) + it)] }
                Gen3Entity.read(tables, raw, 0)
            }

    private fun memberAt(slot: Int) = at.party + 4 + slot * Gen3Entity.SIZE

    override fun put(
        slot: Int,
        entity: Entity,
    ) {
        (entity as Gen3Entity).encrypted().forEachIndexed { index, byte -> bytes[large(memberAt(slot) + index)] = byte }
    }

    override fun hasSeen(national: Int) = bytes.bit(small(SEEN), national - 1)

    override fun register(entity: Entity) {
        val index = entity.national - 1
        // The pattern of the first one is what the Pokédex draws.
        if (!hasSeen(entity.national)) {
            when (entity.national) {
                UNOWN -> bytes.put32(small(0x1C), (entity as Gen3Entity).personality)
                SPINDA -> bytes.put32(small(0x20), (entity as Gen3Entity).personality)
            }
        }
        bytes.setBit(small(CAUGHT), index)
        bytes.setBit(small(SEEN), index)
        at.seenAgain.forEach { place -> bytes.setBit(large(place + index / 8), index % 8) }
    }

    override fun export(): ByteArray {
        sectors.forEach { bytes.put16(it + 0xFF6, checksum(bytes, it)) }
        return bytes
    }

    companion object {
        const val SIZE = 0x20000

        /** mGBA keeps the clock of the cartridge after the save. */
        const val MAX_EXTRA = 0x1000
        private const val SECTOR = 0x1000
        private const val USED = 0xF80
        private const val PER_SAVE = 14
        private const val CAUGHT = 0x28
        private const val SEEN = 0x5C
        private const val UNOWN = 201
        private const val SPINDA = 327

        private val RUBY = Places(0x234, 0x1220, 0x807, listOf(0x938, 0x3A8C))
        private val EMERALD = Places(0x234, 0x1270, 0x867, listOf(0x988, 0x3B24))
        private val FIRERED = Places(0x34, 0xEE0, 0x820, listOf(0x5F8, 0x3A18))

        fun open(
            bytes: ByteArray,
            tables: PokemonData,
        ): GbaSave? {
            val sectors =
                (0..1)
                    .mapNotNull { sectorsOf(bytes, it) }
                    .maxByOrNull { bytes.u32(it[0] + 0xFFC).let { counter -> if (counter == 0xFFFFFFFF) -1 else counter } }
                    ?: return null

            val mark = bytes.u32(sectors[0] + 0xAC)
            val (game, places) =
                when {
                    mark == 1L -> PokemonGame.FIRERED_LEAFGREEN to FIRERED
                    mark != 0L && (0x890 until 0xF2C).any { bytes[sectors[0] + it] != 0.toByte() } ->
                        PokemonGame.EMERALD to EMERALD
                    else -> PokemonGame.RUBY_SAPPHIRE to RUBY
                }
            return GbaSave(game, bytes, tables, places, sectors).takeIf { bytes.u8(it.large(places.party)) in 1..6 }
        }

        /** Null when this half does not hold a complete and healthy save. */
        private fun sectorsOf(
            bytes: ByteArray,
            half: Int,
        ): List<Int>? {
            val found = IntArray(PER_SAVE) { -1 }
            repeat(PER_SAVE) { index ->
                val start = (half * PER_SAVE + index) * SECTOR
                val number = bytes.u16(start + 0xFF4)
                val healthy = bytes.u32(start + 0xFF8) == 0x08012025L && bytes.u16(start + 0xFF6) == checksum(bytes, start)
                if (number >= PER_SAVE || !healthy) return null
                found[number] = start
            }
            return found.toList().takeIf { -1 !in it }
        }

        private fun checksum(
            bytes: ByteArray,
            start: Int,
        ): Int {
            val sum = (start until start + USED step 4).sumOf { bytes.u32(it) }
            return ((sum and 0xFFFF) + (sum shr 16 and 0xFFFF)).toInt() and 0xFFFF
        }
    }
}
