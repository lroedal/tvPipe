/*
 * SPDX-FileCopyrightText: 2026 NewPipe contributors <https://newpipe.net>
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package org.schabi.newpipe.tv.player

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.OutlinedButton
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import org.schabi.newpipe.R
import org.schabi.newpipe.player.helper.PlayerHelper
import org.schabi.newpipe.tv.theme.TvDimens

interface TvPlayerCallbacks {
    fun onPlayPause()
    fun onSeekBy(deltaMs: Long)
    fun onSeekTo(positionMs: Long)
    fun onPrevious()
    fun onNext()
    fun onToggleMute()
    fun onCycleRepeat()
    fun onToggleShuffle()
    fun onOpenPanel(panel: TvPlayerPanel)
    fun onClosePanel()
    fun onSelectQuality(qualityId: String)
    fun onSelectCaption(captionId: String?)
    fun onSelectSpeed(speed: Float)
    fun onSelectAudioTrack(trackId: String)
    fun onSelectChapter(startTimeMs: Long)
    fun onSelectQueueItem(index: Int)
    fun onPlayRelated(video: TvRelatedVideo)
    fun onRetry()
    fun onExit()
}

@Composable
fun TvPlayerOverlay(
    state: TvPlayerUiState,
    callbacks: TvPlayerCallbacks
) {
    val seekBarFocusRequester = remember { FocusRequester() }
    val playPauseFocusRequester = remember { FocusRequester() }

    LaunchedEffect(state.isHudVisible, state.activePanel, state.hudFocusTarget) {
        if (state.isHudVisible && state.activePanel == TvPlayerPanel.NONE) {
            when (state.hudFocusTarget) {
                TvHudFocusTarget.SEEKBAR -> seekBarFocusRequester.requestFocus()

                TvHudFocusTarget.PLAY_PAUSE,
                TvHudFocusTarget.ACTIONS -> playPauseFocusRequester.requestFocus()
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Error state takes precedence if playback failed unrecoverably.
        if (state.errorMessage != null) {
            TvPlayerErrorOverlay(
                message = state.errorMessage,
                onRetry = callbacks::onRetry,
                onExit = callbacks::onExit
            )
            return
        }

        // Buffering indicator when video is loading and no panel obscures it.
        if (state.isBuffering && state.activePanel == TvPlayerPanel.NONE) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(Color(0xAA0F0F12), RoundedCornerShape(16.dp))
                    .padding(horizontal = 24.dp, vertical = 14.dp)
            ) {
                Text(
                    text = stringResource(R.string.tv_player_buffering),
                    fontSize = TvDimens.BodyText,
                    fontWeight = FontWeight.Medium,
                    color = Color.White
                )
            }
        }

        // Instant seek preview pill (shown during D-pad scrubbing even when HUD is hidden).
        AnimatedVisibility(
            visible = state.seekPreview.active && state.activePanel == TvPlayerPanel.NONE,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = if (state.isHudVisible) 180.dp else 72.dp)
        ) {
            TvSeekPreviewCard(
                preview = state.seekPreview,
                durationMs = state.durationMs
            )
        }

        // Brief top-right status toast (Paused, Captions toggled, Quality changed, etc.).
        AnimatedVisibility(
            visible = !state.statusBanner.isNullOrBlank(),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(
                    top = TvDimens.OverscanVertical,
                    end = TvDimens.OverscanHorizontal
                )
        ) {
            Box(
                modifier = Modifier
                    .background(Color(0xCC1A1A20), RoundedCornerShape(24.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(24.dp))
                    .padding(horizontal = 20.dp, vertical = 10.dp)
            ) {
                Text(
                    text = state.statusBanner.orEmpty(),
                    fontSize = TvDimens.BodyText,
                    fontWeight = FontWeight.Medium,
                    color = Color.White
                )
            }
        }

        // Full 10-foot HUD (hidden when a side panel is open so focus stays inside the panel).
        AnimatedVisibility(
            visible = state.isHudVisible && state.activePanel == TvPlayerPanel.NONE,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            TvPlayerMainHud(
                state = state,
                seekBarFocusRequester = seekBarFocusRequester,
                playPauseFocusRequester = playPauseFocusRequester,
                callbacks = callbacks
            )
        }

        // Slide-over right-hand side panel for Quality, Captions, Speed, Chapters, Queue, Related, Info.
        AnimatedVisibility(
            visible = state.activePanel != TvPlayerPanel.NONE,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            TvPlayerSideSheet(
                state = state,
                callbacks = callbacks
            )
        }
    }
}

@Composable
private fun TvPlayerMainHud(
    state: TvPlayerUiState,
    seekBarFocusRequester: FocusRequester,
    playPauseFocusRequester: FocusRequester,
    callbacks: TvPlayerCallbacks
) {
    Box(modifier = Modifier.fillMaxSize()) {
        // Top scrim
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xCC000000), Color.Transparent)
                    )
                )
        )

        // Bottom scrim
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(250.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color(0xE6000000))
                    )
                )
        )

        // Top metadata header
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .padding(
                    start = TvDimens.OverscanHorizontal,
                    end = TvDimens.OverscanHorizontal,
                    top = TvDimens.OverscanVertical
                )
        ) {
            Text(
                text = state.title.ifBlank { stringResource(R.string.app_name) },
                fontSize = 26.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.basicMarquee()
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (state.uploaderName.isNotBlank()) {
                    Text(
                        text = state.uploaderName,
                        fontSize = TvDimens.BodyText,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFFE0E0EA),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (state.isLive) {
                    TvHudBadge(
                        text = stringResource(R.string.duration_live),
                        containerColor = MaterialTheme.colorScheme.primary
                    )
                }
                if (state.selectedQualityLabel.isNotBlank()) {
                    TvHudBadge(text = state.selectedQualityLabel)
                }
                if (state.playbackSpeed != 1.0f) {
                    TvHudBadge(text = PlayerHelper.formatSpeed(state.playbackSpeed.toDouble()))
                }
            }
        }

        // Bottom seekbar + transport & action controls
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(
                    start = TvDimens.OverscanHorizontal,
                    end = TvDimens.OverscanHorizontal,
                    bottom = TvDimens.OverscanVertical
                )
        ) {
            TvFocusSeekBar(
                positionMs = if (state.seekPreview.active) {
                    state.seekPreview.targetPositionMs
                } else {
                    state.positionMs
                },
                durationMs = state.durationMs,
                bufferedPercent = state.bufferedPercent,
                isLive = state.isLive,
                chapters = state.chapters,
                focusRequester = seekBarFocusRequester,
                onSeekBy = callbacks::onSeekBy,
                onPlayPause = callbacks::onPlayPause
            )

            Spacer(modifier = Modifier.height(16.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                item(key = "prev") {
                    TvHudIconButton(
                        iconRes = R.drawable.ic_previous,
                        label = stringResource(R.string.tv_player_previous),
                        onClick = callbacks::onPrevious
                    )
                }
                item(key = "play_pause") {
                    TvHudIconButton(
                        iconRes = when {
                            state.isCompleted -> R.drawable.ic_replay
                            state.isPlaying -> R.drawable.ic_pause
                            else -> R.drawable.ic_play_arrow
                        },
                        label = stringResource(
                            if (state.isPlaying) R.string.pause else R.string.play
                        ),
                        isPrimary = true,
                        modifier = Modifier.focusRequester(playPauseFocusRequester),
                        onClick = callbacks::onPlayPause
                    )
                }
                item(key = "next") {
                    TvHudIconButton(
                        iconRes = R.drawable.ic_next,
                        label = stringResource(R.string.tv_player_next),
                        onClick = callbacks::onNext
                    )
                }
                item(key = "mute") {
                    TvHudIconButton(
                        iconRes = if (state.isMuted) {
                            R.drawable.ic_volume_off
                        } else {
                            R.drawable.ic_volume_up
                        },
                        label = stringResource(
                            if (state.isMuted) R.string.unmute else R.string.mute
                        ),
                        onClick = callbacks::onToggleMute
                    )
                }
                if (state.qualities.isNotEmpty()) {
                    item(key = "quality") {
                        TvHudChipButton(
                            iconRes = R.drawable.ic_settings,
                            text = state.selectedQualityLabel.ifBlank {
                                stringResource(R.string.tv_player_quality)
                            },
                            onClick = { callbacks.onOpenPanel(TvPlayerPanel.QUALITY) }
                        )
                    }
                }
                if (state.captions.isNotEmpty()) {
                    item(key = "captions") {
                        TvHudChipButton(
                            iconRes = R.drawable.ic_subtitles,
                            text = stringResource(R.string.caption_setting_title),
                            active = state.captionsEnabled,
                            onClick = { callbacks.onOpenPanel(TvPlayerPanel.CAPTIONS) }
                        )
                    }
                }
                item(key = "speed") {
                    TvHudChipButton(
                        text = PlayerHelper.formatSpeed(state.playbackSpeed.toDouble()),
                        active = state.playbackSpeed != 1.0f,
                        onClick = { callbacks.onOpenPanel(TvPlayerPanel.SPEED) }
                    )
                }
                if (state.audioTracks.size > 1) {
                    item(key = "audio") {
                        TvHudChipButton(
                            text = state.selectedAudioLabel.ifBlank {
                                stringResource(R.string.tv_player_audio)
                            },
                            onClick = { callbacks.onOpenPanel(TvPlayerPanel.AUDIO) }
                        )
                    }
                }
                if (state.chapters.isNotEmpty()) {
                    item(key = "chapters") {
                        TvHudChipButton(
                            iconRes = R.drawable.ic_list,
                            text = stringResource(R.string.tv_player_chapters),
                            onClick = { callbacks.onOpenPanel(TvPlayerPanel.CHAPTERS) }
                        )
                    }
                }
                if (state.queue.isNotEmpty()) {
                    item(key = "queue") {
                        TvHudChipButton(
                            iconRes = R.drawable.ic_playlist_play,
                            text = stringResource(R.string.tv_player_queue_count, state.queue.size),
                            onClick = { callbacks.onOpenPanel(TvPlayerPanel.QUEUE) }
                        )
                    }
                }
                if (state.relatedVideos.isNotEmpty()) {
                    item(key = "related") {
                        TvHudChipButton(
                            iconRes = R.drawable.ic_smart_display,
                            text = stringResource(R.string.tv_player_related),
                            onClick = { callbacks.onOpenPanel(TvPlayerPanel.RELATED) }
                        )
                    }
                }
                item(key = "comments") {
                    TvHudChipButton(
                        iconRes = R.drawable.ic_list,
                        text = stringResource(R.string.comments_tab_description),
                        onClick = { callbacks.onOpenPanel(TvPlayerPanel.COMMENTS) }
                    )
                }
                item(key = "info") {
                    TvHudChipButton(
                        iconRes = R.drawable.ic_info_outline,
                        text = stringResource(R.string.tv_player_info),
                        onClick = { callbacks.onOpenPanel(TvPlayerPanel.INFO) }
                    )
                }
                item(key = "exit") {
                    TvHudIconButton(
                        iconRes = R.drawable.ic_close,
                        label = stringResource(R.string.close),
                        onClick = callbacks::onExit
                    )
                }
            }
        }
    }
}

@Composable
private fun TvFocusSeekBar(
    positionMs: Long,
    durationMs: Long,
    bufferedPercent: Int,
    isLive: Boolean,
    chapters: List<TvChapterEntry>,
    focusRequester: FocusRequester,
    onSeekBy: (Long) -> Unit,
    onPlayPause: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val safeDuration = durationMs.coerceAtLeast(1L)
    val progressFraction = (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    val bufferFraction = (bufferedPercent / 100f).coerceIn(0f, 1f)
    val accentColor = MaterialTheme.colorScheme.primary
    val currentChapter = remember(chapters, positionMs) {
        chapters.lastOrNull { it.startTimeMs <= positionMs }?.title
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = PlayerHelper.getTimeString(positionMs),
                fontSize = TvDimens.MetadataText,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
            if (!currentChapter.isNullOrBlank()) {
                Text(
                    text = currentChapter,
                    fontSize = TvDimens.MetadataText,
                    color = Color(0xFFD5D5E2),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 16.dp)
                )
            }
            Text(
                text = if (isLive) {
                    stringResource(R.string.duration_live)
                } else {
                    PlayerHelper.getTimeString(durationMs)
                },
                fontSize = TvDimens.MetadataText,
                color = Color(0xFFD5D5E2)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .focusRequester(focusRequester)
                .onFocusChanged { isFocused = it.isFocused }
                .onPreviewKeyEvent { keyEvent ->
                    if (keyEvent.type != KeyEventType.KeyDown) {
                        return@onPreviewKeyEvent false
                    }
                    when (keyEvent.key) {
                        Key.DirectionLeft -> {
                            onSeekBy(-TvPlayerKeyHandler.DEFAULT_SEEK_STEP_MS)
                            true
                        }

                        Key.DirectionRight -> {
                            onSeekBy(TvPlayerKeyHandler.DEFAULT_SEEK_STEP_MS)
                            true
                        }

                        Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                            onPlayPause()
                            true
                        }

                        else -> false
                    }
                }
                .focusable(),
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(24.dp)
            ) {
                val trackHeight = if (isFocused) 8.dp.toPx() else 5.dp.toPx()
                val centerY = size.height / 2f
                val topY = centerY - trackHeight / 2f
                val corner = CornerRadius(trackHeight / 2f, trackHeight / 2f)

                // Background track
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.28f),
                    topLeft = Offset(0f, topY),
                    size = Size(size.width, trackHeight),
                    cornerRadius = corner
                )

                // Buffered track
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.45f),
                    topLeft = Offset(0f, topY),
                    size = Size(size.width * bufferFraction, trackHeight),
                    cornerRadius = corner
                )

                // Played track
                drawRoundRect(
                    color = accentColor,
                    topLeft = Offset(0f, topY),
                    size = Size(size.width * progressFraction, trackHeight),
                    cornerRadius = corner
                )

                // Chapter tick marks
                if (durationMs > 0L) {
                    chapters.forEach { chapter ->
                        val frac = (chapter.startTimeMs.toFloat() / safeDuration.toFloat())
                            .coerceIn(0f, 1f)
                        if (frac > 0.01f && frac < 0.99f) {
                            drawRect(
                                color = Color.Black.copy(alpha = 0.85f),
                                topLeft = Offset(size.width * frac - 1.dp.toPx(), topY),
                                size = Size(2.dp.toPx(), trackHeight)
                            )
                        }
                    }
                }

                // Thumb
                val thumbX = size.width * progressFraction
                val thumbRadius = if (isFocused) 10.dp.toPx() else 6.dp.toPx()
                if (isFocused) {
                    drawCircle(
                        color = Color.White.copy(alpha = 0.35f),
                        radius = thumbRadius + 4.dp.toPx(),
                        center = Offset(thumbX, centerY)
                    )
                }
                drawCircle(
                    color = if (isFocused) Color.White else accentColor,
                    radius = thumbRadius,
                    center = Offset(thumbX, centerY)
                )
            }
        }
    }
}

@Composable
private fun TvSeekPreviewCard(
    preview: TvSeekPreviewState,
    durationMs: Long
) {
    val deltaSec = preview.deltaMs / 1000L
    val deltaText = if (deltaSec >= 0) "+${deltaSec}s" else "${deltaSec}s"

    Column(
        modifier = Modifier
            .background(Color(0xE614141A), RoundedCornerShape(TvDimens.CardCornerRadius))
            .border(1.5.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(TvDimens.CardCornerRadius))
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        preview.thumbnail?.let { bmp ->
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(220.dp)
                    .height(124.dp)
                    .clip(RoundedCornerShape(8.dp))
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = PlayerHelper.getTimeString(preview.targetPositionMs),
                fontSize = TvDimens.CardTitle,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            if (durationMs > 0L) {
                Text(
                    text = "/ ${PlayerHelper.getTimeString(durationMs)}",
                    fontSize = TvDimens.BodyText,
                    color = Color(0xFFB5B5C2)
                )
            }
            TvHudBadge(
                text = deltaText,
                containerColor = MaterialTheme.colorScheme.primary
            )
        }
        if (!preview.chapterTitle.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = preview.chapterTitle,
                fontSize = TvDimens.MetadataText,
                color = Color(0xFFD5D5E2),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TvHudBadge(
    text: String,
    containerColor: Color = Color(0x66FFFFFF)
) {
    Box(
        modifier = Modifier
            .background(containerColor, RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White
        )
    }
}

@Composable
private fun TvHudIconButton(
    @DrawableRes iconRes: Int,
    label: String,
    modifier: Modifier = Modifier,
    isPrimary: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier.size(if (isPrimary) 54.dp else 46.dp),
        shape = ClickableSurfaceDefaults.shape(shape = CircleShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (isPrimary) {
                MaterialTheme.colorScheme.primary
            } else {
                Color(0x661A1A20)
            },
            focusedContainerColor = Color.White,
            contentColor = Color.White,
            focusedContentColor = Color(0xFF0F0F12)
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.1f),
        border = ClickableSurfaceDefaults.border(
            focusedBorder = Border(
                border = BorderStroke(TvDimens.FocusBorderWidth, MaterialTheme.colorScheme.primary),
                shape = CircleShape
            )
        )
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = label,
                modifier = Modifier.size(if (isPrimary) 28.dp else 22.dp)
            )
        }
    }
}

@Composable
private fun TvHudChipButton(
    text: String,
    modifier: Modifier = Modifier,
    @DrawableRes iconRes: Int? = null,
    active: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(44.dp),
        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(22.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (active) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
            } else {
                Color(0x771A1A20)
            },
            focusedContainerColor = Color.White,
            contentColor = Color.White,
            focusedContentColor = Color(0xFF0F0F12)
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.07f),
        border = ClickableSurfaceDefaults.border(
            focusedBorder = Border(
                border = BorderStroke(TvDimens.FocusBorderWidth, MaterialTheme.colorScheme.primary),
                shape = RoundedCornerShape(22.dp)
            )
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (iconRes != null) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = text,
                fontSize = TvDimens.MetadataText,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun TvPlayerErrorOverlay(
    message: String,
    onRetry: () -> Unit,
    onExit: () -> Unit
) {
    val retryFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        retryFocus.requestFocus()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xE60F0F12))
            .padding(
                horizontal = TvDimens.OverscanHorizontal,
                vertical = TvDimens.OverscanVertical
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = stringResource(R.string.tv_player_error_title),
                fontSize = TvDimens.SectionHeader,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = message,
                fontSize = TvDimens.BodyText,
                color = Color(0xFFB5B5C2),
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Button(
                    onClick = onRetry,
                    modifier = Modifier.focusRequester(retryFocus)
                ) {
                    Text(text = stringResource(R.string.retry), fontSize = TvDimens.BodyText)
                }
                OutlinedButton(onClick = onExit) {
                    Text(text = stringResource(R.string.close), fontSize = TvDimens.BodyText)
                }
            }
        }
    }
}
