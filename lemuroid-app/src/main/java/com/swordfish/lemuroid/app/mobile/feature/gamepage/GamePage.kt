package com.swordfish.lemuroid.app.mobile.feature.gamepage

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.text.format.DateFormat
import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AppShortcut
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.swordfish.lemuroid.R
import com.swordfish.lemuroid.app.mobile.feature.game.console.ConsoleColors
import com.swordfish.lemuroid.app.mobile.feature.library.GameCover
import com.swordfish.lemuroid.app.mobile.feature.library.StageBackdrop
import com.swordfish.lemuroid.app.mobile.feature.library.YearDialog
import com.swordfish.lemuroid.app.mobile.feature.library.rememberResumeCount
import com.swordfish.lemuroid.app.mobile.feature.look.ConsoleKind
import com.swordfish.lemuroid.app.shared.game.PlayTime
import com.swordfish.lemuroid.app.shared.pokemon.Entity
import com.swordfish.lemuroid.app.shared.pokemon.PokemonData
import com.swordfish.lemuroid.app.shared.pokemon.PokemonSave
import com.swordfish.lemuroid.app.shared.pokemon.PokemonSaves
import com.swordfish.lemuroid.lib.library.db.entity.Game
import com.swordfish.lemuroid.lib.saves.StatesManager
import com.swordfish.lemuroid.lib.storage.DirectoriesManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Date

private val WIDE = 620.dp
private val CARD_SHAPE = RoundedCornerShape(20.dp)

/** What can be done with a game besides playing it. */
class GamePageActions(
    val onPlay: (Game) -> Unit,
    val onRestart: (Game) -> Unit,
    val onFavoriteToggle: (Game, Boolean) -> Unit,
    /** Null when the phone does not support them. */
    val onCreateShortcut: ((Game) -> Unit)?,
    val onEdit: (Game) -> Unit,
    /** Every game that could be on the other side of a trade. */
    val games: suspend () -> List<Game>,
)

private class SlotPicture(
    val number: Int,
    val savedAt: Long,
    val picture: Bitmap?,
)

/** Everything about one game: how much it was played, where the adventure stands and what was saved. */
@Composable
fun GamePage(
    game: Game,
    actions: GamePageActions,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val resumes by rememberResumeCount()
    var trades by remember { mutableIntStateOf(0) }
    var trading by rememberSaveable(game.id) { mutableStateOf(false) }
    var editingYear by remember { mutableStateOf(false) }

    val record by produceState<PlayTime.Record?>(null, game.id, resumes) {
        value = withContext(Dispatchers.IO) { PlayTime.read(context, game.id) }
    }
    val adventure by produceState<PokemonSaves.Found?>(null, game.id, resumes, trades) {
        value = PokemonSaves.find(context, game)
    }
    val slots by produceState(emptyList<SlotPicture>(), game.id, resumes) {
        value = withContext(Dispatchers.IO) { readSlots(DirectoriesManager(context), game) }
    }

    BackHandler { if (trading) trading = false else onDismiss() }
    if (editingYear) YearDialog(game, onDismiss = { editingYear = false })

    Box(
        Modifier
            .fillMaxSize()
            // The library stays below and must not feel these touches.
            .clickable(remember { MutableInteractionSource() }, indication = null) {},
    ) {
        StageBackdrop(game)
        Box(Modifier.fillMaxSize().background(Color(0xFF0F0C1F).copy(alpha = 0.35f)))
        CompositionLocalProvider(LocalContentColor provides Color.White) {
            val found = adventure
            if (trading && found != null) {
                TradePage(
                    mine = found,
                    games = actions.games,
                    onTraded = { trades++ },
                    onBack = { trading = false },
                )
                return@CompositionLocalProvider
            }
            BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                val details: @Composable ColumnScope.() -> Unit = {
                    PlayedCard(game, record)
                    if (found != null) {
                        AdventureCard(
                            save = found.save,
                            tables = PokemonSaves.tables(context),
                            onTrade = { trading = true }.takeIf { found.save.canTrade },
                        )
                    }
                    if (slots.isNotEmpty()) SlotsCard(slots)
                }
                val sideWidth = maxWidth * 0.34f
                if (maxWidth >= WIDE) {
                    Row(Modifier.fillMaxSize().padding(20.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        Column(
                            Modifier.width(sideWidth).fillMaxHeight().verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            RoundButton(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), onDismiss)
                            Title(game, Modifier.fillMaxWidth())
                            MainActions(game, actions, onDismiss, onEditYear = { editingYear = true })
                        }
                        Column(
                            Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            content = details,
                        )
                    }
                } else {
                    Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        RoundButton(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), onDismiss)
                        Title(game, Modifier.align(Alignment.CenterHorizontally).width(210.dp))
                        MainActions(game, actions, onDismiss, onEditYear = { editingYear = true })
                        details()
                    }
                }
            }
        }
    }
}

private fun readSlots(
    directories: DirectoriesManager,
    game: Game,
): List<SlotPicture> =
    directories
        .getStatesDirectory()
        .listFiles { file -> file.isDirectory }
        .orEmpty()
        .flatMap { core ->
            (1..StatesManager.MAX_STATES).mapNotNull { number ->
                val state = File(core, "${game.fileName}.slot$number").takeIf { it.isFile } ?: return@mapNotNull null
                val picture = File(directories.getStatesPreviewDirectory(), "${core.name}/${game.fileName}.slot$number.jpg")
                SlotPicture(number, state.lastModified(), BitmapFactory.decodeFile(picture.path))
            }
        }

@Composable
private fun Title(
    game: Game,
    modifier: Modifier,
) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        GameCover(game, Modifier.fillMaxWidth().height(210.dp), corner = 16.dp)
        Text(
            text = game.titleWithoutTags,
            modifier = Modifier.padding(top = 12.dp),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(ConsoleKind.of(game.systemId).nameId),
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.7f),
        )
    }
}

@Composable
private fun MainActions(
    game: Game,
    actions: GamePageActions,
    onDismiss: () -> Unit,
    onEditYear: () -> Unit,
) {
    var favorite by remember(game.id) { mutableStateOf(game.isFavorite) }

    fun leave(action: (Game) -> Unit) {
        onDismiss()
        action(game)
    }

    BigButton(
        text = stringResource(if (game.lastPlayedAt == null) R.string.library_play else R.string.library_continue),
        icon = Icons.Default.PlayArrow,
        onClick = { leave(actions.onPlay) },
    )
    Column(Modifier.fillMaxWidth().clip(CARD_SHAPE).background(Color.White.copy(alpha = 0.08f))) {
        ActionRow(
            stringResource(
                if (favorite) R.string.game_context_menu_remove_from_favorites else R.string.game_context_menu_add_to_favorites,
            ),
            if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
        ) {
            favorite = !favorite
            actions.onFavoriteToggle(game, favorite)
        }
        ActionRow(stringResource(R.string.game_context_menu_restart), Icons.Default.RestartAlt) {
            leave(actions.onRestart)
        }
        ActionRow(stringResource(R.string.game_context_menu_edit), Icons.Default.Edit) { leave(actions.onEdit) }
        ActionRow(stringResource(R.string.library_year), Icons.Default.CalendarMonth, onEditYear)
        actions.onCreateShortcut?.let { create ->
            ActionRow(stringResource(R.string.game_context_menu_create_shortcut), Icons.Default.AppShortcut) { create(game) }
        }
    }
}

@Composable
private fun ActionRow(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(21.dp), tint = Color.White.copy(alpha = 0.8f))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun PlayedCard(
    game: Game,
    record: PlayTime.Record?,
) {
    val context = LocalContext.current
    val dates = remember { DateFormat.getMediumDateFormat(context) }
    PageCard(null) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Fact(
                stringResource(R.string.page_time),
                record?.let { duration((it.totalMillis / DateUtils.MINUTE_IN_MILLIS).toInt()) } ?: "—",
                Modifier.weight(1f),
            )
            Fact(
                stringResource(R.string.page_since),
                record?.let { dates.format(Date(it.firstPlayedAt)) } ?: "—",
                Modifier.weight(1f),
            )
            Fact(
                stringResource(R.string.page_last),
                game.lastPlayedAt?.let {
                    DateUtils
                        .getRelativeTimeSpanString(it, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS)
                        .toString()
                } ?: "—",
                Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun duration(minutes: Int): String = stringResource(R.string.page_duration, minutes / 60, minutes % 60)

@Composable
private fun Fact(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.6f))
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun AdventureCard(
    save: PokemonSave,
    tables: PokemonData,
    onTrade: (() -> Unit)?,
) {
    PageCard(stringResource(R.string.page_adventure)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Fact(stringResource(R.string.page_trainer), save.trainer, Modifier.weight(1f))
            Fact(
                stringResource(R.string.page_game_clock),
                duration(save.hours * 60 + save.minutes),
                Modifier.weight(1f),
            )
            Fact(
                stringResource(if (save.game.generation == 7) R.string.page_stamps else R.string.page_badges),
                "${save.badges}/${save.game.badgeCount}",
                Modifier.weight(1f),
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            repeat(save.game.badgeCount) { index ->
                Spacer(
                    Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(if (index < save.badges) ConsoleColors.LedFast else Color.White.copy(alpha = 0.14f)),
                )
            }
        }
        Text(
            stringResource(R.string.page_dex, save.caught, save.seen, save.game.dexSize),
            style = MaterialTheme.typography.bodyMedium,
        )
        Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.12f))) {
            Spacer(
                Modifier
                    .fillMaxWidth(save.seen.toFloat() / save.game.dexSize)
                    .fillMaxHeight()
                    .background(Color(0xFF7FA8FF).copy(alpha = 0.5f)),
            )
            Spacer(
                Modifier
                    .fillMaxWidth(save.caught.toFloat() / save.game.dexSize)
                    .fillMaxHeight()
                    .background(Color(0xFF7FE0A8)),
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            save.party.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    pair.forEach { MemberRow(it, tables, Modifier.weight(1f)) }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        if (onTrade != null) {
            BigButton(stringResource(R.string.page_trade), Icons.Default.SwapHoriz, onTrade)
        }
        Text(
            stringResource(R.string.page_save_note),
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.55f),
        )
    }
}

/** One Pokémon, by its number, name and level. */
@Composable
internal fun MemberRow(
    member: Entity,
    tables: PokemonData,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
) {
    val shape = RoundedCornerShape(14.dp)
    val species = tables.name(member.national)
    Row(
        modifier =
            modifier
                .clip(shape)
                .background(Color.White.copy(alpha = if (selected) 0.22f else 0.07f))
                .border(2.dp, if (selected) ConsoleColors.LedFast else Color.Transparent, shape)
                .then(if (onClick != null) Modifier.clickable(enabled = enabled, onClick = onClick) else Modifier)
                .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Box(
            Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(Brush.verticalGradient(listOf(ConsoleColors.ShellLight, ConsoleColors.ShellDark))),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "%03d".format(member.national),
                color = ConsoleColors.OnShell,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
            )
        }
        Column(Modifier.weight(1f)) {
            val name = if (member.isEgg) stringResource(R.string.page_egg) else member.nickname.ifBlank { species }
            Text(
                text = if (member.isShiny && !member.isEgg) "★ $name" else name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White.copy(alpha = if (enabled) 1f else 0.45f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val level = stringResource(R.string.page_level, member.level)
            Text(
                text =
                    when {
                        member.isEgg -> ""
                        name.equals(species, ignoreCase = true) -> level
                        else -> "$species · $level"
                    },
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.6f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SlotsCard(slots: List<SlotPicture>) {
    PageCard(stringResource(R.string.game_menu_saves)) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            slots.forEach { slot ->
                Column(Modifier.width(150.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(104.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.Black.copy(alpha = 0.45f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        slot.picture?.let {
                            Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                        } ?: Text(slot.number.toString(), color = Color.White.copy(alpha = 0.3f))
                    }
                    Text(
                        text =
                            DateUtils
                                .getRelativeTimeSpanString(
                                    slot.savedAt,
                                    System.currentTimeMillis(),
                                    DateUtils.MINUTE_IN_MILLIS,
                                ).toString(),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.7f),
                    )
                }
            }
        }
    }
}

@Composable
internal fun PageCard(
    title: String?,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(CARD_SHAPE)
                .background(Color(0xFF15122A).copy(alpha = 0.62f))
                .border(1.dp, Color.White.copy(alpha = 0.08f), CARD_SHAPE)
                .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (title != null) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        content()
    }
}

@Composable
internal fun BigButton(
    text: String,
    icon: ImageVector?,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    val fade = if (enabled) 1f else 0.35f
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(54.dp)
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        listOf(ConsoleColors.KeyLight.copy(alpha = fade), ConsoleColors.Key.copy(alpha = fade)),
                    ),
                ).clickable(enabled = enabled, onClick = onClick)
                .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = ConsoleColors.KeyText)
        Text(
            text = text,
            modifier = Modifier.padding(start = 8.dp),
            color = ConsoleColors.KeyText,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun RoundButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.14f))
                .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, description, tint = Color.White)
    }
}
