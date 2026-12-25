package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.local.TrackEntity
import java.io.File

fun resolveBundledArtworkRes(name: String?): Int? = when (name) {
    "img_cover_midnight_pulse_1797947009589" -> R.drawable.img_cover_midnight_pulse_1797947009589
    "img_cover_amber_velvet_1797947010846" -> R.drawable.img_cover_amber_velvet_1797947010846
    "img_cover_aurora_drift_1797947012923" -> R.drawable.img_cover_aurora_drift_1797947012923
    "img_cover_velvet_horizon_1797950850065" -> R.drawable.img_cover_velvet_horizon_1797950850065
    else -> null
}

@Composable
fun TrackArtworkImage(
    track: TrackEntity,
    modifier: Modifier = Modifier,
    contentDescription: String? = stringResource(R.string.cd_album_art)
) {
    val bundledResId = resolveBundledArtworkRes(track.bundledArtworkRes)

    when {
        !track.artworkPath.isNullOrBlank() -> {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(File(track.artworkPath))
                    .crossfade(380)
                    .build(),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = modifier
            )
        }
        !track.coverUrl.isNullOrBlank() -> {
            Box(
                modifier = modifier.background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color(track.primaryColor),
                            Color(track.secondaryColor)
                        )
                    )
                )
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(track.coverUrl)
                        .crossfade(360)
                        .build(),
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
            }
        }
        bundledResId != null -> {
            Image(
                painter = painterResource(id = bundledResId),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = modifier
            )
        }
        else -> {
            Box(
                modifier = modifier.background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color(track.primaryColor),
                            Color(track.secondaryColor),
                            Color(track.accentColor).copy(alpha = 0.72f)
                        )
                    )
                ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = contentDescription,
                    tint = Color.White.copy(alpha = 0.88f),
                    modifier = Modifier.size(44.dp)
                )
            }
        }
    }
}
