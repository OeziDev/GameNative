/*
 * OeziPlay
 * Copyright (C) 2026 OeziDev
 *
 * This file is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, version 3 or later.
 */
package app.gamenative.ui.oezi

import android.app.ActivityManager
import android.content.Context
import android.os.SystemClock
import app.gamenative.PluviaApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File

/**
 * Keeps a big game alive behind other apps. Android moves the memory of a game nobody looks at out of the way. A
 * game that goes on reads it back all the time, the phone gets nowhere, and Android ends the game to get out of
 * it. So when memory runs short the game is held: it stands still, needs nothing, and goes on when the player is
 * back. While there is enough memory it runs on.
 */
internal object OeziMemoryGuard {
    private const val MB = 1024L * 1024

    /** Memory in MB, and how many times per second the game had to wait for memory that was moved away. */
    class Look(
        val low: Boolean,
        val swapFree: Long,
        val swapTotal: Long,
        val held: Long,
        val swapped: Long,
        val waits: Long,
    ) {
        override fun toString() = "swap $swapFree of $swapTotal, game $held here $swapped away, $waits waits/s"
    }

    /** Why the game should stand still now, or null while there is room for it. */
    fun reason(look: Look): String? = when {
        look.low -> "Android is short of memory"
        look.swapTotal > 0 && look.swapFree * 10 < look.swapTotal -> "swap is nearly full"
        look.swapped > look.held && look.swapped > 500 -> "most of the game was moved away"
        look.waits >= 300 -> "the game keeps reading its memory back"
        else -> null
    }

    /** Whether the game stands still because of [reason]. */
    @Volatile
    var holding = false
        private set

    /** Stops the game if the player is still away. The way back is [release]. */
    suspend fun hold(): Boolean = withContext(Dispatchers.Main) {
        val game = PluviaApp.xEnvironment
        if (holding || game == null || PluviaApp.isActivityInForeground || PluviaApp.isOverlayPaused) return@withContext false
        // A key still held down would go on writing to a program that no longer reads
        runCatching { PluviaApp.xServerView?.getxServer()?.inputDeviceManager?.onGuestSuspended() }
            .onFailure { Timber.w(it, "Could not let go of the keys") }
        game.onPause()
        holding = true
        true
    }

    /** Lets a held game go on. On the main thread, like [hold]. */
    fun release() {
        if (!holding) return
        holding = false
        PluviaApp.xEnvironment?.onResume()
    }

    /** The game is closed. */
    fun forget() {
        holding = false
    }

    private var lastPid = 0
    private var lastTime = 0L
    private var lastFaults = 0L
    private var lastWaits = 0L

    @Synchronized
    fun look(context: Context, pid: Int): Look {
        val memory = ActivityManager.MemoryInfo()
        context.getSystemService(ActivityManager::class.java).getMemoryInfo(memory)
        val phone = values(File("/proc/meminfo"))
        val game = if (pid > 0) values(File("/proc/$pid/status")) else emptyMap()
        val now = SystemClock.elapsedRealtime()
        val seconds = (now - lastTime) / 1000.0
        if (pid != lastPid || seconds >= 0.5) {
            val faults = if (pid > 0) majorFaults(pid) else 0
            lastWaits = if (pid == lastPid && faults >= lastFaults) ((faults - lastFaults) / seconds).toLong() else 0
            lastPid = pid
            lastTime = now
            lastFaults = faults
        }
        return Look(
            low = memory.lowMemory,
            swapFree = phone["SwapFree"] ?: 0,
            swapTotal = phone["SwapTotal"] ?: 0,
            held = game["VmRSS"] ?: 0,
            swapped = game["VmSwap"] ?: 0,
            waits = lastWaits,
        )
    }

    /** Lines such as "SwapFree:  123456 kB", in megabytes. */
    private fun values(file: File): Map<String, Long> = runCatching {
        file.readLines().filter { it.endsWith(" kB") }.associate { line ->
            line.substringBefore(':') to line.substringAfter(':').removeSuffix(" kB").trim().toLong() * 1024 / MB
        }
    }.getOrDefault(emptyMap())

    /** Field 12 of the program's stat line. Its second field is the name, which may hold spaces. */
    private fun majorFaults(pid: Int): Long =
        runCatching { File("/proc/$pid/stat").readText().substringAfterLast(") ").split(' ')[9].toLong() }.getOrDefault(0)
}
