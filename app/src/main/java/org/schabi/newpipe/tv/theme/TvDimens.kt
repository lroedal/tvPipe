/*
 * SPDX-FileCopyrightText: 2026 NewPipe contributors <https://newpipe.net>
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package org.schabi.newpipe.tv.theme

import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 10-foot UI spacing, overscan, focus, and typography tokens for Android TV.
 * Based on a 1920x1080 (960x540dp) living-room viewport with 5% overscan safe margins.
 */
object TvDimens {
    val OverscanHorizontal = 48.dp
    val OverscanVertical = 27.dp

    val CardCornerRadius = 12.dp
    val FocusBorderWidth = 2.5.dp
    const val FOCUS_SCALE = 1.06f

    val SectionSpacing = 28.dp
    val ItemSpacing = 20.dp
    val CompactSpacing = 12.dp

    val NavRailCollapsedWidth = 76.dp
    val NavRailExpandedWidth = 240.dp

    val TitleLarge = 30.sp
    val SectionHeader = 24.sp
    val CardTitle = 17.sp
    val BodyText = 15.sp
    val MetadataText = 13.sp
}
