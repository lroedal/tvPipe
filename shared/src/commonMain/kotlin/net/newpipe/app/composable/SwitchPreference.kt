/*
* SPDX-FileCopyrightText: 2026 NewPipe e.V. <https://newpipe-ev.de>
* SPDX-License-Identifier: GPL-3.0-or-later
*/

package net.newpipe.app.composable

import androidx.compose.foundation.border
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.compose.ui.unit.dp
import net.newpipe.app.preview.ThemePreviewProvider

private const val DISABLED_ALPHA = 0.38f

/**
 * A preference row with a trailing switch, mirroring AndroidX SwitchPreferenceCompat.
 *
 * @param title Title text of the preference
 * @param checked Current checked state
 * @param onCheckedChange Called with the new state when toggled
 * @param modifier Modifier applied to the row
 * @param summary Optional secondary line under the title
 * @param enabled Whether the row can be toggled
 */
@Composable
fun SwitchPreference(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    enabled: Boolean = true
) {
    var isFocused by remember { mutableStateOf(false) }

    ListItem(
        modifier = modifier
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .onFocusChanged { isFocused = it.isFocused }
            .then(
                if (isFocused) {
                    Modifier.border(
                        width = 2.dp,
                        color = MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(8.dp)
                    )
                } else {
                    Modifier
                }
            )
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange
            ),
        colors = ListItemDefaults.colors(
            containerColor = if (isFocused) {
                MaterialTheme.colorScheme.surfaceContainerHighest
            } else {
                Color.Unspecified
            }
        ),
        headlineContent = { Text(text = title) },
        supportingContent = summary?.let { text -> { Text(text = text) } },
        trailingContent = {
            Switch(
                modifier = Modifier.clearAndSetSemantics {},
                checked = checked,
                onCheckedChange = null,
                enabled = enabled
            )
        }
    )
}

@PreviewWrapper(ThemePreviewProvider::class)
@PreviewLightDark
@Composable
private fun SwitchPreferencePreview() {
    SwitchPreference(
        title = "Show \"Hold to enqueue\" tip",
        summary = "Show tip when pressing the background button",
        checked = true,
        onCheckedChange = {}
    )
}
