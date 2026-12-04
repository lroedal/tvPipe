/*
 * SPDX-FileCopyrightText: 2026 NewPipe contributors <https://newpipe.net>
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package org.schabi.newpipe.tv.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme

private val TvBackground = Color(0xFF0F0F12)
private val TvSurface = Color(0xFF1A1A20)
private val TvSurfaceVariant = Color(0xFF26262F)
private val TvOnSurface = Color(0xFFF3F3F7)
private val TvOnSurfaceVariant = Color(0xFFB5B5C2)
private val TvOutline = Color(0xFF454556)

/**
 * Resolves the service accent color for TV surfaces while keeping a dark, OLED-friendly palette.
 */
fun serviceAccentColor(serviceId: Int): Color = when (serviceId) {
    0 -> Color(0xFFE53935)

    // YouTube
    1 -> Color(0xFFF57C00)

    // SoundCloud
    2 -> Color(0xFF9E9E9E)

    // media.ccc.de
    3 -> Color(0xFFFF6F00)

    // PeerTube
    4 -> Color(0xFF17A0C4)

    // Bandcamp
    else -> Color(0xFFE53935)
}

@Composable
fun NewPipeTvTheme(
    serviceId: Int = 0,
    content: @Composable () -> Unit
) {
    val accent = serviceAccentColor(serviceId)
    val colorScheme = darkColorScheme(
        primary = accent,
        onPrimary = Color.White,
        primaryContainer = accent.copy(alpha = 0.24f),
        onPrimaryContainer = Color.White,
        secondary = Color(0xFFE0E0EA),
        onSecondary = TvBackground,
        background = TvBackground,
        onBackground = TvOnSurface,
        surface = TvSurface,
        onSurface = TvOnSurface,
        surfaceVariant = TvSurfaceVariant,
        onSurfaceVariant = TvOnSurfaceVariant,
        border = TvOutline
    )

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
