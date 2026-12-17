// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.photos.viewer.ui

import android.content.IntentSender

sealed interface ViewerEffect {
    /** A system dialog the user must accept before MediaStore makes the change. */
    data class Confirm(val request: IntentSender) : ViewerEffect
}
