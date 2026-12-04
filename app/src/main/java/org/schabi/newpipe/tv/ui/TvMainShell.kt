/*
 * SPDX-FileCopyrightText: 2026 NewPipe contributors <https://newpipe.net>
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package org.schabi.newpipe.tv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.OutlinedButton
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import net.newpipe.app.navigation.Destination
import org.schabi.newpipe.R
import org.schabi.newpipe.tv.theme.TvDimens

interface TvMainShellCallbacks {
    fun onSelectDestination(destination: TvNavDestination)
    fun onSelectFeedGroup(groupId: Long)
    fun onRefreshFeed()
    fun onSelectKiosk(kioskId: String)
    fun onReloadKiosk()
    fun onLoadMoreKiosk()
    fun onSearchQueryChange(query: String)
    fun onSelectSearchFilter(filterId: String)
    fun onSubmitSearch(query: String)
    fun onStartVoiceSearch()
    fun onPlayStream(stream: TvStreamCardItem, contextList: List<TvStreamCardItem>, index: Int)
    fun onPlayNext(stream: TvStreamCardItem)
    fun onEnqueue(stream: TvStreamCardItem)
    fun onOpenPlaylistPicker(stream: TvStreamCardItem)
    fun onClosePlaylistPicker()
    fun onAddStreamToPlaylist(playlistId: Long, stream: TvStreamCardItem)
    fun onCreateQuickPlaylist(stream: TvStreamCardItem)
    fun onOpenChannel(serviceId: Int, url: String, name: String)
    fun onSelectChannelTab(index: Int)
    fun onToggleSubscribe()
    fun onOpenPlaylist(playlist: TvPlaylistCardItem)
    fun onPlayAllPlaylist(streams: List<TvStreamCardItem>, shuffle: Boolean)
    fun onCloseDrillDown()
    fun onOpenActionMenu(stream: TvStreamCardItem)
    fun onCloseActionMenu()
    fun onOpenServicePicker()
    fun onCloseServicePicker()
    fun onSelectService(serviceId: Int)
    fun onOpenTvSettings()
    fun onToggleSidebarTab(destination: TvNavDestination)
    fun onMoveSidebarTab(destination: TvNavDestination, delta: Int)
    fun onToggleShortsBlocked()
    fun onCycleTvInterfaceMode()
    fun onOpenFullSettings(destination: Destination)
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun TvMainShell(
    state: TvBrowseUiState,
    callbacks: TvMainShellCallbacks
) {
    var railHasFocus by remember { mutableStateOf(false) }
    var isTypingInSearch by remember { mutableStateOf(false) }
    val selectedRailItemFocusRequester = remember { FocusRequester() }
    val contentFocusRequester = remember { FocusRequester() }

    val visibleTabs = remember(state.sidebarTabs) {
        state.sidebarTabs.filter { it.visible }.map { it.destination }
    }

    val railWidth by animateDpAsState(
        targetValue = if (railHasFocus) {
            TvDimens.NavRailExpandedWidth
        } else {
            TvDimens.NavRailCollapsedWidth
        },
        label = "navRailWidth"
    )

    LaunchedEffect(Unit) {
        runCatching { selectedRailItemFocusRequester.requestFocus() }
    }

    val canInterceptBack = state.playlistPickerStream != null ||
        state.actionMenuStream != null ||
        state.showServicePicker ||
        state.channelDetail != null ||
        state.playlistDetail != null ||
        !railHasFocus

    fun handleBackAction(): Boolean = when {
        state.playlistPickerStream != null -> {
            callbacks.onClosePlaylistPicker()
            true
        }

        state.actionMenuStream != null -> {
            callbacks.onCloseActionMenu()
            true
        }

        state.showServicePicker -> {
            callbacks.onCloseServicePicker()
            true
        }

        state.channelDetail != null || state.playlistDetail != null -> {
            callbacks.onCloseDrillDown()
            runCatching { selectedRailItemFocusRequester.requestFocus() }
            true
        }

        !railHasFocus -> {
            runCatching { selectedRailItemFocusRequester.requestFocus() }
            true
        }

        else -> false
    }

    BackHandler(enabled = canInterceptBack) {
        handleBackAction()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown) {
                    val isBackOrEsc = event.key == Key.Back ||
                        event.key == Key.Escape ||
                        event.key == Key.ButtonB ||
                        ((event.key == Key.Backspace || event.key == Key.B) && !isTypingInSearch)
                    if (isBackOrEsc) {
                        handleBackAction()
                    } else {
                        false
                    }
                } else {
                    false
                }
            }
    ) {
        // Main 10-foot Content Canvas (fixed horizontal bounds -> ZERO grid relayout when rail expands!)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = TvDimens.NavRailCollapsedWidth + 24.dp,
                    end = TvDimens.OverscanHorizontal,
                    top = TvDimens.OverscanVertical,
                    bottom = TvDimens.OverscanVertical
                )
                .focusRestorer()
                .focusRequester(contentFocusRequester)
        ) {
            when {
                state.showTvSettings -> TvSettingsContent(
                    state = state,
                    callbacks = callbacks
                )

                state.channelDetail != null -> TvChannelDetailContent(
                    detail = state.channelDetail,
                    callbacks = callbacks
                )

                state.playlistDetail != null -> TvPlaylistDetailContent(
                    detail = state.playlistDetail,
                    callbacks = callbacks
                )

                else -> when (state.selectedDestination) {
                    TvNavDestination.FEED -> TvFeedContent(state, callbacks)

                    TvNavDestination.TRENDING -> TvTrendingContent(state, callbacks)

                    TvNavDestination.SUBSCRIPTIONS -> TvSubscriptionsContent(state, callbacks)

                    TvNavDestination.PLAYLISTS -> TvPlaylistsContent(state, callbacks)

                    TvNavDestination.HISTORY -> TvHistoryContent(state, callbacks)

                    TvNavDestination.SEARCH -> TvSearchContent(
                        state = state,
                        callbacks = callbacks,
                        onSearchInputFocusChange = { isTypingInSearch = it }
                    )
                }
            }
        }

        if (railHasFocus) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x55000000))
                    .zIndex(1f)
            )
        }

        // Persistent Left Navigation Rail (overlays content smoothly with zero grid thrashing)
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .width(railWidth)
                .fillMaxHeight()
                .zIndex(2f)
                .background(Color(0xF514141A))
                .padding(
                    start = 12.dp,
                    end = 12.dp,
                    top = TvDimens.OverscanVertical,
                    bottom = TvDimens.OverscanVertical
                )
                .onFocusChanged { railHasFocus = it.hasFocus }
                .focusRestorer(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                visibleTabs.forEach { destination ->
                    val isSelectedDest = state.selectedDestination == destination &&
                        !state.showTvSettings
                    TvNavRailItem(
                        iconRes = destination.iconRes,
                        label = stringResource(destination.labelRes),
                        expanded = railHasFocus,
                        selected = isSelectedDest &&
                            state.channelDetail == null &&
                            state.playlistDetail == null,
                        modifier = if (isSelectedDest) {
                            Modifier.focusRequester(selectedRailItemFocusRequester)
                        } else {
                            Modifier
                        },
                        onClick = {
                            callbacks.onSelectDestination(destination)
                        }
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val activeServiceIcon = state.services
                    .firstOrNull { it.selected }?.iconRes ?: R.drawable.ic_smart_display
                TvNavRailItem(
                    iconRes = activeServiceIcon,
                    label = state.serviceName.ifBlank {
                        stringResource(R.string.tv_nav_switch_service)
                    },
                    expanded = railHasFocus,
                    selected = false,
                    onClick = callbacks::onOpenServicePicker
                )
                TvNavRailItem(
                    iconRes = R.drawable.ic_settings,
                    label = stringResource(R.string.settings),
                    expanded = railHasFocus,
                    selected = state.showTvSettings,
                    modifier = if (state.showTvSettings) {
                        Modifier.focusRequester(selectedRailItemFocusRequester)
                    } else {
                        Modifier
                    },
                    onClick = callbacks::onOpenTvSettings
                )
            }
        }

        // Context Action Drawer (replaces long-press-only menus)
        state.actionMenuStream?.let { stream ->
            TvVideoActionDrawer(
                item = stream,
                onPlayNow = { callbacks.onPlayStream(stream, listOf(stream), 0) },
                onPlayNext = { callbacks.onPlayNext(stream) },
                onEnqueue = { callbacks.onEnqueue(stream) },
                onSaveToPlaylist = { callbacks.onOpenPlaylistPicker(stream) },
                onOpenChannel = stream.uploaderUrl?.takeIf { it.isNotBlank() }?.let { url ->
                    { callbacks.onOpenChannel(stream.serviceId, url, stream.uploaderName) }
                },
                onDismiss = callbacks::onCloseActionMenu
            )
        }

        // Save to Playlist Side Picker
        state.playlistPickerStream?.let { stream ->
            TvPlaylistPickerOverlay(
                streamTitle = stream.title,
                localPlaylists = state.playlists.filter { it.isLocal },
                onSelectPlaylist = { playlistId ->
                    callbacks.onAddStreamToPlaylist(playlistId, stream)
                },
                onCreateQuickPlaylist = { callbacks.onCreateQuickPlaylist(stream) },
                onDismiss = callbacks::onClosePlaylistPicker
            )
        }

        // Service Switcher Modal
        if (state.showServicePicker) {
            TvServicePickerOverlay(
                services = state.services,
                onSelectService = callbacks::onSelectService,
                onDismiss = callbacks::onCloseServicePicker
            )
        }
    }
}

@Composable
private fun TvNavRailItem(
    iconRes: Int,
    label: String,
    expanded: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp),
        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(10.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                Color.Transparent
            },
            focusedContainerColor = Color.White,
            contentColor = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
            focusedContentColor = Color(0xFF0F0F12)
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.04f),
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
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = label,
                modifier = Modifier.size(22.dp)
            )
            if (expanded) {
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
}

@Composable
private fun TvFeedContent(
    state: TvBrowseUiState,
    callbacks: TvMainShellCallbacks
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.fragment_feed_title),
                fontSize = TvDimens.TitleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            TvSelectableChip(
                label = stringResource(R.string.tv_refresh_feed),
                selected = false,
                onClick = callbacks::onRefreshFeed
            )
        }

        if (state.feedGroups.size > 1) {
            Spacer(modifier = Modifier.height(12.dp))
            TvChipBar(
                chips = state.feedGroups.map { it.id.toString() to it.name },
                selectedId = state.selectedFeedGroupId.toString(),
                onSelect = { id -> id.toLongOrNull()?.let(callbacks::onSelectFeedGroup) }
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        when {
            state.isFeedLoading && state.feedStreams.isEmpty() -> {
                TvEmptyOrErrorView(title = stringResource(R.string.tv_player_buffering))
            }

            state.feedStreams.isEmpty() -> {
                TvEmptyOrErrorView(
                    title = stringResource(R.string.tv_feed_empty_title),
                    subtitle = stringResource(R.string.tv_feed_empty_hint),
                    actionLabel = stringResource(R.string.tv_refresh_feed),
                    onAction = callbacks::onRefreshFeed
                )
            }

            else -> {
                TvStreamGrid(
                    streams = state.feedStreams,
                    onPlay = callbacks::onPlayStream,
                    onOpenActions = callbacks::onOpenActionMenu
                )
            }
        }
    }
}

@Composable
private fun TvTrendingContent(
    state: TvBrowseUiState,
    callbacks: TvMainShellCallbacks
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${state.serviceName} • ${stringResource(R.string.tv_nav_trending)}",
                fontSize = TvDimens.TitleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            TvSelectableChip(
                label = stringResource(R.string.tv_refresh_feed),
                selected = false,
                onClick = callbacks::onReloadKiosk
            )
        }

        if (state.kioskTabs.size > 1) {
            Spacer(modifier = Modifier.height(12.dp))
            TvChipBar(
                chips = state.kioskTabs.map { it.id to it.name },
                selectedId = state.selectedKioskId,
                onSelect = callbacks::onSelectKiosk
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        when {
            state.kioskError != null && state.kioskStreams.isEmpty() -> {
                TvEmptyOrErrorView(
                    title = stringResource(R.string.general_error),
                    subtitle = state.kioskError,
                    actionLabel = stringResource(R.string.retry),
                    onAction = callbacks::onReloadKiosk
                )
            }

            state.isKioskLoading && state.kioskStreams.isEmpty() -> {
                TvEmptyOrErrorView(title = stringResource(R.string.tv_player_buffering))
            }

            else -> {
                TvStreamGrid(
                    streams = state.kioskStreams,
                    onPlay = callbacks::onPlayStream,
                    onOpenActions = callbacks::onOpenActionMenu,
                    onNearEnd = if (state.canLoadMoreKiosk) callbacks::onLoadMoreKiosk else null
                )
            }
        }
    }
}

@Composable
private fun TvSubscriptionsContent(
    state: TvBrowseUiState,
    callbacks: TvMainShellCallbacks
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = stringResource(R.string.tab_subscriptions),
            fontSize = TvDimens.TitleLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(16.dp))

        if (state.subscriptions.isEmpty()) {
            TvEmptyOrErrorView(
                title = stringResource(R.string.no_channel_subscribed_yet),
                subtitle = stringResource(R.string.tv_subscriptions_empty_hint)
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                horizontalArrangement = Arrangement.spacedBy(TvDimens.ItemSpacing),
                verticalArrangement = Arrangement.spacedBy(TvDimens.ItemSpacing),
                contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                itemsIndexed(state.subscriptions, key = { _, ch -> ch.url }) { _, channel ->
                    TvChannelCard(
                        item = channel,
                        onClick = {
                            callbacks.onOpenChannel(channel.serviceId, channel.url, channel.name)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun TvPlaylistsContent(
    state: TvBrowseUiState,
    callbacks: TvMainShellCallbacks
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = stringResource(R.string.tab_bookmarks),
            fontSize = TvDimens.TitleLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(16.dp))

        if (state.playlists.isEmpty()) {
            TvEmptyOrErrorView(
                title = stringResource(R.string.no_playlist_bookmarked_yet)
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                horizontalArrangement = Arrangement.spacedBy(TvDimens.ItemSpacing),
                verticalArrangement = Arrangement.spacedBy(TvDimens.ItemSpacing),
                contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                itemsIndexed(
                    state.playlists,
                    key = { _, p -> "${p.isLocal}_${p.id}_${p.url}" }
                ) { _, playlist ->
                    TvPlaylistCard(
                        item = playlist,
                        onClick = { callbacks.onOpenPlaylist(playlist) }
                    )
                }
            }
        }
    }
}

@Composable
private fun TvHistoryContent(
    state: TvBrowseUiState,
    callbacks: TvMainShellCallbacks
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = stringResource(R.string.action_history),
            fontSize = TvDimens.TitleLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(16.dp))

        if (state.historyStreams.isEmpty()) {
            TvEmptyOrErrorView(
                title = stringResource(R.string.empty_list_subtitle)
            )
        } else {
            TvStreamGrid(
                streams = state.historyStreams,
                onPlay = callbacks::onPlayStream,
                onOpenActions = callbacks::onOpenActionMenu
            )
        }
    }
}

@Composable
private fun TvSearchContent(
    state: TvBrowseUiState,
    callbacks: TvMainShellCallbacks,
    onSearchInputFocusChange: (Boolean) -> Unit
) {
    var inputFocused by remember { mutableStateOf(false) }
    var showOnScreenKeyboard by remember { mutableStateOf(true) }
    var pendingFocusResults by remember { mutableStateOf(false) }

    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val keyboardFocusRequester = remember { FocusRequester() }
    val suggestionsFocusRequester = remember { FocusRequester() }
    val resultsFocusRequester = remember { FocusRequester() }

    fun submitAndDismissIme(query: String) {
        val trimmed = query.trim()
        keyboardController?.hide()
        focusManager.clearFocus(force = true)
        if (trimmed.isNotEmpty()) {
            showOnScreenKeyboard = false
            pendingFocusResults = true
            callbacks.onSubmitSearch(trimmed)
        }
    }

    val hasAnyResults = state.searchResults.isNotEmpty() ||
        state.searchChannels.isNotEmpty() ||
        state.searchPlaylists.isNotEmpty()

    LaunchedEffect(pendingFocusResults, state.isSearchLoading, hasAnyResults) {
        if (pendingFocusResults && !state.isSearchLoading && hasAnyResults) {
            pendingFocusResults = false
            runCatching { resultsFocusRequester.requestFocus() }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.search),
                fontSize = TvDimens.TitleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            TvSelectableChip(
                label = stringResource(R.string.tv_toggle_keyboard),
                selected = showOnScreenKeyboard,
                onClick = { showOnScreenKeyboard = !showOnScreenKeyboard }
            )
        }
        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .background(
                        MaterialTheme.colorScheme.surface,
                        RoundedCornerShape(10.dp)
                    )
                    .border(
                        width = if (inputFocused) TvDimens.FocusBorderWidth else 1.dp,
                        color = if (inputFocused) Color.White else MaterialTheme.colorScheme.border,
                        shape = RoundedCornerShape(10.dp)
                    )
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (state.searchQuery.isEmpty()) {
                    Text(
                        text = stringResource(R.string.tv_search_hint),
                        fontSize = TvDimens.BodyText,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                BasicTextField(
                    value = state.searchQuery,
                    onValueChange = callbacks::onSearchQueryChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        color = Color.White,
                        fontSize = TvDimens.BodyText
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = { submitAndDismissIme(state.searchQuery) },
                        onDone = { submitAndDismissIme(state.searchQuery) },
                        onGo = { submitAndDismissIme(state.searchQuery) },
                        onNext = { submitAndDismissIme(state.searchQuery) },
                        onSend = { submitAndDismissIme(state.searchQuery) }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged {
                            inputFocused = it.isFocused
                            onSearchInputFocusChange(it.isFocused)
                        }
                        .onPreviewKeyEvent { event ->
                            if (event.type == KeyEventType.KeyDown) {
                                when (event.key) {
                                    Key.Enter, Key.NumPadEnter -> {
                                        submitAndDismissIme(state.searchQuery)
                                        true
                                    }

                                    Key.Back, Key.Escape -> {
                                        keyboardController?.hide()
                                        focusManager.clearFocus(force = true)
                                        true
                                    }

                                    Key.DirectionDown -> {
                                        keyboardController?.hide()
                                        false
                                    }

                                    else -> false
                                }
                            } else {
                                false
                            }
                        }
                )
            }

            Button(onClick = { submitAndDismissIme(state.searchQuery) }) {
                Text(text = stringResource(R.string.search), fontSize = TvDimens.BodyText)
            }

            OutlinedButton(
                onClick = {
                    keyboardController?.hide()
                    callbacks.onStartVoiceSearch()
                }
            ) {
                Text(text = stringResource(R.string.tv_voice_search), fontSize = TvDimens.BodyText)
            }
        }

        if (state.searchFilters.size > 1) {
            Spacer(modifier = Modifier.height(10.dp))
            TvChipBar(
                chips = state.searchFilters,
                selectedId = state.selectedSearchFilter,
                onSelect = callbacks::onSelectSearchFilter
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        val showingSuggestionsPane = showOnScreenKeyboard && state.searchSuggestions.isNotEmpty()

        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            if (showOnScreenKeyboard) {
                TvCompactKeyboard(
                    onChar = { ch -> callbacks.onSearchQueryChange(state.searchQuery + ch) },
                    onSpace = { callbacks.onSearchQueryChange(state.searchQuery + " ") },
                    onBackspace = {
                        if (state.searchQuery.isNotEmpty()) {
                            callbacks.onSearchQueryChange(state.searchQuery.dropLast(1))
                        }
                    },
                    onClear = { callbacks.onSearchQueryChange("") },
                    onSearch = { submitAndDismissIme(state.searchQuery) },
                    firstKeyFocusRequester = keyboardFocusRequester,
                    rightFocusRequester = if (showingSuggestionsPane) {
                        suggestionsFocusRequester
                    } else if (hasAnyResults) {
                        resultsFocusRequester
                    } else {
                        null
                    }
                )
            }

            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                when {
                    showingSuggestionsPane -> {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Text(
                                text = stringResource(R.string.tv_search_suggestions_title),
                                fontSize = TvDimens.MetadataText,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(bottom = 20.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                itemsIndexed(
                                    items = state.searchSuggestions,
                                    key = { _, suggestion -> suggestion }
                                ) { index, suggestion ->
                                    var rowMod = Modifier.focusProperties {
                                        left = keyboardFocusRequester
                                    }
                                    if (index == 0) {
                                        rowMod = rowMod.focusRequester(suggestionsFocusRequester)
                                    }
                                    TvSuggestionRow(
                                        suggestion = suggestion,
                                        onClick = { submitAndDismissIme(suggestion) },
                                        modifier = rowMod
                                    )
                                }
                            }
                        }
                    }

                    state.isSearchLoading -> {
                        TvEmptyOrErrorView(title = stringResource(R.string.tv_player_buffering))
                    }

                    state.searchError != null -> {
                        TvEmptyOrErrorView(
                            title = stringResource(R.string.general_error),
                            subtitle = state.searchError,
                            actionLabel = stringResource(R.string.retry),
                            onAction = { submitAndDismissIme(state.searchQuery) }
                        )
                    }

                    !hasAnyResults -> {
                        TvEmptyOrErrorView(
                            title = stringResource(R.string.tv_search_empty_title),
                            subtitle = stringResource(R.string.tv_search_empty_subtitle)
                        )
                    }

                    state.searchResults.isNotEmpty() -> {
                        TvStreamGrid(
                            streams = state.searchResults,
                            onPlay = callbacks::onPlayStream,
                            onOpenActions = callbacks::onOpenActionMenu,
                            columns = if (showOnScreenKeyboard) 2 else 3,
                            firstItemFocusRequester = resultsFocusRequester
                        )
                    }

                    state.searchChannels.isNotEmpty() -> {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(if (showOnScreenKeyboard) 2 else 4),
                            horizontalArrangement = Arrangement.spacedBy(TvDimens.ItemSpacing),
                            verticalArrangement = Arrangement.spacedBy(TvDimens.ItemSpacing),
                            contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            itemsIndexed(
                                state.searchChannels,
                                key = { _, ch -> ch.url },
                                contentType = { _, _ -> "channel" }
                            ) { index, channel ->
                                TvChannelCard(
                                    item = channel,
                                    modifier = if (index == 0) {
                                        Modifier.focusRequester(resultsFocusRequester)
                                    } else {
                                        Modifier
                                    },
                                    onClick = {
                                        callbacks.onOpenChannel(
                                            channel.serviceId,
                                            channel.url,
                                            channel.name
                                        )
                                    }
                                )
                            }
                        }
                    }

                    else -> {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(if (showOnScreenKeyboard) 2 else 3),
                            horizontalArrangement = Arrangement.spacedBy(TvDimens.ItemSpacing),
                            verticalArrangement = Arrangement.spacedBy(TvDimens.ItemSpacing),
                            contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            itemsIndexed(
                                state.searchPlaylists,
                                key = { _, pl -> "${pl.serviceId}_${pl.url}" },
                                contentType = { _, _ -> "playlist" }
                            ) { index, playlist ->
                                TvPlaylistCard(
                                    item = playlist,
                                    modifier = if (index == 0) {
                                        Modifier.focusRequester(resultsFocusRequester)
                                    } else {
                                        Modifier
                                    },
                                    onClick = { callbacks.onOpenPlaylist(playlist) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TvChannelDetailContent(
    detail: TvChannelDetailState,
    callbacks: TvMainShellCallbacks
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.weight(1f)
            ) {
                val avatarRequest = rememberTvImageRequest(detail.avatarUrl, 192, 192)
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF2B2B38)),
                    contentAlignment = Alignment.Center
                ) {
                    if (avatarRequest != null) {
                        AsyncImage(
                            model = avatarRequest,
                            contentDescription = detail.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            painter = painterResource(R.drawable.ic_person),
                            contentDescription = null,
                            modifier = Modifier.size(32.dp),
                            tint = Color.White
                        )
                    }
                }
                Column {
                    Text(
                        text = detail.name,
                        fontSize = TvDimens.TitleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (detail.subscriberCountText.isNotBlank()) {
                        Text(
                            text = detail.subscriberCountText,
                            fontSize = TvDimens.MetadataText,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Button(onClick = callbacks::onToggleSubscribe) {
                Text(
                    text = stringResource(
                        if (detail.isSubscribed) {
                            R.string.subscribed_button_title
                        } else {
                            R.string.subscribe_button_title
                        }
                    ),
                    fontSize = TvDimens.BodyText
                )
            }
        }

        if (detail.tabs.size > 1) {
            Spacer(modifier = Modifier.height(14.dp))
            TvChipBar(
                chips = detail.tabs,
                selectedId = detail.selectedTabIndex.toString(),
                onSelect = { idx -> idx.toIntOrNull()?.let(callbacks::onSelectChannelTab) }
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        when {
            detail.isLoading && detail.streams.isEmpty() -> {
                TvEmptyOrErrorView(title = stringResource(R.string.tv_player_buffering))
            }

            detail.error != null -> {
                TvEmptyOrErrorView(
                    title = stringResource(R.string.general_error),
                    subtitle = detail.error
                )
            }

            detail.streams.isEmpty() -> {
                TvEmptyOrErrorView(title = stringResource(R.string.empty_list_subtitle))
            }

            else -> {
                TvStreamGrid(
                    streams = detail.streams,
                    onPlay = callbacks::onPlayStream,
                    onOpenActions = callbacks::onOpenActionMenu
                )
            }
        }
    }
}

@Composable
private fun TvPlaylistDetailContent(
    detail: TvPlaylistDetailState,
    callbacks: TvMainShellCallbacks
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = detail.name,
                fontSize = TvDimens.TitleLarge,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (detail.streams.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = { callbacks.onPlayAllPlaylist(detail.streams, false) }) {
                        Text(text = stringResource(R.string.play_all), fontSize = TvDimens.BodyText)
                    }
                    OutlinedButton(onClick = { callbacks.onPlayAllPlaylist(detail.streams, true) }) {
                        Text(text = stringResource(R.string.tv_shuffle_play), fontSize = TvDimens.BodyText)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        when {
            detail.isLoading && detail.streams.isEmpty() -> {
                TvEmptyOrErrorView(title = stringResource(R.string.tv_player_buffering))
            }

            detail.error != null -> {
                TvEmptyOrErrorView(
                    title = stringResource(R.string.general_error),
                    subtitle = detail.error
                )
            }

            detail.streams.isEmpty() -> {
                TvEmptyOrErrorView(title = stringResource(R.string.empty_list_subtitle))
            }

            else -> {
                TvStreamGrid(
                    streams = detail.streams,
                    onPlay = callbacks::onPlayStream,
                    onOpenActions = callbacks::onOpenActionMenu
                )
            }
        }
    }
}

@Composable
private fun TvStreamGrid(
    streams: List<TvStreamCardItem>,
    onPlay: (TvStreamCardItem, List<TvStreamCardItem>, Int) -> Unit,
    onOpenActions: (TvStreamCardItem) -> Unit,
    onNearEnd: (() -> Unit)? = null,
    columns: Int = 3,
    firstItemFocusRequester: FocusRequester? = null
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        horizontalArrangement = Arrangement.spacedBy(TvDimens.ItemSpacing),
        verticalArrangement = Arrangement.spacedBy(TvDimens.ItemSpacing),
        contentPadding = PaddingValues(top = 6.dp, bottom = 28.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        itemsIndexed(
            items = streams,
            key = { idx, item -> "${idx}_${item.url}" },
            contentType = { _, _ -> "stream" }
        ) { index, item ->
            if (onNearEnd != null && index >= streams.size - 6) {
                LaunchedEffect(streams.size) {
                    onNearEnd()
                }
            }
            TvVideoCard(
                item = item,
                modifier = if (index == 0 && firstItemFocusRequester != null) {
                    Modifier.focusRequester(firstItemFocusRequester)
                } else {
                    Modifier
                },
                onClick = { onPlay(item, streams, index) },
                onOpenActions = { onOpenActions(item) }
            )
        }
    }
}
