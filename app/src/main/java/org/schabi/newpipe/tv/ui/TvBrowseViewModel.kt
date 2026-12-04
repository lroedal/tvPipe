/*
 * SPDX-FileCopyrightText: 2026 NewPipe contributors <https://newpipe.net>
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package org.schabi.newpipe.tv.ui

import android.app.Application
import android.content.Intent
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.preference.PreferenceManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.reactive.asFlow
import kotlinx.coroutines.rx3.await
import kotlinx.coroutines.rx3.awaitSingleOrNull
import kotlinx.coroutines.withContext
import net.newpipe.app.preferences.AppearancePreferences
import net.newpipe.app.screen.settings.model.ChannelTab
import org.schabi.newpipe.NewPipeDatabase
import org.schabi.newpipe.R
import org.schabi.newpipe.database.feed.model.FeedGroupEntity
import org.schabi.newpipe.database.stream.model.StreamEntity
import org.schabi.newpipe.database.subscription.SubscriptionEntity
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.Page
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.channel.ChannelInfo
import org.schabi.newpipe.extractor.channel.ChannelInfoItem
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandler
import org.schabi.newpipe.extractor.playlist.PlaylistInfoItem
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.StreamType
import org.schabi.newpipe.local.feed.FeedDatabaseManager
import org.schabi.newpipe.local.feed.service.FeedLoadService
import org.schabi.newpipe.local.history.HistoryRecordManager
import org.schabi.newpipe.local.playlist.LocalPlaylistManager
import org.schabi.newpipe.local.playlist.RemotePlaylistManager
import org.schabi.newpipe.local.subscription.SubscriptionManager
import org.schabi.newpipe.player.playqueue.PlayQueue
import org.schabi.newpipe.player.playqueue.SinglePlayQueue
import org.schabi.newpipe.tv.util.TvShortsFilter
import org.schabi.newpipe.util.ChannelTabHelper
import org.schabi.newpipe.util.ExtractorHelper
import org.schabi.newpipe.util.KioskTranslator
import org.schabi.newpipe.util.Localization
import org.schabi.newpipe.util.ServiceHelper

@Immutable
data class TvChannelDetailState(
    val serviceId: Int,
    val url: String,
    val name: String,
    val avatarUrl: String? = null,
    val subscriberCountText: String = "",
    val isSubscribed: Boolean = false,
    val tabs: List<Pair<String, String>> = emptyList(),
    val selectedTabIndex: Int = 0,
    val streams: List<TvStreamCardItem> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null
)

@Immutable
data class TvPlaylistDetailState(
    val id: Long,
    val serviceId: Int,
    val url: String?,
    val name: String,
    val isLocal: Boolean,
    val streams: List<TvStreamCardItem> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null
)

@Immutable
data class TvBrowseUiState(
    val selectedDestination: TvNavDestination = TvNavDestination.FEED,
    val sidebarTabs: List<TvSidebarTabConfig> = TvNavDestination.entries.map {
        TvSidebarTabConfig(it, visible = true)
    },
    val showTvSettings: Boolean = false,
    val tvInterfaceMode: String = AppearancePreferences.DEFAULT_TV_INTERFACE_MODE,
    val serviceId: Int = 0,
    val serviceName: String = "",
    val services: List<TvServiceOption> = emptyList(),
    val shortsBlocked: Boolean = true,
    // Feed
    val feedGroups: List<TvFeedGroupChip> = emptyList(),
    val selectedFeedGroupId: Long = FeedGroupEntity.GROUP_ALL_ID,
    val feedStreams: List<TvStreamCardItem> = emptyList(),
    val isFeedLoading: Boolean = false,
    // Trending / Kiosks
    val kioskTabs: List<TvKioskTab> = emptyList(),
    val selectedKioskId: String = "",
    val kioskStreams: List<TvStreamCardItem> = emptyList(),
    val isKioskLoading: Boolean = false,
    val kioskError: String? = null,
    val canLoadMoreKiosk: Boolean = false,
    // Subscriptions
    val subscriptions: List<TvChannelCardItem> = emptyList(),
    // Playlists
    val playlists: List<TvPlaylistCardItem> = emptyList(),
    // History
    val historyStreams: List<TvStreamCardItem> = emptyList(),
    // Search
    val searchQuery: String = "",
    val searchFilters: List<Pair<String, String>> = emptyList(),
    val selectedSearchFilter: String = "all",
    val searchSuggestions: List<String> = emptyList(),
    val searchResults: List<TvStreamCardItem> = emptyList(),
    val searchChannels: List<TvChannelCardItem> = emptyList(),
    val searchPlaylists: List<TvPlaylistCardItem> = emptyList(),
    val isSearchLoading: Boolean = false,
    val searchError: String? = null,
    // Overlays & Drill-downs
    val channelDetail: TvChannelDetailState? = null,
    val playlistDetail: TvPlaylistDetailState? = null,
    val actionMenuStream: TvStreamCardItem? = null,
    val playlistPickerStream: TvStreamCardItem? = null,
    val showServicePicker: Boolean = false
)

class TvBrowseViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val database = NewPipeDatabase.getInstance(appContext)
    private val feedManager = FeedDatabaseManager(appContext)
    private val subscriptionManager = SubscriptionManager(appContext)
    private val historyManager = HistoryRecordManager(appContext)
    private val localPlaylistManager = LocalPlaylistManager(database)
    private val remotePlaylistManager = RemotePlaylistManager(database)

    private val _uiState = MutableStateFlow(TvBrowseUiState())
    val uiState: StateFlow<TvBrowseUiState> = _uiState.asStateFlow()

    private var kioskNextPage: Page? = null
    private var kioskUrl: String? = null
    private var kioskJob: Job? = null
    private var feedJob: Job? = null
    private var searchJob: Job? = null
    private var suggestionsJob: Job? = null
    private var channelJob: Job? = null
    private var channelTabHandlers: List<ListLinkHandler> = emptyList()
    private var currentChannelInfo: ChannelInfo? = null
    private var playlistJob: Job? = null

    init {
        refreshServiceMetadata()
        observeFeedGroups()
        observeSubscriptions()
        observePlaylists()
        observeHistory()
        loadFeedStreams(FeedGroupEntity.GROUP_ALL_ID)
        if (_uiState.value.selectedDestination == TvNavDestination.TRENDING) {
            loadKioskForCurrentService(forceReload = false)
        }
    }

    fun refreshPreferencesAndService() {
        val prevService = _uiState.value.serviceId
        refreshServiceMetadata()
        if (_uiState.value.serviceId != prevService &&
            _uiState.value.selectedDestination == TvNavDestination.TRENDING
        ) {
            loadKioskForCurrentService(forceReload = false)
        }
        loadFeedStreams(_uiState.value.selectedFeedGroupId)
    }

    fun selectDestination(destination: TvNavDestination) {
        _uiState.update {
            it.copy(
                selectedDestination = destination,
                showTvSettings = false,
                channelDetail = null,
                playlistDetail = null
            )
        }
        when (destination) {
            TvNavDestination.FEED -> loadFeedStreams(_uiState.value.selectedFeedGroupId)

            TvNavDestination.TRENDING -> {
                if (_uiState.value.kioskStreams.isEmpty() && !_uiState.value.isKioskLoading) {
                    loadKioskForCurrentService(forceReload = false)
                }
            }

            TvNavDestination.SEARCH,
            TvNavDestination.SUBSCRIPTIONS,
            TvNavDestination.PLAYLISTS,
            TvNavDestination.HISTORY -> Unit
        }
    }

    fun openTvSettings() {
        _uiState.update {
            it.copy(
                showTvSettings = true,
                channelDetail = null,
                playlistDetail = null
            )
        }
    }

    fun closeTvSettings() {
        _uiState.update { it.copy(showTvSettings = false) }
    }

    fun toggleSidebarTab(destination: TvNavDestination) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(appContext)
        val updated = TvSidebarPrefs.toggleVisibility(_uiState.value.sidebarTabs, destination)
        TvSidebarPrefs.saveTabs(prefs, updated)
        val firstVisible = updated.firstOrNull { it.visible }?.destination ?: TvNavDestination.SEARCH
        val nextSelected = if (updated.any {
                it.destination == _uiState.value.selectedDestination && it.visible
            }
        ) {
            _uiState.value.selectedDestination
        } else {
            firstVisible
        }
        _uiState.update {
            it.copy(
                sidebarTabs = updated,
                selectedDestination = nextSelected
            )
        }
    }

    fun moveSidebarTab(destination: TvNavDestination, delta: Int) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(appContext)
        val updated = TvSidebarPrefs.moveTab(_uiState.value.sidebarTabs, destination, delta)
        TvSidebarPrefs.saveTabs(prefs, updated)
        _uiState.update { it.copy(sidebarTabs = updated) }
    }

    fun toggleShortsBlocked() {
        val prefs = PreferenceManager.getDefaultSharedPreferences(appContext)
        val hideShortsNow = !_uiState.value.shortsBlocked

        val showTabsKey = appContext.getString(R.string.show_channel_tabs_key)
        val shortsShowVal = appContext.getString(R.string.show_channel_tabs_shorts)
        val currentShowTabs = prefs.getStringSet(showTabsKey, null)?.toMutableSet()
            ?: ChannelTab.SHOW_KEYS.toMutableSet()
        if (hideShortsNow) {
            currentShowTabs.remove(shortsShowVal)
        } else {
            currentShowTabs.add(shortsShowVal)
        }

        val fetchTabsKey = appContext.getString(R.string.feed_fetch_channel_tabs_key)
        val shortsFetchVal = appContext.getString(R.string.fetch_channel_tabs_shorts)
        val currentFetchTabs = prefs.getStringSet(fetchTabsKey, null)?.toMutableSet()
            ?: ChannelTab.FETCH_KEYS.toMutableSet()
        if (hideShortsNow) {
            currentFetchTabs.remove(shortsFetchVal)
        } else {
            currentFetchTabs.add(shortsFetchVal)
        }

        prefs.edit()
            .putStringSet(showTabsKey, currentShowTabs)
            .putStringSet(fetchTabsKey, currentFetchTabs)
            .apply()

        _uiState.update { it.copy(shortsBlocked = hideShortsNow) }
        loadFeedStreams(_uiState.value.selectedFeedGroupId)
    }

    fun cycleTvInterfaceMode(): Boolean {
        val prefs = PreferenceManager.getDefaultSharedPreferences(appContext)
        val nextMode = when (_uiState.value.tvInterfaceMode) {
            AppearancePreferences.TV_INTERFACE_MODE_AUTO -> AppearancePreferences.TV_INTERFACE_MODE_ON
            AppearancePreferences.TV_INTERFACE_MODE_ON -> AppearancePreferences.TV_INTERFACE_MODE_OFF
            else -> AppearancePreferences.TV_INTERFACE_MODE_AUTO
        }
        prefs.edit()
            .putString(AppearancePreferences.KEY_TV_INTERFACE_MODE, nextMode)
            .apply()
        _uiState.update { it.copy(tvInterfaceMode = nextMode) }
        return nextMode == AppearancePreferences.TV_INTERFACE_MODE_OFF
    }

    fun selectFeedGroup(groupId: Long) {
        _uiState.update { it.copy(selectedFeedGroupId = groupId) }
        loadFeedStreams(groupId)
    }

    fun triggerFeedRefresh() {
        val groupId = _uiState.value.selectedFeedGroupId
        val intent = Intent(appContext, FeedLoadService::class.java).apply {
            putExtra(FeedLoadService.EXTRA_GROUP_ID, groupId)
        }
        ContextCompat.startForegroundService(appContext, intent)
        loadFeedStreams(groupId)
    }

    fun selectKiosk(kioskId: String) {
        _uiState.update { it.copy(selectedKioskId = kioskId) }
        loadKiosk(kioskId, forceReload = false)
    }

    fun reloadKiosk() {
        val kioskId = _uiState.value.selectedKioskId
        if (kioskId.isNotBlank()) {
            loadKiosk(kioskId, forceReload = true)
        } else {
            loadKioskForCurrentService(forceReload = true)
        }
    }

    fun loadMoreKioskItems() {
        val nextPage = kioskNextPage ?: return
        val url = kioskUrl ?: return
        if (_uiState.value.isKioskLoading) return

        val serviceId = _uiState.value.serviceId
        _uiState.update { it.copy(isKioskLoading = true) }
        kioskJob = viewModelScope.launch {
            try {
                val page = withContext(Dispatchers.IO) {
                    ExtractorHelper.getMoreKioskItems(serviceId, url, nextPage).await()
                }
                kioskNextPage = page.nextPage
                val filtered = TvShortsFilter.filterStreams(
                    page.items.orEmpty(),
                    hideShorts = TvShortsFilter.shouldHideShorts(appContext)
                ).map(::mapStreamInfoItem)

                _uiState.update { current ->
                    val existingUrls = current.kioskStreams.map { it.url }.toHashSet()
                    current.copy(
                        kioskStreams = current.kioskStreams +
                            filtered.filterNot { it.url in existingUrls },
                        isKioskLoading = false,
                        canLoadMoreKiosk = page.hasNextPage()
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isKioskLoading = false, kioskError = e.localizedMessage)
                }
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        suggestionsJob?.cancel()
        if (query.trim().length < 2) {
            _uiState.update { it.copy(searchSuggestions = emptyList()) }
            return
        }
        val serviceId = _uiState.value.serviceId
        suggestionsJob = viewModelScope.launch {
            try {
                val suggestions = withContext(Dispatchers.IO) {
                    ExtractorHelper.suggestionsFor(serviceId, query.trim()).await()
                }
                _uiState.update { it.copy(searchSuggestions = suggestions.take(8)) }
            } catch (_: Exception) {
                // Non-fatal suggestion error
            }
        }
    }

    fun selectSearchFilter(filterId: String) {
        _uiState.update { it.copy(selectedSearchFilter = filterId) }
        if (_uiState.value.searchQuery.isNotBlank()) {
            submitSearch(_uiState.value.searchQuery)
        }
    }

    fun submitSearch(query: String = _uiState.value.searchQuery) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return

        val filter = _uiState.value.selectedSearchFilter
        val contentFilters = if (filter == "all" || filter.isBlank()) {
            emptyList()
        } else {
            listOf(filter)
        }

        _uiState.update {
            it.copy(
                searchQuery = trimmed,
                searchSuggestions = emptyList(),
                isSearchLoading = true,
                searchError = null
            )
        }
        val serviceId = _uiState.value.serviceId
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            try {
                val searchInfo = withContext(Dispatchers.IO) {
                    ExtractorHelper.searchFor(serviceId, trimmed, contentFilters, "").await()
                }
                val filteredItems = TvShortsFilter.filterInfoItems(
                    searchInfo.relatedItems.orEmpty(),
                    hideShorts = TvShortsFilter.shouldHideShorts(appContext)
                )
                val streams = filteredItems
                    .filterIsInstance<StreamInfoItem>()
                    .map(::mapStreamInfoItem)
                val channels = filteredItems
                    .filterIsInstance<ChannelInfoItem>()
                    .map { ch ->
                        TvChannelCardItem(
                            serviceId = ch.serviceId,
                            url = ch.url,
                            name = ch.name.orEmpty(),
                            avatarUrl = ch.thumbnails.maxByOrNull { it.width }?.url,
                            subscriberCountText = if (ch.subscriberCount >= 0L) {
                                Localization.shortSubscriberCount(appContext, ch.subscriberCount)
                            } else {
                                ""
                            }
                        )
                    }
                val playlists = filteredItems
                    .filterIsInstance<PlaylistInfoItem>()
                    .mapIndexed { idx, pl ->
                        TvPlaylistCardItem(
                            id = idx.toLong(),
                            serviceId = pl.serviceId,
                            url = pl.url,
                            name = pl.name.orEmpty(),
                            uploader = pl.uploaderName.orEmpty(),
                            thumbnailUrl = pl.thumbnails.maxByOrNull { it.width }?.url,
                            streamCount = pl.streamCount,
                            isLocal = false
                        )
                    }

                _uiState.update {
                    it.copy(
                        searchResults = streams,
                        searchChannels = channels,
                        searchPlaylists = playlists,
                        isSearchLoading = false,
                        searchError = null
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSearchLoading = false,
                        searchError = e.localizedMessage ?: e.javaClass.simpleName
                    )
                }
            }
        }
    }

    fun openChannel(serviceId: Int, url: String, name: String) {
        channelJob?.cancel()
        currentChannelInfo = null
        channelTabHandlers = emptyList()
        _uiState.update {
            it.copy(
                channelDetail = TvChannelDetailState(
                    serviceId = serviceId,
                    url = url,
                    name = name,
                    isLoading = true
                ),
                playlistDetail = null
            )
        }

        channelJob = viewModelScope.launch {
            try {
                val info = withContext(Dispatchers.IO) {
                    ExtractorHelper.getChannelInfo(serviceId, url, false).await()
                }
                currentChannelInfo = info
                val subscribed = withContext(Dispatchers.IO) {
                    subscriptionManager.subscriptionTable()
                        .getSubscription(serviceId, url)
                        .awaitSingleOrNull() != null
                }

                // Strictly gate tabs via ChannelTabHelper to honor Shorts blocking!
                val prefs = PreferenceManager.getDefaultSharedPreferences(appContext)
                val visibleTabs = info.tabs.orEmpty().filter { tab ->
                    val filter = tab.contentFilters.firstOrNull() ?: return@filter false
                    ChannelTabHelper.isStreamsTab(filter) &&
                        ChannelTabHelper.showChannelTab(appContext, prefs, filter)
                }
                channelTabHandlers = visibleTabs

                val tabLabels = visibleTabs.mapIndexed { idx, tab ->
                    val filter = tab.contentFilters.firstOrNull().orEmpty()
                    val label = appContext.getString(ChannelTabHelper.getTranslationKey(filter))
                    idx.toString() to label
                }

                val subText = if (info.subscriberCount >= 0L) {
                    Localization.shortSubscriberCount(appContext, info.subscriberCount)
                } else {
                    ""
                }

                _uiState.update { state ->
                    state.copy(
                        channelDetail = TvChannelDetailState(
                            serviceId = serviceId,
                            url = info.url,
                            name = info.name.orEmpty(),
                            avatarUrl = info.avatars.maxByOrNull { it.width }?.url,
                            subscriberCountText = subText,
                            isSubscribed = subscribed,
                            tabs = tabLabels,
                            selectedTabIndex = 0,
                            isLoading = visibleTabs.isNotEmpty()
                        )
                    )
                }

                if (visibleTabs.isNotEmpty()) {
                    loadChannelTab(serviceId, 0)
                }
            } catch (e: Exception) {
                _uiState.update { state ->
                    state.copy(
                        channelDetail = state.channelDetail?.copy(
                            isLoading = false,
                            error = e.localizedMessage ?: e.javaClass.simpleName
                        )
                    )
                }
            }
        }
    }

    fun selectChannelTab(index: Int) {
        val detail = _uiState.value.channelDetail ?: return
        loadChannelTab(detail.serviceId, index)
    }

    fun toggleChannelSubscription() {
        val detail = _uiState.value.channelDetail ?: return
        val info = currentChannelInfo ?: return
        viewModelScope.launch(Dispatchers.IO) {
            if (detail.isSubscribed) {
                subscriptionManager.deleteSubscription(detail.serviceId, detail.url).await()
                _uiState.update { state ->
                    state.copy(channelDetail = state.channelDetail?.copy(isSubscribed = false))
                }
            } else {
                subscriptionManager.insertSubscription(SubscriptionEntity.from(info))
                _uiState.update { state ->
                    state.copy(channelDetail = state.channelDetail?.copy(isSubscribed = true))
                }
            }
        }
    }

    fun openPlaylist(playlist: TvPlaylistCardItem) {
        playlistJob?.cancel()
        _uiState.update {
            it.copy(
                playlistDetail = TvPlaylistDetailState(
                    id = playlist.id,
                    serviceId = playlist.serviceId,
                    url = playlist.url,
                    name = playlist.name,
                    isLocal = playlist.isLocal,
                    isLoading = true
                ),
                channelDetail = null
            )
        }

        playlistJob = viewModelScope.launch {
            try {
                val streams = if (playlist.isLocal) {
                    withContext(Dispatchers.IO) {
                        localPlaylistManager.getPlaylistStreams(playlist.id)
                            .firstOrError()
                            .await()
                            .map { entry ->
                                val item = entry.toStreamInfoItem()
                                mapStreamInfoItem(item)
                            }
                    }
                } else {
                    val playlistUrl = playlist.url.orEmpty()
                    val info = withContext(Dispatchers.IO) {
                        ExtractorHelper.getPlaylistInfo(playlist.serviceId, playlistUrl, false)
                            .await()
                    }
                    TvShortsFilter.filterStreams(
                        info.relatedItems.orEmpty(),
                        hideShorts = TvShortsFilter.shouldHideShorts(appContext)
                    ).map(::mapStreamInfoItem)
                }

                _uiState.update { state ->
                    state.copy(
                        playlistDetail = state.playlistDetail?.copy(
                            streams = streams,
                            isLoading = false,
                            error = null
                        )
                    )
                }
            } catch (e: Exception) {
                _uiState.update { state ->
                    state.copy(
                        playlistDetail = state.playlistDetail?.copy(
                            isLoading = false,
                            error = e.localizedMessage ?: e.javaClass.simpleName
                        )
                    )
                }
            }
        }
    }

    fun closeDrillDown() {
        _uiState.update { it.copy(channelDetail = null, playlistDetail = null) }
    }

    fun openActionMenu(item: TvStreamCardItem) {
        _uiState.update { it.copy(actionMenuStream = item) }
    }

    fun closeActionMenu() {
        _uiState.update { it.copy(actionMenuStream = null) }
    }

    fun openPlaylistPicker(item: TvStreamCardItem) {
        _uiState.update { it.copy(actionMenuStream = null, playlistPickerStream = item) }
    }

    fun closePlaylistPicker() {
        _uiState.update { it.copy(playlistPickerStream = null) }
    }

    fun addStreamToLocalPlaylist(playlistId: Long, stream: TvStreamCardItem) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                localPlaylistManager.appendToPlaylist(playlistId, listOf(toStreamEntity(stream)))
                    .awaitSingleOrNull()
            }
        }
    }

    fun createQuickPlaylistWithStream(name: String, stream: TvStreamCardItem) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                localPlaylistManager.createPlaylist(name, listOf(toStreamEntity(stream)))
                    .awaitSingleOrNull()
            }
        }
    }

    private fun toStreamEntity(stream: TvStreamCardItem): StreamEntity = StreamEntity(
        serviceId = stream.serviceId,
        url = stream.url,
        title = stream.title,
        streamType = if (stream.isLive) StreamType.LIVE_STREAM else StreamType.VIDEO_STREAM,
        duration = stream.durationSec.coerceAtLeast(0L),
        uploader = stream.uploaderName,
        uploaderUrl = stream.uploaderUrl,
        thumbnailUrl = stream.thumbnailUrl
    )

    fun openServicePicker() {
        _uiState.update { it.copy(showServicePicker = true) }
    }

    fun closeServicePicker() {
        _uiState.update { it.copy(showServicePicker = false) }
    }

    fun selectService(serviceId: Int) {
        ServiceHelper.setSelectedServiceId(appContext, serviceId)
        refreshServiceMetadata()
        _uiState.update {
            it.copy(
                kioskStreams = emptyList(),
                searchResults = emptyList(),
                searchSuggestions = emptyList(),
                channelDetail = null,
                playlistDetail = null
            )
        }
        if (_uiState.value.selectedDestination == TvNavDestination.TRENDING) {
            loadKioskForCurrentService(forceReload = true)
        }
    }

    fun buildPlayQueue(streams: List<TvStreamCardItem>, startIndex: Int): PlayQueue {
        val items = streams.map { card ->
            StreamInfoItem(
                card.serviceId,
                card.url,
                card.title,
                if (card.isLive) StreamType.LIVE_STREAM else StreamType.VIDEO_STREAM
            ).apply {
                duration = card.durationSec
                uploaderName = card.uploaderName
                uploaderUrl = card.uploaderUrl
            }
        }
        return SinglePlayQueue(items, startIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0)))
    }

    private fun loadChannelTab(serviceId: Int, tabIndex: Int) {
        val handler = channelTabHandlers.getOrNull(tabIndex) ?: return
        _uiState.update { state ->
            state.copy(
                channelDetail = state.channelDetail?.copy(
                    selectedTabIndex = tabIndex,
                    isLoading = true,
                    error = null
                )
            )
        }
        channelJob?.cancel()
        channelJob = viewModelScope.launch {
            try {
                val tabInfo = withContext(Dispatchers.IO) {
                    ExtractorHelper.getChannelTab(serviceId, handler, false).await()
                }
                val filtered = TvShortsFilter.filterInfoItems(
                    tabInfo.relatedItems.orEmpty(),
                    hideShorts = TvShortsFilter.shouldHideShorts(appContext)
                ).filterIsInstance<StreamInfoItem>().map(::mapStreamInfoItem)

                _uiState.update { state ->
                    state.copy(
                        channelDetail = state.channelDetail?.copy(
                            streams = filtered,
                            isLoading = false
                        )
                    )
                }
            } catch (e: Exception) {
                _uiState.update { state ->
                    state.copy(
                        channelDetail = state.channelDetail?.copy(
                            isLoading = false,
                            error = e.localizedMessage ?: e.javaClass.simpleName
                        )
                    )
                }
            }
        }
    }

    private fun refreshServiceMetadata() {
        val selectedId = ServiceHelper.getSelectedServiceId(appContext)
        val serviceName = ServiceHelper.getNameOfServiceById(selectedId)
        val serviceOptions = ServiceList.all().map { svc ->
            TvServiceOption(
                serviceId = svc.serviceId,
                name = svc.serviceInfo.name,
                iconRes = ServiceHelper.getIcon(svc.serviceId),
                selected = svc.serviceId == selectedId
            )
        }
        val shortsBlocked = TvShortsFilter.shouldHideShorts(appContext)

        val kioskTabs = runCatching {
            val kioskList = NewPipe.getService(selectedId).kioskList
            kioskList.availableKiosks.map { id ->
                TvKioskTab(
                    id = id,
                    name = KioskTranslator.getTranslatedKioskName(id, appContext)
                )
            }
        }.getOrDefault(emptyList())

        val defaultKioskId = runCatching {
            NewPipe.getService(selectedId).kioskList.defaultKioskId
        }.getOrDefault(kioskTabs.firstOrNull()?.id.orEmpty())

        val searchFilters = runCatching {
            val rawFilters = NewPipe.getService(selectedId).searchQHFactory.availableContentFilter
            val seenLabels = HashSet<String>()
            buildList {
                val allLabel = appContext.getString(R.string.all)
                seenLabels.add(allLabel.lowercase())
                add("all" to allLabel)
                rawFilters.forEach { f ->
                    if (f != "all") {
                        val label = ServiceHelper.getTranslatedFilterString(f, appContext)
                        if (seenLabels.add(label.lowercase())) {
                            add(f to label)
                        }
                    }
                }
            }
        }.getOrDefault(listOf("all" to appContext.getString(R.string.all)))

        val prefs = PreferenceManager.getDefaultSharedPreferences(appContext)
        val sidebarTabs = TvSidebarPrefs.loadTabs(prefs)
        val tvMode = prefs.getString(
            AppearancePreferences.KEY_TV_INTERFACE_MODE,
            AppearancePreferences.DEFAULT_TV_INTERFACE_MODE
        ) ?: AppearancePreferences.DEFAULT_TV_INTERFACE_MODE

        _uiState.update { current ->
            val selectedDest = if (sidebarTabs.any {
                    it.destination == current.selectedDestination && it.visible
                }
            ) {
                current.selectedDestination
            } else {
                sidebarTabs.firstOrNull { it.visible }?.destination ?: TvNavDestination.SEARCH
            }
            current.copy(
                selectedDestination = selectedDest,
                sidebarTabs = sidebarTabs,
                tvInterfaceMode = tvMode,
                serviceId = selectedId,
                serviceName = serviceName,
                services = serviceOptions,
                shortsBlocked = shortsBlocked,
                kioskTabs = kioskTabs,
                selectedKioskId = defaultKioskId,
                searchFilters = searchFilters,
                selectedSearchFilter = "all"
            )
        }
    }

    private fun observeFeedGroups() {
        viewModelScope.launch {
            feedManager.groups()
                .asFlow()
                .catch { /* ignore db observe error */ }
                .collect { groups ->
                    val chips = buildList {
                        add(
                            TvFeedGroupChip(
                                id = FeedGroupEntity.GROUP_ALL_ID,
                                name = appContext.getString(R.string.all)
                            )
                        )
                        groups.forEach { group ->
                            add(TvFeedGroupChip(id = group.uid, name = group.name))
                        }
                    }
                    _uiState.update { it.copy(feedGroups = chips) }
                }
        }
    }

    private fun loadFeedStreams(groupId: Long) {
        feedJob?.cancel()
        _uiState.update { it.copy(isFeedLoading = true) }
        feedJob = viewModelScope.launch {
            try {
                val streams = withContext(Dispatchers.IO) {
                    feedManager.getStreams(
                        groupId = groupId,
                        includePlayedStreams = true,
                        includePartiallyPlayedStreams = true,
                        includeFutureStreams = false
                    ).awaitSingleOrNull().orEmpty()
                }
                val hideShorts = TvShortsFilter.shouldHideShorts(appContext)
                val cards = streams.mapNotNull { entry ->
                    val s = entry.stream
                    if (hideShorts && TvShortsFilter.isShortUrl(s.url)) {
                        return@mapNotNull null
                    }
                    val viewsText = if ((s.viewCount ?: -1L) >= 0L) {
                        Localization.shortViewCount(appContext, s.viewCount ?: 0L)
                    } else {
                        ""
                    }
                    val dateText = s.uploadDate?.let { Localization.relativeTime(it) }
                        ?: s.textualUploadDate.orEmpty()
                    TvStreamCardItem(
                        serviceId = s.serviceId,
                        url = s.url,
                        title = s.title,
                        uploaderName = s.uploader,
                        uploaderUrl = s.uploaderUrl,
                        durationSec = s.duration,
                        progressMs = entry.stateProgressMillis ?: 0L,
                        viewCountText = viewsText,
                        uploadDateText = dateText,
                        thumbnailUrl = s.thumbnailUrl,
                        isLive = s.streamType == StreamType.LIVE_STREAM ||
                            s.streamType == StreamType.AUDIO_LIVE_STREAM
                    )
                }
                _uiState.update { it.copy(feedStreams = cards, isFeedLoading = false) }
            } catch (_: Exception) {
                _uiState.update { it.copy(isFeedLoading = false) }
            }
        }
    }

    private fun loadKioskForCurrentService(forceReload: Boolean) {
        val kioskId = _uiState.value.selectedKioskId.ifBlank {
            _uiState.value.kioskTabs.firstOrNull()?.id.orEmpty()
        }
        if (kioskId.isNotBlank()) {
            loadKiosk(kioskId, forceReload)
        }
    }

    private fun loadKiosk(kioskId: String, forceReload: Boolean) {
        kioskJob?.cancel()
        kioskNextPage = null
        val serviceId = _uiState.value.serviceId
        _uiState.update { it.copy(isKioskLoading = true, kioskError = null) }

        kioskJob = viewModelScope.launch {
            try {
                val url = withContext(Dispatchers.IO) {
                    val kioskList = NewPipe.getService(serviceId).kioskList
                    kioskList.getListLinkHandlerFactoryByType(kioskId).fromId(kioskId).url
                }
                kioskUrl = url
                val info = withContext(Dispatchers.IO) {
                    ExtractorHelper.getKioskInfo(serviceId, url, forceReload).await()
                }
                kioskNextPage = info.nextPage
                val filtered = TvShortsFilter.filterStreams(
                    info.relatedItems.orEmpty(),
                    hideShorts = TvShortsFilter.shouldHideShorts(appContext)
                ).map(::mapStreamInfoItem)

                _uiState.update {
                    it.copy(
                        kioskStreams = filtered,
                        isKioskLoading = false,
                        kioskError = null,
                        canLoadMoreKiosk = info.hasNextPage()
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isKioskLoading = false,
                        kioskError = e.localizedMessage ?: e.javaClass.simpleName
                    )
                }
            }
        }
    }

    private fun observeSubscriptions() {
        viewModelScope.launch {
            subscriptionManager.subscriptions()
                .asFlow()
                .catch { /* ignore db observe error */ }
                .collect { subs ->
                    val cards = subs.mapNotNull { entity ->
                        val channelUrl = entity.url ?: return@mapNotNull null
                        val subText = entity.subscriberCount?.takeIf { it >= 0L }?.let {
                            Localization.shortSubscriberCount(appContext, it)
                        }.orEmpty()
                        TvChannelCardItem(
                            serviceId = entity.serviceId,
                            url = channelUrl,
                            name = entity.name.orEmpty(),
                            avatarUrl = entity.avatarUrl,
                            subscriberCountText = subText
                        )
                    }
                    _uiState.update { it.copy(subscriptions = cards) }
                }
        }
    }

    private fun observePlaylists() {
        viewModelScope.launch {
            combine(
                localPlaylistManager.getPlaylists().asFlow().catch { emit(mutableListOf()) },
                remotePlaylistManager.playlists.asFlow().catch { emit(mutableListOf()) }
            ) { local, remote ->
                val localCards = local.map { entry ->
                    TvPlaylistCardItem(
                        id = entry.uid,
                        serviceId = _uiState.value.serviceId,
                        url = null,
                        name = entry.orderingName.orEmpty(),
                        thumbnailUrl = entry.thumbnailUrl,
                        streamCount = entry.streamCount,
                        isLocal = true
                    )
                }
                val remoteCards = remote.map { entry ->
                    TvPlaylistCardItem(
                        id = entry.uid,
                        serviceId = entry.serviceId,
                        url = entry.url,
                        name = entry.orderingName.orEmpty(),
                        uploader = entry.uploader.orEmpty(),
                        thumbnailUrl = entry.thumbnailUrl,
                        streamCount = entry.streamCount ?: -1L,
                        isLocal = false
                    )
                }
                localCards + remoteCards
            }.collect { combined ->
                _uiState.update { it.copy(playlists = combined) }
            }
        }
    }

    private fun observeHistory() {
        viewModelScope.launch {
            historyManager.getStreamHistorySortedById()
                .asFlow()
                .catch { /* ignore db observe error */ }
                .collect { entries ->
                    val hideShorts = TvShortsFilter.shouldHideShorts(appContext)
                    val cards = entries.mapNotNull { entry ->
                        val s = entry.streamEntity
                        if (hideShorts && TvShortsFilter.isShortUrl(s.url)) {
                            return@mapNotNull null
                        }
                        TvStreamCardItem(
                            serviceId = s.serviceId,
                            url = s.url,
                            title = s.title,
                            uploaderName = s.uploader,
                            uploaderUrl = s.uploaderUrl,
                            durationSec = s.duration,
                            uploadDateText = Localization.relativeTime(entry.accessDate),
                            thumbnailUrl = s.thumbnailUrl,
                            isLive = s.streamType == StreamType.LIVE_STREAM ||
                                s.streamType == StreamType.AUDIO_LIVE_STREAM
                        )
                    }
                    _uiState.update { it.copy(historyStreams = cards) }
                }
        }
    }

    private fun mapStreamInfoItem(item: StreamInfoItem): TvStreamCardItem {
        val viewsText = if (item.viewCount >= 0L) {
            Localization.shortViewCount(appContext, item.viewCount)
        } else {
            ""
        }
        val dateText = Localization.relativeTimeOrTextual(
            appContext,
            item.uploadDate,
            item.textualUploadDate
        ).orEmpty()
        return TvStreamCardItem(
            serviceId = item.serviceId,
            url = item.url,
            title = item.name.orEmpty(),
            uploaderName = item.uploaderName.orEmpty(),
            uploaderUrl = item.uploaderUrl,
            durationSec = item.duration,
            viewCountText = viewsText,
            uploadDateText = dateText,
            thumbnailUrl = item.thumbnails.maxByOrNull { it.width }?.url,
            isLive = item.streamType == StreamType.LIVE_STREAM ||
                item.streamType == StreamType.AUDIO_LIVE_STREAM
        )
    }
}
