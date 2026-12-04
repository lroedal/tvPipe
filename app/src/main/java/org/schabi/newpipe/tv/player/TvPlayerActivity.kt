/*
 * SPDX-FileCopyrightText: 2026 NewPipe contributors <https://newpipe.net>
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package org.schabi.newpipe.tv.player

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.text.HtmlCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.google.android.exoplayer2.PlaybackException
import com.google.android.exoplayer2.PlaybackParameters
import com.google.android.exoplayer2.ui.SubtitleView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.rx3.await
import kotlinx.coroutines.withContext
import org.schabi.newpipe.R
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.player.Player
import org.schabi.newpipe.player.PlayerIntentType
import org.schabi.newpipe.player.PlayerService
import org.schabi.newpipe.player.PlayerType
import org.schabi.newpipe.player.event.PlayerServiceExtendedEventListener
import org.schabi.newpipe.player.helper.PlayerHelper
import org.schabi.newpipe.player.helper.PlayerHolder
import org.schabi.newpipe.player.playqueue.PlayQueue
import org.schabi.newpipe.player.playqueue.SinglePlayQueue
import org.schabi.newpipe.tv.theme.NewPipeTvTheme
import org.schabi.newpipe.util.ExtractorHelper
import org.schabi.newpipe.util.Localization
import org.schabi.newpipe.util.NavigationHelper
import org.schabi.newpipe.util.SerializedCache
import org.schabi.newpipe.util.ServiceHelper
import org.schabi.newpipe.views.ExpandableSurfaceView

/**
 * Dedicated fullscreen Android TV playback activity backed by NewPipe's [PlayerService] and
 * rendered with a 10-foot Compose TV HUD overlay and remote-control key map.
 */
class TvPlayerActivity : ComponentActivity(), PlayerServiceExtendedEventListener, TvPlayerCallbacks {

    private val uiState = MutableStateFlow(TvPlayerUiState())
    private val playerHolder = PlayerHolder.getInstance()
    private val mainHandler = Handler(Looper.getMainLooper())

    private var player: Player? = null
    private var uiBridge: TvPlayerUiBridge? = null
    private var surfaceView: ExpandableSurfaceView? = null
    private var subtitleView: SubtitleView? = null
    private var pendingPlayQueue: PlayQueue? = null
    private var loadJob: Job? = null
    private var commentsJob: Job? = null
    private var commentsLoadedForUrl: String? = null

    private var lastServiceId: Int = 0
    private var lastUrl: String? = null
    private var lastTitle: String = ""

    private val hideHudRunnable = Runnable {
        if (uiState.value.isPlaying && uiState.value.activePanel == TvPlayerPanel.NONE) {
            uiState.update { it.copy(isHudVisible = false) }
        }
    }

    private val hideSeekPreviewRunnable = Runnable {
        uiState.update { it.copy(seekPreview = TvSeekPreviewState()) }
    }

    private val hideStatusBannerRunnable = Runnable {
        uiState.update { it.copy(statusBanner = null) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enterImmersiveFullscreen()

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    val state = uiState.value
                    when {
                        state.activePanel != TvPlayerPanel.NONE -> onClosePanel()
                        state.isHudVisible -> hideHud()
                        else -> onExit()
                    }
                }
            }
        )

        val selectedServiceId = intent.getIntExtra(
            EXTRA_SERVICE_ID,
            ServiceHelper.getSelectedServiceId(this)
        )
        lastServiceId = selectedServiceId

        setContent {
            val state by uiState.collectAsState()
            NewPipeTvTheme(serviceId = state.serviceId.takeIf { it >= 0 } ?: selectedServiceId) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(androidx.compose.ui.graphics.Color.Black)
                ) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            FrameLayout(ctx).apply {
                                setBackgroundColor(Color.BLACK)
                                val surface = ExpandableSurfaceView(ctx, null).apply {
                                    layoutParams = FrameLayout.LayoutParams(
                                        FrameLayout.LayoutParams.MATCH_PARENT,
                                        FrameLayout.LayoutParams.MATCH_PARENT,
                                        Gravity.CENTER
                                    )
                                }
                                val subtitles = SubtitleView(ctx).apply {
                                    layoutParams = FrameLayout.LayoutParams(
                                        FrameLayout.LayoutParams.MATCH_PARENT,
                                        FrameLayout.LayoutParams.MATCH_PARENT,
                                        Gravity.CENTER
                                    )
                                }
                                addView(surface)
                                addView(subtitles)
                                surfaceView = surface
                                subtitleView = subtitles
                                uiBridge?.attachViews(surface, subtitles)
                            }
                        }
                    )
                    TvPlayerOverlay(
                        state = state,
                        callbacks = this@TvPlayerActivity
                    )
                }
            }
        }

        handleLaunchIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLaunchIntent(intent)
    }

    override fun onStart() {
        super.onStart()
        playerHolder.setListener(this)
        playerHolder.tryBindIfNeeded(this)
    }

    override fun onStop() {
        super.onStop()
        if (isFinishing) {
            teardownPlayerBridge()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        loadJob?.cancel()
        commentsJob?.cancel()
        mainHandler.removeCallbacksAndMessages(null)
        teardownPlayerBridge()
        playerHolder.setListener(null)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) {
            val state = uiState.value
            val baseSeekMs = player?.let {
                PlayerHelper.retrieveSeekDurationFromPreferences(it).toLong()
            } ?: TvPlayerKeyHandler.DEFAULT_SEEK_STEP_MS

            val action = TvPlayerKeyHandler.handleKeyDown(
                keyCode = event.keyCode,
                repeatCount = event.repeatCount,
                isHudVisible = state.isHudVisible,
                activePanel = state.activePanel,
                baseSeekStepMs = baseSeekMs
            )

            when (action) {
                TvPlayerKeyAction.Unhandled -> Unit

                TvPlayerKeyAction.PassThroughAndResetTimer -> {
                    scheduleHudAutoHide()
                    return super.dispatchKeyEvent(event)
                }

                TvPlayerKeyAction.TogglePlayPause -> {
                    onPlayPause()
                    return true
                }

                TvPlayerKeyAction.Play -> {
                    player?.play()
                    showStatusBanner(getString(R.string.play))
                    return true
                }

                TvPlayerKeyAction.Pause -> {
                    player?.pause()
                    showHud(TvHudFocusTarget.PLAY_PAUSE)
                    showStatusBanner(getString(R.string.pause))
                    return true
                }

                is TvPlayerKeyAction.SeekBy -> {
                    onSeekBy(action.deltaMs)
                    return true
                }

                TvPlayerKeyAction.NextItem -> {
                    onNext()
                    return true
                }

                TvPlayerKeyAction.PreviousItem -> {
                    onPrevious()
                    return true
                }

                is TvPlayerKeyAction.ShowHud -> {
                    showHud(action.focusTarget)
                    return true
                }

                TvPlayerKeyAction.HideHud -> {
                    hideHud()
                    return true
                }

                is TvPlayerKeyAction.OpenPanel -> {
                    onOpenPanel(action.panel)
                    return true
                }

                TvPlayerKeyAction.ClosePanel -> {
                    onClosePanel()
                    return true
                }

                TvPlayerKeyAction.ToggleCaptions -> {
                    val captionStatus = uiBridge?.toggleCaptions()
                    if (!captionStatus.isNullOrBlank()) {
                        showStatusBanner("${getString(R.string.caption_setting_title)}: $captionStatus")
                    }
                    return true
                }

                TvPlayerKeyAction.ExitPlayer -> {
                    onExit()
                    return true
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    private fun handleLaunchIntent(launchIntent: Intent) {
        val serviceId = launchIntent.getIntExtra(
            EXTRA_SERVICE_ID,
            ServiceHelper.getSelectedServiceId(this)
        )
        val url = launchIntent.getStringExtra(EXTRA_URL)
        val title = launchIntent.getStringExtra(EXTRA_TITLE).orEmpty()
        val cacheKey = launchIntent.getStringExtra(Player.PLAY_QUEUE_KEY)
        val playQueue = cacheKey?.let {
            SerializedCache.getInstance().take(it, PlayQueue::class.java)
        }

        lastServiceId = serviceId
        lastUrl = url
        lastTitle = title

        uiState.update {
            it.copy(
                serviceId = serviceId,
                title = title.ifBlank { it.title },
                isBuffering = true,
                errorMessage = null,
                activePanel = TvPlayerPanel.NONE,
                isHudVisible = true,
                hudFocusTarget = TvHudFocusTarget.PLAY_PAUSE
            )
        }

        if (playQueue != null) {
            startPlaybackQueue(playQueue)
        } else if (!url.isNullOrBlank()) {
            loadStreamAndPlay(serviceId, url)
        } else {
            playerHolder.startService(false, this)
        }
    }

    private fun loadStreamAndPlay(serviceId: Int, url: String) {
        loadJob?.cancel()
        loadJob = lifecycleScope.launch {
            try {
                val streamInfo = withContext(Dispatchers.IO) {
                    ExtractorHelper.getStreamInfo(serviceId, url, false).await()
                }
                val queue = SinglePlayQueue(streamInfo)
                startPlaybackQueue(queue)
            } catch (e: Exception) {
                uiState.update {
                    it.copy(
                        isBuffering = false,
                        errorMessage = e.localizedMessage ?: e.javaClass.simpleName
                    )
                }
            }
        }
    }

    private fun startPlaybackQueue(queue: PlayQueue) {
        pendingPlayQueue = queue
        val serviceIntent = NavigationHelper.getPlayerIntent(
            this,
            PlayerService::class.java,
            queue,
            PlayerIntentType.AllOthers
        ).apply {
            putExtra(Player.PLAYER_TYPE, PlayerType.MAIN)
            putExtra(Player.RESUME_PLAYBACK, true)
        }
        ContextCompat.startForegroundService(this, serviceIntent)
        playerHolder.startService(true, this)
    }

    private fun teardownPlayerBridge() {
        uiBridge?.detachViews()
        player?.UIs()?.destroyAll(TvPlayerUiBridge::class.java)
        uiBridge = null
    }

    private fun showHud(focusTarget: TvHudFocusTarget) {
        uiState.update {
            it.copy(
                isHudVisible = true,
                hudFocusTarget = focusTarget,
                activePanel = TvPlayerPanel.NONE
            )
        }
        scheduleHudAutoHide()
    }

    private fun hideHud() {
        mainHandler.removeCallbacks(hideHudRunnable)
        uiState.update { it.copy(isHudVisible = false) }
    }

    private fun scheduleHudAutoHide() {
        mainHandler.removeCallbacks(hideHudRunnable)
        if (uiState.value.isPlaying && uiState.value.activePanel == TvPlayerPanel.NONE) {
            mainHandler.postDelayed(hideHudRunnable, HUD_AUTO_HIDE_MS)
        }
    }

    private fun showStatusBanner(message: String) {
        mainHandler.removeCallbacks(hideStatusBannerRunnable)
        uiState.update { it.copy(statusBanner = message) }
        mainHandler.postDelayed(hideStatusBannerRunnable, STATUS_BANNER_MS)
    }

    private fun updateKeepScreenOn(keepOn: Boolean) {
        if (keepOn) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    private fun enterImmersiveFullscreen() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    // region TvPlayerCallbacks
    override fun onPlayPause() {
        val activePlayer = player ?: return
        if (uiState.value.isCompleted) {
            activePlayer.seekTo(0L)
            activePlayer.play()
            showStatusBanner(getString(R.string.play))
            scheduleHudAutoHide()
            return
        }
        val willPlay = !activePlayer.isPlaying
        activePlayer.playPause()
        if (willPlay) {
            showStatusBanner(getString(R.string.play))
            scheduleHudAutoHide()
        } else {
            showHud(TvHudFocusTarget.PLAY_PAUSE)
            showStatusBanner(getString(R.string.pause))
        }
    }

    override fun onSeekBy(deltaMs: Long) {
        val activePlayer = player ?: return
        val current = uiState.value
        val basePos = if (current.seekPreview.active) {
            current.seekPreview.targetPositionMs
        } else {
            current.positionMs
        }
        val maxPos = current.durationMs.takeIf { it > 0L } ?: Long.MAX_VALUE
        val targetPos = (basePos + deltaMs).coerceIn(0L, maxPos)
        activePlayer.seekTo(targetPos)

        val accumulatedDelta = if (current.seekPreview.active) {
            current.seekPreview.deltaMs + deltaMs
        } else {
            deltaMs
        }
        uiState.update {
            it.copy(
                positionMs = targetPos,
                seekPreview = TvSeekPreviewState(
                    active = true,
                    targetPositionMs = targetPos,
                    deltaMs = accumulatedDelta,
                    chapterTitle = uiBridge?.chapterTitleAt(targetPos),
                    thumbnail = uiBridge?.previewBitmapAt(targetPos)
                )
            )
        }
        mainHandler.removeCallbacks(hideSeekPreviewRunnable)
        mainHandler.postDelayed(hideSeekPreviewRunnable, SEEK_PREVIEW_HIDE_MS)
        if (uiState.value.isHudVisible) {
            scheduleHudAutoHide()
        }
    }

    override fun onSeekTo(positionMs: Long) {
        player?.seekTo(positionMs)
        uiState.update { it.copy(positionMs = positionMs) }
        scheduleHudAutoHide()
    }

    override fun onPrevious() {
        player?.playPrevious()
        scheduleHudAutoHide()
    }

    override fun onNext() {
        player?.playNext()
        scheduleHudAutoHide()
    }

    override fun onToggleMute() {
        player?.toggleMute()
        scheduleHudAutoHide()
    }

    override fun onCycleRepeat() {
        player?.cycleNextRepeatMode()
    }

    override fun onToggleShuffle() {
        player?.toggleShuffleModeEnabled()
    }

    override fun onOpenPanel(panel: TvPlayerPanel) {
        mainHandler.removeCallbacks(hideHudRunnable)
        uiState.update { it.copy(activePanel = panel, isHudVisible = true) }
        if (panel == TvPlayerPanel.COMMENTS) {
            loadCommentsIfNeeded()
        }
    }

    private fun loadCommentsIfNeeded() {
        val state = uiState.value
        val url = state.streamUrl ?: lastUrl ?: return
        if (commentsLoadedForUrl == url && state.comments.isNotEmpty()) {
            return
        }
        commentsJob?.cancel()
        uiState.update { it.copy(isCommentsLoading = true, commentsError = null) }
        commentsJob = lifecycleScope.launch {
            try {
                val info = withContext(Dispatchers.IO) {
                    ExtractorHelper.getCommentsInfo(state.serviceId, url, false).await()
                }
                val items = info.relatedItems.orEmpty().map { comment ->
                    val rawText = comment.commentText?.content.orEmpty()
                    val plainText = HtmlCompat.fromHtml(
                        rawText,
                        HtmlCompat.FROM_HTML_MODE_COMPACT
                    ).toString().trim()
                    val dateText = Localization.relativeTimeOrTextual(
                        this@TvPlayerActivity,
                        comment.uploadDate,
                        comment.textualUploadDate
                    ).orEmpty()
                    val likesText = if (comment.likeCount > 0) {
                        Localization.likeCount(this@TvPlayerActivity, comment.likeCount)
                    } else {
                        ""
                    }
                    TvCommentEntry(
                        id = comment.commentId ?: "${comment.uploaderName}_${plainText.hashCode()}",
                        author = Localization.localizeUserName(comment.uploaderName.orEmpty()),
                        text = plainText,
                        likeCountText = likesText,
                        dateText = dateText
                    )
                }
                commentsLoadedForUrl = url
                uiState.update {
                    it.copy(
                        comments = items,
                        isCommentsLoading = false,
                        commentsError = null
                    )
                }
            } catch (e: Exception) {
                uiState.update {
                    it.copy(
                        isCommentsLoading = false,
                        commentsError = e.localizedMessage ?: e.javaClass.simpleName
                    )
                }
            }
        }
    }

    override fun onClosePanel() {
        uiState.update {
            it.copy(
                activePanel = TvPlayerPanel.NONE,
                isHudVisible = true,
                hudFocusTarget = TvHudFocusTarget.PLAY_PAUSE
            )
        }
        scheduleHudAutoHide()
    }

    override fun onSelectQuality(qualityId: String) {
        uiBridge?.selectQuality(qualityId)
        showStatusBanner("${getString(R.string.tv_player_quality)}: $qualityId")
    }

    override fun onSelectCaption(captionId: String?) {
        uiBridge?.selectCaption(captionId)
        val label = captionId ?: getString(R.string.caption_none)
        showStatusBanner("${getString(R.string.caption_setting_title)}: $label")
    }

    override fun onSelectSpeed(speed: Float) {
        player?.setPlaybackSpeed(speed)
        showStatusBanner(PlayerHelper.formatSpeed(speed.toDouble()))
    }

    override fun onSelectAudioTrack(trackId: String) {
        uiBridge?.selectAudioTrack(trackId)
        showStatusBanner(getString(R.string.tv_player_audio))
    }

    override fun onSelectChapter(startTimeMs: Long) {
        onSeekTo(startTimeMs)
    }

    override fun onSelectQueueItem(index: Int) {
        val queue = player?.playQueue ?: return
        val item = queue.getItem(index) ?: return
        player?.selectQueueItem(item)
    }

    override fun onPlayRelated(video: TvRelatedVideo) {
        lastServiceId = video.serviceId
        lastUrl = video.url
        lastTitle = video.title
        uiState.update {
            it.copy(
                title = video.title,
                uploaderName = video.uploader,
                isBuffering = true,
                activePanel = TvPlayerPanel.NONE
            )
        }
        loadStreamAndPlay(video.serviceId, video.url)
    }

    override fun onRetry() {
        val queue = pendingPlayQueue
        val url = lastUrl
        uiState.update { it.copy(errorMessage = null, isBuffering = true) }
        if (queue != null) {
            startPlaybackQueue(queue)
        } else if (!url.isNullOrBlank()) {
            loadStreamAndPlay(lastServiceId, url)
        }
    }

    override fun onExit() {
        player?.pause()
        teardownPlayerBridge()
        playerHolder.stopService()
        finish()
    }
    // endregion

    // region PlayerServiceExtendedEventListener
    override fun onServiceConnected(playerService: PlayerService) {
        // Player connection is handled in onPlayerConnected.
    }

    override fun onPlayerConnected(player: Player, playAfterConnect: Boolean) {
        this.player = player
        player.UIs().destroyAll(TvPlayerUiBridge::class.java)
        val bridge = TvPlayerUiBridge(
            player = player,
            stateFlow = uiState,
            onPlaybackStateUpdated = { isPlaying ->
                runOnUiThread {
                    updateKeepScreenOn(isPlaying)
                    if (isPlaying) {
                        scheduleHudAutoHide()
                    } else {
                        mainHandler.removeCallbacks(hideHudRunnable)
                    }
                }
            }
        )
        uiBridge = bridge
        player.UIs().addAndPrepare(bridge)
        val surface = surfaceView
        val subtitles = subtitleView
        if (surface != null && subtitles != null) {
            bridge.attachViews(surface, subtitles)
        }
        if (playAfterConnect && !player.isPlaying) {
            player.play()
        }
        scheduleHudAutoHide()
    }

    override fun onPlayerDisconnected() {
        teardownPlayerBridge()
        player = null
        updateKeepScreenOn(false)
    }

    override fun onServiceDisconnected() {
        player = null
        updateKeepScreenOn(false)
    }

    override fun onViewCreated() = Unit
    override fun onFullscreenStateChanged(fullscreen: Boolean) = Unit
    override fun onScreenRotationButtonClicked() = Unit
    override fun onMoreOptionsLongClicked() = Unit
    override fun hideSystemUiIfNeeded() = enterImmersiveFullscreen()
    override fun onQueueUpdate(queue: PlayQueue?) = Unit
    override fun onPlaybackUpdate(
        state: Int,
        repeatMode: Int,
        shuffled: Boolean,
        parameters: PlaybackParameters?
    ) = Unit

    override fun onProgressUpdate(currentProgress: Int, duration: Int, bufferPercent: Int) = Unit
    override fun onMetadataUpdate(info: StreamInfo?, queue: PlayQueue?) = Unit

    override fun onPlayerError(error: PlaybackException?, isCatchableException: Boolean) {
        uiState.update {
            it.copy(
                isBuffering = false,
                isPlaying = false,
                errorMessage = error?.localizedMessage ?: getString(R.string.tv_player_error_title)
            )
        }
    }

    override fun onServiceStopped() {
        if (!isFinishing) {
            finish()
        }
    }
    // endregion

    companion object {
        private const val EXTRA_SERVICE_ID = "org.schabi.newpipe.tv.EXTRA_SERVICE_ID"
        private const val EXTRA_URL = "org.schabi.newpipe.tv.EXTRA_URL"
        private const val EXTRA_TITLE = "org.schabi.newpipe.tv.EXTRA_TITLE"

        private const val HUD_AUTO_HIDE_MS = 5_000L
        private const val SEEK_PREVIEW_HIDE_MS = 1_800L
        private const val STATUS_BANNER_MS = 2_000L

        @JvmStatic
        fun createIntent(
            context: Context,
            serviceId: Int,
            url: String?,
            title: String,
            playQueue: PlayQueue?
        ): Intent {
            val intent = Intent(context, TvPlayerActivity::class.java).apply {
                putExtra(EXTRA_SERVICE_ID, serviceId)
                putExtra(EXTRA_URL, url)
                putExtra(EXTRA_TITLE, title)
            }
            if (playQueue != null) {
                val cacheKey = SerializedCache.getInstance().put(playQueue, PlayQueue::class.java)
                if (cacheKey != null) {
                    intent.putExtra(Player.PLAY_QUEUE_KEY, cacheKey)
                }
            }
            return intent
        }

        @JvmStatic
        fun start(
            context: Context,
            serviceId: Int,
            url: String?,
            title: String,
            playQueue: PlayQueue?
        ) {
            val intent = createIntent(context, serviceId, url, title, playQueue)
            if (context !is android.app.Activity) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }
}
