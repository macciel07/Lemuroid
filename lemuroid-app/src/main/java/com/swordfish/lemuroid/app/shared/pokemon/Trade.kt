package com.swordfish.lemuroid.app.shared.pokemon

enum class TradeProblem {
    DIFFERENT_GENERATIONS,
    NOT_SUPPORTED,
    EGG,
    MAIL,
    ITEM_UNKNOWN,
    FORM_UNKNOWN,
}

/** One side of a finished trade, as it is now in the save that received it. */
class Arrival(
    val received: String,
    val evolvedInto: String?,
)

object Trade {
    private val EVERSTONES = mapOf(2 to 112, 3 to 195, 4 to 229, 5 to 229)

    // Looks that the first game of each generation does not have.
    private val PLATINUM_FORMS = setOf(479, 487, 492)
    private val SPIKY_EARED = 172
    private val SEQUEL_FORMS = setOf(641, 642, 645, 646, 647)

    // The Pokédex also draws the look that was seen first, and only the game itself knows how to write that down.
    private val MANY_LOOKS =
        setOf(
            172, 201, 351, 386, 412, 413, 421, 422, 423, 479, 487, 492, 550, 555, 585, 586, 641, 642, 645, 646, 647, 648,
        )

    /** Null when nothing is in the way. */
    fun problem(
        first: PokemonSave,
        second: PokemonSave,
    ): TradeProblem? =
        when {
            !first.canTrade || !second.canTrade -> TradeProblem.NOT_SUPPORTED
            first.game.generation != second.game.generation -> TradeProblem.DIFFERENT_GENERATIONS
            else -> null
        }

    /** Whether this one may go to [target]. */
    fun problem(
        entity: Entity,
        target: PokemonSave,
    ): TradeProblem? {
        val national = entity.national
        val looks =
            entity.generation >= 4 && national in MANY_LOOKS && !target.hasSeen(national) ||
                entity.form != 0 &&
                when (target.game) {
                    PokemonGame.DIAMOND_PEARL -> national in PLATINUM_FORMS || national == SPIKY_EARED
                    PokemonGame.PLATINUM -> national == SPIKY_EARED
                    PokemonGame.BLACK_WHITE -> national in SEQUEL_FORMS
                    else -> false
                }
        return when {
            entity.isEgg -> TradeProblem.EGG
            entity.hasMail -> TradeProblem.MAIL
            entity.item > target.game.lastItem -> TradeProblem.ITEM_UNKNOWN
            looks -> TradeProblem.FORM_UNKNOWN
            else -> null
        }
    }

    /** What it will become on the other side, or null. */
    fun evolution(
        entity: Entity,
        other: Entity,
        tables: PokemonData,
    ): TradeEvolution? {
        if (entity.isEgg || entity.item != 0 && entity.item == EVERSTONES[entity.generation]) return null
        return tables.evolutionsOf(entity.generation, entity.national).firstOrNull {
            when {
                it.needsPartner -> setOf(entity.national, other.national) == PARTNERS
                it.item != 0 -> entity.item == it.item
                else -> true
            }
        }
    }

    /**
     * Swaps one member of each party, like two people with a cable would. Both saves are changed in memory, export
     * them to get the files. Check [problem] first.
     */
    fun run(
        first: PokemonSave,
        firstSlot: Int,
        second: PokemonSave,
        secondSlot: Int,
        tables: PokemonData,
    ): Pair<Arrival, Arrival> {
        val fromFirst = first.party[firstSlot]
        val fromSecond = second.party[secondSlot]
        check(problem(first, second) == null && problem(fromFirst, second) == null && problem(fromSecond, first) == null)
        val evolutionOfFirst = evolution(fromFirst, fromSecond, tables)
        val evolutionOfSecond = evolution(fromSecond, fromFirst, tables)
        val toFirst = arrive(fromSecond, evolutionOfSecond, first, firstSlot, tables)
        val toSecond = arrive(fromFirst, evolutionOfFirst, second, secondSlot, tables)
        return toFirst to toSecond
    }

    private fun arrive(
        entity: Entity,
        evolution: TradeEvolution?,
        target: PokemonSave,
        slot: Int,
        tables: PokemonData,
    ): Arrival {
        val name = entity.nickname
        entity.settle()
        target.register(entity)
        if (evolution != null) {
            entity.evolve(evolution)
            target.register(entity)
        }
        target.put(slot, entity)
        return Arrival(name, evolution?.let { tables.name(it.into) })
    }

    private val PARTNERS = setOf(588, 616)
}
