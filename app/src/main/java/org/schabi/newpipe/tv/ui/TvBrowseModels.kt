/*
 * SPDX-FileCopyrightText: 2026 NewPipe contributors <https://newpipe.net>
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package org.schabi.newpipe.tv.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import org.schabi.newpipe.R

enum class TvNavDestination(
    @StringRes val labelRes: Int,
    @DrawableRes val iconRes: Int,
    val removable: Boolean = true
) {
    SEARCH(R.string.search, R.drawable.ic_search, removable = false),
    FEED(R.string.fragment_feed_title, R.drawable.ic_home),
    TRENDING(R.string.tv_nav_trending, R.drawable.ic_whatshot),
    SUBSCRIPTIONS(R.string.tab_subscriptions, R.drawable.ic_tv),
    PLAYLISTS(R.string.playlists, R.drawable.ic_bookmark),
    HISTORY(R.string.action_history, R.drawable.ic_history)
}

@Immutable
data class TvStreamCardItem(
    val serviceId: Int,
    val url: String,
    val title: String,
    val uploaderName: String,
    val uploaderUrl: String? = null,
    val durationSec: Long = -1L,
    val progressMs: Long = 0L,
    val viewCountText: String = "",
    val uploadDateText: String = "",
    val thumbnailUrl: String? = null,
    val isLive: Boolean = false
)

@Immutable
data class TvChannelCardItem(
    val serviceId: Int,
    val url: String,
    val name: String,
    val avatarUrl: String? = null,
    val subscriberCountText: String = ""
)

@Immutable
data class TvPlaylistCardItem(
    val id: Long,
    val serviceId: Int,
    val url: String?,
    val name: String,
    val uploader: String = "",
    val thumbnailUrl: String? = null,
    val streamCount: Long = 0L,
    val isLocal: Boolean
)

@Immutable
data class TvFeedGroupChip(
    val id: Long,
    val name: String
)

@Immutable
data class TvKioskTab(
    val id: String,
    val name: String
)

@Immutable
data class TvServiceOption(
    val serviceId: Int,
    val name: String,
    @DrawableRes val iconRes: Int,
    val selected: Boolean
)

@Immutable
data class TvSidebarTabConfig(
    val destination: TvNavDestination,
    val visible: Boolean
)
