/*
 * OeziPlay
 * Copyright (C) 2026 OeziDev
 *
 * This file is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, version 3 or later.
 */
package app.gamenative.ui.oezi

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class OeziMemoryGuardTest {
    private fun look(low: Boolean = false, swapFree: Long = 5000, held: Long = 3200, swapped: Long = 300, waits: Long = 5) =
        OeziMemoryGuard.Look(low, swapFree, swapTotal = 8000, held = held, swapped = swapped, waits = waits)

    /** The numbers are from the phone: Hearts of Iron IV just before Android ended it, and in good health. */
    @Test fun `a game is held only when the phone runs short`() {
        assertNull(OeziMemoryGuard.reason(look()))
        assertNotNull(OeziMemoryGuard.reason(look(held = 1199, swapped = 2045)))
        assertNotNull(OeziMemoryGuard.reason(look(low = true)))
        assertNotNull(OeziMemoryGuard.reason(look(swapFree = 400)))
        assertNotNull(OeziMemoryGuard.reason(look(waits = 2000)))
        // Before the game has started nothing is known about it
        assertNull(OeziMemoryGuard.reason(look(held = 0, swapped = 0, waits = 0)))
    }
}
