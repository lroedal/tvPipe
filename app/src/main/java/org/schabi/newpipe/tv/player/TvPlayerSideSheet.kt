/*
 * SPDX-FileCopyrightText: 2026 NewPipe contributors <https://newpipe.net>
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package org.schabi.newpipe.tv.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.google.android.exoplayer2.Player as ExoPlayerConst
import org.schabi.newpipe.R
import org.schabi.newpipe.player.helper.PlayerHelper
import org.schabi.newpipe.tv.theme.TvDimens
import org.schabi.newpipe.tv.ui.rememberTvImageRequest

@Composable
fun TvPlayerSideSheet(
    state: TvPlayerUiState,
    callbacks: TvPlayerCallbacks
) {
    val firstItemFocus = remember(state.activePanel) { FocusRequester() }

    LaunchedEffect(state.activePanel) {
        runCatching { firstItemFocus.requestFocus() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x66000000))
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(420.dp)
                .background(Color(0xF214141A))
                .padding(
                    start = 24.dp,
                    end = TvDimens.OverscanHorizontal,
                    top = TvDimens.OverscanVertical,
                    bottom = TvDimens.OverscanVertical
                )
        ) {
            Text(
                text = panelTitle(state.activePanel),
                fontSize = TvDimens.SectionHeader,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(16.dp))

            when (state.activePanel) {
                TvPlayerPanel.QUALITY -> {
                    TvTrackOptionsList(
                        options = state.qualities,
                        firstItemFocus = firstItemFocus,
                        onSelect = { option ->
                            callbacks.onSelectQuality(option.id)
                            callbacks.onClosePanel()
                        }
                    )
                }

                TvPlayerPanel.CAPTIONS -> {
                    val captionOptions = buildList {
                        add(
                            TvTrackOption(
                                id = CAPTION_OFF_ID,
                                label = stringResource(R.string.caption_none),
                                selected = !state.captionsEnabled
                            )
                        )
                        addAll(state.captions)
                    }
                    TvTrackOptionsList(
                        options = captionOptions,
                        firstItemFocus = firstItemFocus,
                        onSelect = { option ->
                            callbacks.onSelectCaption(
                                if (option.id == CAPTION_OFF_ID) null else option.id
                            )
                            callbacks.onClosePanel()
                        }
                    )
                }

                TvPlayerPanel.SPEED -> {
                    val speedOptions = state.speeds.map { speed ->
                        TvTrackOption(
                            id = speed.toString(),
                            label = PlayerHelper.formatSpeed(speed.toDouble()),
                            selected = kotlin.math.abs(speed - state.playbackSpeed) < 0.01f
                        )
                    }
                    TvTrackOptionsList(
                        options = speedOptions,
                        firstItemFocus = firstItemFocus,
                        onSelect = { option ->
                            option.id.toFloatOrNull()?.let(callbacks::onSelectSpeed)
                            callbacks.onClosePanel()
                        }
                    )
                }

                TvPlayerPanel.AUDIO -> {
                    TvTrackOptionsList(
                        options = state.audioTracks,
                        firstItemFocus = firstItemFocus,
                        onSelect = { option ->
                            callbacks.onSelectAudioTrack(option.id)
                            callbacks.onClosePanel()
                        }
                    )
                }

                TvPlayerPanel.CHAPTERS -> {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 16.dp)
                    ) {
                        itemsIndexed(state.chapters, key = { idx, c -> "${idx}_${c.startTimeMs}" }) { index, chapter ->
                            TvSideSheetRow(
                                title = chapter.title,
                                subtitle = PlayerHelper.getTimeString(chapter.startTimeMs),
                                selected = chapter.isCurrent,
                                modifier = if (index == 0) {
                                    Modifier.focusRequester(firstItemFocus)
                                } else {
                                    Modifier
                                },
                                onClick = {
                                    callbacks.onSelectChapter(chapter.startTimeMs)
                                    callbacks.onClosePanel()
                                }
                            )
                        }
                    }
                }

                TvPlayerPanel.QUEUE -> {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 16.dp)
                    ) {
                        itemsIndexed(state.queue, key = { idx, item -> "${idx}_${item.title}" }) { index, item ->
                            TvSideSheetMediaRow(
                                title = item.title,
                                subtitle = item.uploader,
                                durationSec = item.durationSec,
                                thumbnailUrl = item.thumbnailUrl,
                                selected = item.isCurrent,
                                modifier = if (index == 0) {
                                    Modifier.focusRequester(firstItemFocus)
                                } else {
                                    Modifier
                                },
                                onClick = {
                                    callbacks.onSelectQueueItem(item.index)
                                    callbacks.onClosePanel()
                                }
                            )
                        }
                    }
                }

                TvPlayerPanel.RELATED -> {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 16.dp)
                    ) {
                        itemsIndexed(state.relatedVideos, key = { _, item -> item.url }) { index, video ->
                            TvSideSheetMediaRow(
                                title = video.title,
                                subtitle = video.uploader,
                                durationSec = video.durationSec,
                                thumbnailUrl = video.thumbnailUrl,
                                selected = false,
                                modifier = if (index == 0) {
                                    Modifier.focusRequester(firstItemFocus)
                                } else {
                                    Modifier
                                },
                                onClick = {
                                    callbacks.onPlayRelated(video)
                                    callbacks.onClosePanel()
                                }
                            )
                        }
                    }
                }

                TvPlayerPanel.COMMENTS -> {
                    TvCommentsPanel(
                        comments = state.comments,
                        isLoading = state.isCommentsLoading,
                        error = state.commentsError,
                        firstItemFocus = firstItemFocus
                    )
                }

                TvPlayerPanel.INFO -> {
                    TvVideoInfoPanel(
                        state = state,
                        firstItemFocus = firstItemFocus,
                        callbacks = callbacks
                    )
                }

                TvPlayerPanel.NONE -> Unit
            }
        }
    }
}

@Composable
private fun panelTitle(panel: TvPlayerPanel): String = when (panel) {
    TvPlayerPanel.QUALITY -> stringResource(R.string.tv_player_quality)
    TvPlayerPanel.CAPTIONS -> stringResource(R.string.caption_setting_title)
    TvPlayerPanel.SPEED -> stringResource(R.string.playback_speed_control)
    TvPlayerPanel.AUDIO -> stringResource(R.string.tv_player_audio)
    TvPlayerPanel.CHAPTERS -> stringResource(R.string.tv_player_chapters)
    TvPlayerPanel.QUEUE -> stringResource(R.string.title_activity_play_queue)
    TvPlayerPanel.RELATED -> stringResource(R.string.tv_player_related)
    TvPlayerPanel.COMMENTS -> stringResource(R.string.comments_tab_description)
    TvPlayerPanel.INFO -> stringResource(R.string.tv_player_info)
    TvPlayerPanel.NONE -> ""
}

@Composable
private fun TvTrackOptionsList(
    options: List<TvTrackOption>,
    firstItemFocus: FocusRequester,
    onSelect: (TvTrackOption) -> Unit
) {
    val selectedIndex = options.indexOfFirst { it.selected }.coerceAtLeast(0)
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        itemsIndexed(options, key = { idx, item -> "${idx}_${item.id}" }) { index, option ->
            TvSideSheetRow(
                title = option.label,
                subtitle = null,
                selected = option.selected,
                modifier = if (index == selectedIndex) {
                    Modifier.focusRequester(firstItemFocus)
                } else {
                    Modifier
                },
                onClick = { onSelect(option) }
            )
        }
    }
}

@Composable
private fun TvSideSheetRow(
    title: String,
    subtitle: String?,
    selected: Boolean,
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
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = TvDimens.BodyText,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        fontSize = TvDimens.MetadataText,
                        maxLines = 1
                    )
                }
            }
            if (selected) {
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    painter = painterResource(R.drawable.ic_playlist_add_check),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun TvSideSheetMediaRow(
    title: String,
    subtitle: String,
    durationSec: Long,
    thumbnailUrl: String?,
    selected: Boolean,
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
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val thumbRequest = rememberTvImageRequest(thumbnailUrl, 224, 126)
            Box(
                modifier = Modifier
                    .width(112.dp)
                    .height(63.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF2B2B36))
            ) {
                if (thumbRequest != null) {
                    AsyncImage(
                        model = thumbRequest,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                if (durationSec > 0L) {
                    Text(
                        text = PlayerHelper.getTimeString(durationSec * 1000L),
                        fontSize = 11.sp,
                        color = Color.White,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(4.dp)
                            .background(Color(0xCC000000), RoundedCornerShape(4.dp))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = TvDimens.MetadataText,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle.isNotBlank()) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = subtitle,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun TvVideoInfoPanel(
    state: TvPlayerUiState,
    firstItemFocus: FocusRequester,
    callbacks: TvPlayerCallbacks
) {
    val repeatLabel = when (state.repeatMode) {
        ExoPlayerConst.REPEAT_MODE_ONE -> stringResource(R.string.tv_player_repeat_one)
        ExoPlayerConst.REPEAT_MODE_ALL -> stringResource(R.string.tv_player_repeat_all)
        else -> stringResource(R.string.tv_player_repeat_off)
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item(key = "repeat") {
            TvSideSheetRow(
                title = repeatLabel,
                subtitle = null,
                selected = state.repeatMode != ExoPlayerConst.REPEAT_MODE_OFF,
                modifier = Modifier.focusRequester(firstItemFocus),
                onClick = callbacks::onCycleRepeat
            )
        }
        item(key = "shuffle") {
            TvSideSheetRow(
                title = stringResource(
                    if (state.isShuffled) {
                        R.string.tv_player_shuffle_on
                    } else {
                        R.string.tv_player_shuffle_off
                    }
                ),
                subtitle = null,
                selected = state.isShuffled,
                onClick = callbacks::onToggleShuffle
            )
        }
        item(key = "meta") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF1A1A22), RoundedCornerShape(10.dp))
                    .padding(14.dp)
            ) {
                Text(
                    text = state.title,
                    fontSize = TvDimens.BodyText,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
                if (state.uploaderName.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = state.uploaderName,
                        fontSize = TvDimens.MetadataText,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                val metaLine = listOf(state.viewCountText, state.uploadDateText)
                    .filter { it.isNotBlank() }
                    .joinToString(" • ")
                if (metaLine.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = metaLine,
                        fontSize = TvDimens.MetadataText,
                        color = Color(0xFFB5B5C2)
                    )
                }
                if (state.description.isNotBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = state.description,
                        fontSize = TvDimens.MetadataText,
                        color = Color(0xFFD5D5E2)
                    )
                }
            }
        }
    }
}

private const val CAPTION_OFF_ID = "__tv_caption_off__"

@Composable
private fun TvCommentsPanel(
    comments: List<TvCommentEntry>,
    isLoading: Boolean,
    error: String?,
    firstItemFocus: FocusRequester
) {
    when {
        isLoading && comments.isEmpty() -> {
            Text(
                text = stringResource(R.string.tv_player_buffering),
                fontSize = TvDimens.BodyText,
                color = Color(0xFFB5B5C2)
            )
        }

        error != null && comments.isEmpty() -> {
            Text(
                text = error,
                fontSize = TvDimens.BodyText,
                color = Color(0xFFB5B5C2)
            )
        }

        comments.isEmpty() -> {
            Text(
                text = stringResource(R.string.no_comments),
                fontSize = TvDimens.BodyText,
                color = Color(0xFFB5B5C2)
            )
        }

        else -> {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 20.dp)
            ) {
                itemsIndexed(comments, key = { idx, c -> "${idx}_${c.id}" }) { index, comment ->
                    Surface(
                        onClick = {},
                        modifier = if (index == 0) {
                            Modifier
                                .fillMaxWidth()
                                .focusRequester(firstItemFocus)
                        } else {
                            Modifier.fillMaxWidth()
                        },
                        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(10.dp)),
                        colors = ClickableSurfaceDefaults.colors(
                            containerColor = Color(0xFF1F1F28),
                            focusedContainerColor = Color(0xFF2D2D3B),
                            contentColor = Color.White,
                            focusedContentColor = Color.White
                        ),
                        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.02f),
                        border = ClickableSurfaceDefaults.border(
                            focusedBorder = Border(
                                border = BorderStroke(
                                    TvDimens.FocusBorderWidth,
                                    MaterialTheme.colorScheme.primary
                                ),
                                shape = RoundedCornerShape(10.dp)
                            )
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = comment.author,
                                    fontSize = TvDimens.MetadataText,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (comment.dateText.isNotBlank()) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = comment.dateText,
                                        fontSize = 11.sp,
                                        color = Color(0xFFB5B5C2)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = comment.text,
                                fontSize = TvDimens.MetadataText,
                                color = Color(0xFFE5E5F0)
                            )
                            if (comment.likeCountText.isNotBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = comment.likeCountText,
                                    fontSize = 11.sp,
                                    color = Color(0xFFB5B5C2)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
