// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.photos.common.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.flow.Flow

/** Shows each system confirmation [effects] asks for. */
@Composable
fun ConfirmationLauncher(effects: Flow<MediaEffect>) {
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {}
    LaunchedEffect(effects) {
        effects.collect { effect ->
            when (effect) {
                is MediaEffect.Confirm ->
                    launcher.launch(IntentSenderRequest.Builder(effect.request).build())
            }
        }
    }
}
