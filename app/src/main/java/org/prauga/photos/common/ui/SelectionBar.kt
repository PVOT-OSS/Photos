// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.photos.common.ui

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.prauga.pvot.designsystem.components.PvotGlassSurface
import java.text.NumberFormat
import kotlinx.collections.immutable.ImmutableList
import org.prauga.photos.R
import org.prauga.photos.media.model.MediaItem

/** Share, favourite and delete for the [selected] items; shown while at least one is selected. */
@Composable
fun SelectionBar(
    selected: ImmutableList<MediaItem>,
    onFavorite: (Boolean) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    AnimatedVisibility(
        visible = selected.isNotEmpty(),
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
        modifier = modifier,
    ) {
        PvotGlassSurface(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ActionIcon(
                    R.drawable.ic_share_2,
                    R.string.action_share,
                    { context.shareMedia(selected) },
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val allFavorite = selected.isNotEmpty() && selected.all { it.isFavorite }
                    ActionIcon(
                        icon = if (allFavorite) R.drawable.ic_heart_filled else R.drawable.ic_heart,
                        label =
                            if (allFavorite) R.string.action_unfavorite
                            else R.string.action_favorite,
                        onClick = { onFavorite(!allFavorite) },
                        tint = if (allFavorite) MaterialTheme.colorScheme.error else null,
                    )
                }
                ActionIcon(R.drawable.ic_trash, R.string.action_delete, onClick = onDelete)
            }
        }
    }
}

/** "Select" while browsing, "Cancel" while selecting. */
@Composable
fun SelectButton(selecting: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    PvotGlassSurface(
        onClick = onClick,
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(
            text =
                stringResource(if (selecting) R.string.action_cancel else R.string.action_select),
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        )
    }
}

/** The header title while selecting: how many are selected, or a prompt before any is. */
@Composable
fun selectionTitle(count: Int): String =
    if (count == 0) {
        stringResource(R.string.select_items)
    } else {
        pluralStringResource(
            R.plurals.selected_count,
            count,
            NumberFormat.getIntegerInstance().format(count),
        )
    }
