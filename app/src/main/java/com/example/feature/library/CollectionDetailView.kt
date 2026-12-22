package com.example.feature.library

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.design.formatDurationMs
import com.example.core.design.liquidGlass
import com.example.data.local.TrackEntity
import com.example.feature.player.CollectionDetail
import com.example.ui.components.TrackArtworkImage
import com.example.ui.theme.GlassWhite10
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.ObsidianBase

/**
 * Rich editorial Album / Artist / Playlist detail screen with BackHandler support.
 */
@Composable
fun CollectionDetailView(
    detail: CollectionDetail,
    currentTrackId: String?,
    accentColor: Color,
    bottomClearance: Dp,
    onBack: () -> Unit,
    onPlayTracks: (List<TrackEntity>, Int) -> Unit,
    onDeletePlaylist: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val heroTrack = detail.tracks.firstOrNull()
    val detailAccent = heroTrack?.let { Color(it.accentColor) } ?: accentColor

    LazyColumn(
        contentPadding = PaddingValues(bottom = bottomClearance + 28.dp),
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        item {
            // Top Nav Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("detail_back_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = InkPrimary
                    )
                }

                if (detail is CollectionDetail.PlaylistDetail && onDeletePlaylist != null) {
                    IconButton(
                        onClick = { onDeletePlaylist(detail.summary.playlist.id) },
                        modifier = Modifier.testTag("detail_delete_playlist_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.cd_delete),
                            tint = InkMuted
                        )
                    }
                }
            }

            // Editorial Cover Hero + Play All CTA
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (heroTrack != null) {
                    TrackArtworkImage(
                        track = heroTrack,
                        modifier = Modifier
                            .size(188.dp)
                            .clip(RoundedCornerShape(24.dp))
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = detail.title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = InkPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = detail.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary
                )
                Spacer(modifier = Modifier.height(18.dp))

                if (detail.tracks.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .height(50.dp)
                            .clip(CircleShape)
                            .background(detailAccent)
                            .testTag("detail_play_all_btn")
                            .clickable { onPlayTracks(detail.tracks, 0) }
                            .padding(horizontal = 28.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = ObsidianBase,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = stringResource(R.string.play_all),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = ObsidianBase
                        )
                    }
                }
                Spacer(modifier = Modifier.height(22.dp))
            }
        }

        if (detail.tracks.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 44.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "歌单暂无曲目 · 在播放页点击「加入歌单」收藏",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkMuted
                    )
                }
            }
        } else {
            itemsIndexed(detail.tracks, key = { idx, t -> "${t.id}_$idx" }) { index, track ->
                val isCurrent = track.id == currentTrackId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp)
                        .liquidGlass(
                            shape = RoundedCornerShape(16.dp),
                            containerColor = if (isCurrent) detailAccent.copy(alpha = 0.16f) else GlassWhite10,
                            accentTint = if (isCurrent) detailAccent else Color.White
                        )
                        .clickable { onPlayTracks(detail.tracks, index) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "%02d".format(index + 1),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isCurrent) detailAccent else InkMuted,
                        modifier = Modifier.width(28.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (isCurrent) detailAccent else InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${track.artist} · ${track.formatBadge}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (isCurrent) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = detailAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Text(
                            text = formatDurationMs(track.durationMs),
                            style = MaterialTheme.typography.labelMedium,
                            color = InkMuted
                        )
                    }
                }
            }
        }
    }
}
