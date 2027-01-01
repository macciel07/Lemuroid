package com.swordfish.lemuroid.app.mobile.feature.gamemenu

import android.content.Intent
import android.graphics.Bitmap
import android.text.format.DateUtils
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.swordfish.lemuroid.R
import com.swordfish.lemuroid.app.mobile.feature.game.console.ConsoleColors
import com.swordfish.lemuroid.app.mobile.feature.look.Look
import com.swordfish.lemuroid.app.mobile.feature.look.ShellPalette
import com.swordfish.lemuroid.app.shared.GameMenuContract
import com.swordfish.lemuroid.app.shared.game.BaseGameScreenViewModel
import com.swordfish.lemuroid.lib.saves.SaveInfo
import com.swordfish.lemuroid.lib.saves.StatesManager
import com.swordfish.lemuroid.lib.saves.StatesPreviewManager
import com.swordfish.libretrodroid.session.LibretroDroidSession
import com.swordfish.libretrodroid.session.SessionConfig.ColorProfile
import kotlinx.coroutines.delay

private const val CONFIRM_MILLIS = 3000L
private val WIDE = 560.dp
private val CARD_SHAPE = RoundedCornerShape(16.dp)

private data class Slot(
    val info: SaveInfo,
    val picture: Bitmap?,
)

/** Everything a player reaches for in the middle of a game, one touch away. */
@Composable
fun GameMenuHome(
    request: GameMenuActivity.GameMenuRequest,
    statesManager: StatesManager,
    previews: StatesPreviewManager,
    onAdvanced: () -> Unit,
    onResult: (Intent.() -> Unit) -> Unit,
) {
    // Actions that throw something away ask for a second touch of the same key.
    var armed by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(armed) {
        delay(CONFIRM_MILLIS)
        armed = null
    }

    fun confirmed(
        name: String,
        needed: Boolean = true,
        action: () -> Unit,
    ) {
        if (!needed || armed == name) action() else armed = name
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MenuKey(
            text = stringResource(R.string.library_continue),
            icon = Icons.Default.PlayArrow,
            onClick = { onResult { } },
            modifier = Modifier.weight(1f),
        )
        if (Look.kind.rewindInterval > 0) {
            MenuKey(
                text = stringResource(R.string.game_menu_rewind, BaseGameScreenViewModel.shortRewindSeconds(Look.kind)),
                icon = Icons.Default.FastRewind,
                onClick = { onResult { putExtra(GameMenuContract.RESULT_REWIND, true) } },
                modifier = Modifier.weight(1f),
            )
        }
        var audible by remember { mutableStateOf(request.audioEnabled) }
        MenuKey(
            text = stringResource(if (audible) R.string.game_menu_sound_on else R.string.game_menu_sound_off),
            icon = if (audible) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
            lit = !audible,
            onClick = {
                audible = !audible
                LibretroDroidSession.audioEnabled = audible
            },
            modifier = Modifier.weight(1f),
        )
        MenuKey(
            text = stringResource(R.string.game_menu_quit),
            icon = Icons.AutoMirrored.Filled.ExitToApp,
            onClick = { onResult { putExtra(GameMenuContract.RESULT_QUIT, true) } },
            modifier = Modifier.weight(1f),
        )
    }

    if (request.fastForwardSupported) SpeedRow()

    if (request.coreConfig.statesSupported) {
        MenuSection(stringResource(R.string.game_menu_saves))
        val slots by
            produceState(emptyList<Slot>()) {
                val core = request.coreConfig.coreID
                value =
                    statesManager.getSavedSlotsInfo(request.game, core).mapIndexed { index, info ->
                        Slot(info, if (info.exists) previews.getFullPreviewForSlot(request.game, core, index) else null)
                    }
            }
        BoxWithConstraints {
            val columns = if (maxWidth >= WIDE) 4 else 2
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                slots.withIndex().chunked(columns).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { (index, slot) ->
                            SlotCard(
                                number = index + 1,
                                slot = slot,
                                savingAsks = armed == "save$index",
                                loadingAsks = armed == "load$index",
                                onSave = {
                                    confirmed("save$index", needed = slot.info.exists) {
                                        onResult { putExtra(GameMenuContract.RESULT_SAVE, index) }
                                    }
                                },
                                onLoad = {
                                    confirmed("load$index") {
                                        onResult { putExtra(GameMenuContract.RESULT_LOAD, index) }
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }

    LookRows()

    Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MenuKey(
            text = stringResource(if (armed == "reset") R.string.game_menu_confirm_again else R.string.game_menu_restart),
            icon = Icons.Default.RestartAlt,
            lit = armed == "reset",
            onClick = { confirmed("reset") { onResult { putExtra(GameMenuContract.RESULT_RESET, true) } } },
            modifier = Modifier.weight(1f),
        )
        MenuKey(
            text = stringResource(R.string.game_menu_advanced),
            icon = Icons.Default.Tune,
            onClick = onAdvanced,
            modifier = Modifier.weight(1f),
        )
    }
}

/** One choice for both things: how fast it goes now, and how fast the key on the console makes it go. */
@Composable
private fun SpeedRow() {
    val context = LocalContext.current
    var speed by remember { mutableStateOf(LibretroDroidSession.frameSpeed) }
    MenuSection(stringResource(R.string.game_menu_speed))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        (1..Look.MAX_SPEED).forEach { option ->
            MenuKey(
                text = if (option == 1) stringResource(R.string.game_menu_speed_normal) else "${option}x",
                lit = speed == option,
                compact = true,
                onClick = {
                    speed = option
                    if (option > 1) Look.chooseFastSpeed(context, option)
                    LibretroDroidSession.frameSpeed = option
                },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun SlotCard(
    number: Int,
    slot: Slot,
    savingAsks: Boolean,
    loadingAsks: Boolean,
    onSave: () -> Unit,
    onLoad: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.clip(CARD_SHAPE).background(Color.White.copy(alpha = 0.07f)).padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.45f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.Black.copy(alpha = 0.5f)),
            contentAlignment = Alignment.Center,
        ) {
            if (slot.picture != null) {
                Image(
                    bitmap = slot.picture.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = if (Look.kind.screens.size > 1) ContentScale.Fit else ContentScale.Crop,
                )
            } else {
                Text(
                    text = number.toString(),
                    color = Color.White.copy(alpha = 0.25f),
                    style = MaterialTheme.typography.headlineMedium,
                )
            }
        }
        Text(
            text =
                if (slot.info.exists) {
                    DateUtils
                        .getRelativeTimeSpanString(
                            slot.info.date,
                            System.currentTimeMillis(),
                            DateUtils.MINUTE_IN_MILLIS,
                        ).toString()
                } else {
                    stringResource(R.string.game_menu_slot_empty)
                },
            color = Color.White.copy(alpha = 0.7f),
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        MenuKey(
            text = stringResource(if (savingAsks) R.string.game_menu_confirm_replace else R.string.game_menu_save),
            lit = savingAsks,
            compact = true,
            onClick = onSave,
            modifier = Modifier.fillMaxWidth(),
        )
        MenuKey(
            text = stringResource(if (loadingAsks) R.string.game_menu_confirm_again else R.string.game_menu_load),
            lit = loadingAsks,
            compact = true,
            enabled = slot.info.exists,
            onClick = onLoad,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun LookRows() {
    val context = LocalContext.current
    if (Look.kind.hasColorProfiles) {
        MenuSection(stringResource(R.string.look_colors))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                ColorProfile.VIVID to R.string.look_colors_vivid,
                ColorProfile.BACKLIT to R.string.look_colors_backlit,
                ColorProfile.CLASSIC to R.string.look_colors_classic,
            ).forEach { (profile, name) ->
                MenuKey(
                    text = stringResource(name),
                    lit = Look.colors == profile,
                    compact = true,
                    onClick = { Look.chooseColors(context, profile) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
    MenuSection(stringResource(R.string.look_shell))
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ShellPalette.entries.forEach { palette ->
            val selected = Look.shell == palette
            Box(
                Modifier
                    .size(48.dp)
                    .border(2.5.dp, if (selected) Color.White else Color.Transparent, CircleShape)
                    .padding(5.dp)
                    .clip(CircleShape)
                    .background(Brush.verticalGradient(listOf(palette.light, palette.shell, palette.dark)))
                    .clickable(onClickLabel = stringResource(palette.nameId)) {
                        Look.chooseShell(context, Look.kind, palette)
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(13.dp).background(palette.face, CircleShape))
            }
        }
    }
}
