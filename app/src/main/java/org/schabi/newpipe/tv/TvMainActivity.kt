/*
 * SPDX-FileCopyrightText: 2026 NewPipe contributors <https://newpipe.net>
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package org.schabi.newpipe.tv

import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import net.newpipe.app.extensions.navigateTo
import net.newpipe.app.navigation.Destination
import org.schabi.newpipe.MainActivity
import org.schabi.newpipe.R
import org.schabi.newpipe.player.PlayerType
import org.schabi.newpipe.tv.player.TvPlayerActivity
import org.schabi.newpipe.tv.theme.NewPipeTvTheme
import org.schabi.newpipe.tv.ui.TvBrowseViewModel
import org.schabi.newpipe.tv.ui.TvMainShell
import org.schabi.newpipe.tv.ui.TvMainShellCallbacks
import org.schabi.newpipe.tv.ui.TvNavDestination
import org.schabi.newpipe.tv.ui.TvPlaylistCardItem
import org.schabi.newpipe.tv.ui.TvStreamCardItem
import org.schabi.newpipe.util.DeviceUtils
import org.schabi.newpipe.util.Localization
import org.schabi.newpipe.util.NavigationHelper

/**
 * Dedicated Android TV / 10-foot Compose entry point registered for LEANBACK_LAUNCHER.
 * Hosts the persistent left Navigation Rail, 10-foot browse grids, channel/playlist drill-downs,
 * voice/remote search, and direct fullscreen launch into [TvPlayerActivity].
 */
class TvMainActivity : ComponentActivity(), TvMainShellCallbacks {

    private val viewModel: TvBrowseViewModel by viewModels()

    private val voiceSearchLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrEmpty()) {
                viewModel.submitSearch(spoken)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        Localization.migrateAppLanguageSettingIfNecessary(applicationContext)
        super.onCreate(savedInstanceState)

        if (!DeviceUtils.isTv(this)) {
            openClassicMainActivityAndFinish()
            return
        }

        setContent {
            val state by viewModel.uiState.collectAsState()
            NewPipeTvTheme(serviceId = state.serviceId) {
                TvMainShell(
                    state = state,
                    callbacks = this@TvMainActivity
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (!DeviceUtils.isTv(this)) {
            openClassicMainActivityAndFinish()
            return
        }
        viewModel.refreshPreferencesAndService()
    }

    private fun openClassicMainActivityAndFinish() {
        val intent = Intent(this, MainActivity::class.java).apply {
            putExtra(EXTRA_SKIP_TV_REDIRECT, true)
        }
        startActivity(intent)
        finish()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN &&
            (
                event.keyCode == KeyEvent.KEYCODE_ESCAPE ||
                    event.keyCode == KeyEvent.KEYCODE_BUTTON_B
                )
        ) {
            onBackPressedDispatcher.onBackPressed()
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onSelectDestination(destination: TvNavDestination) = viewModel.selectDestination(destination)

    override fun onSelectFeedGroup(groupId: Long) = viewModel.selectFeedGroup(groupId)

    override fun onRefreshFeed() = viewModel.triggerFeedRefresh()

    override fun onSelectKiosk(kioskId: String) = viewModel.selectKiosk(kioskId)

    override fun onReloadKiosk() = viewModel.reloadKiosk()

    override fun onLoadMoreKiosk() = viewModel.loadMoreKioskItems()

    override fun onSearchQueryChange(query: String) = viewModel.updateSearchQuery(query)

    override fun onSelectSearchFilter(filterId: String) = viewModel.selectSearchFilter(filterId)

    override fun onSubmitSearch(query: String) = viewModel.submitSearch(query)

    override fun onStartVoiceSearch() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_PROMPT, getString(R.string.tv_search_hint))
        }
        runCatching {
            voiceSearchLauncher.launch(intent)
        }.onFailure {
            Toast.makeText(this, R.string.tv_voice_search_unavailable, Toast.LENGTH_SHORT).show()
        }
    }

    override fun onPlayStream(
        stream: TvStreamCardItem,
        contextList: List<TvStreamCardItem>,
        index: Int
    ) {
        val queue = if (contextList.size > 1) {
            viewModel.buildPlayQueue(contextList, index)
        } else {
            null
        }
        TvPlayerActivity.start(
            context = this,
            serviceId = stream.serviceId,
            url = stream.url,
            title = stream.title,
            playQueue = queue
        )
    }

    override fun onPlayNext(stream: TvStreamCardItem) {
        val queue = viewModel.buildPlayQueue(listOf(stream), 0)
        NavigationHelper.enqueueNextOnPlayer(this, queue)
    }

    override fun onEnqueue(stream: TvStreamCardItem) {
        val queue = viewModel.buildPlayQueue(listOf(stream), 0)
        NavigationHelper.enqueueOnPlayer(this, queue, PlayerType.MAIN)
    }

    override fun onOpenPlaylistPicker(stream: TvStreamCardItem) = viewModel.openPlaylistPicker(stream)

    override fun onClosePlaylistPicker() = viewModel.closePlaylistPicker()

    override fun onAddStreamToPlaylist(playlistId: Long, stream: TvStreamCardItem) {
        viewModel.addStreamToLocalPlaylist(playlistId, stream)
        Toast.makeText(this, R.string.playlist_add_stream_success, Toast.LENGTH_SHORT).show()
    }

    override fun onCreateQuickPlaylist(stream: TvStreamCardItem) {
        viewModel.createQuickPlaylistWithStream("Watch Later", stream)
        Toast.makeText(this, R.string.playlist_creation_success, Toast.LENGTH_SHORT).show()
    }

    override fun onOpenChannel(serviceId: Int, url: String, name: String) = viewModel.openChannel(serviceId, url, name)

    override fun onSelectChannelTab(index: Int) = viewModel.selectChannelTab(index)

    override fun onToggleSubscribe() = viewModel.toggleChannelSubscription()

    override fun onOpenPlaylist(playlist: TvPlaylistCardItem) = viewModel.openPlaylist(playlist)

    override fun onPlayAllPlaylist(streams: List<TvStreamCardItem>, shuffle: Boolean) {
        if (streams.isEmpty()) return
        val ordered = if (shuffle) streams.shuffled() else streams
        val first = ordered.first()
        val queue = viewModel.buildPlayQueue(ordered, 0)
        TvPlayerActivity.start(
            context = this,
            serviceId = first.serviceId,
            url = first.url,
            title = first.title,
            playQueue = queue
        )
    }

    override fun onCloseDrillDown() = viewModel.closeDrillDown()

    override fun onOpenActionMenu(stream: TvStreamCardItem) = viewModel.openActionMenu(stream)

    override fun onCloseActionMenu() = viewModel.closeActionMenu()

    override fun onOpenServicePicker() = viewModel.openServicePicker()

    override fun onCloseServicePicker() = viewModel.closeServicePicker()

    override fun onSelectService(serviceId: Int) = viewModel.selectService(serviceId)

    override fun onOpenTvSettings() = viewModel.openTvSettings()

    override fun onToggleSidebarTab(destination: TvNavDestination) = viewModel.toggleSidebarTab(destination)

    override fun onMoveSidebarTab(destination: TvNavDestination, delta: Int) = viewModel.moveSidebarTab(destination, delta)

    override fun onToggleShortsBlocked() = viewModel.toggleShortsBlocked()

    override fun onCycleTvInterfaceMode() {
        val switchedToClassic = viewModel.cycleTvInterfaceMode()
        if (switchedToClassic) {
            openClassicMainActivityAndFinish()
        }
    }

    override fun onOpenFullSettings(destination: Destination) {
        navigateTo(destination)
    }

    companion object {
        const val EXTRA_SKIP_TV_REDIRECT = "org.schabi.newpipe.tv.EXTRA_SKIP_TV_REDIRECT"
    }
}
