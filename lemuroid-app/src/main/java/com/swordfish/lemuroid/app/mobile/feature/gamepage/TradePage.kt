package com.swordfish.lemuroid.app.mobile.feature.gamepage

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.swordfish.lemuroid.R
import com.swordfish.lemuroid.app.mobile.feature.library.GameCover
import com.swordfish.lemuroid.app.shared.pokemon.Arrival
import com.swordfish.lemuroid.app.shared.pokemon.Entity
import com.swordfish.lemuroid.app.shared.pokemon.PokemonData
import com.swordfish.lemuroid.app.shared.pokemon.PokemonSave
import com.swordfish.lemuroid.app.shared.pokemon.PokemonSaves
import com.swordfish.lemuroid.app.shared.pokemon.Trade
import com.swordfish.lemuroid.app.shared.pokemon.TradeProblem
import com.swordfish.lemuroid.lib.library.db.entity.Game
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import timber.log.Timber

/** The cable between two saves of the same player. */
@Composable
internal fun TradePage(
    mine: PokemonSaves.Found,
    games: suspend () -> List<Game>,
    onTraded: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val tables = remember { PokemonSaves.tables(context) }
    var version by remember { mutableIntStateOf(0) }
    var partnerId by remember { mutableStateOf<Int?>(null) }
    var mySlot by remember { mutableStateOf<Int?>(null) }
    var theirSlot by remember { mutableStateOf<Int?>(null) }
    var confirming by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var arrivals by remember { mutableStateOf<Pair<Arrival, Arrival>?>(null) }
    var message by remember { mutableStateOf<String?>(null) }

    val partners by produceState<List<PokemonSaves.Found>?>(null, mine.game.id, version) {
        value =
            games()
                .filter { it.id != mine.game.id }
                .mapNotNull { PokemonSaves.find(context, it) }
                .filter { Trade.problem(mine.save, it.save) == null }
    }
    val undoable by produceState(false, mine.game.id, version) { value = PokemonSaves.canUndo(context, mine.game) }
    val partner = partners?.firstOrNull { it.game.id == partnerId }

    fun finish(text: String?) {
        mySlot = null
        theirSlot = null
        message = text
        busy = false
        version++
        onTraded()
    }

    fun trade() {
        val other = partner ?: return
        val first = mySlot ?: return
        val second = theirSlot ?: return
        confirming = false
        busy = true
        scope.launch {
            try {
                arrivals = PokemonSaves.trade(context, mine.game, first, other.game, second)
                finish(null)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Could not trade")
                finish(
                    context.getString(
                        if (PokemonSaves.isGameOpen(context)) R.string.trade_game_open else R.string.trade_failed,
                    ),
                )
            }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            RoundButton(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), onBack)
            Text(
                stringResource(R.string.page_trade),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
        }

        arrivals?.let { (here, there) ->
            PageCard(stringResource(R.string.trade_done)) {
                ArrivalText(here, mine.game)
                partner?.let { ArrivalText(there, it.game) }
            }
        }
        message?.let { PageCard(null) { Text(it) } }

        val found = partners
        when {
            found == null -> CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally), color = Color.White)
            found.isEmpty() -> PageCard(null) { Text(stringResource(R.string.trade_no_partner)) }
            partner == null ->
                PageCard(stringResource(R.string.trade_with)) {
                    found.forEach { option ->
                        PartnerRow(option) {
                            partnerId = option.game.id
                            theirSlot = null
                            arrivals = null
                            message = null
                        }
                    }
                }
            else -> {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Team(mine, partner.save, tables, mySlot, { mySlot = it }, Modifier.weight(1f))
                    Team(partner, mine.save, tables, theirSlot, { theirSlot = it }, Modifier.weight(1f))
                }
                val leaving = mySlot?.let { mine.save.party.getOrNull(it) }
                val coming = theirSlot?.let { partner.save.party.getOrNull(it) }
                if (leaving != null && coming != null) {
                    listOf(leaving to coming, coming to leaving).forEach { (one, other) ->
                        Trade.evolution(one, other, tables)?.let {
                            Text(
                                stringResource(R.string.trade_will_evolve, nameOf(one, tables), tables.name(it.into)),
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
                BigButton(
                    text = stringResource(R.string.trade_start),
                    icon = Icons.Default.SwapHoriz,
                    enabled = leaving != null && coming != null && !busy,
                    onClick = {
                        arrivals = null
                        message = null
                        confirming = true
                    },
                )
                if (found.size > 1) {
                    TextButton(
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                        enabled = !busy,
                        onClick = {
                            partnerId = null
                            arrivals = null
                        },
                    ) { Text(stringResource(R.string.trade_other_game), color = Color.White) }
                }
            }
        }

        if (undoable) {
            TextButton(
                modifier = Modifier.align(Alignment.CenterHorizontally),
                enabled = !busy,
                onClick = {
                    busy = true
                    arrivals = null
                    scope.launch {
                        val undone = PokemonSaves.undo(context, mine.game)
                        finish(context.getString(if (undone) R.string.trade_undone else R.string.trade_game_open))
                    }
                },
            ) { Text(stringResource(R.string.trade_undo), color = Color.White) }
        }

        Text(
            stringResource(R.string.trade_note),
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.6f),
        )
    }

    if (confirming) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text(stringResource(R.string.trade_confirm_title)) },
            text = { Text(stringResource(R.string.trade_confirm_text)) },
            confirmButton = { TextButton(onClick = ::trade) { Text(stringResource(R.string.trade_start)) } },
            dismissButton = {
                TextButton(onClick = { confirming = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

private fun nameOf(
    member: Entity,
    tables: PokemonData,
) = member.nickname.ifBlank { tables.name(member.national) }

@Composable
private fun ArrivalText(
    arrival: Arrival,
    game: Game,
) {
    Text(stringResource(R.string.trade_arrived, arrival.received, game.titleWithoutTags))
    arrival.evolvedInto?.let {
        Text(stringResource(R.string.trade_evolved, arrival.received, it), fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun PartnerRow(
    option: PokemonSaves.Found,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        GameCover(option.game, Modifier.size(60.dp), corner = 8.dp)
        Column {
            Text(option.game.titleWithoutTags, style = MaterialTheme.typography.titleMedium)
            Text(
                "${option.save.trainer} · " +
                    stringResource(R.string.page_duration, option.save.hours, option.save.minutes),
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.65f),
            )
        }
    }
}

@Composable
private fun Team(
    owner: PokemonSaves.Found,
    target: PokemonSave,
    tables: PokemonData,
    selected: Int?,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text(
            owner.game.titleWithoutTags,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        owner.save.party.forEachIndexed { slot, member ->
            val problem = Trade.problem(member, target)
            MemberRow(
                member = member,
                tables = tables,
                modifier = Modifier.fillMaxWidth(),
                selected = selected == slot,
                enabled = problem == null,
                onClick = { onSelect(slot) },
            )
            if (problem != null) {
                Text(
                    stringResource(
                        when (problem) {
                            TradeProblem.EGG -> R.string.trade_problem_egg
                            TradeProblem.MAIL -> R.string.trade_problem_mail
                            TradeProblem.ITEM_UNKNOWN -> R.string.trade_problem_item
                            else -> R.string.trade_problem_form
                        },
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.55f),
                )
            }
        }
    }
}
