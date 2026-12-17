// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.photos.viewer.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import kotlinx.coroutines.flow.Flow
import org.prauga.photos.R
import org.prauga.photos.media.model.MediaItem

@Stable
class MediaActions(
    private val context: Context,
    private val onFavorite: (MediaItem) -> Unit,
    private val onDelete: (MediaItem) -> Unit,
) {

    val canFavorite: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R

    fun share(item: MediaItem) {
        val uri = item.uri.toUri()
        // The share sheet only previews the stream when it is also the clip.
        val send =
            Intent(Intent.ACTION_SEND)
                .setType(item.mimeType.ifEmpty { if (item.isVideo) "video/*" else "image/*" })
                .putExtra(Intent.EXTRA_STREAM, uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newRawUri(null, uri)
        context.startActivity(
            Intent.createChooser(send, context.getString(R.string.share_title))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    fun toggleFavorite(item: MediaItem) = onFavorite(item)

    fun delete(item: MediaItem) = onDelete(item)
}

@Composable
fun rememberMediaActions(
    onFavorite: (MediaItem) -> Unit,
    onDelete: (MediaItem) -> Unit,
): MediaActions {
    val context = LocalContext.current
    val currentOnFavorite by rememberUpdatedState(onFavorite)
    val currentOnDelete by rememberUpdatedState(onDelete)
    return remember(context) {
        MediaActions(context, { currentOnFavorite(it) }, { currentOnDelete(it) })
    }
}

/** Shows each system confirmation [effects] asks for. */
@Composable
fun ConfirmationLauncher(effects: Flow<ViewerEffect>) {
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {}
    LaunchedEffect(effects) {
        effects.collect { effect ->
            when (effect) {
                is ViewerEffect.Confirm ->
                    launcher.launch(IntentSenderRequest.Builder(effect.request).build())
            }
        }
    }
}
