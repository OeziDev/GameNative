/*
 * OeziPlay
 * Copyright (C) 2026 OeziDev
 *
 * This file is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, version 3 or later.
 */
package app.gamenative.ui.oezi

import android.content.Context
import android.system.Os
import android.system.OsConstants
import app.gamenative.PluviaApp
import app.gamenative.PrefManager
import app.gamenative.powercontrol.TaskAffinity
import app.gamenative.utils.HotThreadFilter
import app.gamenative.utils.ProcStatParser
import kotlinx.coroutines.delay
import java.io.File

/**
 * Most games do the greater part of their work in one thread, and that thread decides how quick the game is. This
 * watches for it and keeps it on the phone's fastest cores while it has a lot to do. Everything else stays where
 * Android puts it.
 */
internal object OeziThreadGuide {
    private const val EVERY_MS = 3_000L

    /** Percent of a core: from [BUSY] on a thread is worth the fast cores, below [CALM] it gives them back. */
    private const val BUSY = 65
    private const val CALM = 35

    data class Look(val pid: Int, val tid: Int, val name: String, val load: Int, val core: Int)

    /** The busiest thread of the game at the last look, null while there is none to look at. */
    @Volatile
    var hottest: Look? = null
        private set

    @Volatile
    private var placed = 0
    private var before = 0
    private var refused = false

    var enabled: Boolean
        get() = PrefManager.getBoolean("oezi_thread_guide", true)
        set(value) = PrefManager.setBoolean("oezi_thread_guide", value)

    /** Runs for as long as the game is open. */
    suspend fun run(context: Context) {
        hottest = null
        placed = 0
        refused = false
        val fast = fastCores()
        if (fast == 0) OeziSessionLog.note(context, "threads: no core stands out")
        val sampler = Sampler()
        var last: Look? = null
        var round = 0
        while (true) {
            delay(EVERY_MS)
            if (!PluviaApp.isActivityInForeground || OeziMemoryGuard.holding) {
                sampler.forget()
                hottest = null
                last = null
                continue
            }
            // Before the game itself is up another program is the largest
            if (round++ % 5 == 0) OeziSessionLog.lookForGame()
            val now = sampler.look(OeziSessionLog.gamePid)
            hottest = now
            val target = if (enabled && fast != 0 && !refused && !slowed(fast)) choose(placed, now, last) else 0
            last = now
            if (target != placed) place(context, target, now, fast)
        }
    }

    /** The thread to keep on the fast cores, 0 for none. Two looks in a row have to agree before one goes there. */
    internal fun choose(placed: Int, now: Look?, last: Look?): Int = when {
        now == null -> 0
        now.load >= BUSY && last?.tid == now.tid && last.load >= BUSY -> now.tid
        placed != 0 && now.load >= CALM -> placed
        else -> 0
    }

    private fun place(context: Context, tid: Int, look: Look?, fast: Int) {
        if (placed != 0) {
            TaskAffinity.set(placed, before)
            placed = 0
        }
        if (tid == 0 || look == null || look.tid != tid) return
        val allowed = allowed(look.pid, tid) ?: return
        val mask = allowed and fast
        // Only on fast cores already, or kept away from them by the player's own list
        if (mask == 0 || mask == allowed) return
        val error = TaskAffinity.set(tid, mask)
        if (error == 0) {
            before = allowed
            placed = tid
            OeziSessionLog.note(context, "threads: ${look.name} ${look.load}% from core ${look.core} to the fast cores")
        } else {
            refused = true
            OeziSessionLog.note(context, "threads: Android refuses, error $error")
        }
    }

    fun describe(): String {
        val look = hottest ?: return "busiest ?"
        val clock = clock(look.core, "scaling_cur_freq")?.let { " ${it / 1000} MHz" }.orEmpty()
        return "busiest ${look.name} ${look.load}% on core ${look.core}$clock" + if (placed == look.tid) " (placed)" else ""
    }

    private fun clock(core: Int, name: String): Long? =
        runCatching { File("/sys/devices/system/cpu/cpu$core/cpufreq/$name").readText().trim().toLong() }.getOrNull()

    private fun cores(): Int = Os.sysconf(OsConstants._SC_NPROCESSORS_CONF).toInt()

    private fun fastCores(): Int = fastest(List(cores()) { clock(it, "cpuinfo_max_freq") ?: 0L })

    /** A bit for each core that is clearly quicker than the others, 0 when they are all alike or unknown. */
    internal fun fastest(clocks: List<Long>): Int {
        val top = clocks.maxOrNull() ?: return 0
        if (top <= 0L || clocks.any { it <= 0L }) return 0
        val quick = clocks.indices.filter { clocks[it] >= top * 95 / 100 }
        return if (quick.size > clocks.size / 2) 0 else quick.fold(0) { mask, core -> mask or (1 shl core) }
    }

    /** A hot phone holds its fast cores back, at times below the others. Then they are the wrong place. */
    private fun slowed(fast: Int): Boolean {
        val (quick, rest) = (0 until cores()).partition { fast shr it and 1 == 1 }
        val fastNow = quick.mapNotNull { clock(it, "scaling_max_freq") }.maxOrNull() ?: return false
        val restNow = rest.mapNotNull { clock(it, "scaling_max_freq") }.maxOrNull() ?: return false
        return fastNow <= restNow
    }

    /** The cores the thread may use now, as Linux writes them: "Cpus_allowed: ff". */
    private fun allowed(pid: Int, tid: Int): Int? = runCatching {
        File("/proc/$pid/task/$tid/status").useLines { lines -> lines.first { it.startsWith("Cpus_allowed:") } }
            .substringAfter(':').trim().substringAfterLast(',').toLong(16).toInt()
    }.getOrNull()

    /** Percent, -1 when the phone does not say. */
    fun graphicsLoad(): Int = runCatching {
        File("/sys/class/kgsl/kgsl-3d0/gpu_busy_percentage").readText().filter { it.isDigit() }.toInt()
    }.getOrDefault(-1)

    private class Sampler {
        private val ticks = Os.sysconf(OsConstants._SC_CLK_TCK).coerceAtLeast(1)
        private var pid = 0
        private var time = 0L
        private var used = emptyMap<Int, Long>()

        fun forget() {
            pid = 0
            used = emptyMap()
        }

        fun look(game: Int): Look? {
            val threads = if (game > 0) File("/proc/$game/task").list() else null
            if (threads == null) {
                forget()
                return null
            }
            val now = System.nanoTime()
            val next = HashMap<Int, Long>()
            val cores = HashMap<Int, Int>()
            val candidates = ArrayList<HotThreadFilter.Candidate>()
            for (name in threads) {
                val tid = name.toIntOrNull() ?: continue
                val stat = runCatching { ProcStatParser.parse(File("/proc/$game/task/$name/stat").readText()) }.getOrNull() ?: continue
                val total = stat.utime + stat.stime
                next[tid] = total
                val earlier = used[tid]
                if (pid != game || earlier == null) continue
                cores[tid] = stat.processor ?: -1
                candidates += HotThreadFilter.Candidate(game, tid, stat.comm, (total - earlier).coerceAtLeast(0))
            }
            val seconds = (now - time) / 1e9
            pid = game
            time = now
            used = next
            val top = HotThreadFilter.pick(candidates, game) ?: return null
            return Look(game, top.tid, top.name, (top.totalTicks * 100 / ticks / seconds).toInt().coerceIn(0, 100), cores[top.tid] ?: -1)
        }
    }
}
