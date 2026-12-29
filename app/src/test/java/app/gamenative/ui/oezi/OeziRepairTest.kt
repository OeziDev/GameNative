/*
 * OeziPlay
 * Copyright (C) 2026 OeziDev
 *
 * This file is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, version 3 or later.
 */
package app.gamenative.ui.oezi

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import app.gamenative.service.SteamService
import app.gamenative.ui.component.dialog.state.MessageDialogState
import app.gamenative.utils.DepotManifestFiles
import `in`.dragonbra.javasteam.enums.EDepotFileFlag
import `in`.dragonbra.javasteam.types.ChunkData
import `in`.dragonbra.javasteam.types.DepotManifest
import `in`.dragonbra.javasteam.types.FileData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.RandomAccessFile
import java.util.Base64
import java.util.EnumSet
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.io.path.createTempDirectory

/** A game whose file list was cut short on disk must neither close the app nor stay broken. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class OeziRepairTest {
    private val game = createTempDirectory("oezi-repair").toFile()
    private val completed = File(game, ".DepotDownloader/completed").apply { mkdirs() }
    private val list = File(completed, "394361_1793113866903817206.manifest")

    @After fun tearDown() { game.deleteRecursively() }

    private fun manifest(names: List<String>, encrypted: Boolean = false) = DepotManifest().apply {
        depotID = 394361
        manifestGID = 1793113866903817206L
        filenamesEncrypted = encrypted
        files = ArrayList(
            names.mapIndexed { i, name ->
                FileData(
                    name,
                    ByteArray(20) { i.toByte() },
                    MutableList(1 + i % 3) { c -> ChunkData(ByteArray(20) { (i + c).toByte() }, i, c * 1_048_576L, 900_000, 1_048_576) },
                    EnumSet.noneOf(EDepotFileFlag::class.java),
                    1_048_576L * (1 + i % 3),
                    ByteArray(20),
                    "",
                )
            },
        )
    }

    private fun cut(file: File, to: Long) = RandomAccessFile(file, "rw").use { it.setLength(to) }

    @Test fun `a large list survives saving and reading`() {
        val names = List(40_000) { "history/countries/file number $it.txt" }
        manifest(names).saveToFile(list.path)
        assertTrue(DepotManifestFiles.isComplete(list))
        assertEquals(names.size, DepotManifestFiles.load(list)?.files?.size)
        assertEquals(emptySet<Int>(), DepotManifestFiles.discardDamaged(game.path))
        assertTrue(list.isFile)
    }

    @Test fun `a list cut short anywhere is noticed and does not throw`() {
        manifest(List(500) { "common/file$it.txt" }).saveToFile(list.path)
        val whole = list.readBytes()
        for (length in listOf(0, 3, 4, 7, 8, 9, 100, whole.size / 2, whole.size - 40, whole.size - 9, whole.size - 4, whole.size - 1)) {
            list.writeBytes(whole.copyOf(length))
            assertFalse("$length of ${whole.size} bytes", DepotManifestFiles.isComplete(list))
            assertNull("$length of ${whole.size} bytes", DepotManifestFiles.load(list))
        }
        list.writeBytes(whole)
        assertTrue(DepotManifestFiles.isComplete(list))
    }

    @Test fun `a damaged list leaves the record and is repaired once`() {
        manifest(List(500) { "common/file$it.txt" }).saveToFile(list.path)
        val good = File(completed, "394362_5.manifest")
        manifest(listOf("hoi4.exe")).saveToFile(good.path)
        cut(list, list.length() / 2)

        assertEquals(setOf(394361), DepotManifestFiles.discardDamaged(game.path))
        assertFalse(list.exists())
        assertEquals(setOf(394362), DepotManifestFiles.installedManifests(game.path).keys)

        // The same list damaged again: it leaves the record, but no second repair is asked for.
        manifest(List(500) { "common/file$it.txt" }).saveToFile(list.path)
        cut(list, 1000)
        assertEquals(emptySet<Int>(), DepotManifestFiles.discardDamaged(game.path))
        assertFalse(list.exists())
        assertTrue(good.isFile)
        assertTrue(DepotManifestFiles.hasSetAside(game.path, 394361))

        // A good list, even of a newer build, ends the matter.
        manifest(listOf("hoi4.exe")).saveToFile(File(completed, "394361_7.manifest").path)
        assertEquals(emptySet<Int>(), DepotManifestFiles.discardDamaged(game.path))
        assertFalse(DepotManifestFiles.hasSetAside(game.path, 394361))
    }

    @Test fun `decrypting file names replaces the list only with a whole one`() {
        val key = ByteArray(32) { (it * 7).toByte() }
        val names = List(300) { "map\\terrain\\part $it.dds" }
        manifest(names.map { encrypt(it, key) }, encrypted = true).saveToFile(list.path)

        assertTrue(DepotManifestFiles.decryptFilenames(list, key))
        val read = DepotManifestFiles.load(list)
        assertNotNull(read)
        assertFalse(read!!.filenamesEncrypted)
        assertEquals(names.map { it.replace('\\', '/') }.toSet(), read.files.map { it.fileName.replace('\\', '/') }.toSet())
        assertEquals(listOf(list.name), completed.list()!!.toList())

        cut(list, list.length() / 2)
        assertFalse(DepotManifestFiles.decryptFilenames(list, key))
        assertEquals(listOf(list.name), completed.list()!!.toList())
    }

    private fun encrypt(name: String, key: ByteArray): String {
        val aes = SecretKeySpec(key, "AES")
        val iv = ByteArray(16) { (name.length + it).toByte() }
        val head = Cipher.getInstance("AES/ECB/NoPadding").apply { init(Cipher.ENCRYPT_MODE, aes) }.doFinal(iv)
        val body = Cipher.getInstance("AES/CBC/PKCS5Padding").apply { init(Cipher.ENCRYPT_MODE, aes, IvParameterSpec(iv)) }
            .doFinal(name.toByteArray() + 0)
        return Base64.getEncoder().encodeToString(head + body)
    }

    private fun exe(path: String, bytes: Long) = File(game, path).let { file ->
        file.parentFile?.mkdirs()
        RandomAccessFile(file, "rw").use { it.setLength(bytes) }
    }

    @Test fun `without a list the exe is found on disk`() {
        assertNull(SteamService.exeOnDisk(File(game, "missing"), setOf("dowser.exe"), "hearts of iron iv"))
        exe("hoi4.exe", 60_000_000)
        exe("tools/crash_reporter.exe", 3_000_000)
        exe(".DepotDownloader/old.exe", 90_000_000)
        assertEquals("hoi4.exe", SteamService.exeOnDisk(game, setOf("dowser.exe", "dowser"), "hearts of iron iv"))
        exe("dowser.exe", 2_000_000)
        assertEquals("dowser.exe", SteamService.exeOnDisk(game, setOf("dowser.exe", "dowser"), "hearts of iron iv"))
        exe("bin/Game.exe", 5_000_000)
        assertEquals("bin/Game.exe", SteamService.exeOnDisk(game, setOf("bin\\game.exe"), "game"))
    }

    @Test fun `an error while preparing a launch is shown and does not escape`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        var loading = true
        var dialog: MessageDialogState? = null
        val guard = OeziRepair.launchGuard(app, { loading = it }, { dialog = it })
        CoroutineScope(SupervisorJob() + Dispatchers.Unconfined + guard).launch { throw IllegalStateException("list is broken") }
        assertFalse(loading)
        assertTrue(dialog!!.visible)
        assertTrue(dialog!!.message!!.contains("IllegalStateException: list is broken"))
    }
}
