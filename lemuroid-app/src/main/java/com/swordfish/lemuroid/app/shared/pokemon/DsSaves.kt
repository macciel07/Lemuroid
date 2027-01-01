package com.swordfish.lemuroid.app.shared.pokemon

object DsSave {
    const val SIZE = 0x80000
}

/** Diamond, Pearl, Platinum, HeartGold and SoulSilver. Two copies take turns, each with a counter. */
class Gen4Save private constructor(
    game: PokemonGame,
    bytes: ByteArray,
    tables: PokemonData,
    private val at: Places,
    private val start: Int,
) : PokemonSave(game, bytes, tables) {
    private class Places(
        val game: PokemonGame,
        val size: Int,
        val footer: Int,
        val trainer: Int,
        val party: Int,
        val dex: Int,
    )

    private val person = start + at.trainer
    private val dex = start + at.dex + 4
    private val members = start + at.party

    override val trainer: String
        get() =
            (0 until 8)
                .map { bytes.u16(person + it * 2) }
                .takeWhile { it != 0xFFFF }
                .mapNotNull { tables.text4.character(it) }
                .joinToString("")
    override val hours get() = bytes.u16(person + 0x22)
    override val minutes get() = bytes.u8(person + 0x24)
    override val badges
        get() =
            bytes.countBits(person + 0x1A, 8) +
                if (game == PokemonGame.HEARTGOLD_SOULSILVER) bytes.countBits(person + 0x1F, 8) else 0
    override val caught get() = bytes.countBits(dex, game.dexSize)
    override val seen get() = bytes.countBits(dex + REGION, game.dexSize)
    override val party
        get() = (0 until bytes.u8(members - 4)).map { DsEntity.read(4, tables, bytes, members + it * MEMBER) }

    override fun put(
        slot: Int,
        entity: Entity,
    ) {
        (entity as DsEntity).encrypted().copyInto(bytes, members + slot * MEMBER)
    }

    override fun hasSeen(national: Int) = bytes.bit(dex + REGION, national - 1)

    override fun register(entity: Entity) {
        val index = entity.national - 1
        val female = (entity as DsEntity).isFemale
        val known = hasSeen(entity.national)
        // Two more tables remember which gender came first and whether the other one was seen too.
        if (!known) {
            if (entity.national == SPINDA) bytes.put32(dex + 4 * REGION, entity.personality)
            if (female) {
                bytes.setBit(dex + 2 * REGION, index)
                bytes.setBit(dex + 3 * REGION, index)
            }
        } else {
            val firstFemale = bytes.bit(dex + 2 * REGION, index)
            val place = dex + 3 * REGION + index / 8
            val mask = 1 shl (index % 8)
            if (female && !firstFemale) bytes.put8(place, bytes.u8(place) or mask)
            if (!female && firstFemale) bytes.put8(place, bytes.u8(place) and mask.inv())
        }
        bytes.setBit(dex, index)
        bytes.setBit(dex + REGION, index)
    }

    override fun export(): ByteArray {
        bytes.put16(start + at.size - 2, bytes.crc16(start, at.size - at.footer))
        return bytes
    }

    companion object {
        private const val COPY = 0x40000
        private const val MEMBER = 236
        private const val REGION = 0x40
        private const val SPINDA = 327

        private val GAMES =
            listOf(
                Places(PokemonGame.DIAMOND_PEARL, 0xC100, 0x14, 0x64, 0x98, 0x12DC),
                Places(PokemonGame.PLATINUM, 0xCF2C, 0x14, 0x68, 0xA0, 0x1328),
                Places(PokemonGame.HEARTGOLD_SOULSILVER, 0xF628, 0x10, 0x64, 0x98, 0x12B8),
            )

        fun open(
            bytes: ByteArray,
            tables: PokemonData,
        ): Gen4Save? {
            for (places in GAMES) {
                val copies = listOf(0, COPY).filter { isHealthy(bytes, it, places) }
                val newest =
                    copies.maxWithOrNull(
                        compareBy({ counter(bytes, it + places.size - 0x14) }, { counter(bytes, it + places.size - 0x10) }),
                    ) ?: continue
                return Gen4Save(places.game, bytes, tables, places, newest)
                    .takeIf { bytes.u8(newest + places.party - 4) in 1..6 }
            }
            return null
        }

        private fun counter(
            bytes: ByteArray,
            offset: Int,
        ): Long = bytes.u32(offset).let { if (it == 0xFFFFFFFF) -1 else it }

        private fun isHealthy(
            bytes: ByteArray,
            start: Int,
            places: Places,
        ): Boolean {
            val end = start + places.size
            return bytes.u32(end - 0xC) == places.size.toLong() &&
                bytes.u32(end - 8).let { it == 0x20060623L || it == 0x20070903L } &&
                bytes.u16(end - 2) == bytes.crc16(start, places.size - places.footer)
        }
    }
}

/** Black, White and their sequels. Many blocks with a checksum each, and a table that repeats them all. */
class Gen5Save private constructor(
    game: PokemonGame,
    bytes: ByteArray,
    tables: PokemonData,
    private val at: Places,
) : PokemonSave(game, bytes, tables) {
    private class Block(
        val start: Int,
        val length: Int,
        val checksum: Int,
        /** Its place in the table. */
        val copy: Int,
    )

    private class Places(
        val game: PokemonGame,
        val table: Block,
        val dex: Block,
        val badges: Int,
    )

    private val party0 = Block(0x18E00, 0x0534, 0x19336, at.table.start + 0x34)
    private val dex = at.dex.start + 8

    override val trainer: String
        get() =
            (0 until 8)
                .map { bytes.u16(PERSON + 4 + it * 2) }
                .takeWhile { it != 0xFFFF && it != 0 }
                .map { it.toChar() }
                .joinToString("")
    override val hours get() = bytes.u16(PERSON + 0x24)
    override val minutes get() = bytes.u8(PERSON + 0x26)
    override val badges get() = bytes.countBits(at.badges, 8)
    override val caught get() = bytes.countBits(dex, game.dexSize)
    override val seen get() = (1..game.dexSize).count(::hasSeen)
    override val party
        get() =
            (0 until bytes.u8(party0.start + 4)).map {
                DsEntity.read(5, tables, bytes, party0.start + 8 + it * MEMBER)
            }

    override fun put(
        slot: Int,
        entity: Entity,
    ) {
        (entity as DsEntity).encrypted().copyInto(bytes, party0.start + 8 + slot * MEMBER)
    }

    override fun hasSeen(national: Int) = (1..4).any { bytes.bit(dex + it * REGION, national - 1) }

    override fun register(entity: Entity) {
        entity as DsEntity
        val index = entity.national - 1
        val look = (if (entity.isShiny) 2 else 0) + (if (entity.isFemale) 1 else 0)
        val shown = (5..8).any { bytes.bit(dex + it * REGION, index) }
        if (!hasSeen(entity.national) && entity.national == SPINDA) {
            bytes.put32(at.dex.start + at.dex.length - 4, entity.personality)
        }
        bytes.setBit(dex, index)
        bytes.setBit(dex + (1 + look) * REGION, index)
        if (!shown) bytes.setBit(dex + (5 + look) * REGION, index)
    }

    override fun export(): ByteArray {
        listOf(party0, at.dex).forEach { block ->
            val sum = bytes.crc16(block.start, block.length)
            bytes.put16(block.checksum, sum)
            bytes.put16(block.copy, sum)
        }
        bytes.put16(at.table.checksum, bytes.crc16(at.table.start, at.table.length))
        return bytes
    }

    private fun isHealthy(block: Block): Boolean {
        val sum = bytes.crc16(block.start, block.length)
        return bytes.u16(block.checksum) == sum && bytes.u16(block.copy) == sum
    }

    companion object {
        private const val PERSON = 0x19400
        private const val MEMBER = 220
        private const val REGION = 0x54
        private const val SPINDA = 327

        private val GAMES =
            listOf(
                Places(
                    PokemonGame.BLACK_WHITE,
                    table = Block(0x23F00, 0x8C, 0x23F9A, 0x23F9A),
                    dex = Block(0x21600, 0x4D4, 0x21AD6, 0x23F6E),
                    badges = 0x21204,
                ),
                Places(
                    PokemonGame.BLACK2_WHITE2,
                    table = Block(0x25F00, 0x94, 0x25FA2, 0x25FA2),
                    dex = Block(0x21400, 0x4DC, 0x218DE, 0x25F6C),
                    badges = 0x21104,
                ),
            )

        fun open(
            bytes: ByteArray,
            tables: PokemonData,
        ): Gen5Save? =
            GAMES
                .firstOrNull { bytes.u16(it.table.checksum) == bytes.crc16(it.table.start, it.table.length) }
                ?.let { Gen5Save(it.game, bytes, tables, it) }
                ?.takeIf {
                    it.isHealthy(it.party0) && it.isHealthy(it.at.dex) && bytes.u8(it.party0.start + 4) in 1..6
                }
    }
}

/** X and Y up to Ultra Sun and Ultra Moon. Only for looking at. */
class N3dsSave private constructor(
    game: PokemonGame,
    bytes: ByteArray,
    tables: PokemonData,
    private val at: Places,
) : PokemonSave(game, bytes, tables) {
    private class Places(
        val game: PokemonGame,
        val size: Int,
        val person: Int,
        val time: Int,
        val party: Int,
        val dex: Int,
        val misc: Int,
    )

    private val old = game.generation == 6
    private val dex = at.dex + if (old) 0x08 else 0x88
    private val firstSeen = dex + if (old) 0x60 else 0x68
    private val region = if (old) 0x60 else 0x8C

    override val canTrade = false
    override val trainer: String
        get() =
            (0 until 12)
                .map { bytes.u16(at.person + (if (old) 0x48 else 0x38) + it * 2) }
                .takeWhile { it != 0 }
                .map { it.toChar() }
                .joinToString("")
    override val hours get() = bytes.u16(at.time)
    override val minutes get() = bytes.u8(at.time + 2)
    override val badges
        get() = if (old) bytes.countBits(at.misc + 0x0C, 8) else (4 until 19).count { bytes.bit(at.misc + 0x08, it) }
    override val caught
        get() =
            (0 until game.dexSize).count {
                // X and Y write down separately the ones that came from older games.
                bytes.bit(dex, it) || (game == PokemonGame.X_Y && it < 649 && bytes.bit(at.dex + 0x64C, it))
            }
    override val seen get() = (1..game.dexSize).count(::hasSeen)
    override val party
        get() =
            (0 until bytes.u8(at.party + 6 * N3dsEntity.SIZE)).map {
                N3dsEntity.read(game.generation, tables, bytes, at.party + it * N3dsEntity.SIZE)
            }

    override fun hasSeen(national: Int) = (0..3).any { bytes.bit(firstSeen + it * region, national - 1) }

    override fun put(
        slot: Int,
        entity: Entity,
    ) = error("Read only")

    override fun register(entity: Entity) = error("Read only")

    override fun export(): ByteArray = error("Read only")

    companion object {
        private val GAMES =
            listOf(
                Places(PokemonGame.X_Y, 0x65600, 0x14000, 0x1800, 0x14200, 0x15000, 0x4200),
                Places(PokemonGame.OMEGA_RUBY_ALPHA_SAPPHIRE, 0x76000, 0x14000, 0x1800, 0x14200, 0x15000, 0x4200),
                Places(PokemonGame.SUN_MOON, 0x6BE00, 0x1200, 0x40C00, 0x1400, 0x2A00, 0x4000),
                Places(PokemonGame.ULTRA_SUN_ULTRA_MOON, 0x6CC00, 0x1400, 0x41000, 0x1600, 0x2C00, 0x4400),
            )

        fun isSize(size: Int) = GAMES.any { it.size == size }

        fun open(
            bytes: ByteArray,
            tables: PokemonData,
        ): N3dsSave? {
            val places = GAMES.first { it.size == bytes.size }
            if (bytes.u32(bytes.size - 0x1F0) != 0x42454546L) return null
            return N3dsSave(places.game, bytes, tables, places)
                .takeIf { bytes.u8(places.party + 6 * N3dsEntity.SIZE) in 1..6 }
        }
    }
}
