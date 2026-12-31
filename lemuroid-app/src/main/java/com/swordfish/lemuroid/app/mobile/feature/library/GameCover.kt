package com.swordfish.lemuroid.app.mobile.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.swordfish.lemuroid.lib.library.db.entity.Game

private val FALLBACK_PALETTE =
    listOf(
        Color(0xFF7B5BD6) to Color(0xFF2C1E6B),
        Color(0xFFD65B8B) to Color(0xFF5A1740),
        Color(0xFF3D9BC9) to Color(0xFF123C63),
        Color(0xFF3FAE7C) to Color(0xFF0F4A3A),
        Color(0xFFE08A45) to Color(0xFF6B2A1A),
        Color(0xFFC9525A) to Color(0xFF551325),
        Color(0xFF6C7BD9) to Color(0xFF1F2866),
    )

/** Box art as a physical object: rounded box, lit spine on the left and a thin bright edge. */
@Composable
fun GameCover(
    game: Game,
    modifier: Modifier = Modifier,
    corner: Dp = 10.dp,
) {
    val shape = RoundedCornerShape(corner)
    var failed by remember(game.coverFrontUrl) { mutableStateOf(game.coverFrontUrl == null) }

    Box(
        modifier =
            modifier
                .clip(shape)
                .drawWithContent {
                    drawContent()
                    val spine = size.width * 0.07f
                    drawRect(
                        Brush.horizontalGradient(
                            0f to Color.White.copy(alpha = 0.28f),
                            0.55f to Color.White.copy(alpha = 0.05f),
                            0.9f to Color.Black.copy(alpha = 0.28f),
                            1f to Color.Transparent,
                            startX = 0f,
                            endX = spine,
                        ),
                        size = Size(spine, size.height),
                    )
                    drawRoundRect(
                        Color.White.copy(alpha = 0.16f),
                        cornerRadius = CornerRadius(corner.toPx()),
                        style = Stroke(1.dp.toPx() * 1.5f),
                    )
                },
    ) {
        if (failed) {
            DrawnCover(game)
        } else {
            AsyncImage(
                model =
                    ImageRequest
                        .Builder(LocalContext.current)
                        .data(game.coverFrontUrl)
                        .crossfade(true)
                        .build(),
                contentDescription = game.title,
                modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentScale = ContentScale.Crop,
                onError = { failed = true },
            )
        }
    }
}

/** The two colors of a title, always the same ones. */
fun coverColors(game: Game): Pair<Color, Color> =
    FALLBACK_PALETTE[Math.floorMod(game.titleWithoutTags.hashCode(), FALLBACK_PALETTE.size)]

/** Every game gets a cover: without art we print one, always with the same colors for the same title. */
@Composable
private fun DrawnCover(game: Game) {
    val (light, dark) = coverColors(game)
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .drawBehind {
                    drawRect(Brush.linearGradient(listOf(light, dark), Offset.Zero, Offset(size.width, size.height)))
                    drawCircle(
                        Color.White.copy(alpha = 0.10f),
                        radius = size.width * 0.42f,
                        center = Offset(size.width * 0.92f, size.height * 0.12f),
                    )
                    drawCircle(
                        Color.White.copy(alpha = 0.10f),
                        radius = size.width * 0.27f,
                        center = Offset(size.width * 0.92f, size.height * 0.12f),
                        style = Stroke(size.width * 0.015f),
                    )
                },
    ) {
        Column(modifier = Modifier.align(Alignment.BottomStart).padding(start = 14.dp, end = 8.dp, bottom = 10.dp)) {
            Text(
                text = game.titleWithoutTags,
                color = Color.White,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Start,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
