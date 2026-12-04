/*
 * SPDX-FileCopyrightText: 2026 NewPipe contributors <https://newpipe.net>
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package org.schabi.newpipe.tv.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TvSidebarPrefsTest {

    @Test
    fun resolveTabs_defaultsToAllVisibleInEnumOrder() {
        val tabs = TvSidebarPrefs.resolveTabs(orderRaw = null, hiddenNames = emptySet())
        assertEquals(TvNavDestination.entries, tabs.map { it.destination })
        assertTrue(tabs.all { it.visible })
    }

    @Test
    fun resolveTabs_honorsSavedOrderAndHiddenSetAndKeepsSearchVisible() {
        val tabs = TvSidebarPrefs.resolveTabs(
            orderRaw = "FEED,SUBSCRIPTIONS,SEARCH",
            hiddenNames = setOf("SEARCH", "TRENDING", "HISTORY")
        )
        assertEquals(TvNavDestination.FEED, tabs[0].destination)
        assertEquals(TvNavDestination.SUBSCRIPTIONS, tabs[1].destination)
        assertEquals(TvNavDestination.SEARCH, tabs[2].destination)
        assertTrue(tabs.first { it.destination == TvNavDestination.SEARCH }.visible)
        assertFalse(tabs.first { it.destination == TvNavDestination.TRENDING }.visible)
        assertFalse(tabs.first { it.destination == TvNavDestination.HISTORY }.visible)
    }

    @Test
    fun toggleVisibility_hidesRemovableTabAndIgnoresNonRemovable() {
        val initial = TvSidebarPrefs.resolveTabs(null, emptySet())
        val afterHideTrending = TvSidebarPrefs.toggleVisibility(initial, TvNavDestination.TRENDING)
        assertFalse(afterHideTrending.first { it.destination == TvNavDestination.TRENDING }.visible)

        val afterTryHideSearch = TvSidebarPrefs.toggleVisibility(
            afterHideTrending,
            TvNavDestination.SEARCH
        )
        assertTrue(afterTryHideSearch.first { it.destination == TvNavDestination.SEARCH }.visible)
    }

    @Test
    fun moveTab_reordersUpAndDownWithinBounds() {
        val initial = TvSidebarPrefs.resolveTabs(null, emptySet())
        val movedUp = TvSidebarPrefs.moveTab(initial, TvNavDestination.TRENDING, -1)
        assertEquals(TvNavDestination.TRENDING, movedUp[1].destination)
        assertEquals(TvNavDestination.FEED, movedUp[2].destination)

        val clamped = TvSidebarPrefs.moveTab(movedUp, TvNavDestination.SEARCH, -1)
        assertEquals(TvNavDestination.SEARCH, clamped[0].destination)
    }
}
