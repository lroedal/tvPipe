/*
 * SPDX-FileCopyrightText: 2026 NewPipe contributors <https://newpipe.net>
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package org.schabi.newpipe.tv.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import org.schabi.newpipe.R
import org.schabi.newpipe.player.helper.PlayerHelper
import org.schabi.newpipe.tv.theme.TvDimens

@Composable
fun rememberTvImageRequest(
    url: String?,
    widthPx: Int,
    heightPx: Int
): ImageRequest? {
    if (url.isNullOrBlank()) return null
    val context = LocalContext.current
    return remember(url, widthPx, heightPx) {
        ImageRequest.Builder(context)
            .data(url)
            .size(widthPx, heightPx)
            .crossfade(false)
            .build()
    }
}

@Composable
fun TvVideoCard(
    item: TvStreamCardItem,
    onClick: () -> Unit,
    onOpenActions: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progressFraction = if (item.durationSec > 0L && item.progressMs > 0L) {
        (item.progressMs.toFloat() / (item.durationSec * 1000f)).coerceIn(0f, 1f)
    } else {
        0f
    }
    val durationText = remember(item.durationSec) {
        if (item.durationSec > 0L) PlayerHelper.getTimeString(item.durationSec * 1000L) else ""
    }
    val metaText = remember(item.uploaderName, item.viewCountText, item.uploadDateText) {
        listOf(item.uploaderName, item.viewCountText, item.uploadDateText)
            .filter { it.isNotBlank() }
            .joinToString(" • ")
    }
    val imageRequest = rememberTvImageRequest(item.thumbnailUrl, 480, 270)

    Surface(
        onClick = onClick,
        onLongClick = onOpenActions,
        modifier = modifier
            .fillMaxWidth()
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown &&
                    (event.key == Key.Menu || event.key == Key.Info)
                ) {
                    onOpenActions()
                    true
                } else {
                    false
                }
            },
        shape = ClickableSurfaceDefaults.shape(
            shape = RoundedCornerShape(TvDimens.CardCornerRadius)
        ),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surface,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurface,
            focusedContentColor = Color.White
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = TvDimens.FOCUS_SCALE),
        border = ClickableSurfaceDefaults.border(
            focusedBorder = Border(
                border = BorderStroke(TvDimens.FocusBorderWidth, Color.White),
                shape = RoundedCornerShape(TvDimens.CardCornerRadius)
            )
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Color(0xFF252530))
            ) {
                if (imageRequest != null) {
                    AsyncImage(
                        model = imageRequest,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                if (item.isLive) {
                    Text(
                        text = stringResource(R.string.duration_live),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .background(
                                MaterialTheme.colorScheme.primary,
                                RoundedCornerShape(4.dp)
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                } else if (durationText.isNotEmpty()) {
                    Text(
                        text = durationText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .background(Color(0xCC000000), RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                if (progressFraction > 0.01f) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(Color.White.copy(alpha = 0.25f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progressFraction)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Text(
                    text = item.title,
                    fontSize = TvDimens.CardTitle,
                    fontWeight = FontWeight.Medium,
                    minLines = 2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = metaText,
                    fontSize = TvDimens.MetadataText,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun TvChannelCard(
    item: TvChannelCardItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = ClickableSurfaceDefaults.shape(
            shape = RoundedCornerShape(TvDimens.CardCornerRadius)
        ),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surface,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurface,
            focusedContentColor = Color.White
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = TvDimens.FOCUS_SCALE),
        border = ClickableSurfaceDefaults.border(
            focusedBorder = Border(
                border = BorderStroke(TvDimens.FocusBorderWidth, Color.White),
                shape = RoundedCornerShape(TvDimens.CardCornerRadius)
            )
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val avatarRequest = rememberTvImageRequest(item.avatarUrl, 192, 192)
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF2B2B38)),
                contentAlignment = Alignment.Center
            ) {
                if (avatarRequest != null) {
                    AsyncImage(
                        model = avatarRequest,
                        contentDescription = item.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        painter = painterResource(R.drawable.ic_person),
                        contentDescription = null,
                        modifier = Modifier.size(38.dp),
                        tint = Color.White.copy(alpha = 0.7f)
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = item.name,
                fontSize = TvDimens.CardTitle,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            if (item.subscriberCountText.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = item.subscriberCountText,
                    fontSize = TvDimens.MetadataText,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun TvPlaylistCard(
    item: TvPlaylistCardItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = ClickableSurfaceDefaults.shape(
            shape = RoundedCornerShape(TvDimens.CardCornerRadius)
        ),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surface,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurface,
            focusedContentColor = Color.White
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = TvDimens.FOCUS_SCALE),
        border = ClickableSurfaceDefaults.border(
            focusedBorder = Border(
                border = BorderStroke(TvDimens.FocusBorderWidth, Color.White),
                shape = RoundedCornerShape(TvDimens.CardCornerRadius)
            )
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            val thumbRequest = rememberTvImageRequest(item.thumbnailUrl, 480, 270)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Color(0xFF252530))
            ) {
                if (thumbRequest != null) {
                    AsyncImage(
                        model = thumbRequest,
                        contentDescription = item.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .width(86.dp)
                        .background(Color(0xBB0F0F12)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            painter = painterResource(R.drawable.ic_playlist_play),
                            contentDescription = null,
                            modifier = Modifier.size(26.dp),
                            tint = Color.White
                        )
                        if (item.streamCount >= 0L) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = item.streamCount.toString(),
                                fontSize = TvDimens.BodyText,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Text(
                    text = item.name,
                    fontSize = TvDimens.CardTitle,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = item.uploader.ifBlank {
                        stringResource(
                            if (item.isLocal) {
                                R.string.tv_playlist_local_badge
                            } else {
                                R.string.tv_playlist_remote_badge
                            }
                        )
                    },
                    fontSize = TvDimens.MetadataText,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun TvSelectableChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(40.dp),
        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(20.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.surface
            },
            focusedContainerColor = Color.White,
            contentColor = Color.White,
            focusedContentColor = Color(0xFF0F0F12)
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f),
        border = ClickableSurfaceDefaults.border(
            focusedBorder = Border(
                border = BorderStroke(TvDimens.FocusBorderWidth, MaterialTheme.colorScheme.primary),
                shape = RoundedCornerShape(20.dp)
            )
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = 18.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                fontSize = TvDimens.MetadataText,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@Composable
fun TvEmptyOrErrorView(
    title: String,
    subtitle: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = title,
                fontSize = TvDimens.SectionHeader,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = subtitle,
                    fontSize = TvDimens.BodyText,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(20.dp))
                Button(onClick = onAction) {
                    Text(text = actionLabel, fontSize = TvDimens.BodyText)
                }
            }
        }
    }
}

@Composable
fun TvVideoActionDrawer(
    item: TvStreamCardItem,
    onPlayNow: () -> Unit,
    onPlayNext: () -> Unit,
    onEnqueue: () -> Unit,
    onSaveToPlaylist: () -> Unit,
    onOpenChannel: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(item.url) {
        runCatching { firstFocus.requestFocus() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x88000000))
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown &&
                    (event.key == Key.Back || event.key == Key.Escape)
                ) {
                    onDismiss()
                    true
                } else {
                    false
                }
            }
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(420.dp)
                .background(Color(0xF514141A))
                .padding(
                    start = 24.dp,
                    end = TvDimens.OverscanHorizontal,
                    top = TvDimens.OverscanVertical,
                    bottom = TvDimens.OverscanVertical
                )
        ) {
            Text(
                text = item.title,
                fontSize = TvDimens.CardTitle,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (item.uploaderName.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = item.uploaderName,
                    fontSize = TvDimens.MetadataText,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(20.dp))

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TvDrawerActionRow(
                    iconRes = R.drawable.ic_play_arrow,
                    label = stringResource(R.string.play),
                    modifier = Modifier.focusRequester(firstFocus),
                    onClick = {
                        onDismiss()
                        onPlayNow()
                    }
                )
                TvDrawerActionRow(
                    iconRes = R.drawable.ic_playlist_play,
                    label = stringResource(R.string.enqueue_next_stream),
                    onClick = {
                        onDismiss()
                        onPlayNext()
                    }
                )
                TvDrawerActionRow(
                    iconRes = R.drawable.ic_playlist_add,
                    label = stringResource(R.string.enqueue_stream),
                    onClick = {
                        onDismiss()
                        onEnqueue()
                    }
                )
                TvDrawerActionRow(
                    iconRes = R.drawable.ic_bookmark,
                    label = stringResource(R.string.add_to_playlist),
                    onClick = {
                        onDismiss()
                        onSaveToPlaylist()
                    }
                )
                if (onOpenChannel != null) {
                    TvDrawerActionRow(
                        iconRes = R.drawable.ic_person,
                        label = stringResource(R.string.show_channel_details),
                        onClick = {
                            onDismiss()
                            onOpenChannel()
                        }
                    )
                }
                TvDrawerActionRow(
                    iconRes = R.drawable.ic_close,
                    label = stringResource(R.string.close),
                    onClick = onDismiss
                )
            }
        }
    }
}

@Composable
fun TvServicePickerOverlay(
    services: List<TvServiceOption>,
    onSelectService: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { firstFocus.requestFocus() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x88000000))
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown &&
                    (event.key == Key.Back || event.key == Key.Escape)
                ) {
                    onDismiss()
                    true
                } else {
                    false
                }
            }
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(380.dp)
                .background(Color(0xF514141A))
                .padding(
                    start = 24.dp,
                    end = TvDimens.OverscanHorizontal,
                    top = TvDimens.OverscanVertical,
                    bottom = TvDimens.OverscanVertical
                )
        ) {
            Text(
                text = stringResource(R.string.tv_nav_switch_service),
                fontSize = TvDimens.SectionHeader,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(16.dp))
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                itemsIndexed(services, key = { _, svc -> svc.serviceId }) { index, service ->
                    TvDrawerActionRow(
                        iconRes = service.iconRes,
                        label = service.name,
                        selected = service.selected,
                        modifier = if (index == 0) Modifier.focusRequester(firstFocus) else Modifier,
                        onClick = {
                            onSelectService(service.serviceId)
                            onDismiss()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun TvDrawerActionRow(
    iconRes: Int,
    label: String,
    selected: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(10.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                Color(0xFF1F1F28)
            },
            focusedContainerColor = Color.White,
            contentColor = Color.White,
            focusedContentColor = Color(0xFF0F0F12)
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.03f),
        border = ClickableSurfaceDefaults.border(
            focusedBorder = Border(
                border = BorderStroke(TvDimens.FocusBorderWidth, MaterialTheme.colorScheme.primary),
                shape = RoundedCornerShape(10.dp)
            )
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = label,
                fontSize = TvDimens.BodyText,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun TvChipBar(
    chips: List<Pair<String, String>>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(vertical = 4.dp)
    ) {
        itemsIndexed(chips, key = { _, pair -> pair.first }) { _, (id, label) ->
            TvSelectableChip(
                label = label,
                selected = id == selectedId,
                onClick = { onSelect(id) }
            )
        }
    }
}

@Composable
fun TvPlaylistPickerOverlay(
    streamTitle: String,
    localPlaylists: List<TvPlaylistCardItem>,
    onSelectPlaylist: (Long) -> Unit,
    onCreateQuickPlaylist: () -> Unit,
    onDismiss: () -> Unit
) {
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { firstFocus.requestFocus() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x88000000))
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown &&
                    (event.key == Key.Back || event.key == Key.Escape)
                ) {
                    onDismiss()
                    true
                } else {
                    false
                }
            }
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(420.dp)
                .background(Color(0xF514141A))
                .padding(
                    start = 24.dp,
                    end = TvDimens.OverscanHorizontal,
                    top = TvDimens.OverscanVertical,
                    bottom = TvDimens.OverscanVertical
                )
        ) {
            Text(
                text = stringResource(R.string.add_to_playlist),
                fontSize = TvDimens.SectionHeader,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = streamTitle,
                fontSize = TvDimens.MetadataText,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(16.dp))

            TvDrawerActionRow(
                iconRes = R.drawable.ic_add,
                label = stringResource(R.string.tv_playlist_create_watch_later),
                modifier = if (localPlaylists.isEmpty()) {
                    Modifier.focusRequester(firstFocus)
                } else {
                    Modifier
                },
                onClick = {
                    onCreateQuickPlaylist()
                    onDismiss()
                }
            )
            Spacer(modifier = Modifier.height(10.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                itemsIndexed(localPlaylists, key = { _, p -> p.id }) { index, playlist ->
                    TvDrawerActionRow(
                        iconRes = R.drawable.ic_playlist_play,
                        label = "${playlist.name} (${playlist.streamCount})",
                        modifier = if (index == 0) Modifier.focusRequester(firstFocus) else Modifier,
                        onClick = {
                            onSelectPlaylist(playlist.id)
                            onDismiss()
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun TvCompactKeyboard(
    onChar: (Char) -> Unit,
    onSpace: () -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
    firstKeyFocusRequester: FocusRequester? = null,
    rightFocusRequester: FocusRequester? = null
) {
    val rows = remember {
        listOf(
            "ABCDEF",
            "GHIJKL",
            "MNOPQR",
            "STUVWX",
            "YZ0123",
            "456789"
        )
    }

    Column(
        modifier = modifier
            .width(318.dp)
            .background(Color(0xFF16161E), RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        rows.forEachIndexed { rowIndex, rowChars ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                rowChars.forEachIndexed { colIndex, ch ->
                    var keyMod: Modifier = Modifier.weight(1f)
                    if (rowIndex == 0 && colIndex == 0 && firstKeyFocusRequester != null) {
                        keyMod = keyMod.focusRequester(firstKeyFocusRequester)
                    }
                    if (colIndex == rowChars.lastIndex && rightFocusRequester != null) {
                        keyMod = keyMod.focusProperties { right = rightFocusRequester }
                    }
                    TvKeyCap(
                        label = ch.toString(),
                        onClick = { onChar(ch.lowercaseChar()) },
                        modifier = keyMod
                    )
                }
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            TvKeyCap(
                label = stringResource(R.string.tv_key_space),
                onClick = onSpace,
                modifier = Modifier.weight(1.4f)
            )
            TvKeyCap(
                label = "⌫",
                onClick = onBackspace,
                modifier = Modifier.weight(1f)
            )
            TvKeyCap(
                label = stringResource(R.string.clear),
                onClick = onClear,
                modifier = Modifier.weight(1f)
            )
            val searchMod = Modifier
                .weight(1.4f)
                .then(
                    if (rightFocusRequester != null) {
                        Modifier.focusProperties { right = rightFocusRequester }
                    } else {
                        Modifier
                    }
                )
            TvKeyCap(
                label = stringResource(R.string.search),
                isPrimary = true,
                onClick = onSearch,
                modifier = searchMod
            )
        }
    }
}

@Composable
fun TvSuggestionRow(
    suggestion: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp),
        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(10.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color(0xFF1A1A24),
            focusedContainerColor = Color.White,
            contentColor = Color.White,
            focusedContentColor = Color(0xFF0F0F12)
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.02f),
        border = ClickableSurfaceDefaults.border(
            focusedBorder = Border(
                border = BorderStroke(TvDimens.FocusBorderWidth, MaterialTheme.colorScheme.primary),
                shape = RoundedCornerShape(10.dp)
            )
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_search),
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = suggestion,
                fontSize = TvDimens.BodyText,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TvKeyCap(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isPrimary: Boolean = false
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(38.dp),
        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(8.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (isPrimary) {
                MaterialTheme.colorScheme.primary
            } else {
                Color(0xFF242432)
            },
            focusedContainerColor = Color.White,
            contentColor = Color.White,
            focusedContentColor = Color(0xFF0F0F12)
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f),
        border = ClickableSurfaceDefaults.border(
            focusedBorder = Border(
                border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
                shape = RoundedCornerShape(8.dp)
            )
        )
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}
