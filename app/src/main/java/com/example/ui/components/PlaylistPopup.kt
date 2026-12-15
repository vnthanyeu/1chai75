package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode as AnimRepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.PlayerSource
import com.example.model.Song
import com.example.ui.theme.GlassIridescentPink
import com.example.ui.theme.GlassSpecularSoft
import com.example.ui.theme.GlassSpecularStrong
import com.example.ui.theme.LiquidGlassPopupBase
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonCyanSoft
import com.example.ui.theme.NeonPink
import com.example.ui.theme.NeonPinkSoft
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorSoft
import com.example.ui.theme.SurfaceOverlay
import com.example.ui.theme.TextMain
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.ThumbGradients

@Composable
fun PlaylistPopupCard(
    songs: List<Song>,
    currentIndex: Int,
    isPlaying: Boolean,
    source: PlayerSource,
    modeLabel: String,
    trackCounterText: String,
    isLoadingOnline: Boolean,
    onlineError: String?,
    onSelectSong: (Int) -> Unit,
    onAddOfflineMusic: () -> Unit,
    onClearOfflineMusic: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()

    LaunchedEffect(songs.size, currentIndex) {
        if (songs.isNotEmpty() && currentIndex in songs.indices) {
            listState.scrollToItem(currentIndex)
        }
    }

    LiquidGlassSurface(
        modifier = modifier
            .widthIn(min = 264.dp, max = 350.dp)
            .heightIn(min = 200.dp, max = 385.dp)
            .testTag("playlist_popup"),
        shape = RoundedCornerShape(24.dp),
        baseColor = LiquidGlassPopupBase,
        borderWidth = 1.dp,
        shadowElevation = 8.dp,
        accentRim = NeonPink.copy(alpha = 0.25f),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.playlist_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = TextMain,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Surface(
                    shape = CircleShape,
                    color = SurfaceOverlay,
                    border = BorderStroke(1.dp, GlassSpecularSoft),
                ) {
                    Text(
                        text = modeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    )
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                        .testTag("playlist_close_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close),
                        tint = TextMain,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            // Sub-header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = if (source == PlayerSource.ONLINE) {
                        stringResource(R.string.source_online).uppercase()
                    } else {
                        stringResource(R.string.source_offline).uppercase()
                    },
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                    ),
                    color = if (source == PlayerSource.ONLINE) NeonPinkSoft else NeonCyanSoft,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = trackCounterText,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                )
            }

            if (source == PlayerSource.OFFLINE) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClick = onAddOfflineMusic)
                            .testTag("playlist_add_offline_button"),
                        shape = CircleShape,
                        color = NeonCyan.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.55f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = NeonCyanSoft,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "Thêm nhạc",
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonCyanSoft,
                            )
                        }
                    }
                    if (songs.isNotEmpty()) {
                        Surface(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(onClick = onClearOfflineMusic)
                                .testTag("playlist_clear_offline_button"),
                            shape = CircleShape,
                            color = StatusError.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, StatusError.copy(alpha = 0.55f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    tint = StatusErrorSoft,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "Xóa tất cả",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StatusErrorSoft,
                                )
                            }
                        }
                    }
                }
            }

            // Song list
            if (songs.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 28.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = when {
                            source == PlayerSource.OFFLINE -> "Chưa có bài hát offline nào."
                            onlineError != null -> onlineError
                            isLoadingOnline -> stringResource(R.string.connecting_soundcloud)
                            else -> "Danh sách trống."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    itemsIndexed(songs, key = { idx, s -> "${s.id}_$idx" }) { index, song ->
                        val isActive = index == currentIndex
                        val grad = ThumbGradients[index % ThumbGradients.size]
                        PlaylistSongRow(
                            index = index,
                            song = song,
                            isActive = isActive,
                            isPlaying = isActive && isPlaying,
                            thumbGradient = grad,
                            onClick = { onSelectSong(index) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaylistSongRow(
    index: Int,
    song: Song,
    isActive: Boolean,
    isPlaying: Boolean,
    thumbGradient: List<Color>,
    onClick: () -> Unit,
) {
    val bgBrush = if (isActive) {
        Brush.horizontalGradient(
            colors = listOf(
                NeonPink.copy(alpha = 0.22f),
                Color(0xA613151F),
                Color(0xBF0E1017),
            ),
        )
    } else {
        Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(bgBrush)
            .then(
                if (isActive) {
                    Modifier.border(
                        width = 0.9.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(GlassSpecularSoft, NeonPink.copy(alpha = 0.42f), Color.Black.copy(alpha = 0.28f)),
                        ),
                        shape = RoundedCornerShape(14.dp),
                    )
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp)
            .testTag("playlist_song_item_$index"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.width(26.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (isPlaying) {
                EqMiniBars()
            } else {
                Text(
                    text = "%02d".format(index + 1),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                    ),
                    color = if (isActive) NeonPinkSoft else TextMuted,
                )
            }
        }

        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Brush.linearGradient(thumbGradient))
                .border(0.8.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = TextMain,
                modifier = Modifier.size(16.dp),
            )
        }

        Spacer(modifier = Modifier.width(10.dp))

        Text(
            text = song.title,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = if (isActive) TextMain else TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )

        Spacer(modifier = Modifier.width(8.dp))

        Text(
            text = song.durationText,
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted,
        )
    }
}

@Composable
private fun EqMiniBars() {
    val transition = rememberInfiniteTransition(label = "eq")
    val h1 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(360, easing = LinearEasing),
            repeatMode = AnimRepeatMode.Reverse,
        ),
        label = "bar1",
    )
    val h2 by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(440, easing = LinearEasing),
            repeatMode = AnimRepeatMode.Reverse,
        ),
        label = "bar2",
    )
    val h3 by transition.animateFloat(
        initialValue = 0.4f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(310, easing = LinearEasing),
            repeatMode = AnimRepeatMode.Reverse,
        ),
        label = "bar3",
    )

    Row(
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier.height(13.dp),
    ) {
        listOf(h1, h2, h3).forEach { fraction ->
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .height((13f * fraction).dp)
                    .background(NeonPink, RoundedCornerShape(1.dp)),
            )
        }
    }
}
