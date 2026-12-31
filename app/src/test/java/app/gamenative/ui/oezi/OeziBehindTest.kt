/*
 * OeziPlay
 * Copyright (C) 2026 OeziDev
 *
 * This file is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, version 3 or later.
 */
package app.gamenative.ui.oezi

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import app.gamenative.PrefManager
import com.winlator.xserver.XServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class OeziBehindTest {
    /** The choice reaches the part that hands out the frames, and a paused game is one that does not go on. */
    @Test fun `the speed behind other apps follows the choice`() {
        PrefManager.init(ApplicationProvider.getApplicationContext())
        assertEquals(5, OeziPrefs.behindFps)
        OeziPrefs.behindFps = 15
        assertTrue(OeziPrefs.keepRunning)
        assertEquals(15, XServer.getHiddenFrameRate())
        OeziPrefs.behindFps = 0
        assertFalse(OeziPrefs.keepRunning)
        // Behind the home page it still goes on
        assertEquals(5, XServer.getHiddenFrameRate())
        OeziPrefs.behindFps = 5
        assertTrue(OeziPrefs.keepRunning)
    }
}
