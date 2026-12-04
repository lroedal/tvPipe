/*
 * SPDX-FileCopyrightText: 2026 NewPipe contributors <https://newpipe.net>
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package org.schabi.newpipe.tv.ui

import android.content.SharedPreferences

/**
 * Persists user-customized visibility and ordering for the TV Left Navigation Rail tabs.
 * Designed for pure D-pad toggle/reorder interactions (zero touch drag-and-drop).
 */
object TvSidebarPrefs {
    const val KEY_HIDDEN_TABS = "tv_sidebar_hidden_tabs"
    const val KEY_TAB_ORDER = "tv_sidebar_tab_order"

    fun loadTabs(prefs: SharedPreferences): List<TvSidebarTabConfig> {
        val hidden = prefs.getStringSet(KEY_HIDDEN_TABS, emptySet()).orEmpty()
        val orderRaw = prefs.getString(KEY_TAB_ORDER, null)
        return resolveTabs(orderRaw, hidden)
    }

    fun resolveTabs(
        orderRaw: String?,
        hiddenNames: Set<String>
    ): List<TvSidebarTabConfig> {
        val allEntries = TvNavDestination.entries
        val parsedOrder = orderRaw
            ?.split(",")
            ?.mapNotNull { name -> allEntries.firstOrNull { it.name == name.trim() } }
            ?.distinct()
            .orEmpty()
        val ordered = parsedOrder + allEntries.filterNot { it in parsedOrder }
        return ordered.map { dest ->
            val visible = !dest.removable || dest.name !in hiddenNames
            TvSidebarTabConfig(destination = dest, visible = visible)
        }
    }

    fun toggleVisibility(
        current: List<TvSidebarTabConfig>,
        destination: TvNavDestination
    ): List<TvSidebarTabConfig> {
        if (!destination.removable) return current
        val updated = current.map { item ->
            if (item.destination == destination) item.copy(visible = !item.visible) else item
        }
        return if (updated.any { it.visible }) updated else current
    }

    fun moveTab(
        current: List<TvSidebarTabConfig>,
        destination: TvNavDestination,
        delta: Int
    ): List<TvSidebarTabConfig> {
        val index = current.indexOfFirst { it.destination == destination }
        if (index == -1) return current
        val targetIndex = (index + delta).coerceIn(0, current.lastIndex)
        if (targetIndex == index) return current
        val mutable = current.toMutableList()
        val item = mutable.removeAt(index)
        mutable.add(targetIndex, item)
        return mutable
    }

    fun saveTabs(prefs: SharedPreferences, tabs: List<TvSidebarTabConfig>) {
        val hidden = tabs
            .filter { !it.visible && it.destination.removable }
            .map { it.destination.name }
            .toSet()
        val order = tabs.joinToString(",") { it.destination.name }
        prefs.edit()
            .putStringSet(KEY_HIDDEN_TABS, hidden)
            .putString(KEY_TAB_ORDER, order)
            .apply()
    }
}
