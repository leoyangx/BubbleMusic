package com.example.core.design

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.TrackEntity
import com.example.ui.components.TrackArtworkImage
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.SodaCoral
import com.example.ui.theme.SodaGold
import com.example.ui.theme.SodaMint
import com.example.ui.theme.SurfaceLevel1
import com.example.ui.theme.SurfaceLevel2
import com.example.ui.theme.SurfaceLevel3
import com.example.ui.theme.TabularMetaStyle

/**
 * Commercial spring press-scale interaction (Apple Music / Soda Music tactile bounce).
 * Gently scales down to [scaleDown] when pressed and springs back cleanly on release.
 */
fun Modifier.bouncingClickable(
    enabled: Boolean = true,
    scaleDown: Float = 0.965f,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) scaleDown else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "bouncing_press_scale"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onClick = onClick
        )
}

/**
 * 45-degree diagonal luminous shimmer sweep for commercial skeleton placeholders.
 */
@Composable
fun rememberDiagonalShimmerBrush(): Brush {
    val transition = rememberInfiniteTransition(label = "diagonal_shimmer")
    val translate by transition.animateFloat(
        initialValue = -350f,
        targetValue = 1150f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_sweep_x"
    )
    return Brush.linearGradient(
        colors = listOf(
            SurfaceLevel1,
            SurfaceLevel2.copy(alpha = 0.95f),
            SurfaceLevel3.copy(alpha = 0.72f),
            SurfaceLevel2.copy(alpha = 0.95f),
            SurfaceLevel1
        ),
        start = Offset(translate, 0f),
        end = Offset(translate + 320f, 320f)
    )
}

/**
 * Live 3-bar micro equalizer indicator layered on the active track's artwork.
 */
@Composable
fun MiniEqualizerBars(
    isPlaying: Boolean,
    color: Color = SodaMint,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "mini_eq")
    val b1 by transition.animateFloat(
        initialValue = 0.28f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(420, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "eq_b1"
    )
    val b2 by transition.animateFloat(
        initialValue = 0.92f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(340, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "eq_b2"
    )
    val b3 by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.86f,
        animationSpec = infiniteRepeatable(tween(490, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "eq_b3"
    )

    val heights = if (isPlaying) listOf(b1, b2, b3) else listOf(0.36f, 0.52f, 0.36f)
    Row(
        modifier = modifier.height(14.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(2.5.dp)
    ) {
        heights.forEach { frac ->
            Box(
                modifier = Modifier
                    .width(2.6.dp)
                    .height((14f * frac).dp)
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}

/**
 * Clean commercial section header with 20.dp horizontal alignment and optional right action chevron.
 */
@Composable
fun EditorialSectionHeader(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    horizontalPadding: Dp = 20.dp,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = InkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        if (actionLabel != null && onAction != null) {
            Row(
                modifier = Modifier
                    .height(48.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onAction)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = InkSecondary
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = InkMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

/**
 * Borderless commercial text tab bar with smooth pill underline indicator.
 */
@Composable
fun EditorialTabStrip(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    indicatorColor: Color = SodaMint,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(22.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        tabs.forEachIndexed { idx, label ->
            val selected = idx == selectedIndex
            val textColor by animateColorAsState(
                targetValue = if (selected) InkPrimary else InkMuted,
                animationSpec = tween(200),
                label = "editorial_tab_color"
            )
            val indicatorWidth by animateDpAsState(
                targetValue = if (selected) 18.dp else 0.dp,
                animationSpec = spring(dampingRatio = 0.8f, stiffness = 420f),
                label = "editorial_tab_ind"
            )
            Column(
                modifier = Modifier
                    .height(48.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { onSelect(idx) }
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = if (selected) 16.sp else 15.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = textColor
                )
                Spacer(modifier = Modifier.height(5.dp))
                Box(
                    modifier = Modifier
                        .width(indicatorWidth)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(indicatorColor)
                )
            }
        }
    }
}

/**
 * Crisp 4.dp audio quality / lossless badge (champagne gold for lossless/Hi-Res, subtle pearl otherwise).
 */
@Composable
fun QualityMicroBadge(
    label: String,
    isPremiumGold: Boolean = false,
    modifier: Modifier = Modifier
) {
    val bg = if (isPremiumGold) SodaGold.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.08f)
    val fg = if (isPremiumGold) SodaGold else InkSecondary
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(bg)
            .padding(horizontal = 5.dp, vertical = 1.5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.5.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = fg,
            maxLines = 1
        )
    }
}

/**
 * Flagship borderless 64.dp commercial track row (Apple Music / Soda Music rhythm):
 *  - Zero card outlines, zero neon borders
 *  - 50.dp rounded-8dp artwork with live equalizer overlay when playing
 *  - Clean title + subtle champagne lossless badge + muted artist/album
 *  - Optional rank number, download button (online), or favorite heart (local)
 */
@Composable
fun CommercialTrackRow(
    track: TrackEntity,
    isCurrent: Boolean,
    isPlaying: Boolean = true,
    rankNumber: Int? = null,
    downloadProgress: Float? = null,
    showFavoriteButton: Boolean = false,
    onPlay: () -> Unit,
    onDownload: (() -> Unit)? = null,
    onToggleFavorite: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isLossless = track.formatBadge.contains("FLAC", ignoreCase = true) ||
        track.formatBadge.contains("WAV", ignoreCase = true) ||
        track.formatBadge.contains("HI-RES", ignoreCase = true) ||
        track.formatBadge.contains("SQ", ignoreCase = true)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onPlay)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (rankNumber != null) {
            val rankColor = when (rankNumber) {
                1 -> SodaGold
                2 -> Color(0xFFD2DAE6)
                3 -> Color(0xFFD69A6C)
                else -> InkMuted
            }
            Text(
                text = rankNumber.toString().padStart(2, '0'),
                style = TabularMetaStyle.copy(
                    fontSize = 14.sp,
                    fontWeight = if (rankNumber <= 3) FontWeight.Bold else FontWeight.Medium
                ),
                color = rankColor,
                modifier = Modifier.width(28.dp)
            )
        }

        Box(
            modifier = Modifier
                .size(50.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(SurfaceLevel2),
            contentAlignment = Alignment.Center
        ) {
            TrackArtworkImage(
                track = track,
                modifier = Modifier.fillMaxSize()
            )
            if (isCurrent) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center
                ) {
                    MiniEqualizerBars(isPlaying = isPlaying, color = SodaMint)
                }
            }
        }

        Spacer(modifier = Modifier.width(13.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold
                ),
                color = if (isCurrent) SodaMint else InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (isLossless || track.hasLocalFile) {
                    QualityMicroBadge(
                        label = if (isLossless) "SQ" else "本地",
                        isPremiumGold = isLossless
                    )
                }
                Text(
                    text = if (track.album.isNotBlank() && track.album != track.title) {
                        "${track.artist} · ${track.album}"
                    } else {
                        track.artist
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (track.isOnline && onDownload != null) {
            IconButton(
                onClick = onDownload,
                enabled = downloadProgress == null || downloadProgress >= 1f
            ) {
                when {
                    downloadProgress != null && downloadProgress < 1f -> {
                        CircularProgressIndicator(
                            progress = { downloadProgress.coerceIn(0.05f, 1f) },
                            color = SodaMint,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    downloadProgress != null && downloadProgress >= 1f -> {
                        Icon(
                            imageVector = Icons.Rounded.DownloadDone,
                            contentDescription = "已下载到本地",
                            tint = SodaMint,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    else -> {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = "离线下载",
                            tint = InkMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        } else if (showFavoriteButton && onToggleFavorite != null) {
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (track.isFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = stringResource(R.string.cd_favorite),
                    tint = if (track.isFavorite) SodaCoral else InkMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
        } else if (track.durationMs > 0L) {
            Text(
                text = formatDurationMs(track.durationMs),
                style = TabularMetaStyle,
                color = InkMuted,
                modifier = Modifier.padding(start = 8.dp, end = 4.dp)
            )
        }
    }
}

fun formatPlayCountCompact(count: Long): String {
    return when {
        count >= 100_000_000L -> String.format("%.1f亿", count / 100_000_000.0)
        count >= 10_000L -> "${count / 10_000L}万"
        count > 0L -> "$count"
        else -> ""
    }
}
