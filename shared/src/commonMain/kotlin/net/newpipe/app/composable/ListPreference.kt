/*
* SPDX-FileCopyrightText: 2026 NewPipe e.V. <https://newpipe-ev.de>
* SPDX-License-Identifier: GPL-3.0-or-later
*/

package net.newpipe.app.composable

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.compose.ui.unit.dp
import net.newpipe.app.preview.ThemePreviewProvider
import newpipe.shared.generated.resources.Res
import newpipe.shared.generated.resources.cancel
import org.jetbrains.compose.resources.stringResource

private const val DISABLED_ALPHA = 0.38f

/**
 * A selectable option in a [ListPreference]: a stored [value] and its displayed [title].
 */
data class ListPreferenceEntry(val value: String, val title: String)

/**
 * A preference row that opens a single-choice dialog, mirroring AndroidX ListPreference.
 *
 * @param title Title text of the preference and of the dialog
 * @param entries Selectable options
 * @param selectedValue Currently stored value
 * @param onValueSelected Called with the chosen value
 * @param modifier Modifier applied to the row
 * @param summary Secondary line; when null, the selected entry's title is shown
 * @param enabled Whether the row can be opened
 */
@Composable
fun ListPreference(
    title: String,
    entries: List<ListPreferenceEntry>,
    selectedValue: String,
    onValueSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    enabled: Boolean = true
) {
    var showDialog by remember { mutableStateOf(false) }
    var isFocused by remember { mutableStateOf(false) }
    val effectiveSummary = summary ?: entries.firstOrNull { it.value == selectedValue }?.title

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
            .clickable(enabled = enabled) { showDialog = true },
        colors = ListItemDefaults.colors(
            containerColor = if (isFocused) {
                MaterialTheme.colorScheme.surfaceContainerHighest
            } else {
                Color.Unspecified
            }
        ),
        headlineContent = { Text(text = title) },
        supportingContent = effectiveSummary?.let { text -> { Text(text = text) } }
    )

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(text = title) },
            text = {
                val listState = rememberLazyListState(
                    initialFirstVisibleItemIndex = entries
                        .indexOfFirst { it.value == selectedValue }
                        .coerceAtLeast(0)
                )
                LazyColumn(state = listState, modifier = Modifier.selectableGroup()) {
                    items(items = entries, key = { entry -> entry.value }) { entry ->
                        var itemFocused by remember { mutableStateOf(false) }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { itemFocused = it.isFocused }
                                .then(
                                    if (itemFocused) {
                                        Modifier
                                            .background(
                                                MaterialTheme.colorScheme.surfaceContainerHighest,
                                                RoundedCornerShape(8.dp)
                                            )
                                            .border(
                                                width = 2.dp,
                                                color = MaterialTheme.colorScheme.primary,
                                                shape = RoundedCornerShape(8.dp)
                                            )
                                    } else {
                                        Modifier
                                    }
                                )
                                .selectable(
                                    selected = entry.value == selectedValue,
                                    role = Role.RadioButton,
                                    onClick = {
                                        onValueSelected(entry.value)
                                        showDialog = false
                                    }
                                )
                                .padding(horizontal = 8.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = entry.value == selectedValue, onClick = null)
                            Text(text = entry.title, modifier = Modifier.padding(start = 16.dp))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text(text = stringResource(Res.string.cancel))
                }
            }
        )
    }
}

@PreviewWrapper(ThemePreviewProvider::class)
@PreviewLightDark
@Composable
private fun ListPreferencePreview() {
    ListPreference(
        title = "Theme",
        entries = listOf(
            ListPreferenceEntry("light_theme", "Light"),
            ListPreferenceEntry("dark_theme", "Dark")
        ),
        selectedValue = "dark_theme",
        onValueSelected = {}
    )
}
