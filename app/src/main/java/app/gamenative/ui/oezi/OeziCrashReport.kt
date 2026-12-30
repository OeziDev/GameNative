/*
 * OeziPlay
 * Copyright (C) 2026 OeziDev
 *
 * This file is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, version 3 or later.
 */
package app.gamenative.ui.oezi

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.FileProvider
import app.gamenative.PluviaApp
import app.gamenative.PrefManager
import app.gamenative.R
import app.gamenative.ui.theme.PluviaTheme
import app.gamenative.utils.GuestOutputTail
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Tells the player why the app died last time and offers the log. The app's own crash handler only
 * sees Kotlin and Java errors; Android also remembers crashes in native code (Wine, the graphics
 * driver), kills for low memory and freezes, so this asks Android.
 */
internal object OeziCrashReport {
    private const val LAST_SEEN = "oezi_last_exit_seen"
    private const val MAX_TRACE_LINES = 900

    class Report(val messageRes: Int, val file: File)

    /** A game that ended by itself behind another app while the app lived on. Shown on the way back. */
    val gameEnd = MutableStateFlow<Report?>(null)

    /** The game's program is gone and the player did not close it. [status] is what it left with. */
    fun gameEnded(context: Context, status: Int) {
        val behind = !PluviaApp.isActivityInForeground
        val where = if (behind) "behind another app" else "in front"
        OeziSessionLog.noteGameEnd(context, "the game's program ended with $status, $where", GuestOutputTail.snapshot())
        if (!behind) return
        Thread({
            // 137: ended from outside, which on a phone is Android
            val message = if (status == 137) R.string.oezi_crash_background else R.string.oezi_crash_game
            history(context)?.let { gameEnd.value = Report(message, it) }
        }, "game-end-record").start()
    }

    /** Everything known about past ends, for the player to share at any time. Blocking. */
    fun history(context: Context): File? = try {
        val exits = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            context.getSystemService(ActivityManager::class.java)?.getHistoricalProcessExitReasons(context.packageName, 0, 16).orEmpty()
        } else {
            emptyList()
        }
        write(context, exits.firstOrNull(), exits)
    } catch (e: Exception) {
        Timber.tag("OeziPlay").w(e, "Could not write the record")
        null
    }

    /** The newest unseen crash, written to a file. Blocking. */
    fun takePending(context: Context): Report? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        return try {
            val manager = context.getSystemService(ActivityManager::class.java) ?: return null
            val exits = manager.getHistoricalProcessExitReasons(context.packageName, 0, 10)
            val seen = PrefManager.getString(LAST_SEEN, "0").toLongOrNull() ?: 0L
            val open = OeziSessionLog.unfinished(context)
            // Only the newest end can be the one that took the open game along
            val crash = exits.firstOrNull { it.timestamp > seen && messageFor(it, open && it === exits.first()) != null } ?: return null
            PrefManager.setString(LAST_SEEN, crash.timestamp.toString())
            Report(messageFor(crash, open && crash === exits.first()) ?: return null, write(context, crash, exits))
        } catch (e: Exception) {
            Timber.tag("OeziPlay").w(e, "Could not read the last exit reason")
            null
        } finally {
            // Told once: the next end of the app has nothing to do with this game any more
            if (OeziRunning.game.isEmpty() && OeziSessionLog.unfinished(context)) OeziSessionLog.end(context)
        }
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun messageFor(info: ApplicationExitInfo, gameOpen: Boolean): Int? = when (info.reason) {
        ApplicationExitInfo.REASON_CRASH, ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> R.string.oezi_crash_java
        ApplicationExitInfo.REASON_CRASH_NATIVE -> R.string.oezi_crash_native
        ApplicationExitInfo.REASON_LOW_MEMORY, ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> R.string.oezi_crash_memory
        ApplicationExitInfo.REASON_ANR -> R.string.oezi_crash_frozen
        // A plain kill counts only if the player was looking at the app
        ApplicationExitInfo.REASON_SIGNALED ->
            R.string.oezi_crash_native.takeIf { info.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE }
                ?: R.string.oezi_crash_background.takeIf { gameOpen }
        // The player closed it, or it closed itself
        ApplicationExitInfo.REASON_USER_REQUESTED, ApplicationExitInfo.REASON_USER_STOPPED, ApplicationExitInfo.REASON_EXIT_SELF -> null
        else -> R.string.oezi_crash_background.takeIf { gameOpen }
    }

    @SuppressLint("NewApi") // The list is empty below Android 11
    private fun write(context: Context, crash: ApplicationExitInfo?, all: List<ApplicationExitInfo>): File {
        val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        val dir = File(context.getExternalFilesDir(null), "debug_reports").apply { mkdirs() }
        val file = File(dir, "OeziPlay-crash.txt")
        file.bufferedWriter().use { out ->
            out.appendLine("${OeziPlay.NAME} ${OeziPlay.VERSION} (${app.gamenative.BuildConfig.VERSION_NAME})")
            out.appendLine("${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            out.appendLine()
            out.appendLine("== What Android recorded ==")
            all.forEach {
                val mark = if (it === crash) ">" else " "
                out.appendLine(
                    "$mark ${time.format(Date(it.timestamp))} reason=${it.reason} status=${it.status} " +
                        "importance=${it.importance} rss=${it.rss / 1024}MB process=${it.processName} ${it.description.orEmpty()}",
                )
            }
            out.appendLine()
            out.appendLine("== The last game ==")
            OeziSessionLog.flush()
            out.appendLine(runCatching { OeziSessionLog.file(context).readText() }.getOrDefault("none"))
            out.appendLine("battery saving: ${if (OeziBattery.isFree(context)) "off for OeziPlay" else "on"}")
            out.appendLine()
            out.appendLine("== Trace ==")
            val trace = runCatching { crash?.traceInputStream?.use { it.readBytes() } }.getOrNull()
            if (trace == null) {
                out.appendLine("none")
            } else {
                readable(trace).take(MAX_TRACE_LINES).forEach(out::appendLine)
            }
            // The app's own report has the Kotlin stack, when there is one from the same moment
            File(context.getExternalFilesDir(null), "crash_logs").listFiles()
                ?.maxByOrNull { it.lastModified() }
                ?.takeIf { crash != null && kotlin.math.abs(it.lastModified() - crash.timestamp) < 120_000 }
                ?.let {
                    out.appendLine()
                    out.appendLine("== App log ==")
                    out.appendLine(it.readText())
                }
            // Android keeps the last warnings of the app and its Windows programs for a while
            out.appendLine()
            out.appendLine("== Warnings ==")
            runCatching {
                ProcessBuilder("logcat", "-d", "-v", "time", "-t", "700", "*:W").redirectErrorStream(true).start()
                    .inputStream.bufferedReader().useLines { lines -> lines.forEach(out::appendLine) }
            }
        }
        return file
    }

    /** ANR traces are text; native tombstones are a binary record whose names and paths are plain strings. */
    internal fun readable(bytes: ByteArray): List<String> {
        val head = bytes.take(512)
        if (head.none { it.toInt() in 0..8 }) return String(bytes).lines()
        val lines = ArrayList<String>()
        val run = StringBuilder()
        for (b in bytes) {
            val c = b.toInt()
            if (c in 32..126) {
                run.append(c.toChar())
            } else {
                if (run.length >= 5) lines += run.toString()
                run.setLength(0)
            }
        }
        if (run.length >= 5) lines += run.toString()
        return lines
    }

    fun share(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val send = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newRawUri(null, uri)
        context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

@Composable
internal fun OeziCrashDialog() {
    val context = LocalContext.current
    var report by remember { mutableStateOf<OeziCrashReport.Report?>(null) }
    LaunchedEffect(Unit) {
        report = withContext(Dispatchers.IO) { OeziCrashReport.takePending(context.applicationContext) }
    }
    val gameEnd by OeziCrashReport.gameEnd.collectAsState()
    var explainLimit by remember { mutableStateOf(false) }
    if (explainLimit) OeziHelperLimitDialog(onDone = { explainLimit = false })
    val shown = gameEnd ?: report ?: return
    val done = {
        report = null
        OeziCrashReport.gameEnd.value = null
    }
    PluviaTheme {
        AlertDialog(
            onDismissRequest = done,
            title = { Text(stringResource(R.string.oezi_crash_title)) },
            text = { Text(stringResource(shown.messageRes)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        runCatching { OeziCrashReport.share(context, shown.file) }
                            .onFailure { Timber.tag("OeziPlay").w(it, "Could not share the crash log") }
                        done()
                    },
                ) { Text(stringResource(R.string.oezi_crash_share)) }
            },
            dismissButton = {
                // Our own engine is on trial, so the way back is at hand
                if (shown.messageRes == R.string.oezi_crash_native && OeziEngine.own) {
                    TextButton(
                        onClick = {
                            OeziEngine.own = false
                            done()
                            if (OeziEngine.needsRestart && OeziRunning.game.isEmpty()) OeziEngine.restart(context)
                        },
                    ) { Text(stringResource(R.string.oezi_engine_back)) }
                }
                if (shown.messageRes == R.string.oezi_crash_background && OeziHelperLimit.isInTheWay(context)) {
                    TextButton(
                        onClick = {
                            done()
                            explainLimit = true
                        },
                    ) { Text(stringResource(R.string.oezi_limit_more)) }
                }
                TextButton(onClick = done) { Text(stringResource(R.string.close)) }
            },
        )
    }
}
