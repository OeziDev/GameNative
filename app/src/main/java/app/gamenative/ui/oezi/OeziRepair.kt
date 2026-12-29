/*
 * OeziPlay
 * Copyright (C) 2026 OeziDev
 *
 * This file is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, version 3 or later.
 */
package app.gamenative.ui.oezi

import android.content.Context
import app.gamenative.R
import app.gamenative.enums.Marker
import app.gamenative.service.SteamService
import app.gamenative.service.download.SteamDownloadMode
import app.gamenative.ui.component.dialog.state.MessageDialogState
import app.gamenative.ui.enums.DialogType
import app.gamenative.utils.DepotManifestFiles
import app.gamenative.utils.MarkerUtils
import kotlinx.coroutines.CoroutineExceptionHandler
import timber.log.Timber

/** Keeps a damaged install or an unexpected error from closing the app when a game is started. */
object OeziRepair {
    /**
     * Repairs the list of a Steam game's files when it was cut short on disk. The update run fetches the
     * list again and checks the files that are already there, so an intact game is not downloaded twice.
     *
     * True when the repair runs and the launch has to wait for it. False when there is nothing to repair,
     * or when it cannot run now or did not help last time: the launch then goes on without the list.
     */
    fun start(appId: Int): Boolean {
        val appDir = SteamService.getAppDirPath(appId)
        val damaged = DepotManifestFiles.discardDamaged(appDir)
        if (damaged.isEmpty()) return false
        Timber.w("Repairing the file list of depot(s) $damaged of app $appId")
        val run = runCatching { SteamService.downloadApp(appId, SteamDownloadMode.UPDATE) }
            .onFailure { Timber.e(it, "Could not start the repair of app $appId") }
            .getOrNull() ?: return false
        // The run restores original files, so the next launch has to prepare them again.
        MarkerUtils.removeMarker(appDir, Marker.STEAM_DLL_REPLACED)
        MarkerUtils.removeMarker(appDir, Marker.STEAM_DLL_RESTORED)
        MarkerUtils.removeMarker(appDir, Marker.STEAM_COLDCLIENT_USED)
        Timber.i("Repair of app $appId started: $run")
        return true
    }

    fun repairDialog(context: Context) = MessageDialogState(
        visible = true,
        type = DialogType.SYNC_FAIL,
        title = context.getString(R.string.oezi_repair_title),
        message = context.getString(R.string.oezi_repair_text),
        dismissBtnText = context.getString(R.string.ok),
    )

    /** Shows what went wrong while a launch was prepared, instead of letting it take the app down. */
    fun launchGuard(
        context: Context,
        setLoadingDialogVisible: (Boolean) -> Unit,
        setMessageDialogState: (MessageDialogState) -> Unit,
    ) = CoroutineExceptionHandler { _, error ->
        Timber.tag("OeziPlay").e(error, "Launch preparation failed")
        setLoadingDialogVisible(false)
        setMessageDialogState(
            MessageDialogState(
                visible = true,
                type = DialogType.SYNC_FAIL,
                title = context.getString(R.string.oezi_launch_failed_title),
                message = context.getString(
                    R.string.oezi_launch_failed_text,
                    listOfNotNull(error.javaClass.simpleName, error.message?.take(300)).joinToString(": "),
                ),
                dismissBtnText = context.getString(R.string.ok),
            ),
        )
    }
}
