/*
 * SPDX-FileCopyrightText: 2026 NewPipe contributors <https://newpipe.net>
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package org.schabi.newpipe.tv.player

import android.graphics.Bitmap
import com.google.android.exoplayer2.Player as ExoPlayerConst

enum class TvPlayerPanel {
    NONE,
    QUEUE,
    CHAPTERS,
    RELATED,
    QUALITY,
    CAPTIONS,
    SPEED,
    AUDIO,
    COMMENTS,
    INFO
}

enum class TvHudFocusTarget {
    PLAY_PAUSE,
    SEEKBAR,
    ACTIONS
}

data class TvSeekPreviewState(
    val active: Boolean = false,
    val targetPositionMs: Long = 0L,
    val deltaMs: Long = 0L,
    val chapterTitle: String? = null,
    val thumbnail: Bitmap? = null
)

data class TvTrackOption(
    val id: String,
    val label: String,
    val selected: Boolean
)

data class TvQueueEntry(
    val index: Int,
    val title: String,
    val uploader: String,
    val durationSec: Long,
    val thumbnailUrl: String?,
    val isCurrent: Boolean
)

data class TvChapterEntry(
    val index: Int,
    val title: String,
    val startTimeMs: Long,
    val isCurrent: Boolean
)

data class TvRelatedVideo(
    val serviceId: Int,
    val url: String,
    val title: String,
    val uploader: String,
    val durationSec: Long,
    val thumbnailUrl: String?,
    val isLive: Boolean
)

data class TvCommentEntry(
    val id: String,
    val author: String,
    val text: String,
    val likeCountText: String,
    val dateText: String
)

data class TvPlayerUiState(
    val title: String = "",
    val uploaderName: String = "",
    val uploaderUrl: String? = null,
    val serviceId: Int = 0,
    val streamUrl: String? = null,
    val description: String = "",
    val viewCountText: String = "",
    val uploadDateText: String = "",
    val isLive: Boolean = false,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = true,
    val isCompleted: Boolean = false,
    val isMuted: Boolean = false,
    val repeatMode: Int = ExoPlayerConst.REPEAT_MODE_OFF,
    val isShuffled: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val bufferedPercent: Int = 0,
    val playbackSpeed: Float = 1.0f,
    val selectedQualityLabel: String = "",
    val selectedCaptionLabel: String = "",
    val selectedAudioLabel: String = "",
    val captionsEnabled: Boolean = false,
    val isHudVisible: Boolean = true,
    val hudFocusTarget: TvHudFocusTarget = TvHudFocusTarget.PLAY_PAUSE,
    val activePanel: TvPlayerPanel = TvPlayerPanel.NONE,
    val seekPreview: TvSeekPreviewState = TvSeekPreviewState(),
    val statusBanner: String? = null,
    val qualities: List<TvTrackOption> = emptyList(),
    val captions: List<TvTrackOption> = emptyList(),
    val audioTracks: List<TvTrackOption> = emptyList(),
    val speeds: List<Float> = DEFAULT_SPEEDS,
    val chapters: List<TvChapterEntry> = emptyList(),
    val queue: List<TvQueueEntry> = emptyList(),
    val relatedVideos: List<TvRelatedVideo> = emptyList(),
    val comments: List<TvCommentEntry> = emptyList(),
    val isCommentsLoading: Boolean = false,
    val commentsError: String? = null,
    val errorMessage: String? = null
) {
    companion object {
        val DEFAULT_SPEEDS = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)
    }
}
