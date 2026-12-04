/*
 * SPDX-FileCopyrightText: 2026 NewPipe contributors <https://newpipe.net>
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package org.schabi.newpipe.tv.util

import android.content.Context
import android.content.SharedPreferences
import androidx.preference.PreferenceManager
import org.schabi.newpipe.extractor.InfoItem
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabs
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.util.ChannelTabHelper

/**
 * Central Shorts-blocking guard for all TV browse, feed, channel, search, and related surfaces.
 * Honors NewPipe's channel tab visibility preferences so disabled Shorts never leak into the TV UI.
 */
object TvShortsFilter {

    fun shouldHideShorts(
        context: Context,
        preferences: SharedPreferences = PreferenceManager.getDefaultSharedPreferences(context)
    ): Boolean = !ChannelTabHelper.showChannelTab(context, preferences, ChannelTabs.SHORTS)

    fun isShortStream(item: StreamInfoItem): Boolean = item.isShortFormContent || isShortUrl(item.url)

    fun isShortUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) {
            return false
        }
        return url.contains("/shorts/", ignoreCase = true) ||
            url.endsWith("/shorts", ignoreCase = true)
    }

    fun filterStreams(
        items: List<StreamInfoItem>,
        hideShorts: Boolean
    ): List<StreamInfoItem> {
        if (!hideShorts) {
            return items
        }
        return items.filterNot(::isShortStream)
    }

    fun filterInfoItems(
        items: List<InfoItem>,
        hideShorts: Boolean
    ): List<InfoItem> {
        if (!hideShorts) {
            return items
        }
        return items.filterNot { item ->
            item is StreamInfoItem && isShortStream(item)
        }
    }
}
