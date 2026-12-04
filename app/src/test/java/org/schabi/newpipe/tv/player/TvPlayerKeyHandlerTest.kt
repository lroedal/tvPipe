/*
 * SPDX-FileCopyrightText: 2026 NewPipe contributors <https://newpipe.net>
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package org.schabi.newpipe.tv.player

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Test

class TvPlayerKeyHandlerTest {

    @Test
    fun hiddenHudMapsLeftRightToAcceleratedSeekAndCenterToPlayPause() {
        assertEquals(
            TvPlayerKeyAction.SeekBy(-10_000L),
            TvPlayerKeyHandler.handleKeyDown(
                keyCode = KeyEvent.KEYCODE_DPAD_LEFT,
                repeatCount = 0,
                isHudVisible = false,
                activePanel = TvPlayerPanel.NONE
            )
        )
        assertEquals(
            TvPlayerKeyAction.SeekBy(20_000L),
            TvPlayerKeyHandler.handleKeyDown(
                keyCode = KeyEvent.KEYCODE_DPAD_RIGHT,
                repeatCount = 4,
                isHudVisible = false,
                activePanel = TvPlayerPanel.NONE
            )
        )
        assertEquals(
            TvPlayerKeyAction.SeekBy(60_000L),
            TvPlayerKeyHandler.handleKeyDown(
                keyCode = KeyEvent.KEYCODE_DPAD_RIGHT,
                repeatCount = 12,
                isHudVisible = false,
                activePanel = TvPlayerPanel.NONE
            )
        )
        assertEquals(
            TvPlayerKeyAction.TogglePlayPause,
            TvPlayerKeyHandler.handleKeyDown(
                keyCode = KeyEvent.KEYCODE_DPAD_CENTER,
                repeatCount = 0,
                isHudVisible = false,
                activePanel = TvPlayerPanel.NONE
            )
        )
    }

    @Test
    fun backButtonFollowsPanelThenHudThenExitHierarchy() {
        assertEquals(
            TvPlayerKeyAction.ClosePanel,
            TvPlayerKeyHandler.handleKeyDown(
                keyCode = KeyEvent.KEYCODE_BACK,
                repeatCount = 0,
                isHudVisible = true,
                activePanel = TvPlayerPanel.QUALITY
            )
        )
        assertEquals(
            TvPlayerKeyAction.HideHud,
            TvPlayerKeyHandler.handleKeyDown(
                keyCode = KeyEvent.KEYCODE_BACK,
                repeatCount = 0,
                isHudVisible = true,
                activePanel = TvPlayerPanel.NONE
            )
        )
        assertEquals(
            TvPlayerKeyAction.ExitPlayer,
            TvPlayerKeyHandler.handleKeyDown(
                keyCode = KeyEvent.KEYCODE_BACK,
                repeatCount = 0,
                isHudVisible = false,
                activePanel = TvPlayerPanel.NONE
            )
        )
    }

    @Test
    fun visibleHudPassesDpadThroughWhileResettingAutoHideTimer() {
        assertEquals(
            TvPlayerKeyAction.PassThroughAndResetTimer,
            TvPlayerKeyHandler.handleKeyDown(
                keyCode = KeyEvent.KEYCODE_DPAD_RIGHT,
                repeatCount = 0,
                isHudVisible = true,
                activePanel = TvPlayerPanel.NONE
            )
        )
        assertEquals(
            TvPlayerKeyAction.Unhandled,
            TvPlayerKeyHandler.handleKeyDown(
                keyCode = KeyEvent.KEYCODE_DPAD_DOWN,
                repeatCount = 0,
                isHudVisible = true,
                activePanel = TvPlayerPanel.CHAPTERS
            )
        )
    }

    @Test
    fun hardwareMediaKeysWorkRegardlessOfHudOrPanelState() {
        assertEquals(
            TvPlayerKeyAction.TogglePlayPause,
            TvPlayerKeyHandler.handleKeyDown(
                keyCode = KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                repeatCount = 0,
                isHudVisible = true,
                activePanel = TvPlayerPanel.QUALITY
            )
        )
        assertEquals(
            TvPlayerKeyAction.NextItem,
            TvPlayerKeyHandler.handleKeyDown(
                keyCode = KeyEvent.KEYCODE_MEDIA_NEXT,
                repeatCount = 0,
                isHudVisible = false,
                activePanel = TvPlayerPanel.NONE
            )
        )
        assertEquals(
            TvPlayerKeyAction.ToggleCaptions,
            TvPlayerKeyHandler.handleKeyDown(
                keyCode = KeyEvent.KEYCODE_CAPTIONS,
                repeatCount = 0,
                isHudVisible = false,
                activePanel = TvPlayerPanel.NONE
            )
        )
    }
}
