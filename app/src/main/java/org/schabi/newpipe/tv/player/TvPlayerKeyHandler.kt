/*
 * SPDX-FileCopyrightText: 2026 NewPipe contributors <https://newpipe.net>
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package org.schabi.newpipe.tv.player

import android.view.KeyEvent

sealed interface TvPlayerKeyAction {
    data object Unhandled : TvPlayerKeyAction
    data object PassThroughAndResetTimer : TvPlayerKeyAction
    data object TogglePlayPause : TvPlayerKeyAction
    data object Play : TvPlayerKeyAction
    data object Pause : TvPlayerKeyAction
    data class SeekBy(val deltaMs: Long) : TvPlayerKeyAction
    data object NextItem : TvPlayerKeyAction
    data object PreviousItem : TvPlayerKeyAction
    data class ShowHud(val focusTarget: TvHudFocusTarget) : TvPlayerKeyAction
    data object HideHud : TvPlayerKeyAction
    data class OpenPanel(val panel: TvPlayerPanel) : TvPlayerKeyAction
    data object ClosePanel : TvPlayerKeyAction
    data object ToggleCaptions : TvPlayerKeyAction
    data object ExitPlayer : TvPlayerKeyAction
}

/**
 * Pure remote-control key mapper for fullscreen TV playback, modeling YouTube TV ergonomics:
 * - Instant D-pad Left/Right seeking with hold acceleration when the HUD is hidden.
 * - Direct OK/Enter play-pause toggle when the HUD is hidden.
 * - Clean Back hierarchy: Side Panel -> HUD -> Exit Player.
 * - Full hardware media-key support regardless of HUD visibility.
 */
object TvPlayerKeyHandler {

    const val DEFAULT_SEEK_STEP_MS = 10_000L

    fun acceleratedSeekStepMs(
        baseStepMs: Long = DEFAULT_SEEK_STEP_MS,
        repeatCount: Int = 0
    ): Long {
        val safeBase = if (baseStepMs > 0L) baseStepMs else DEFAULT_SEEK_STEP_MS
        val multiplier = when {
            repeatCount >= 12 -> 6L
            repeatCount >= 6 -> 3L
            repeatCount >= 3 -> 2L
            else -> 1L
        }
        return safeBase * multiplier
    }

    fun handleKeyDown(
        keyCode: Int,
        repeatCount: Int,
        isHudVisible: Boolean,
        activePanel: TvPlayerPanel,
        baseSeekStepMs: Long = DEFAULT_SEEK_STEP_MS
    ): TvPlayerKeyAction {
        // Hardware media keys work in every state.
        when (keyCode) {
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> return TvPlayerKeyAction.TogglePlayPause

            KeyEvent.KEYCODE_MEDIA_PLAY -> return TvPlayerKeyAction.Play

            KeyEvent.KEYCODE_MEDIA_PAUSE -> return TvPlayerKeyAction.Pause

            KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                return TvPlayerKeyAction.SeekBy(acceleratedSeekStepMs(baseSeekStepMs, repeatCount))
            }

            KeyEvent.KEYCODE_MEDIA_REWIND -> {
                return TvPlayerKeyAction.SeekBy(-acceleratedSeekStepMs(baseSeekStepMs, repeatCount))
            }

            KeyEvent.KEYCODE_MEDIA_NEXT -> return TvPlayerKeyAction.NextItem

            KeyEvent.KEYCODE_MEDIA_PREVIOUS -> return TvPlayerKeyAction.PreviousItem

            KeyEvent.KEYCODE_CAPTIONS -> return TvPlayerKeyAction.ToggleCaptions

            KeyEvent.KEYCODE_SPACE -> {
                if (activePanel == TvPlayerPanel.NONE) {
                    return TvPlayerKeyAction.TogglePlayPause
                }
            }

            KeyEvent.KEYCODE_MENU -> {
                return if (activePanel != TvPlayerPanel.NONE) {
                    TvPlayerKeyAction.ClosePanel
                } else {
                    TvPlayerKeyAction.OpenPanel(TvPlayerPanel.QUALITY)
                }
            }

            KeyEvent.KEYCODE_INFO -> {
                return if (activePanel == TvPlayerPanel.INFO) {
                    TvPlayerKeyAction.ClosePanel
                } else {
                    TvPlayerKeyAction.OpenPanel(TvPlayerPanel.INFO)
                }
            }
        }

        // When a side-sheet panel is open, Back closes it and D-pad keys navigate inside the sheet.
        if (activePanel != TvPlayerPanel.NONE) {
            return if (isBackKey(keyCode)) {
                TvPlayerKeyAction.ClosePanel
            } else {
                TvPlayerKeyAction.Unhandled
            }
        }

        // Fullscreen playback with HUD hidden: direct remote shortcuts.
        if (!isHudVisible) {
            return when (keyCode) {
                KeyEvent.KEYCODE_DPAD_CENTER,
                KeyEvent.KEYCODE_ENTER,
                KeyEvent.KEYCODE_NUMPAD_ENTER -> TvPlayerKeyAction.TogglePlayPause

                KeyEvent.KEYCODE_DPAD_LEFT -> {
                    TvPlayerKeyAction.SeekBy(-acceleratedSeekStepMs(baseSeekStepMs, repeatCount))
                }

                KeyEvent.KEYCODE_DPAD_RIGHT -> {
                    TvPlayerKeyAction.SeekBy(acceleratedSeekStepMs(baseSeekStepMs, repeatCount))
                }

                KeyEvent.KEYCODE_DPAD_UP -> TvPlayerKeyAction.ShowHud(TvHudFocusTarget.SEEKBAR)

                KeyEvent.KEYCODE_DPAD_DOWN -> TvPlayerKeyAction.ShowHud(TvHudFocusTarget.ACTIONS)

                KeyEvent.KEYCODE_BACK,
                KeyEvent.KEYCODE_ESCAPE,
                KeyEvent.KEYCODE_DEL,
                KeyEvent.KEYCODE_B,
                KeyEvent.KEYCODE_BUTTON_B -> TvPlayerKeyAction.ExitPlayer

                else -> TvPlayerKeyAction.Unhandled
            }
        }

        // HUD is visible (no panel open): Back dismisses HUD, D-pad navigates HUD and resets timer.
        return when (keyCode) {
            KeyEvent.KEYCODE_BACK,
            KeyEvent.KEYCODE_ESCAPE,
            KeyEvent.KEYCODE_DEL,
            KeyEvent.KEYCODE_B,
            KeyEvent.KEYCODE_BUTTON_B -> TvPlayerKeyAction.HideHud

            KeyEvent.KEYCODE_DPAD_UP,
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_LEFT,
            KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyEvent.KEYCODE_DPAD_CENTER,
            KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_NUMPAD_ENTER -> TvPlayerKeyAction.PassThroughAndResetTimer

            else -> TvPlayerKeyAction.Unhandled
        }
    }

    private fun isBackKey(keyCode: Int): Boolean = keyCode == KeyEvent.KEYCODE_BACK ||
        keyCode == KeyEvent.KEYCODE_ESCAPE ||
        keyCode == KeyEvent.KEYCODE_DEL ||
        keyCode == KeyEvent.KEYCODE_B ||
        keyCode == KeyEvent.KEYCODE_BUTTON_B
}
