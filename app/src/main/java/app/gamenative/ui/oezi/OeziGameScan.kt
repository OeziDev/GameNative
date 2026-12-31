/*
 * OeziPlay
 * Copyright (C) 2026 OeziDev
 *
 * This file is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, version 3 or later.
 */
package app.gamenative.ui.oezi

import com.winlator.container.Container
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** What a game's program tells about itself, read from the file without starting it. */
internal data class OeziGameFacts(
    val bits: Int,
    /** "DirectX 11", "Vulkan" and so on, empty when the program loads it later by itself. */
    val graphics: String,
    /**
     * Whether the program lists where threads really depend on the order of memory. FEX then guards only those
     * places, so the game is quick without giving up any safety.
     */
    val marked: Boolean,
)

internal object OeziGameScan {
    private const val IMPORTS = 1
    private const val LOAD_CONFIG = 10

    /** The game's own program. The container has the game's folder as drive A. Null when it is not there. */
    fun program(container: Container): File? {
        val path = container.executablePath.replace('\\', '/').substringAfter(":/").trimStart('/')
        if (path.isEmpty()) return null
        // The iterator hands out the same array each time
        val folder = Container.drivesIterator(container.drives).firstNotNullOfOrNull { (letter, place) -> place.takeIf { letter == "A" } }
        return File(folder ?: return null, path).takeIf { it.isFile }
    }

    fun read(program: File): OeziGameFacts? = runCatching {
        RandomAccessFile(program, "r").use { read(it) }
    }.getOrNull()

    private fun read(file: RandomAccessFile): OeziGameFacts? {
        val start = file.at(0, 64)
        if (start.getShort(0).toInt() != 0x5A4D) return null
        val pe = start.getInt(60).toLong()
        val head = file.at(pe, 24)
        if (head.getInt(0) != 0x4550) return null
        val sectionCount = head.getShort(6).toInt()
        val optionalSize = head.getShort(20).toInt() and 0xFFFF
        val optional = file.at(pe + 24, optionalSize)
        val wide = optional.getShort(0).toInt() == 0x20B
        val directories = if (wide) 112 else 96
        val table = file.at(pe + 24 + optionalSize, sectionCount * 40)
        val sections = List(sectionCount) {
            Section(table.getInt(it * 40 + 12), table.getInt(it * 40 + 16), table.getInt(it * 40 + 20))
        }

        fun place(address: Int): Long? =
            sections.firstOrNull { address >= it.address && address < it.address + it.size }?.let { it.offset.toLong() + (address - it.address) }

        fun directory(index: Int): Int = (directories + index * 8).let { if (it + 8 <= optionalSize) optional.getInt(it) else 0 }

        val names = ArrayList<String>()
        directory(IMPORTS).takeIf { it != 0 }?.let(::place)?.let { first ->
            for (i in 0 until 512) {
                val name = file.at(first + i * 20L, 20).getInt(12)
                if (name == 0) break
                place(name)?.let { names += file.text(it) }
            }
        }

        val marked = directory(LOAD_CONFIG).takeIf { it != 0 }?.let(::place)?.let { config ->
            val field = if (wide) 0x100 else 0xA0
            val width = if (wide) 8 else 4
            // Older compilers wrote a shorter list, without this field
            if (file.at(config, 4).getInt(0) < field + width) return@let false
            val value = file.at(config + field, width)
            (if (wide) value.getLong(0) else value.getInt(0).toLong()) != 0L
        } ?: false

        return OeziGameFacts(if (wide) 64 else 32, graphics(names), marked)
    }

    internal fun graphics(imports: List<String>): String {
        val names = imports.map { it.lowercase() }
        return when {
            "d3d12.dll" in names -> "DirectX 12"
            "d3d11.dll" in names -> "DirectX 11"
            names.any { it.startsWith("d3d10") } -> "DirectX 10"
            "d3d9.dll" in names -> "DirectX 9"
            "vulkan-1.dll" in names -> "Vulkan"
            "opengl32.dll" in names -> "OpenGL"
            "d3d8.dll" in names -> "DirectX 8"
            else -> ""
        }
    }

    private class Section(val address: Int, val size: Int, val offset: Int)

    private fun RandomAccessFile.at(place: Long, size: Int): ByteBuffer {
        val bytes = ByteArray(size)
        seek(place)
        readFully(bytes)
        return ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
    }

    private fun RandomAccessFile.text(place: Long): String {
        seek(place)
        val bytes = ByteArray(64)
        val read = read(bytes)
        return String(bytes, 0, bytes.indexOf(0).takeIf { it in 0 until read } ?: maxOf(read, 0), Charsets.ISO_8859_1)
    }
}
