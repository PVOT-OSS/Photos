// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.photos.media.data

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
interface MediaDataModule {
    @Binds fun mediaSource(source: MediaStoreDataSource): MediaSource

    @Binds fun captureDetailsSource(source: ExifDataSource): CaptureDetailsSource
}
