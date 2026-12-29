/*
 * OeziPlay
 * Copyright (C) 2026 OeziDev
 *
 * This file is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, version 3 or later.
 */
package app.gamenative.ui.oezi

import app.gamenative.BuildConfig

/** Who made this build and which one it is. */
internal object OeziPlay {
    const val NAME = "OeziPlay"
    const val AUTHOR = "OeziDev"
    const val COPYRIGHT = "Copyright (C) 2026 OeziDev"

    /** "3" out of "1.4.3-oezi.3": the number the player knows the build by. */
    val VERSION: String = BuildConfig.VERSION_NAME.substringAfterLast('.')
}
