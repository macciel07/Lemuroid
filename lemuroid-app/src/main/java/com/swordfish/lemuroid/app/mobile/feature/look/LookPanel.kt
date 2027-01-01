package com.swordfish.lemuroid.app.mobile.feature.look

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.swordfish.lemuroid.R
import com.swordfish.libretrodroid.session.SessionConfig.ColorProfile

private const val SHELLS_PER_ROW = 4

private val SAMPLES =
    listOf(
        Color(0xFFF83030),
        Color(0xFFF89820),
        Color(0xFFF8E040),
        Color(0xFF38C048),
        Color(0xFF30A8F8),
        Color(0xFF4050F0),
        Color(0xFFC050E0),
        Color(0xFFF8D0A8),
    )

/** Shell and picture colors. Everything applies at once, there is nothing to save. */
@Composable
fun LookPanel(
    kinds: List<ConsoleKind>,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        var kind by rememberSaveable { mutableStateOf(kinds.first()) }

        Text(stringResource(R.string.look_shell), style = MaterialTheme.typography.titleMedium)
        if (kinds.size > 1) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                kinds.forEach { option ->
                    FilterChip(
                        selected = kind == option,
                        onClick = { kind = option },
                        label = { Text(stringResource(option.nameId)) },
                        shape = CircleShape,
                    )
                }
            }
        }
        ShellPalette.entries.chunked(SHELLS_PER_ROW).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { palette ->
                    ShellSwatch(
                        palette = palette,
                        selected = Look.shellOf(kind) == palette,
                        onClick = { Look.chooseShell(context, kind, palette) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        if (kinds.none { it.hasColorProfiles }) return@Column

        Text(
            stringResource(R.string.look_colors),
            modifier = Modifier.padding(top = 8.dp),
            style = MaterialTheme.typography.titleMedium,
        )
        ProfileOption(ColorProfile.VIVID, R.string.look_colors_vivid, R.string.look_colors_vivid_description)
        ProfileOption(ColorProfile.BACKLIT, R.string.look_colors_backlit, R.string.look_colors_backlit_description)
        ProfileOption(ColorProfile.CLASSIC, R.string.look_colors_classic, R.string.look_colors_classic_description)
    }
}

@Composable
private fun ShellSwatch(
    palette: ShellPalette,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(52.dp)
                .border(
                    3.dp,
                    if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                    CircleShape,
                ).padding(5.dp)
                .clip(CircleShape)
                .background(Brush.verticalGradient(listOf(palette.light, palette.shell, palette.dark))),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(16.dp).background(palette.face, CircleShape))
        }
        Text(
            text = stringResource(palette.nameId),
            modifier = Modifier.padding(top = 4.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

@Composable
private fun ProfileOption(
    profile: ColorProfile,
    titleId: Int,
    descriptionId: Int,
) {
    val context = LocalContext.current
    val selected = Look.colors == profile
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .border(2.dp, if (selected) MaterialTheme.colorScheme.primary else Color.Transparent, shape)
                .clickable { Look.chooseColors(context, profile) }
                .padding(14.dp),
    ) {
        Row(Modifier.fillMaxWidth().height(22.dp).clip(RoundedCornerShape(6.dp))) {
            SAMPLES.forEach { sample ->
                Spacer(Modifier.weight(1f).fillMaxHeight().background(profile.preview(sample)))
            }
        }
        Text(
            stringResource(titleId),
            modifier = Modifier.padding(top = 10.dp),
            style = MaterialTheme.typography.titleSmall,
        )
        Text(
            stringResource(descriptionId),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
