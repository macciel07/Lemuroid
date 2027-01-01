package com.swordfish.lemuroid.app.mobile.feature.library

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.swordfish.lemuroid.R
import com.swordfish.lemuroid.app.mobile.feature.game.console.ConsoleColors
import com.swordfish.lemuroid.app.mobile.feature.look.ConsoleKind
import com.swordfish.lemuroid.app.mobile.feature.look.Look
import com.swordfish.lemuroid.lib.library.db.entity.Game

private val WIDE_BREAKPOINT = 600.dp
private val COMPACT_HEIGHT = 440.dp

@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    openingGame: Game?,
    onGameClick: (Game) -> Unit,
    onGameLongClick: (Game) -> Unit,
    onFavoriteToggle: (Game, Boolean) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val state by viewModel.state.collectAsState()
    val shelfMode by viewModel.shelf.collectAsState()
    val shelf = shelfMode || state.query.isNotBlank()
    var launching by remember { mutableStateOf<Game?>(null) }
    val context = LocalContext.current

    val onLaunch = { game: Game ->
        if (launching == null) {
            // From here on the console on screen is the one this game belongs to.
            Look.kind = ConsoleKind.of(game.systemId)
            launching = game
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        if (!state.loaded) return@Surface

        if (state.total == 0) {
            Box(Modifier.fillMaxSize().libraryBackground().windowInsetsPadding(WindowInsets.safeDrawing)) {
                EmptyLibrary(scanning = state.scanning, onPickFolder = { viewModel.pickFolder(context) })
            }
        } else if (shelf) {
            Shelf(state, viewModel, openingGame, onLaunch, onGameLongClick, onOpenSettings)
        } else {
            Stage(state, viewModel, openingGame, onLaunch, onGameLongClick, onFavoriteToggle, onOpenSettings)
        }

        launching?.let { game ->
            CartridgeLaunch(game, onFinished = { onGameClick(game) })

            // The game covers this screen; by the time the player is back the console is gone.
            val resumes by rememberResumeCount()
            val launchedAt = remember(game) { mutableStateOf(resumes) }
            LaunchedEffect(resumes) {
                if (launchedAt.value == 0) launchedAt.value = resumes
                if (resumes > launchedAt.value) {
                    launching = null
                    Look.kind = ConsoleKind.GBA
                }
            }
        }
    }
}

private fun Modifier.libraryBackground(): Modifier =
    background(
        Brush.verticalGradient(
            0f to ConsoleColors.Groove.copy(alpha = 0.6f),
            0.4f to Color.Transparent,
        ),
    )

@Composable
private fun Stage(
    state: LibraryViewModel.UiState,
    viewModel: LibraryViewModel,
    openingGame: Game?,
    onPlay: (Game) -> Unit,
    onOptions: (Game) -> Unit,
    onFavoriteToggle: (Game, Boolean) -> Unit,
    onOpenSettings: () -> Unit,
) {
    // Each filter keeps its own place in the line.
    key(state.filter, state.byYear) {
        val pager = rememberStagePager(state.games, state.lastPlayed)
        Box(Modifier.fillMaxSize()) {
            StageBackdrop(state.games.getOrNull(pager.settledPage))
            BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                val compact = maxHeight < COMPACT_HEIGHT
                Column(Modifier.fillMaxSize()) {
                    LibraryHeader(state, viewModel, onOpenSettings, compact = compact)
                    ScanProgress(state.scanning || openingGame != null)
                    if (state.games.isEmpty()) {
                        NothingHere()
                    } else {
                        GameStage(
                            games = state.games,
                            years = state.years,
                            byYear = state.byYear,
                            pager = pager,
                            onPlay = onPlay,
                            onOptions = onOptions,
                            onFavoriteToggle = onFavoriteToggle,
                            showIndex =
                                state.filter != LibraryViewModel.Filter.RECENT && !compact,
                            modifier = Modifier.fillMaxWidth().weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Shelf(
    state: LibraryViewModel.UiState,
    viewModel: LibraryViewModel,
    openingGame: Game?,
    onGameClick: (Game) -> Unit,
    onGameLongClick: (Game) -> Unit,
    onOpenSettings: () -> Unit,
) {
    BoxWithConstraints(
        Modifier.fillMaxSize().libraryBackground().windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        val wide = maxWidth >= WIDE_BREAKPOINT
        val compact = maxHeight < COMPACT_HEIGHT
        Row(Modifier.fillMaxSize()) {
            val lastPlayed = state.lastPlayed
            if (wide && !compact && lastPlayed != null) {
                FeaturedPane(
                    game = lastPlayed,
                    modifier = Modifier.width(252.dp).fillMaxHeight(),
                    onClick = { onGameClick(lastPlayed) },
                    onLongClick = { onGameLongClick(lastPlayed) },
                )
            }
            LibraryGrid(
                state = state,
                viewModel = viewModel,
                minCell = if (wide) 118 else 100,
                featured = if (wide) null else lastPlayed,
                compact = compact,
                openingGame = openingGame,
                onGameClick = onGameClick,
                onGameLongClick = onGameLongClick,
                onOpenSettings = onOpenSettings,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ScanProgress(visible: Boolean) {
    AnimatedVisibility(visible) {
        LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(3.dp))
    }
}

@Composable
private fun NothingHere() {
    Text(
        text = stringResource(R.string.library_nothing_here),
        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
        textAlign = TextAlign.Center,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun LibraryGrid(
    state: LibraryViewModel.UiState,
    viewModel: LibraryViewModel,
    minCell: Int,
    featured: Game?,
    compact: Boolean,
    openingGame: Game?,
    onGameClick: (Game) -> Unit,
    onGameLongClick: (Game) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        LibraryHeader(state, viewModel, onOpenSettings, compact)
        ScanProgress(state.scanning || openingGame != null)

        LazyVerticalGrid(
            modifier = Modifier.fillMaxWidth().weight(1f),
            columns = GridCells.Adaptive(minCell.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (featured != null && state.query.isBlank() && state.filter == LibraryViewModel.Filter.ALL) {
                item(key = "featured", span = { GridItemSpan(maxLineSpan) }) {
                    ContinueCard(
                        game = featured,
                        onClick = { onGameClick(featured) },
                        onLongClick = { onGameLongClick(featured) },
                    )
                }
            }
            if (state.games.isEmpty()) {
                item(key = "nothing", span = { GridItemSpan(maxLineSpan) }) {
                    NothingHere()
                }
            }
            val chapters =
                if (state.byYear && state.query.isBlank() && state.filter != LibraryViewModel.Filter.RECENT) {
                    state.games.groupBy { state.years[it.id] }
                } else {
                    null
                }
            (chapters?.values ?: listOf(state.games)).forEach { games ->
                if (chapters != null && games.isNotEmpty()) {
                    val year = state.years[games.first().id]
                    item(key = "year-$year", span = { GridItemSpan(maxLineSpan) }) { YearTitle(year, games.size) }
                }
                items(games, key = { it.id }) { game ->
                    GameTile(
                        modifier = Modifier.animateItem(),
                        game = game,
                        onClick = { onGameClick(game) },
                        onLongClick = { onGameLongClick(game) },
                    )
                }
            }
        }
    }
}

/** A new chapter of the collection. */
@Composable
private fun YearTitle(
    year: Int?,
    count: Int,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = year?.toString() ?: stringResource(R.string.library_no_year),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )
        Spacer(
            Modifier
                .weight(1f)
                .height(1.dp)
                .background(Brush.horizontalGradient(listOf(ConsoleColors.Highlight.copy(alpha = 0.5f), Color.Transparent))),
        )
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun LibraryHeader(
    state: LibraryViewModel.UiState,
    viewModel: LibraryViewModel,
    onOpenSettings: () -> Unit,
    compact: Boolean,
) {
    val context = LocalContext.current
    val shelf by viewModel.shelf.collectAsState()
    var searching by rememberSaveable { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var lookOpen by rememberSaveable { mutableStateOf(false) }
    var backupOpen by rememberSaveable { mutableStateOf(false) }

    if (lookOpen) LookDialog(onDismiss = { lookOpen = false })
    if (backupOpen) BackupDialog(onDismiss = { backupOpen = false })

    val closeSearch = {
        searching = false
        viewModel.setQuery("")
    }
    BackHandler(enabled = searching) { closeSearch() }

    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (searching) {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = viewModel::setQuery,
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    shape = CircleShape,
                    placeholder = { Text(stringResource(R.string.title_search)) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                )
                IconButton(onClick = closeSearch) {
                    Icon(Icons.Default.Close, stringResource(R.string.close))
                }
            } else {
                Column(Modifier.weight(1f)) {
                    if (compact) {
                        FilterChips(state, viewModel)
                        return@Column
                    }
                    Text(
                        text = "ÍNDIGO",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.18.em,
                    )
                    Text(
                        text = pluralStringResource(R.plurals.library_game_count, state.total, state.total),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { viewModel.setShelf(!shelf) }) {
                    Icon(
                        if (shelf) Icons.Default.ViewCarousel else Icons.Default.GridView,
                        stringResource(if (shelf) R.string.library_view_stage else R.string.library_view_shelf),
                    )
                }
                IconButton(onClick = { searching = true }) {
                    Icon(Icons.Default.Search, stringResource(R.string.title_search))
                }
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Default.MoreVert, stringResource(R.string.title_settings))
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = {
                                Text(stringResource(if (state.byYear) R.string.library_sort_name else R.string.library_sort_year))
                            },
                            onClick = {
                                menuOpen = false
                                viewModel.setByYear(!state.byYear)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.look_title)) },
                            onClick = {
                                menuOpen = false
                                lookOpen = true
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.backup_title)) },
                            onClick = {
                                menuOpen = false
                                backupOpen = true
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.library_rescan)) },
                            onClick = {
                                menuOpen = false
                                viewModel.rescan()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.library_change_folder)) },
                            onClick = {
                                menuOpen = false
                                viewModel.pickFolder(context)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.title_settings)) },
                            onClick = {
                                menuOpen = false
                                onOpenSettings()
                            },
                        )
                    }
                }
            }
        }
        if (!compact) FilterChips(state, viewModel)
    }
}

@Composable
private fun FilterChips(
    state: LibraryViewModel.UiState,
    viewModel: LibraryViewModel,
) {
    Row(
        modifier = Modifier.padding(top = 4.dp).horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        state.filters.forEach { filter ->
            FilterChip(
                selected = state.filter == filter,
                onClick = { viewModel.setFilter(filter) },
                label = { Text(stringResource(filter.label())) },
                shape = CircleShape,
            )
        }
    }
}

private fun LibraryViewModel.Filter.label(): Int =
    when (this) {
        LibraryViewModel.Filter.ALL -> R.string.library_filter_all
        LibraryViewModel.Filter.GB -> R.string.console_gb
        LibraryViewModel.Filter.GBC -> R.string.console_gbc
        LibraryViewModel.Filter.GBA -> R.string.console_gba
        LibraryViewModel.Filter.DS -> R.string.console_ds
        LibraryViewModel.Filter.N3DS -> R.string.console_3ds
        LibraryViewModel.Filter.FAVORITES -> R.string.favorites
        LibraryViewModel.Filter.RECENT -> R.string.library_filter_recent
    }

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GameTile(
    game: Game,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.94f else 1f, label = "tile")

    Column(
        modifier =
            modifier
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }.combinedClickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick,
                    onLongClick = onLongClick,
                ),
    ) {
        Box {
            GameCover(
                game = game,
                modifier = Modifier.fillMaxWidth().aspectRatio(1f).shadow(8.dp, RoundedCornerShape(10.dp)),
            )
            if (game.isFavorite) {
                Icon(
                    imageVector = Icons.Default.Favorite,
                    contentDescription = stringResource(R.string.favorites),
                    modifier =
                        Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                            .padding(5.dp)
                            .size(13.dp),
                    tint = Color.White,
                )
            }
        }
        Text(
            text = game.titleWithoutTags,
            modifier = Modifier.padding(top = 8.dp),
            style = MaterialTheme.typography.labelLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ContinueCard(
    game: Game,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(listOf(ConsoleColors.Shell, ConsoleColors.ShellDark)),
                    RoundedCornerShape(22.dp),
                ).combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GameCover(game, Modifier.size(104.dp))
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(
                text = stringResource(R.string.library_continue),
                style = MaterialTheme.typography.labelMedium,
                color = ConsoleColors.OnShell.copy(alpha = 0.75f),
            )
            Text(
                text = game.titleWithoutTags,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = ConsoleColors.OnShell,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
        PlayBadge()
    }
}

@Composable
private fun PlayBadge() {
    Box(
        modifier = Modifier.size(48.dp).background(ConsoleColors.KeyLight, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = ConsoleColors.KeyText)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FeaturedPane(
    game: Game,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .padding(start = 16.dp, top = 12.dp, bottom = 16.dp)
                .background(
                    Brush.verticalGradient(listOf(ConsoleColors.Shell, ConsoleColors.ShellDark)),
                    RoundedCornerShape(28.dp),
                ).combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
    ) {
        GameCover(game, Modifier.fillMaxWidth().aspectRatio(1f), corner = 14.dp)
        Text(
            text = stringResource(R.string.library_continue),
            modifier = Modifier.padding(top = 20.dp),
            style = MaterialTheme.typography.labelLarge,
            color = ConsoleColors.OnShell.copy(alpha = 0.75f),
        )
        Text(
            text = game.titleWithoutTags,
            modifier = Modifier.padding(top = 2.dp),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = ConsoleColors.OnShell,
        )
        game.developer?.let {
            Text(
                text = it,
                modifier = Modifier.padding(top = 4.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = ConsoleColors.OnShell.copy(alpha = 0.75f),
            )
        }
        Spacer(Modifier.height(20.dp))
        PlayBadge()
    }
}

@Composable
private fun EmptyLibrary(
    scanning: Boolean,
    onPickFolder: () -> Unit,
) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier.widthIn(max = 420.dp).padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "ÍNDIGO",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.18.em,
            )
            Text(
                text = stringResource(if (scanning) R.string.library_scanning else R.string.library_empty_message),
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (scanning) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            } else {
                Button(onClick = onPickFolder) { Text(stringResource(R.string.library_choose_folder)) }
            }
        }
    }
}
