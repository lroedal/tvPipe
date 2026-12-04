/*
 * SPDX-FileCopyrightText: 2026 NewPipe contributors <https://newpipe-ev.de>
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package org.schabi.newpipe.tv.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import net.newpipe.app.navigation.Destination
import net.newpipe.app.preferences.AppearancePreferences
import org.schabi.newpipe.R
import org.schabi.newpipe.tv.theme.TvDimens

@Composable
fun TvSettingsContent(
    state: TvBrowseUiState,
    callbacks: TvMainShellCallbacks
) {
    val tvModeLabel = when (state.tvInterfaceMode) {
        AppearancePreferences.TV_INTERFACE_MODE_ON -> stringResource(R.string.tv_settings_tv_mode_on)
        AppearancePreferences.TV_INTERFACE_MODE_OFF -> stringResource(R.string.tv_settings_tv_mode_off)
        else -> stringResource(R.string.tv_settings_tv_mode_auto)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 32.dp)
    ) {
        item(key = "settings_header") {
            Text(
                text = stringResource(R.string.tv_settings_title),
                fontSize = TvDimens.TitleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
        }

        // Section 1: Sidebar Tabs (D-pad toggle & reorder — zero dragging)
        item(key = "sidebar_section_header") {
            Text(
                text = stringResource(R.string.tv_settings_sidebar_section),
                fontSize = TvDimens.SectionHeader,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.tv_settings_sidebar_hint),
                fontSize = TvDimens.MetadataText,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        itemsIndexed(
            items = state.sidebarTabs,
            key = { _, item -> "tab_${item.destination.name}" }
        ) { index, tab ->
            TvSidebarTabConfigRow(
                tab = tab,
                canMoveUp = index > 0,
                canMoveDown = index < state.sidebarTabs.lastIndex,
                onToggleVisible = { callbacks.onToggleSidebarTab(tab.destination) },
                onMoveUp = { callbacks.onMoveSidebarTab(tab.destination, -1) },
                onMoveDown = { callbacks.onMoveSidebarTab(tab.destination, +1) }
            )
        }

        // Section 2: Quick TV Preferences
        item(key = "quick_section_header") {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.tv_settings_quick_section),
                fontSize = TvDimens.SectionHeader,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
        }

        item(key = "quick_shorts_toggle") {
            TvSettingsActionRow(
                title = stringResource(R.string.tv_settings_block_shorts_title),
                subtitle = stringResource(R.string.tv_settings_block_shorts_summary),
                valueBadge = stringResource(
                    if (state.shortsBlocked) R.string.tv_settings_on else R.string.tv_settings_off
                ),
                isHighlighted = state.shortsBlocked,
                onClick = callbacks::onToggleShortsBlocked
            )
        }

        item(key = "quick_tv_mode") {
            TvSettingsActionRow(
                title = stringResource(R.string.tv_settings_tv_mode_title),
                subtitle = tvModeLabel,
                valueBadge = tvModeLabel,
                isHighlighted = false,
                onClick = callbacks::onCycleTvInterfaceMode
            )
        }

        // Section 3: Full NewPipe Settings (Compose Settings in :shared)
        item(key = "full_settings_header") {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.tv_settings_all_section),
                fontSize = TvDimens.SectionHeader,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
        }

        item(key = "full_settings_grid") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TvSettingsCategoryTile(
                        label = stringResource(R.string.tv_settings_open_all),
                        modifier = Modifier.weight(1f),
                        onClick = { callbacks.onOpenFullSettings(Destination.Settings) }
                    )
                    TvSettingsCategoryTile(
                        label = stringResource(R.string.tv_settings_open_video_audio),
                        modifier = Modifier.weight(1f),
                        onClick = { callbacks.onOpenFullSettings(Destination.VideoAudioSettings) }
                    )
                    TvSettingsCategoryTile(
                        label = stringResource(R.string.tv_settings_open_player),
                        modifier = Modifier.weight(1f),
                        onClick = { callbacks.onOpenFullSettings(Destination.PlayerSettings) }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TvSettingsCategoryTile(
                        label = stringResource(R.string.tv_settings_open_content),
                        modifier = Modifier.weight(1f),
                        onClick = { callbacks.onOpenFullSettings(Destination.ContentSettings) }
                    )
                    TvSettingsCategoryTile(
                        label = stringResource(R.string.tv_settings_open_history),
                        modifier = Modifier.weight(1f),
                        onClick = { callbacks.onOpenFullSettings(Destination.HistorySettings) }
                    )
                    TvSettingsCategoryTile(
                        label = stringResource(R.string.tv_settings_open_backup),
                        modifier = Modifier.weight(1f),
                        onClick = { callbacks.onOpenFullSettings(Destination.BackupRestoreSettings) }
                    )
                }
            }
        }
    }
}

@Composable
private fun TvSidebarTabConfigRow(
    tab: TvSidebarTabConfig,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onToggleVisible: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF191922), RoundedCornerShape(12.dp))
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            painter = painterResource(tab.destination.iconRes),
            contentDescription = null,
            tint = if (tab.visible) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = stringResource(tab.destination.labelRes),
            fontSize = TvDimens.BodyText,
            fontWeight = FontWeight.Medium,
            color = if (tab.visible) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        if (tab.destination.removable) {
            TvSelectableChip(
                label = stringResource(
                    if (tab.visible) R.string.tv_settings_tab_shown else R.string.tv_settings_tab_hidden
                ),
                selected = tab.visible,
                onClick = onToggleVisible
            )
        } else {
            Text(
                text = stringResource(R.string.tv_settings_tab_always_shown),
                fontSize = TvDimens.MetadataText,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 10.dp)
            )
        }

        if (canMoveUp) {
            TvSelectableChip(
                label = "▲",
                selected = false,
                onClick = onMoveUp
            )
        } else {
            Spacer(modifier = Modifier.width(52.dp))
        }

        if (canMoveDown) {
            TvSelectableChip(
                label = "▼",
                selected = false,
                onClick = onMoveDown
            )
        } else {
            Spacer(modifier = Modifier.width(52.dp))
        }
    }
}

@Composable
private fun TvSettingsActionRow(
    title: String,
    subtitle: String,
    valueBadge: String,
    isHighlighted: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(12.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color(0xFF191922),
            focusedContainerColor = Color.White,
            contentColor = Color.White,
            focusedContentColor = Color(0xFF0F0F12)
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.02f),
        border = ClickableSurfaceDefaults.border(
            focusedBorder = Border(
                border = BorderStroke(TvDimens.FocusBorderWidth, MaterialTheme.colorScheme.primary),
                shape = RoundedCornerShape(12.dp)
            )
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = TvDimens.BodyText,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontSize = TvDimens.MetadataText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = valueBadge,
                fontSize = TvDimens.MetadataText,
                fontWeight = FontWeight.Bold,
                color = if (isHighlighted) MaterialTheme.colorScheme.primary else Color.Unspecified
            )
        }
    }
}

@Composable
private fun TvSettingsCategoryTile(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(56.dp),
        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(12.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color(0xFF1E1E29),
            focusedContainerColor = Color.White,
            contentColor = Color.White,
            focusedContentColor = Color(0xFF0F0F12)
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.04f),
        border = ClickableSurfaceDefaults.border(
            focusedBorder = Border(
                border = BorderStroke(TvDimens.FocusBorderWidth, MaterialTheme.colorScheme.primary),
                shape = RoundedCornerShape(12.dp)
            )
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = label,
                fontSize = TvDimens.BodyText,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
