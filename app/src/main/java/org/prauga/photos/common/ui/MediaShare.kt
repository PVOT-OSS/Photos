// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.photos.common.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import org.prauga.photos.R
import org.prauga.photos.media.model.MediaItem

/** Opens the share sheet for [items], one or many. */
fun Context.shareMedia(items: List<MediaItem>) {
    if (items.isEmpty()) return
    val uris = items.map { it.uri.toUri() }
    val send =
        if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris.single())
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE)
                .putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
        }
    send.setType(shareMimeType(items)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    // The share sheet only previews streams that are also in the clip.
    send.clipData =
        ClipData.newRawUri(null, uris.first()).apply {
            uris.drop(1).forEach { addItem(ClipData.Item(it)) }
        }
    startActivity(
        Intent.createChooser(send, getString(R.string.share_title))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )
}

/** The narrowest type covering [items]: their own type when they share one, else by kind. */
internal fun shareMimeType(items: List<MediaItem>): String {
    val types = items.map { it.mimeType }.toSet()
    val single = types.singleOrNull()
    return when {
        single != null && single.isNotEmpty() -> single
        items.all { it.isVideo } -> "video/*"
        items.none { it.isVideo } -> "image/*"
        else -> "*/*"
    }
}
