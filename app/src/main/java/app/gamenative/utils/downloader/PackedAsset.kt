/*
 * OeziPlay
 * Copyright (C) 2026 OeziDev
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.gamenative.utils.downloader

import android.content.Context
import java.io.IOException

/**
 * The engine files that are packed into the APK. OeziPlay leaves the largest ones out to stay small
 * enough to send; those are downloaded the first time a game needs them.
 */
object PackedAsset {
    @JvmStatic
    fun exists(context: Context, path: String): Boolean = try {
        context.assets.open(path).close()
        true
    } catch (_: IOException) {
        false
    }
}
