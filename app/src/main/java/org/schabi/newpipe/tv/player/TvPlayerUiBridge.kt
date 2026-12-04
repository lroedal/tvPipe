/*
 * SPDX-FileCopyrightText: 2026 NewPipe contributors <https://newpipe.net>
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package org.schabi.newpipe.tv.player

import android.graphics.Bitmap
import android.view.View
import com.google.android.exoplayer2.C
import com.google.android.exoplayer2.PlaybackParameters
import com.google.android.exoplayer2.Tracks
import com.google.android.exoplayer2.text.Cue
import com.google.android.exoplayer2.ui.SubtitleView
import com.google.android.exoplayer2.video.VideoSize
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import org.schabi.newpipe.R
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.StreamType
import org.schabi.newpipe.player.Player
import org.schabi.newpipe.player.helper.PlayerHelper
import org.schabi.newpipe.player.playback.SurfaceHolderCallback
import org.schabi.newpipe.player.seekbarpreview.SeekbarPreviewThumbnailHolder
import org.schabi.newpipe.player.ui.PlayerUi
import org.schabi.newpipe.tv.util.TvShortsFilter
import org.schabi.newpipe.util.Localization
import org.schabi.newpipe.views.ExpandableSurfaceView

/**
 * Plugs into NewPipe's [Player] UI pipeline to drive [TvPlayerActivity]'s fullscreen video
 * surface, subtitles, and Compose TV [TvPlayerUiState] without touching mobile XML layouts.
 */
class TvPlayerUiBridge(
    player: Player,
    private val stateFlow: MutableStateFlow<TvPlayerUiState>,
    private val onPlaybackStateUpdated: (isPlaying: Boolean) -> Unit
) : PlayerUi(player) {

    private var surfaceView: ExpandableSurfaceView? = null
    private var subtitleView: SubtitleView? = null
    private var surfaceHolderCallback: SurfaceHolderCallback? = null
    private var surfaceIsSetup = false

    private val thumbnailHolder = SeekbarPreviewThumbnailHolder()

    fun attachViews(surface: ExpandableSurfaceView, subtitles: SubtitleView) {
        surfaceView = surface
        subtitleView = subtitles
        subtitleView?.apply {
            setStyle(PlayerHelper.getCaptionStyle(context))
            setFractionalTextSize(
                SubtitleView.DEFAULT_TEXT_SIZE_FRACTION * PlayerHelper.getCaptionScale(context)
            )
            setApplyEmbeddedStyles(false)
        }
        setupVideoSurfaceIfNeeded()
        syncAllStateFromPlayer()
    }

    fun detachViews() {
        clearVideoSurface()
        surfaceView = null
        subtitleView = null
    }

    fun previewBitmapAt(positionMs: Long): Bitmap? = thumbnailHolder.getBitmapAt(positionMs.toInt()).orElse(null)

    fun chapterTitleAt(positionMs: Long): String? = stateFlow.value.chapters.lastOrNull { it.startTimeMs <= positionMs }?.title

    fun selectQuality(resolution: String) {
        player.setPlaybackQuality(resolution)
        refreshTrackSelections()
    }

    fun selectAudioTrack(audioTrackId: String) {
        player.setAudioTrack(audioTrackId)
        refreshTrackSelections()
    }

    fun selectCaption(language: String?) {
        val textRendererIndex = player.captionRendererIndex
        if (textRendererIndex == Player.RENDERER_UNAVAILABLE) {
            return
        }
        val selector = player.trackSelector
        if (language.isNullOrBlank()) {
            selector.setParameters(
                selector.buildUponParameters().setRendererDisabled(textRendererIndex, true)
            )
            player.prefs.edit().remove(context.getString(R.string.caption_user_set_key)).apply()
        } else {
            selector.setParameters(
                selector.buildUponParameters()
                    .setPreferredTextLanguages(
                        language,
                        PlayerHelper.captionLanguageStemOf(language)
                    )
                    .setPreferredTextRoleFlags(C.ROLE_FLAG_CAPTION)
                    .setRendererDisabled(textRendererIndex, false)
            )
            player.prefs.edit()
                .putString(context.getString(R.string.caption_user_set_key), language)
                .apply()
        }
        stateFlow.update { current ->
            current.copy(
                captionsEnabled = !language.isNullOrBlank(),
                selectedCaptionLabel = language.orEmpty(),
                captions = current.captions.map { opt ->
                    opt.copy(selected = opt.id == language)
                }
            )
        }
    }

    fun toggleCaptions(): String {
        val current = stateFlow.value
        return if (current.captionsEnabled) {
            selectCaption(null)
            context.getString(R.string.caption_none)
        } else {
            val preferred = player.prefs.getString(
                context.getString(R.string.caption_user_set_key),
                null
            )
            val target = preferred?.takeIf { lang -> current.captions.any { it.id == lang } }
                ?: current.captions.firstOrNull()?.id
            if (target != null) {
                selectCaption(target)
                target
            } else {
                context.getString(R.string.caption_none)
            }
        }
    }

    override fun initPlayer() {
        super.initPlayer()
        setupVideoSurfaceIfNeeded()
        syncAllStateFromPlayer()
    }

    override fun initPlayback() {
        super.initPlayback()
        setupVideoSurfaceIfNeeded()
        syncAllStateFromPlayer()
    }

    override fun destroyPlayer() {
        super.destroyPlayer()
        clearVideoSurface()
    }

    override fun destroy() {
        super.destroy()
        clearVideoSurface()
    }

    override fun onPlaying() {
        super.onPlaying()
        stateFlow.update {
            it.copy(isPlaying = true, isBuffering = false, isCompleted = false, errorMessage = null)
        }
        onPlaybackStateUpdated(true)
    }

    override fun onPaused() {
        super.onPaused()
        stateFlow.update {
            it.copy(isPlaying = false, isBuffering = false, isCompleted = false)
        }
        onPlaybackStateUpdated(false)
    }

    override fun onBuffering() {
        super.onBuffering()
        stateFlow.update { it.copy(isBuffering = true) }
    }

    override fun onBlocked() {
        super.onBlocked()
        stateFlow.update { it.copy(isBuffering = true) }
    }

    override fun onPrepared() {
        super.onPrepared()
        stateFlow.update { it.copy(isBuffering = false, errorMessage = null) }
        refreshTrackSelections()
    }

    override fun onCompleted() {
        super.onCompleted()
        stateFlow.update {
            it.copy(isPlaying = false, isBuffering = false, isCompleted = true, isHudVisible = true)
        }
        onPlaybackStateUpdated(false)
    }

    override fun onUpdateProgress(currentProgress: Int, duration: Int, bufferPercent: Int) {
        super.onUpdateProgress(currentProgress, duration, bufferPercent)
        val posMs = currentProgress.toLong().coerceAtLeast(0L)
        val durMs = duration.toLong().coerceAtLeast(0L)
        stateFlow.update { current ->
            val activeChapterIdx = current.chapters.indexOfLast { it.startTimeMs <= posMs }
            val updatedChapters = if (activeChapterIdx >= 0) {
                current.chapters.mapIndexed { idx, ch ->
                    if (ch.isCurrent == (idx == activeChapterIdx)) {
                        ch
                    } else {
                        ch.copy(isCurrent = idx == activeChapterIdx)
                    }
                }
            } else {
                current.chapters
            }
            current.copy(
                positionMs = posMs,
                durationMs = durMs,
                bufferedPercent = bufferPercent,
                chapters = updatedChapters
            )
        }
    }

    override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
        super.onPlaybackParametersChanged(playbackParameters)
        stateFlow.update { it.copy(playbackSpeed = playbackParameters.speed) }
    }

    override fun onRepeatModeChanged(repeatMode: Int) {
        super.onRepeatModeChanged(repeatMode)
        stateFlow.update { it.copy(repeatMode = repeatMode) }
    }

    override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
        super.onShuffleModeEnabledChanged(shuffleModeEnabled)
        stateFlow.update { it.copy(isShuffled = shuffleModeEnabled) }
    }

    override fun onMuteUnmuteChanged(isMuted: Boolean) {
        super.onMuteUnmuteChanged(isMuted)
        stateFlow.update { it.copy(isMuted = isMuted) }
    }

    override fun onVideoSizeChanged(videoSize: VideoSize) {
        super.onVideoSizeChanged(videoSize)
        if (videoSize.width > 0 && videoSize.height > 0) {
            surfaceView?.setAspectRatio(videoSize.width.toFloat() / videoSize.height.toFloat())
        }
    }

    override fun onCues(cues: List<Cue>) {
        super.onCues(cues)
        subtitleView?.setCues(cues)
    }

    override fun onTextTracksChanged(currentTracks: Tracks) {
        super.onTextTracksChanged(currentTracks)
        val textSupported = !currentTracks.containsType(C.TRACK_TYPE_TEXT) ||
            currentTracks.isTypeSupported(C.TRACK_TYPE_TEXT, false)
        if (player.trackSelector.currentMappedTrackInfo == null || !textSupported) {
            stateFlow.update {
                it.copy(captions = emptyList(), captionsEnabled = false, selectedCaptionLabel = "")
            }
            return
        }

        val textGroups = currentTracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }
        val selectedLang = textGroups
            .firstOrNull { it.isSelected && it.mediaTrackGroup.length > 0 }
            ?.mediaTrackGroup?.getFormat(0)?.language

        val options = textGroups
            .mapNotNull { group ->
                if (group.mediaTrackGroup.length > 0) {
                    val format = group.mediaTrackGroup.getFormat(0)
                    val langId = format.language ?: return@mapNotNull null
                    val label = format.label?.takeIf { it.isNotBlank() } ?: langId
                    TvTrackOption(
                        id = langId,
                        label = label,
                        selected = langId == selectedLang
                    )
                } else {
                    null
                }
            }
            .distinctBy { it.id }

        stateFlow.update {
            it.copy(
                captions = options,
                captionsEnabled = !selectedLang.isNullOrBlank(),
                selectedCaptionLabel = selectedLang.orEmpty()
            )
        }
    }

    override fun onMetadataChanged(info: StreamInfo) {
        super.onMetadataChanged(info)
        thumbnailHolder.resetFrom(context, info.previewFrames)
        applyStreamInfo(info)
        refreshTrackSelections()
        refreshQueue()
    }

    override fun onPlayQueueEdited() {
        super.onPlayQueueEdited()
        refreshQueue()
    }

    private fun syncAllStateFromPlayer() {
        player.currentStreamInfo.ifPresent(::applyStreamInfo)
        refreshTrackSelections()
        refreshQueue()
        val exo = player.exoPlayer
        if (exo != null) {
            val videoSize = exo.videoSize
            if (videoSize.width > 0 && videoSize.height > 0) {
                surfaceView?.setAspectRatio(videoSize.width.toFloat() / videoSize.height.toFloat())
            }
        }
        stateFlow.update {
            it.copy(
                isPlaying = player.isPlaying,
                isBuffering = player.isLoading,
                isMuted = player.isMuted,
                repeatMode = player.repeatMode,
                isShuffled = player.playQueue?.isShuffled ?: false,
                playbackSpeed = player.playbackSpeed
            )
        }
    }

    private fun applyStreamInfo(info: StreamInfo) {
        val isLive = info.streamType == StreamType.LIVE_STREAM ||
            info.streamType == StreamType.AUDIO_LIVE_STREAM
        val hideShorts = TvShortsFilter.shouldHideShorts(context)
        val filteredRelated = TvShortsFilter.filterInfoItems(
            info.relatedItems.orEmpty(),
            hideShorts = hideShorts
        ).filterIsInstance<StreamInfoItem>().map { item ->
            TvRelatedVideo(
                serviceId = item.serviceId,
                url = item.url,
                title = item.name.orEmpty(),
                uploader = item.uploaderName.orEmpty(),
                durationSec = item.duration,
                thumbnailUrl = item.thumbnails.maxByOrNull { it.width }?.url,
                isLive = item.streamType == StreamType.LIVE_STREAM ||
                    item.streamType == StreamType.AUDIO_LIVE_STREAM
            )
        }

        val chapters = info.streamSegments.orEmpty().mapIndexed { index, segment ->
            TvChapterEntry(
                index = index,
                title = segment.title.orEmpty(),
                startTimeMs = segment.startTimeSeconds * 1000L,
                isCurrent = index == 0
            )
        }

        val viewsText = if (info.viewCount >= 0L) {
            Localization.shortViewCount(context, info.viewCount)
        } else {
            ""
        }
        val dateText = Localization.relativeTimeOrTextual(
            context,
            info.uploadDate,
            info.textualUploadDate
        ).orEmpty()

        stateFlow.update { current ->
            current.copy(
                title = info.name.orEmpty(),
                uploaderName = info.uploaderName.orEmpty(),
                uploaderUrl = info.uploaderUrl,
                serviceId = info.serviceId,
                streamUrl = info.url,
                description = info.description?.content.orEmpty(),
                viewCountText = viewsText,
                uploadDateText = dateText,
                isLive = isLive,
                chapters = chapters,
                relatedVideos = filteredRelated,
                errorMessage = null
            )
        }
    }

    private fun refreshTrackSelections() {
        val metadata = player.currentMetadata ?: return
        val qualityOptions = metadata.maybeQuality.map { quality ->
            val selectedIndex = quality.selectedVideoStreamIndex
            quality.sortedVideoStreams.mapIndexed { idx, stream ->
                TvTrackOption(
                    id = stream.resolution,
                    label = stream.resolution,
                    selected = idx == selectedIndex
                )
            }.distinctBy { it.id }
        }.orElse(emptyList())

        val selectedQuality = qualityOptions.firstOrNull { it.selected }?.label.orEmpty()

        val audioOptions = metadata.maybeAudioTrack.map { audio ->
            val selectedIndex = audio.selectedAudioStreamIndex
            audio.audioStreams.mapIndexed { idx, stream ->
                val trackId = stream.audioTrackId ?: idx.toString()
                TvTrackOption(
                    id = trackId,
                    label = Localization.audioTrackName(context, stream),
                    selected = idx == selectedIndex
                )
            }
        }.orElse(emptyList())

        val selectedAudio = audioOptions.firstOrNull { it.selected }?.label.orEmpty()

        stateFlow.update { current ->
            current.copy(
                qualities = qualityOptions,
                selectedQualityLabel = selectedQuality,
                audioTracks = audioOptions,
                selectedAudioLabel = selectedAudio
            )
        }
    }

    private fun refreshQueue() {
        val queue = player.playQueue ?: return
        val currentIndex = queue.index
        val entries = queue.streams.mapIndexed { index, item ->
            TvQueueEntry(
                index = index,
                title = item.title,
                uploader = item.uploader,
                durationSec = item.duration,
                thumbnailUrl = item.thumbnails.maxByOrNull { it.width }?.url,
                isCurrent = index == currentIndex
            )
        }
        stateFlow.update { it.copy(queue = entries) }
    }

    private fun setupVideoSurfaceIfNeeded() {
        val surface = surfaceView ?: return
        val exo = player.exoPlayer ?: return
        if (surfaceIsSetup || surface.parent == null) {
            return
        }
        clearVideoSurface()
        surface.visibility = View.VISIBLE
        surfaceHolderCallback = SurfaceHolderCallback(context, exo).also { callback ->
            surface.holder.addCallback(callback)
        }
        if (surface.holder.surface.isValid) {
            exo.setVideoSurfaceHolder(surface.holder)
        }
        surfaceIsSetup = true
    }

    private fun clearVideoSurface() {
        surfaceHolderCallback?.let { callback ->
            surfaceView?.holder?.removeCallback(callback)
            callback.release()
        }
        surfaceHolderCallback = null
        player.exoPlayer?.clearVideoSurface()
        surfaceIsSetup = false
    }
}
