package com.swordfish.lemuroid.app.mobile.feature.gamemenu

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.swordfish.lemuroid.R
import com.swordfish.lemuroid.app.mobile.feature.game.console.ConsoleColors

private val PANEL_SHAPE = RoundedCornerShape(30.dp)
private val GLASS_SHAPE = RoundedCornerShape(20.dp)
private val KEY_SHAPE = RoundedCornerShape(14.dp)

/** The menu is a piece of the same console: its plastic around a dark glass. Touching outside goes back to the game. */
@Composable
fun GameMenuPanel(
    title: String,
    page: Any,
    onBack: (() -> Unit)?,
    onClose: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, tween(220, easing = FastOutSlowInEasing)) }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Spacer(
            Modifier
                .fillMaxSize()
                .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onClose),
        )
        Column(
            modifier =
                Modifier
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(12.dp)
                    .widthIn(max = 720.dp)
                    .graphicsLayer {
                        alpha = appear.value
                        scaleX = 0.94f + 0.06f * appear.value
                        scaleY = scaleX
                        translationY = (1 - appear.value) * 24.dp.toPx()
                    }.clip(PANEL_SHAPE)
                    .background(
                        Brush.verticalGradient(
                            listOf(ConsoleColors.ShellLight, ConsoleColors.Shell, ConsoleColors.ShellDark),
                        ),
                    ).border(1.5.dp, ConsoleColors.Highlight.copy(alpha = 0.55f), PANEL_SHAPE)
                    // Nothing inside counts as touching outside.
                    .clickable(remember { MutableInteractionSource() }, indication = null) {}
                    .padding(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 6.dp, end = 2.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (onBack != null) {
                    RoundKey(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), onBack)
                }
                Column(Modifier.weight(1f).padding(start = 4.dp)) {
                    Text(
                        text = "ÍNDIGO",
                        color = ConsoleColors.OnShell.copy(alpha = 0.7f),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.3.em,
                    )
                    Text(
                        text = title,
                        color = ConsoleColors.OnShell,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                RoundKey(Icons.Default.Close, stringResource(R.string.close), onClose)
            }
            CompositionLocalProvider(LocalContentColor provides Color.White) {
                // Every page starts from its top.
                key(page) {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .clip(GLASS_SHAPE)
                                .background(ConsoleColors.Lens)
                                .border(1.dp, Color.Black.copy(alpha = 0.5f), GLASS_SHAPE)
                                .verticalScroll(rememberScrollState())
                                .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        content = content,
                    )
                }
            }
        }
    }
}

@Composable
fun MenuSection(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(start = 2.dp, top = 4.dp),
        color = ConsoleColors.LensText,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
    )
}

@Composable
private fun RoundKey(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    Box(
        modifier =
            Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(ConsoleColors.Groove)
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onClick()
                },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, description, modifier = Modifier.size(22.dp), tint = Color.White)
    }
}

/** A key of the console. [lit] is how it shows that something is on. */
@Composable
fun MenuKey(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    lit: Boolean = false,
    enabled: Boolean = true,
    compact: Boolean = false,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    val fill =
        if (lit) {
            listOf(ConsoleColors.LedFast, ConsoleColors.LedFast)
        } else {
            listOf(ConsoleColors.KeyLight, ConsoleColors.Key)
        }
    val color = if (lit) Color(0xFF3A2500) else ConsoleColors.KeyText
    val label = @Composable {
        Text(
            text = text,
            color = color,
            style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = if (compact) 1 else 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
    Box(
        modifier =
            modifier
                .graphicsLayer { alpha = if (enabled) 1f else 0.3f }
                .padding(bottom = 3.dp)
                .background(ConsoleColors.KeyDark, KEY_SHAPE)
                .offset(y = if (pressed) 0.dp else (-3).dp)
                .clip(KEY_SHAPE)
                .background(Brush.verticalGradient(fill))
                .clickable(interactionSource, indication = null, enabled = enabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onClick()
                }.heightIn(min = if (compact) 38.dp else 50.dp)
                .padding(horizontal = if (compact) 4.dp else 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (icon == null) {
            label()
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp), tint = color)
                label()
            }
        }
    }
}
