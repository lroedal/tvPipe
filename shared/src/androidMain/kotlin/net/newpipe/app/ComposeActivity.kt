/*
 * SPDX-FileCopyrightText: 2026 NewPipe e.V. <https://newpipe-ev.de>
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package net.newpipe.app

import android.app.UiModeManager
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.preference.PreferenceManager
import kotlinx.serialization.json.Json
import net.newpipe.Constants
import net.newpipe.app.navigation.Destination
import net.newpipe.app.preferences.AppearancePreferences
import net.newpipe.app.theme.currentService

/**
 * Entry point for compose-related UI components on Android
 */
class ComposeActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val isTvLayout = isTvModeActive()

        setContent {
            val containerModifier = if (isTvLayout) {
                Modifier
                    .fillMaxSize()
                    .background(Color(0xFF0F0F12))
                    .padding(horizontal = 48.dp, vertical = 27.dp)
            } else {
                Modifier.fillMaxSize()
            }

            Box(modifier = containerModifier) {
                App(
                    // TODO: Change when everything is in compose and this is the primary activity
                    startDestination = Json.decodeFromString<Destination>(
                        intent.getStringExtra(Constants.INTENT_SCREEN_KEY)!!
                    ),
                    onCloseRequest = ::finish
                ) {
                    val view = LocalView.current
                    val service = currentService()

                    DisposableEffect(service) {
                        val windowController = WindowCompat.getInsetsController(window, view)
                        windowController.isAppearanceLightStatusBars = service.isSchemeColorDensityLight
                        onDispose {
                            windowController.isAppearanceLightStatusBars = false
                        }
                    }
                }
            }
        }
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

    private fun isTvModeActive(): Boolean {
        val pref = PreferenceManager.getDefaultSharedPreferences(this)
            .getString(AppearancePreferences.KEY_TV_INTERFACE_MODE, "")
        if (pref == AppearancePreferences.TV_INTERFACE_MODE_ON) return true
        if (pref == AppearancePreferences.TV_INTERFACE_MODE_OFF) return false

        val uiMode = ContextCompat.getSystemService(this, UiModeManager::class.java)
            ?.currentModeType
        return uiMode == Configuration.UI_MODE_TYPE_TELEVISION ||
            packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
    }
}
