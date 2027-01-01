package com.swordfish.lemuroid.app.mobile.feature.library

import android.text.format.DateUtils
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.swordfish.lemuroid.R
import com.swordfish.lemuroid.app.mobile.feature.game.console.ConsoleColors
import com.swordfish.lemuroid.app.mobile.feature.look.ConsoleKind
import com.swordfish.lemuroid.app.shared.game.LastScreens
import com.swordfish.lemuroid.lib.library.CoverArtPolicy
import com.swordfish.lemuroid.lib.library.db.entity.Game
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.abs

private const val INDEX_MIN_GAMES = 10

/** Where the box after the selected one ends, in box widths from the start of the selected one. */
private const val NEXT_BOX_END = 1.65f
private val EDGE_FADE = 24.dp
private val MIN_INFO_WIDTH = 300.dp

@Composable
fun rememberStagePager(
    games: List<Game>,
    firstGame: Game?,
): PagerState {
    val currentGames by rememberUpdatedState(games)
    return rememberPagerState(initialPage = games.indexOfFirst { it.id == firstGame?.id }.coerceAtLeast(0)) {
        currentGames.size
    }
}

/** The whole room takes the colors of the selected game. */
@Composable
fun StageBackdrop(game: Game?) {
    Crossfade(targetState = game, animationSpec = tween(650), label = "backdrop") { shown ->
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            if (shown != null) {
                val (light, dark) = coverColors(shown)
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(light, dark))))
                AsyncImage(
                    model =
                        ImageRequest
                            .Builder(LocalContext.current)
                            .data(shown.coverFrontUrl)
                            .size(96)
                            .build(),
                    contentDescription = null,
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = 1.25f
                                scaleY = 1.25f
                            }.blur(44.dp),
                    contentScale = ContentScale.Crop,
                )
            }
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color(0xFF0F0C1F).copy(alpha = 0.72f),
                            0.35f to Color(0xFF0F0C1F).copy(alpha = 0.40f),
                            0.65f to Color(0xFF0F0C1F).copy(alpha = 0.72f),
                            1f to Color(0xFF0F0C1F).copy(alpha = 0.94f),
                        ),
                    ),
            )
        }
    }
}

@Composable
fun GameStage(
    games: List<Game>,
    years: Map<Int, Int>,
    byYear: Boolean,
    pager: PagerState,
    onPlay: (Game) -> Unit,
    onOptions: (Game) -> Unit,
    onFavoriteToggle: (Game, Boolean) -> Unit,
    showIndex: Boolean,
    modifier: Modifier = Modifier,
) {
    val game = games.getOrNull(pager.currentPage) ?: games.lastOrNull() ?: return
    val tilt = rememberDeviceTilt()
    val haptic = LocalHapticFeedback.current

    LaunchedEffect(pager) {
        snapshotFlow { pager.currentPage }
            .drop(1)
            .collect { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
    }

    Column(modifier) {
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            val stageHeight = maxHeight
            val sideBySide = maxWidth > stageHeight * 1.25f
            if (sideBySide) {
                val cover = min(maxHeight * 0.74f, maxWidth * 0.32f)
                // The next box stands whole beside the selected one, and the words start where it ends.
                val boxes = cover * NEXT_BOX_END + EDGE_FADE
                val start = max(cover * 0.2f, (maxWidth - MIN_INFO_WIDTH - boxes) / 2)
                Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    CoverFlow(
                        games = games,
                        pager = pager,
                        coverSize = cover,
                        tilt = tilt,
                        onPlay = onPlay,
                        onOptions = onOptions,
                        modifier = Modifier.width(start + boxes).fillMaxHeight().fadeEnd(EDGE_FADE),
                        startPadding = start,
                    )
                    GameInfo(
                        game = game,
                        year = years[game.id],
                        centered = false,
                        showLastScreen = stageHeight > 330.dp,
                        onPlay = onPlay,
                        onOptions = onOptions,
                        onFavoriteToggle = onFavoriteToggle,
                        modifier = Modifier.weight(1f).padding(end = 24.dp),
                    )
                }
            } else {
                val cover = min(maxWidth * 0.64f, maxHeight * 0.46f)
                Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                    CoverFlow(games, pager, cover, tilt, onPlay, onOptions, Modifier.fillMaxWidth().weight(1f))
                    GameInfo(
                        game = game,
                        year = years[game.id],
                        centered = true,
                        showLastScreen = stageHeight > 560.dp,
                        onPlay = onPlay,
                        onOptions = onOptions,
                        onFavoriteToggle = onFavoriteToggle,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
                    )
                }
            }
        }
        if (showIndex && games.size >= INDEX_MIN_GAMES) {
            StageIndex(games, pager) { game ->
                if (byYear) years[game.id]?.let { "%02d".format(it % 100) } ?: "?" else initial(game).toString()
            }
        } else {
            Spacer(Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CoverFlow(
    games: List<Game>,
    pager: PagerState,
    coverSize: Dp,
    tilt: State<Offset>,
    onPlay: (Game) -> Unit,
    onOptions: (Game) -> Unit,
    modifier: Modifier = Modifier,
    startPadding: Dp? = null,
) {
    val scope = rememberCoroutineScope()
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val start = startPadding ?: ((maxWidth - coverSize) / 2).coerceAtLeast(0.dp)
        val end = (maxWidth - coverSize - start).coerceAtLeast(0.dp)
        HorizontalPager(
            state = pager,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = start, end = end),
            pageSize = PageSize.Fixed(coverSize),
            beyondViewportPageCount = 2,
            verticalAlignment = Alignment.CenterVertically,
            key = { index -> games.getOrNull(index)?.id ?: -index - 1 },
        ) { page ->
            val game = games.getOrNull(page) ?: return@HorizontalPager
            val coverHeight = coverSize / boxShape(game)

            // 0 for the selected game, negative to its right and positive to its left.
            fun position() = (pager.currentPage - page) + pager.currentPageOffsetFraction

            Column(
                modifier =
                    Modifier
                        .zIndex(-abs(page - pager.currentPage).toFloat())
                        .graphicsLayer {
                            val offset = position()
                            val distance = abs(offset).coerceAtMost(1f)
                            val selected = 1f - distance
                            cameraDistance = 14f
                            rotationY = offset.coerceIn(-1f, 1f) * 46f - tilt.value.x * 13f * selected
                            rotationX = tilt.value.y * 9f * selected
                            val scale = 1f - 0.24f * distance
                            scaleX = scale
                            scaleY = scale
                            translationX = offset * size.width * 0.20f
                            alpha = (2.6f - abs(offset)).coerceIn(0f, 1f) * (1f - 0.35f * distance)
                        },
            ) {
                Box(
                    Modifier
                        .size(coverSize, coverHeight)
                        .shadow(28.dp, RoundedCornerShape(14.dp))
                        .combinedClickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {
                                if (page == pager.currentPage) {
                                    onPlay(game)
                                } else {
                                    scope.launch { pager.animateScrollToPage(page) }
                                }
                            },
                            onLongClick = { onOptions(game) },
                        ),
                ) {
                    GameCover(game, Modifier.fillMaxSize(), corner = 14.dp)
                    // A band of light that slides over the box as the phone moves.
                    Box(
                        Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(14.dp))
                            .drawWithContent {
                                val selected = 1f - abs(position()).coerceAtMost(1f)
                                val center = 0.5f + tilt.value.x * 0.75f + tilt.value.y * 0.35f
                                val band = size.width * 0.34f
                                val x = size.width * center
                                drawRect(
                                    Brush.linearGradient(
                                        0f to Color.Transparent,
                                        0.35f to Color(0xFFB9F5FF).copy(alpha = 0.10f * selected),
                                        0.5f to Color.White.copy(alpha = 0.26f * selected),
                                        0.65f to Color(0xFFFFC4F4).copy(alpha = 0.10f * selected),
                                        1f to Color.Transparent,
                                        start = Offset(x - band, 0f),
                                        end = Offset(x + band, size.height * 0.45f),
                                    ),
                                )
                            },
                    )
                }
                Spacer(Modifier.height(5.dp))
                Reflection(game, coverSize, coverHeight)
            }
        }
    }
}

/** Boxes on their way out dissolve instead of being cut. */
private fun Modifier.fadeEnd(length: Dp): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            drawRect(
                Brush.horizontalGradient(
                    listOf(Color.Black, Color.Transparent),
                    startX = size.width - length.toPx(),
                    endX = size.width,
                ),
                blendMode = BlendMode.DstIn,
            )
        }

@Composable
private fun Reflection(
    game: Game,
    coverSize: Dp,
    coverHeight: Dp,
) {
    Box(
        Modifier
            .size(coverSize, coverSize * 0.2f)
            .clipToBounds()
            .graphicsLayer {
                compositingStrategy = CompositingStrategy.Offscreen
                alpha = 0.42f
            }.drawWithContent {
                drawContent()
                drawRect(
                    Brush.verticalGradient(listOf(Color.Black, Color.Transparent)),
                    blendMode = BlendMode.DstIn,
                )
            },
    ) {
        GameCover(
            game = game,
            modifier =
                Modifier
                    .wrapContentSize(Alignment.TopStart, unbounded = true)
                    .size(coverSize, coverHeight)
                    .graphicsLayer { scaleY = -1f },
            corner = 14.dp,
        )
    }
}

@Composable
private fun GameInfo(
    game: Game,
    year: Int?,
    centered: Boolean,
    showLastScreen: Boolean,
    onPlay: (Game) -> Unit,
    onOptions: (Game) -> Unit,
    onFavoriteToggle: (Game, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val horizontal = if (centered) Alignment.CenterHorizontally else Alignment.Start
    Column(modifier, horizontalAlignment = horizontal) {
        AnimatedContent(
            targetState = game to year,
            contentKey = { it.first.id },
            transitionSpec = {
                (fadeIn(tween(260)) + slideInVertically(tween(260)) { it / 6 }) togetherWith fadeOut(tween(120))
            },
            label = "info",
        ) { (shown, shownYear) ->
            Column(Modifier.fillMaxWidth(), horizontalAlignment = horizontal) {
                Text(
                    text = shown.titleWithoutTags,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    textAlign = if (centered) TextAlign.Center else TextAlign.Start,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = listOfNotNull(
                            stringResource(ConsoleKind.of(shown.systemId).nameId),
                            shownYear?.toString(),
                            shown.developer,
                            shown.tags.firstOrNull(),
                        ).joinToString("  ·  "),
                    modifier = Modifier.padding(top = 4.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (showLastScreen) LastScreen(shown)
            }
        }
        Row(
            modifier = Modifier.padding(top = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier =
                    Modifier
                        .height(56.dp)
                        .clip(CircleShape)
                        .background(Brush.verticalGradient(listOf(ConsoleColors.KeyLight, ConsoleColors.Key)))
                        .clickable { onPlay(game) }
                        .padding(start = 20.dp, end = 26.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = ConsoleColors.KeyText)
                Text(
                    text =
                        stringResource(
                            if (game.lastPlayedAt == null) R.string.library_play else R.string.library_continue,
                        ),
                    modifier = Modifier.padding(start = 8.dp),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = ConsoleColors.KeyText,
                )
            }
            GlassButton(
                icon = if (game.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                description = stringResource(R.string.favorites),
                onClick = { onFavoriteToggle(game, !game.isFavorite) },
            )
            GlassButton(
                icon = Icons.Default.MoreHoriz,
                description = stringResource(R.string.library_options),
                onClick = { onOptions(game) },
            )
        }
    }
}

@Composable
private fun GlassButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.14f))
                .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, description, tint = Color.White)
    }
}

/** A little powered-on screen with the exact moment the player left. */
@Composable
private fun LastScreen(game: Game) {
    val context = LocalContext.current
    val resumes by rememberResumeCount()
    val file: File? =
        remember(game.id, game.lastPlayedAt, resumes) {
            LastScreens.file(context, game.id).takeIf { it.exists() }
        }
    val playedAt = game.lastPlayedAt ?: return

    Row(
        modifier =
            Modifier
                .padding(top = 14.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.Black.copy(alpha = 0.34f))
                .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (file != null) {
            AsyncImage(
                model = ImageRequest.Builder(context).data(file).build(),
                contentDescription = null,
                modifier =
                    Modifier
                        .height(72.dp)
                        .widthIn(max = 108.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .border(2.dp, ConsoleColors.Lens, RoundedCornerShape(8.dp)),
                contentScale = ContentScale.Fit,
            )
        }
        Column(Modifier.padding(horizontal = 12.dp)) {
            Text(
                text = stringResource(R.string.library_last_played),
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.66f),
            )
            Text(
                text =
                    DateUtils
                        .getRelativeTimeSpanString(
                            playedAt,
                            System.currentTimeMillis(),
                            DateUtils.MINUTE_IN_MILLIS,
                        ).toString(),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
            )
        }
    }
}

/** Slide a finger over the letters or years to fly through a big collection. */
@Composable
private fun StageIndex(
    games: List<Game>,
    pager: PagerState,
    label: (Game) -> String,
) {
    val scope = rememberCoroutineScope()
    var width by remember { mutableIntStateOf(0) }
    val entries =
        remember(games, label) {
            games
                .mapIndexed { index, game -> label(game) to index }
                .distinctBy { it.first }
        }
    val current = games.getOrNull(pager.currentPage)?.let(label)

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 16.dp)
                .onSizeChanged { width = it.width }
                .pointerInput(entries) {
                    awaitEachGesture {
                        fun jump(x: Float) {
                            val slot = (x / size.width * entries.size).toInt().coerceIn(0, entries.lastIndex)
                            val page = entries[slot].second
                            if (label(games[page]) != games.getOrNull(pager.currentPage)?.let(label)) {
                                scope.launch { pager.scrollToPage(page) }
                            }
                        }

                        val down = awaitFirstDown()
                        down.consume()
                        jump(down.position.x)
                        do {
                            val event = awaitPointerEvent()
                            val change = event.changes.first()
                            change.consume()
                            if (change.pressed) jump(change.position.x)
                        } while (event.changes.any { it.pressed })
                    }
                },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // When they do not all fit, the ones in between become dots.
        val room = with(LocalDensity.current) { width / 22.dp.toPx() }.toInt().coerceAtLeast(1)
        val step = (entries.size + room - 1) / room
        entries.forEachIndexed { index, (name, _) ->
            val selected = name == current
            Text(
                text = if (selected || step <= 1 || index % step == 0) name else "·",
                modifier = Modifier.weight(1f).wrapContentWidth(unbounded = true),
                textAlign = TextAlign.Center,
                style = if (selected) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = Color.White.copy(alpha = if (selected) 1f else 0.55f),
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/** Game Boy boxes are square, the cases that came later are a little wider. */
private fun boxShape(game: Game): Float =
    if (ConsoleKind.of(game.systemId).screens.size == 1) 1f else CoverArtPolicy.aspectRatio(game)

private fun initial(game: Game): Char = game.title.firstOrNull()?.uppercaseChar()?.takeIf { it.isLetter() } ?: '#'
