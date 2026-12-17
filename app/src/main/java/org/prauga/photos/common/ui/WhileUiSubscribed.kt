// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.photos.common.ui

import kotlinx.coroutines.flow.SharingStarted

// Survives a rotation without re-querying MediaStore, but stops the queries soon after the app
// leaves view.
private const val STOP_TIMEOUT_MILLIS = 5_000L

val WhileUiSubscribed: SharingStarted = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS)
