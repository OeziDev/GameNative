/*
 * OeziPlay
 * Copyright (C) 2026 OeziDev
 *
 * This file is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, version 3 or later.
 */
package app.gamenative.ui.oezi

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import app.gamenative.PluviaApp
import app.gamenative.PrefManager
import app.gamenative.R
import app.gamenative.service.NotificationActionReceiver
import app.gamenative.service.NotificationHelper
import app.gamenative.utils.ContainerUtils
import app.gamenative.utils.LocaleHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

/**
 * Tells Android that a game is running, so it leaves the app and its Windows processes alone while
 * another app is in front. The notification leads back to the game or ends it.
 */
class OeziGameService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var watch: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        name = intent?.getStringExtra(GAME)
        shown = state()
        startForeground(NOTIFICATION, notification(shown))
        if (watch == null) {
            watch = scope.launch { watchMemory() }
            scope.launch { OeziThreadGuide.run(this@OeziGameService) }
        }
        // A game does not survive the end of the app, so neither does this
        return START_NOT_STICKY
    }

    /** Notes the memory now and then, and behind other apps holds the game before Android would end it. */
    private suspend fun watchMemory() {
        while (true) {
            OeziSessionLog.noteUsage(this)
            show()
            val front = PluviaApp.isActivityInForeground
            var seconds = if (front) 60 else 20
            var tight = 0
            while (seconds-- > 0 && PluviaApp.isActivityInForeground == front) {
                delay(1_000)
                if (front || OeziMemoryGuard.holding || !OeziPrefs.keepRunning) continue
                val look = OeziMemoryGuard.look(this, OeziSessionLog.gamePid)
                val why = OeziMemoryGuard.reason(look)
                tight = if (why == null) 0 else tight + 1
                // Twice in a row: one short jam is no reason to stop
                if (tight >= 2 && OeziMemoryGuard.hold()) {
                    OeziSessionLog.note(this, "held: $why ($look)")
                    show()
                }
            }
        }
    }

    private var name: String? = null
    private var shown = 0

    /** What the notification says about the game. */
    private fun state(): Int = when {
        OeziMemoryGuard.holding -> R.string.oezi_game_held
        !PluviaApp.isActivityInForeground && !OeziPrefs.keepRunning -> R.string.oezi_running_paused
        else -> R.string.oezi_game_running
    }

    private fun show() {
        val now = state()
        if (now == shown) return
        shown = now
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION, notification(now))
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        OeziSessionLog.note(this, "Android wants memory back, level $level")
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        stopSelf()
    }

    private fun notification(text: Int): Notification {
        val texts = LocaleHelper.applyLanguage(this, PrefManager.appLanguage)
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, texts.getString(R.string.oezi_game_channel), NotificationManager.IMPORTANCE_LOW)
                .apply { setShowBadge(false) },
        )
        val back = packageManager.getLaunchIntentForPackage(packageName)?.putExtra(TO_GAME, true)?.let {
            PendingIntent.getActivity(this, 1, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }
        val end = PendingIntent.getBroadcast(
            this,
            1,
            Intent(this, NotificationActionReceiver::class.java).setAction(NotificationHelper.ACTION_EXIT),
            PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL)
            .setContentTitle(name ?: texts.getString(R.string.app_name))
            .setContentText(texts.getString(text))
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFF2DD4BF.toInt())
            .setOngoing(true)
            .setShowWhen(false)
            .setContentIntent(back)
            .addAction(0, texts.getString(R.string.oezi_game_close), end)
            .build()
    }

    companion object {
        private const val CHANNEL = "oezi_game"
        private const val GAME = "game"

        /** Marks the way back from the notification: to the game itself, not to the page last open. */
        const val TO_GAME = "oezi_to_game"
        private const val NOTIFICATION = 70

        /** The game being started, as the library names it. Set by the launch. */
        @Volatile
        var appId: String = ""

        internal suspend fun start(context: Context) {
            val name = withContext(Dispatchers.IO) {
                runCatching { ContainerUtils.resolveGameName(appId) }.getOrNull()?.takeIf { it.isNotBlank() && it != "Unknown" }
            }
            // Not startForegroundService: that one ends the app when the game closes before the service is up
            runCatching { context.startService(Intent(context, OeziGameService::class.java).putExtra(GAME, name)) }
                .onFailure { Timber.w(it, "Could not mark the game as running") }
        }

        internal fun stop(context: Context) {
            context.stopService(Intent(context, OeziGameService::class.java))
        }
    }
}

/** Keeps [OeziGameService] up for as long as the game is on screen or behind another app. */
@Composable
internal fun OeziGameSession() {
    val context = LocalContext.current.applicationContext
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    // Also for a game that is paused behind other apps: without this Android ends it as one of the first
    LaunchedEffect(lifecycle) {
        // Android only allows the start while the app is in front; a minimized start is made up for here
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { OeziGameService.start(context) }
    }
    DisposableEffect(Unit) {
        OeziRunning.opened(OeziGameService.appId)
        OeziSessionLog.begin(context, OeziGameService.appId)
        onDispose {
            OeziRunning.ended()
            OeziMemoryGuard.forget()
            OeziSessionLog.end(context)
            OeziGameService.stop(context)
        }
    }
}
