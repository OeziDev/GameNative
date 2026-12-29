/*
 * OeziPlay
 * Copyright (C) 2026 OeziDev
 *
 * This file is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, version 3 or later.
 */
package app.gamenative.ui.oezi

import com.winlator.xserver.XKeycode
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OeziKeyboardTest {
    private val sent = mutableListOf<String>()
    private val sink = object : OeziKeySink {
        override fun press(key: XKeycode) { sent += "+${key.name.removePrefix("KEY_")}" }
        override fun release(key: XKeycode) { sent += "-${key.name.removePrefix("KEY_")}" }
        override fun type(codePoint: Int) { sent += String(Character.toChars(codePoint)) }
    }
    private val logic = OeziKeyLogic(sink)

    private fun tap(key: XKeycode) {
        logic.keyDown(key)
        logic.keyUp(key)
    }

    private fun tapModifier(key: XKeycode) {
        logic.modifierDown(key)
        logic.modifierUp(key)
    }

    private fun taken(): String = sent.joinToString(" ").also { sent.clear() }

    @Test fun `a key stays down until the finger leaves`() {
        logic.keyDown(XKeycode.KEY_W)
        assertEquals("+W", taken())
        logic.keyUp(XKeycode.KEY_W)
        assertEquals("-W", taken())
    }

    @Test fun `shift lasts for one key`() {
        tapModifier(XKeycode.KEY_SHIFT_L)
        assertTrue(logic.shifted)
        tap(XKeycode.KEY_A)
        assertEquals("+SHIFT_L +A -A -SHIFT_L", taken())
        assertFalse(logic.shifted)
    }

    @Test fun `a second tap locks shift, a third lets go`() {
        repeat(2) { tapModifier(XKeycode.KEY_SHIFT_L) }
        assertEquals(OeziKeyLogic.Hold.LOCKED, logic.hold(XKeycode.KEY_SHIFT_L))
        tap(XKeycode.KEY_A)
        tap(XKeycode.KEY_B)
        assertEquals("+SHIFT_L +A -A +B -B", taken())
        tapModifier(XKeycode.KEY_SHIFT_L)
        assertEquals("-SHIFT_L", taken())
        assertNull(logic.hold(XKeycode.KEY_SHIFT_L))
    }

    @Test fun `a held ctrl works for several keys and ends with the finger`() {
        logic.modifierDown(XKeycode.KEY_CTRL_L)
        tap(XKeycode.KEY_C)
        tap(XKeycode.KEY_V)
        logic.modifierUp(XKeycode.KEY_CTRL_L)
        assertEquals("+CTRL_L +C -C +V -V -CTRL_L", taken())
    }

    @Test fun `a typed character does not fight with a pressed shift`() {
        tapModifier(XKeycode.KEY_SHIFT_L)
        logic.type('Ü'.code)
        assertEquals("+SHIFT_L -SHIFT_L Ü -SHIFT_L", taken())
        assertFalse(logic.shifted)
        repeat(2) { tapModifier(XKeycode.KEY_SHIFT_L) }
        logic.type('Ü'.code)
        assertEquals("+SHIFT_L -SHIFT_L Ü +SHIFT_L", taken())
    }

    @Test fun `closing leaves nothing pressed`() {
        logic.keyDown(XKeycode.KEY_W)
        tapModifier(XKeycode.KEY_ALT_L)
        taken()
        logic.releaseAll()
        assertEquals("-W -ALT_L", taken())
        logic.keyUp(XKeycode.KEY_W)
        assertEquals("", taken())
    }

    @Test fun `a command opens the console, types, sends and closes`() = runTest {
        OeziTrainer.consoleOpen = false
        val console = OeziConsole(sink)
        console.run("pp 10")
        assertEquals("$LET_GO +GRAVE -GRAVE p p   1 0 +ENTER -ENTER +GRAVE -GRAVE", taken())
        // Two quick taps: the console stays open in between
        launch { console.run("a") }
        launch { console.run("b") }
        advanceUntilIdle()
        assertEquals("$LET_GO +GRAVE -GRAVE a +ENTER -ENTER b +ENTER -ENTER +GRAVE -GRAVE", taken())
        // The player had it open: it stays open
        OeziTrainer.consoleOpen = true
        console.run("a")
        assertEquals("$LET_GO a +ENTER -ENTER", taken())
        OeziTrainer.reset()
    }

    @Test fun `every layout has what a console needs`() {
        OeziKeyLayout.entries.forEach { layout ->
            val letters = layout.rows(symbols = false, functionKeys = false).flatten()
            val plain = letters.joinToString("") { it.label }
            assertTrue(layout.id, ('a'..'z').all { it in plain } && "1234567890_.".all { it in plain })
            assertEquals(layout.id, 12, layout.rows(symbols = false, functionKeys = true).first().size)
        }
        val german = OeziKeyLayout.GERMAN.rows(symbols = false, functionKeys = false)
        // The key at the place of Z on a German keyboard sends Z
        assertEquals(OeziKeyAction.Press(XKeycode.KEY_Z), german[1][5].action)
        assertEquals(OeziKeyAction.Type('ü'.code, 'Ü'.code), german[1].last().action)
        val turkish = OeziKeyLayout.TURKISH.rows(symbols = false, functionKeys = false).flatten()
        assertEquals("İ", turkish.first { it.label == "i" }.shiftedLabel)
        assertEquals(OeziKeyLayout.TURKISH, OeziKeyLayout.of("tr-TR"))
        assertEquals(OeziKeyLayout.ENGLISH, OeziKeyLayout.of("fr"))
    }

    private companion object {
        const val LET_GO = "-SHIFT_L -CTRL_L -ALT_L"
    }
}
