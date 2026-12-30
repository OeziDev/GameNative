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
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.system.Os
import android.system.OsConstants
import app.gamenative.PluviaApp
import app.gamenative.utils.ContainerUtils
import timber.log.Timber
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.roundToInt

/**
 * Short notes about the open game: how it is set up, how much memory is left, which programs run. When Android
 * ends the app or the game behind another app nobody sees why, and these notes are all that remains.
 */
internal object OeziSessionLog {
    private const val NAME = "oezi_session.txt"
    private const val CLOSED = "closed"
    private const val MAX_LINES = 400

    // One thread, so the lines stay in order and the game never waits for the storage
    private val writer = Executors.newSingleThreadExecutor()

    fun file(context: Context) = File(context.filesDir, NAME)

    fun begin(context: Context, appId: String) = write {
        game = appId
        samples.clear()
        lastTime = 0L
        file(context).writeText("== $appId, ${OeziPlay.NAME} ${OeziPlay.VERSION} ==\n")
        append(context, setup(context, appId))
        append(context, usage(context))
    }

    fun note(context: Context, text: String) = write { append(context, text) }

    fun noteUsage(context: Context) = write {
        val front = PluviaApp.isActivityInForeground && !OeziRunning.away
        val fps = fps()
        if (front && wasFront && fps != null) samples += fps
        wasFront = front
        append(context, "${if (front) "in front" else "behind"}: ${fps ?: "?"} fps, ${power(context)}, ${usage(context)}")
    }

    fun end(context: Context) = write {
        // The middle value: loading screens and pauses do not count, and three minutes are the least to say anything
        if (samples.size >= 3) {
            val fps = samples.sorted()[samples.size / 2]
            OeziEngine.measured(game, fps)
            append(context, "measured $fps fps with ${OeziEngine.name}")
        }
        samples.clear()
        append(context, CLOSED)
    }

    private var game = ""
    private val samples = ArrayList<Int>()
    private var wasFront = false
    private var lastTime = 0L
    private var lastFrames = 0L

    /** Frames per second since the last call. */
    private fun fps(): Int? {
        val frames = PluviaApp.xServerView?.getxServer()?.presentedFrames ?: return null
        val now = SystemClock.elapsedRealtime()
        val seconds = (now - lastTime) / 1000.0
        val made = frames - lastFrames
        val known = lastTime != 0L && seconds > 5 && made >= 0
        lastTime = now
        lastFrames = frames
        return if (known) (made / seconds).roundToInt() else null
    }

    /** What the phone pays for it: battery current, warmth and how far Android already slows things down. */
    private fun power(context: Context): String {
        val current = context.getSystemService(BatteryManager::class.java).getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val warmth = (battery?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10
        val throttled = if (Build.VERSION.SDK_INT >= 29) context.getSystemService(PowerManager::class.java).currentThermalStatus else 0
        return "current $current, $warmth C, thermal $throttled"
    }

    /** Whether the app went away while a game was open. Read this before the next game begins. */
    fun unfinished(context: Context): Boolean =
        runCatching { file(context).takeIf { it.exists() }?.readLines()?.lastOrNull { it.isNotBlank() } }.getOrNull()
            ?.let { !it.endsWith(CLOSED) } ?: false

    /** Waits until everything noted so far is in the file. */
    fun flush() {
        runCatching { writer.submit {}.get() }
    }

    private fun write(block: () -> Unit) {
        writer.execute { runCatching(block).onFailure { Timber.w(it, "Could not note the session") } }
    }

    private fun append(context: Context, text: String) {
        val file = file(context)
        val time = SimpleDateFormat("MM-dd HH:mm:ss", Locale.US).format(Date())
        file.appendText("$time $text\n")
        // A long evening must not fill the storage; the start says how the game is set up, so it stays
        if (file.length() > 120_000) {
            val lines = file.readLines()
            if (lines.size > MAX_LINES) file.writeText((lines.take(3) + "..." + lines.takeLast(MAX_LINES / 2)).joinToString("\n", postfix = "\n"))
        }
    }

    private fun setup(context: Context, appId: String): String {
        val c = ContainerUtils.getContainer(context, appId)
        return listOf(
            "engine=${OeziEngine.name}", "wine=${c.wineVersion}", "emulator=${c.emulator}", "wow64=${c.isWoW64Mode}",
            "fex=${c.fexCoreVersion}/${c.fexCorePreset}", "box64=${c.box64Version}/${c.box64Preset}",
            "driver=${c.graphicsDriver}(${c.graphicsDriverConfig})", "dx=${c.dxWrapper}(${c.dxWrapperConfig})",
            "renderer=${c.displayRenderer}/${c.displayServer}", "present=${c.rendererPresentMode}", "screen=${c.screenSize}",
            "audio=${c.audioDriver}", "cpu=${c.cpuList}", "startup=${c.startupSelection}", "suspend=${c.suspendPolicy}",
            "keepRunning=${OeziPrefs.keepRunning}",
        ).joinToString(" ")
    }

    private fun usage(context: Context): String {
        val memory = ActivityManager.MemoryInfo()
        context.getSystemService(ActivityManager::class.java).getMemoryInfo(memory)
        val programs = programs()
        return "free ${memory.availMem / MB} of ${memory.totalMem / MB} MB" +
            (if (memory.lowMemory) " LOW" else "") +
            ", ${programs.size} programs: " + programs.take(8).joinToString { "${it.first} ${it.second}" }
    }

    /** The app and everything it started, the largest first, with the megabytes each one holds. */
    private fun programs(): List<Pair<String, Long>> {
        val page = Os.sysconf(OsConstants._SC_PAGESIZE)
        val own = Os.getuid()
        return File("/proc").listFiles { f -> f.name.first().isDigit() }.orEmpty().mapNotNull { dir ->
            runCatching {
                if (Os.stat(dir.path).st_uid != own) return@runCatching null
                val name = File(dir, "cmdline").readText().substringBefore('\u0000')
                    .substringAfterLast('/').substringAfterLast('\\').ifEmpty { File(dir, "comm").readText().trim() }
                name.take(28) to File(dir, "statm").readText().split(' ')[1].toLong() * page / MB
            }.getOrNull()
        }.sortedByDescending { it.second }
    }

    private const val MB = 1024L * 1024
}
