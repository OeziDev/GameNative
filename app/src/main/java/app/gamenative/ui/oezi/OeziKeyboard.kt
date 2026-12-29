/*
 * OeziPlay
 * Copyright (C) 2026 OeziDev
 *
 * This file is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, version 3 or later.
 */
package app.gamenative.ui.oezi

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.gamenative.PluviaApp
import com.winlator.xserver.XKeycode
import com.winlator.xserver.XServer
import kotlinx.coroutines.delay

/** Whether the small keyboard is over the game. [toggle] keeps the way to Android's own keyboard. */
internal object OeziKeyboard {
    private var system: (() -> Unit)? = null

    var open by mutableStateOf(false)
        private set

    fun toggle(androidKeyboard: () -> Unit) {
        system = androidKeyboard
        open = !open
        if (open) OeziTrainer.close()
    }

    /** True when it was open, so a back press ends here. */
    fun close(): Boolean {
        val was = open
        open = false
        return was
    }

    fun switchToAndroid() {
        open = false
        system?.invoke()
    }
}

/** Where the keys go. */
internal interface OeziKeySink {
    fun press(key: XKeycode)
    fun release(key: XKeycode)
    fun type(codePoint: Int)
}

/** Sends keys straight to the running game: no text field, no focus change, so an open console stays active. */
internal class GameKeySink(private val server: XServer) : OeziKeySink {
    // A stopped game does not take its keys, and waiting for it would freeze the app
    override fun press(key: XKeycode) {
        if (PluviaApp.isOverlayPaused) return
        server.injectKeyPress(key)
        OeziTrainer.onKey(key)
    }

    override fun release(key: XKeycode) {
        if (!PluviaApp.isOverlayPaused) server.injectKeyRelease(key)
    }

    override fun type(codePoint: Int) {
        if (!PluviaApp.isOverlayPaused) server.injectCharacter(codePoint)
    }
}

/**
 * Turns touches into key presses. A key stays down in the game for as long as the finger is on it.
 * Shift, Ctrl and Alt stay down after a tap until the next key (a second tap keeps them down, a third
 * lets go), and work as usual while a finger holds them.
 */
internal class OeziKeyLogic(private val sink: OeziKeySink) {
    enum class Hold { ONCE, LOCKED }

    companion object {
        private const val PASTE_GAP_MS = 10L
        private const val PASTE_LIMIT = 2_000

        /**
         * Copied text as a game console takes it: web pages use curly quotes, long dashes and hidden spaces
         * that no command knows. A line break in the middle stays (it sends the line), one at the end goes.
         */
        fun forConsole(copied: String): String = copied
            .replace("\r\n", "\n").replace('\r', '\n')
            .replace(Regex("[\u201C\u201D\u201E\u00AB\u00BB]"), "\"")
            .replace(Regex("[\u2018\u2019\u201A]"), "'")
            .replace(Regex("[\u2010-\u2015\u2212]"), "-")
            .replace(Regex("[\u00A0\u2000-\u200A\u202F]"), " ")
            .replace(Regex("[\u200B-\u200F\u2060\uFEFF\u00AD]"), "")
            .trim()
            .take(PASTE_LIMIT)
    }

    private val holds = mutableStateMapOf<XKeycode, Hold>()
    private val underFinger = mutableSetOf<XKeycode>()
    private val usedUnderFinger = mutableSetOf<XKeycode>()
    private val down = mutableSetOf<XKeycode>()

    fun hold(modifier: XKeycode): Hold? = holds[modifier]

    val shifted: Boolean get() = holds[XKeycode.KEY_SHIFT_L] != null

    fun modifierDown(modifier: XKeycode) {
        underFinger += modifier
        when (holds[modifier]) {
            null -> {
                sink.press(modifier)
                holds[modifier] = Hold.ONCE
            }
            Hold.ONCE -> holds[modifier] = Hold.LOCKED
            Hold.LOCKED -> letGo(modifier)
        }
    }

    fun modifierUp(modifier: XKeycode) {
        underFinger -= modifier
        // Held like on a real keyboard: it ends with the finger
        if (usedUnderFinger.remove(modifier) && holds[modifier] == Hold.ONCE) letGo(modifier)
    }

    fun keyDown(key: XKeycode) {
        down += key
        sink.press(key)
    }

    fun keyUp(key: XKeycode) {
        if (!down.remove(key)) return
        sink.release(key)
        spend()
    }

    /** A character without a key of its own on the game's keyboard, such as ü or an underscore. */
    fun type(codePoint: Int) {
        // The server presses Shift itself where the character needs it
        if (shifted) sink.release(XKeycode.KEY_SHIFT_L)
        sink.type(codePoint)
        spend()
        if (shifted) sink.press(XKeycode.KEY_SHIFT_L)
    }

    /** Types [text] letter by letter, which works in every console and chat, also where Ctrl+V does not. */
    suspend fun paste(text: String) {
        // A Ctrl or Shift that is still down would turn the letters into shortcuts
        releaseAll()
        text.codePoints().toArray().forEach {
            sink.type(it)
            delay(PASTE_GAP_MS)
        }
    }

    /** Nothing may stay pressed in the game once the keyboard is gone. */
    fun releaseAll() {
        down.toList().forEach(sink::release)
        down.clear()
        holds.keys.toList().forEach(::letGo)
        underFinger.clear()
        usedUnderFinger.clear()
    }

    private fun spend() {
        holds.filterValues { it == Hold.ONCE }.keys.toList().forEach {
            if (it in underFinger) usedUnderFinger += it else letGo(it)
        }
    }

    private fun letGo(modifier: XKeycode) {
        holds.remove(modifier)
        sink.release(modifier)
    }
}

/** What a key does. */
internal sealed interface OeziKeyAction {
    data class Press(val key: XKeycode) : OeziKeyAction
    data class Type(val plain: Int, val shifted: Int = plain) : OeziKeyAction
    data class Modifier(val key: XKeycode) : OeziKeyAction
    data object Symbols : OeziKeyAction
    data object Language : OeziKeyAction
}

internal data class OeziKey(
    val label: String,
    val action: OeziKeyAction,
    val width: Float = 1f,
    val shiftedLabel: String = label,
    /** Keys that are not letters sit back a little. */
    val quiet: Boolean = false,
)

internal enum class OeziKeyLayout(val id: String, val label: String, private val letters: List<String>, private val upper: Map<Char, Char> = emptyMap()) {
    GERMAN("de", "DE", listOf("qwertzuiopü", "asdfghjklöä", "yxcvbnmß"), mapOf('ß' to 'ẞ')),
    TURKISH("tr", "TR", listOf("qwertyuıopğü", "asdfghjklşi", "zxcvbnmöç"), mapOf('i' to 'İ', 'ı' to 'I')),
    ENGLISH("en", "EN", listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")),
    ;

    val next: OeziKeyLayout get() = entries[(ordinal + 1) % entries.size]

    /** Number row or F keys, three rows of letters or symbols, and the row with the space bar. */
    fun rows(symbols: Boolean, functionKeys: Boolean): List<List<OeziKey>> {
        val top = if (functionKeys) {
            (1..12).map { OeziKey("F$it", OeziKeyAction.Press(XKeycode.valueOf("KEY_F$it")), quiet = true) }
        } else {
            "1234567890".mapIndexed { index, digit ->
                OeziKey("$digit", OeziKeyAction.Press(XKeycode.valueOf("KEY_$digit")), shiftedLabel = "${DIGITS_SHIFTED[index]}", quiet = true)
            }
        }
        val source = if (symbols) SYMBOLS.map { row -> row.map(::symbol) } else letters.map { row -> row.map(::letter) }
        val shift = OeziKey("⇧", OeziKeyAction.Modifier(XKeycode.KEY_SHIFT_L), width = 1.5f, quiet = true)
        val back = OeziKey("⌫", OeziKeyAction.Press(XKeycode.KEY_BKSP), width = 1.5f, quiet = true)
        val bottom = listOf(
            OeziKey(if (this == GERMAN) "Strg" else "Ctrl", OeziKeyAction.Modifier(XKeycode.KEY_CTRL_L), width = 1.3f, quiet = true),
            OeziKey("Alt", OeziKeyAction.Modifier(XKeycode.KEY_ALT_L), width = 1.15f, quiet = true),
            OeziKey(if (symbols) "ABC" else "!#+", OeziKeyAction.Symbols, width = 1.3f, quiet = true),
            OeziKey(label, OeziKeyAction.Language, width = 1.1f, quiet = true),
            OeziKey(" ", OeziKeyAction.Press(XKeycode.KEY_SPACE), width = 2.9f),
            symbol('_'),
            OeziKey(".", OeziKeyAction.Press(XKeycode.KEY_PERIOD), shiftedLabel = ">"),
            OeziKey("◀", OeziKeyAction.Press(XKeycode.KEY_LEFT), quiet = true),
            OeziKey("▲", OeziKeyAction.Press(XKeycode.KEY_UP), quiet = true),
            OeziKey("▼", OeziKeyAction.Press(XKeycode.KEY_DOWN), quiet = true),
            OeziKey("▶", OeziKeyAction.Press(XKeycode.KEY_RIGHT), quiet = true),
            OeziKey("⏎", OeziKeyAction.Press(XKeycode.KEY_ENTER), width = 1.6f, quiet = true),
        )
        return listOf(top, source[0], source[1], listOf(shift) + source[2] + back, bottom)
    }

    private fun letter(char: Char): OeziKey {
        val big = upper[char] ?: char.uppercaseChar()
        // The 26 plain letters are real keys, so games can use them as controls. The Turkish i has no plain capital.
        return if (char in 'a'..'z' && big == char.uppercaseChar()) {
            OeziKey("$char", OeziKeyAction.Press(XKeycode.valueOf("KEY_${char.uppercaseChar()}")), shiftedLabel = "$big")
        } else {
            OeziKey("$char", OeziKeyAction.Type(char.code, big.code), shiftedLabel = "$big")
        }
    }

    private fun symbol(char: Char) = OeziKey("$char", OeziKeyAction.Type(char.code))

    companion object {
        private const val DIGITS_SHIFTED = "!@#$%^&*()"
        private val SYMBOLS = listOf("!\"#$%&/()=", "?+-*:;,'@€", "<>[]{}\\|~")

        fun of(id: String): OeziKeyLayout = entries.firstOrNull { it.id == id.take(2).lowercase() } ?: ENGLISH
    }
}
