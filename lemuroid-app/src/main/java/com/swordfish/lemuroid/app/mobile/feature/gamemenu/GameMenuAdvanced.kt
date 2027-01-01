package com.swordfish.lemuroid.app.mobile.feature.gamemenu

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.alorma.compose.settings.storage.memory.rememberMemoryIntSettingState
import com.swordfish.lemuroid.R
import com.swordfish.lemuroid.app.mobile.feature.game.console.ConsoleColors
import com.swordfish.lemuroid.app.mobile.feature.gamemenu.coreoptions.GameMenuCoreOptionsScreen
import com.swordfish.lemuroid.app.mobile.feature.gamemenu.coreoptions.GameMenuCoreOptionsViewModel
import com.swordfish.lemuroid.app.mobile.feature.gamemenu.tilt.TiltConfigurationMenuEntry
import com.swordfish.lemuroid.app.mobile.feature.look.ConsoleKind
import com.swordfish.lemuroid.app.mobile.feature.look.Look
import com.swordfish.lemuroid.app.shared.GameMenuContract
import com.swordfish.lemuroid.app.utils.android.settings.LemuroidSettingsList
import com.swordfish.libretrodroid.LibretroDroid
import kotlin.math.roundToInt

private const val SMOOTH_MILLIS = 14f
private const val LIMIT_MILLIS = 16.7f

/** What most people never need. */
@Composable
fun GameMenuAdvanced(
    request: GameMenuActivity.GameMenuRequest,
    viewModel: GameMenuCoreOptionsViewModel,
    onResult: (Intent.() -> Unit) -> Unit,
) {
    if (Look.kind == ConsoleKind.N3DS) Performance()

    if (request.allTiltConfigurations.isNotEmpty()) {
        val entries = request.allTiltConfigurations.map { TiltConfigurationMenuEntry.fromTiltConfiguration(it) }
        LemuroidSettingsList(
            title = { Text(stringResource(R.string.game_menu_tilt_sensor)) },
            items = entries.map { stringResource(it.descriptionId) },
            state =
                rememberMemoryIntSettingState(
                    request.allTiltConfigurations.indexOf(request.currentTiltConfiguration).coerceAtLeast(0),
                ),
            onItemSelected = { index, _ ->
                onResult { putExtra(GameMenuContract.RESULT_CHANGE_TILT_CONFIG, entries[index].configuration) }
            },
        )
    }

    GameMenuCoreOptionsScreen(viewModel, request)
}

/** How the heaviest console is doing on this phone, and what that means. */
@Composable
private fun Performance() {
    val numbers = remember { LibretroDroid.getFrameStats() }
    val (average, worst, stalls, frames) = numbers
    val verdict =
        when {
            frames < 300f -> R.string.performance_soon
            average <= SMOOTH_MILLIS && stalls / frames < 0.002f -> R.string.performance_good
            average <= SMOOTH_MILLIS -> R.string.performance_stalls
            average <= LIMIT_MILLIS -> R.string.performance_edge
            else -> R.string.performance_slow
        }
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White.copy(alpha = 0.07f))
                .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            stringResource(R.string.game_menu_performance),
            color = ConsoleColors.LensText,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
        )
        Text(stringResource(verdict), style = MaterialTheme.typography.bodyLarge)
        Text(
            stringResource(
                R.string.game_menu_performance_numbers,
                "%.1f".format(average),
                worst.roundToInt(),
                stalls.roundToInt(),
                frames.roundToInt(),
                numbers[4].roundToInt(),
                numbers[5].roundToInt(),
            ),
            color = Color.White.copy(alpha = 0.6f),
            style = MaterialTheme.typography.bodySmall,
        )
    }
}
