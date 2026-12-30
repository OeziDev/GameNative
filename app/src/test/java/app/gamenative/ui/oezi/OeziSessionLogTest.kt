/*
 * OeziPlay
 * Copyright (C) 2026 OeziDev
 *
 * This file is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, version 3 or later.
 */
package app.gamenative.ui.oezi

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class OeziSessionLogTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    /** Only a game that was never closed counts as taken away by Android. */
    @Test fun `an open game is told apart from a closed one`() {
        assertFalse(OeziSessionLog.unfinished(context))
        OeziSessionLog.begin(context, "STEAM_1")
        OeziSessionLog.note(context, "behind another app")
        OeziSessionLog.flush()
        assertTrue(OeziSessionLog.unfinished(context))
        OeziSessionLog.end(context)
        OeziSessionLog.flush()
        assertFalse(OeziSessionLog.unfinished(context))
        assertTrue("behind another app" in OeziSessionLog.file(context).readText())
        OeziSessionLog.begin(context, "STEAM_2")
        OeziSessionLog.flush()
        assertFalse("the last game's notes go", "STEAM_1" in OeziSessionLog.file(context).readText())
    }

    /** The last words of the programs help to find the reason, but a key among them must not leave the phone. */
    @Test fun `the end of a game keeps the last output without keys`() {
        OeziSessionLog.begin(context, "STEAM_1")
        OeziSessionLog.noteGameEnd(context, "ended with 137", "device lost\ntoken " + "aB3".repeat(40))
        OeziSessionLog.flush()
        val text = OeziSessionLog.file(context).readText()
        assertTrue("ended with 137" in text && "| device lost" in text && "| token ..." in text)
        assertFalse("aB3aB3" in text)
        OeziSessionLog.end(context)
        OeziSessionLog.flush()
    }
}
