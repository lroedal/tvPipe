/*
* SPDX-FileCopyrightText: 2026 NewPipe e.V. <https://newpipe-ev.de>
* SPDX-License-Identifier: GPL-3.0-or-later
*/

package net.newpipe.app.composable

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.compose.ui.unit.dp
import net.newpipe.app.preview.ThemePreviewProvider
import newpipe.shared.generated.resources.Res
import newpipe.shared.generated.resources.ic_headset
import newpipe.shared.generated.resources.settings_category_video_audio_title
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private const val DISABLED_ALPHA = 0.38f

/**
 * A row that mirrors the standard AndroidX preference item
 *
 * @param title Title text of the preference
 * @param modifier Modifier applied to the row
 * @param icon Leading icon painter; null hides the leading slot
 * @param summary Optional secondary line under the title
 * @param enabled Whether the row can be clicked
 * @param onClick Action executed when the row is tapped
 */
@Composable
fun PreferenceRow(
    title: String,
    modifier: Modifier = Modifier,
    icon: Painter? = null,
    summary: String? = null,
    enabled: Boolean = true,
    onClick: () -> Unit = {}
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
            .clickable(enabled = enabled, onClick = onClick),
        colors = ListItemDefaults.colors(
            containerColor = if (isFocused) {
                MaterialTheme.colorScheme.surfaceContainerHighest
            } else {
                Color.Unspecified
            }
        ),
        headlineContent = { Text(text = title) },
        supportingContent = summary?.let { text -> { Text(text = text) } },
        leadingContent = icon?.let { painter ->
            { Icon(painter = painter, contentDescription = null) }
        }
    )
}

@PreviewWrapper(ThemePreviewProvider::class)
@PreviewLightDark
@Composable
private fun PreferenceRowPreview() {
    PreferenceRow(
        title = stringResource(Res.string.settings_category_video_audio_title),
        icon = painterResource(Res.drawable.ic_headset)
    )
}
