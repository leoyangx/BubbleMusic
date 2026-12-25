package com.example.feature.library

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBackIos
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.core.design.CommercialTrackRow
import com.example.core.design.bouncingClickable
import com.example.core.design.rememberDiagonalShimmerBrush
import com.example.data.local.TrackEntity
import com.example.feature.player.CollectionDetail
import com.example.ui.components.TrackArtworkImage
import com.example.ui.theme.CanvasBase
import com.example.ui.theme.HairlineDivider
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.SodaMint
import com.example.ui.theme.SurfaceLevel1
import com.example.ui.theme.SurfaceLevel2

/**
 * Commercial Editorial Collection Detail Screen (Online Playlists, Official Charts, Albums, Artists, Favorites):
 *  - Atmospheric blurred-cover header fading seamlessly into CanvasBase (#0A0B0E)
 *  - Tactile Play-All pill CTA + diagonal shimmer skeleton while loading online lists
 *  - Borderless ranked flagship track rows with live equalizer & one-tap MediaStore download
 */
@Composable
fun CollectionDetailView(
    detail: CollectionDetail,
    currentTrackId: String?,
    isPlaying: Boolean = true,
    accentColor: Color,
    bottomClearance: Dp,
    isLoading: Boolean = false,
    downloadingProgress: Map<String, Float> = emptyMap(),
    onBack: () -> Unit,
    onPlayTracks: (List<TrackEntity>, Int) -> Unit,
    onDownloadTrack: (TrackEntity) -> Unit = {},
    onDeletePlaylist: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val shimmerBrush = rememberDiagonalShimmerBrush()
    val heroTrack = detail.tracks.firstOrNull()
    val onlineDetail = (detail as? CollectionDetail.OnlineDetail)?.online
    val coverUrl = onlineDetail?.coverUrl?.ifBlank { null } ?: heroTrack?.coverUrl?.ifBlank { null }

    LazyColumn(
        contentPadding = PaddingValues(bottom = bottomClearance + 32.dp),
        modifier = modifier
            .fillMaxSize()
            .background(CanvasBase)
    ) {
        // 1. Immersive Atmospheric Cover Hero Header
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clipToBounds()
            ) {
                // Soft blurred cover backdrop
                if (!coverUrl.isNullOrBlank()) {
                    val blurMod = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur(44.dp) else Modifier
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(coverUrl)
                            .crossfade(350)
                            .build(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .matchParentSize()
                            .then(blurMod)
                            .alpha(0.34f)
                    )
                } else if (heroTrack != null) {
                    val blurMod = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur(44.dp) else Modifier
                    TrackArtworkImage(
                        track = heroTrack,
                        contentDescription = null,
                        modifier = Modifier
                            .matchParentSize()
                            .then(blurMod)
                            .alpha(0.30f)
                    )
                }

                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to CanvasBase.copy(alpha = 0.25f),
                                    0.58f to CanvasBase.copy(alpha = 0.72f),
                                    1.0f to CanvasBase
                                )
                            )
                        )
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(bottom = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Top Action Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("detail_back_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBackIos,
                                contentDescription = stringResource(R.string.cd_back),
                                tint = InkPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        if (onlineDetail != null) {
                            Box(
                                modifier = Modifier
                                    .padding(end = 10.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.12f))
                                    .padding(horizontal = 12.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = onlineDetail.badge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = InkPrimary.copy(alpha = 0.88f)
                                )
                            }
                        } else if (detail is CollectionDetail.PlaylistDetail &&
                            detail.summary.playlist.id != "virtual_favorites" &&
                            onDeletePlaylist != null
                        ) {
                            IconButton(
                                onClick = { onDeletePlaylist(detail.summary.playlist.id) },
                                modifier = Modifier.testTag("detail_delete_playlist_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = stringResource(R.string.cd_delete),
                                    tint = InkSecondary
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Hero Square Artwork
                    Box(
                        modifier = Modifier
                            .size(188.dp)
                            .shadow(24.dp, RoundedCornerShape(16.dp), ambientColor = Color.Black, spotColor = Color.Black)
                            .clip(RoundedCornerShape(16.dp))
                            .background(SurfaceLevel2)
                            .border(0.5.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!coverUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = ImageRequest.Builder(LocalContext.current)
                                    .data(coverUrl)
                                    .crossfade(320)
                                    .build(),
                                contentDescription = detail.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else if (heroTrack != null) {
                            TrackArtworkImage(track = heroTrack, modifier = Modifier.fillMaxSize())
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = SodaMint,
                                modifier = Modifier.size(48.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Text(
                        text = detail.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = InkPrimary,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 28.dp)
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = detail.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 32.dp)
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    if (detail.tracks.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .height(46.dp)
                                .clip(CircleShape)
                                .background(SodaMint)
                                .bouncingClickable(scaleDown = 0.95f) { onPlayTracks(detail.tracks, 0) }
                                .testTag("detail_play_all_btn")
                                .padding(horizontal = 26.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = CanvasBase,
                                modifier = Modifier.size(21.dp)
                            )
                            Text(
                                text = "播放全部 (${detail.tracks.size})",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = CanvasBase
                            )
                        }
                    }
                }
            }
            HorizontalDivider(color = HairlineDivider, thickness = 0.6.dp)
        }

        // 2. Track List / Diagonal Shimmer Loading / Empty State
        if (isLoading && detail.tracks.isEmpty()) {
            items(6) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp)
                        .height(56.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(shimmerBrush)
                )
            }
        } else if (detail.tracks.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "暂无曲目",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkMuted
                    )
                }
            }
        } else {
            item { Spacer(modifier = Modifier.height(8.dp)) }
            itemsIndexed(detail.tracks, key = { idx, t -> "${t.id}_$idx" }) { idx, track ->
                CommercialTrackRow(
                    track = track,
                    isCurrent = currentTrackId == track.id,
                    isPlaying = isPlaying,
                    rankNumber = idx + 1,
                    downloadProgress = downloadingProgress[track.id],
                    onPlay = { onPlayTracks(detail.tracks, idx) },
                    onDownload = if (track.isOnline) {
                        { onDownloadTrack(track) }
                    } else null,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }
    }
}
