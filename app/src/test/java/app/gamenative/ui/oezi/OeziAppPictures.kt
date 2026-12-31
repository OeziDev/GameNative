/*
 * OeziPlay
 * Copyright (C) 2026 OeziDev
 *
 * This file is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, version 3 or later.
 */
package app.gamenative.ui.oezi

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import app.gamenative.PrefManager
import app.gamenative.R
import app.gamenative.data.LibraryItem
import app.gamenative.data.StoreGameDetails
import app.gamenative.ui.data.UserLoginState
import app.gamenative.enums.AppTheme
import app.gamenative.ui.enums.ConnectionState
import app.gamenative.ui.component.dialog.ContainerConfigDialog
import app.gamenative.ui.data.AppMenuOption
import app.gamenative.ui.data.DownloadDisplayDetails
import app.gamenative.ui.data.GameDisplayInfo
import app.gamenative.ui.data.LibraryState
import app.gamenative.ui.enums.AppOptionMenuType
import app.gamenative.ui.enums.LibraryTab
import app.gamenative.ui.enums.PaneType
import app.gamenative.ui.screen.library.AppScreenContent
import app.gamenative.ui.screen.library.components.GameOptionsPanel
import app.gamenative.ui.screen.library.components.LibraryListPane
import app.gamenative.ui.screen.login.UserLoginScreenContent
import app.gamenative.ui.screen.settings.SettingsPage
import app.gamenative.ui.screen.settings.SettingsScreenContent
import app.gamenative.ui.theme.PluviaTheme
import com.materialkolor.PaletteStyle
import com.winlator.container.ContainerData
import com.winlator.core.GPUHelper
import com.winlator.core.GPUInformation
import `in`.dragonbra.javasteam.enums.EPersonaState
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowDialog
import java.io.File

/** The graphics chip is read by native code, which a test on a computer has not got. */
@Implements(value = GPUInformation::class, isInAndroidSdk = false)
class NoGraphicsChip {
    companion object {
        @JvmStatic
        @Implementation
        @Suppress("ktlint:standard:function-naming", "FunctionName")
        fun __staticInitializer__() = Unit

        @JvmStatic @Implementation
        fun getRenderer(driverName: String?, context: Context?): String = "Adreno (TM) 830"

        @JvmStatic @Implementation
        fun getVulkanVersion(driverName: String?, context: Context?): String = "1.3.284"

        @JvmStatic @Implementation
        fun enumerateExtensions(driverName: String?, context: Context?): Array<String> = emptyArray()

        @JvmStatic @Implementation
        fun getVendorID(driverName: String?, context: Context?): Int = 0x5143
    }
}

@Implements(value = GPUHelper::class, isInAndroidSdk = false)
class NoGraphicsHelper {
    companion object {
        @JvmStatic
        @Implementation
        @Suppress("ktlint:standard:function-naming", "FunctionName")
        fun __staticInitializer__() = Unit

        @JvmStatic @Implementation
        fun vkGetDeviceExtensions(): Array<String> = emptyArray()

        @JvmStatic @Implementation
        fun vkGetApiVersionSafe(): Int = (1 shl 22) or (3 shl 12) or 284
    }
}

/** Draws the pages around the game the way a Galaxy S25 Ultra lays them out. No network, so games show without their pictures. */
@RunWith(RobolectricTestRunner::class)
@Config(
    application = Application::class, sdk = [34], qualifiers = "tr-w384dp-h832dp-port-xhdpi",
    shadows = [NoGraphicsChip::class, NoGraphicsHelper::class], instrumentedPackages = ["com.winlator.core"],
)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OeziAppPictures {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun setUp() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        PrefManager.init(app)
        com.winlator.PrefManager.init(app)
        com.winlator.PrefManager.putString("gpu_renderer2", "Adreno (TM) 830")
    }

    private fun shot(name: String, dialog: Boolean = false, content: @Composable () -> Unit) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            PluviaTheme { Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) { content() } }
        }
        repeat(6) {
            compose.mainClock.advanceTimeBy(400)
            Thread.sleep(60)
        }
        val view = if (dialog) ShadowDialog.getLatestDialog().window!!.decorView else compose.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        compose.runOnUiThread { view.draw(Canvas(bitmap)) }
        val file = File("build/oezi-screens/$name.png")
        file.parentFile?.mkdirs()
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private val names = listOf(
        "Hearts of Iron IV", "Euro Truck Simulator 2", "Portal 2", "Mount & Blade II: Bannerlord", "Stardew Valley",
        "The Witcher 3: Wild Hunt", "Terraria", "Hades", "Cities: Skylines", "Left 4 Dead 2", "Dead Cells", "Kenshi",
    )
    private val games = names.mapIndexed { index, name ->
        LibraryItem(index = index, appId = "STEAM_${index + 1}", name = name, sizeBytes = (index * 7L + 3) * 900_000_000L, isInstalled = index < 5)
    }
    private val day = 24L * 60 * 60 * 1000

    @Composable
    private fun Shell(place: OeziPlace, content: @Composable (androidx.compose.ui.unit.Dp) -> Unit) =
        OeziShell(place = place, onPlace = {}, onDownloads = {}, lastGame = games.first(), onContinue = {}) { content(it) }

    @Composable
    private fun Home(installed: List<LibraryItem> = games.filter { it.isInstalled }, signedIn: Boolean = true) = Shell(OeziPlace.HOME) {
        val now = System.currentTimeMillis()
        OeziHome(
            state = OeziHomeState(
                games = installed,
                lastPlayed = mapOf("STEAM_1" to now, "STEAM_2" to now - day, "STEAM_3" to now - 5 * day),
                librarySize = if (signedIn) 142 else 0,
                loading = false,
                signedIn = signedIn,
                offline = false,
            ),
            bottomSpace = it, onPlay = {}, onOpen = {}, onLibrary = {}, onSearch = {}, onSignIn = {},
        )
    }

    @Composable
    private fun Library(pane: PaneType, searching: Boolean = false, items: List<LibraryItem> = games) = Shell(OeziPlace.LIBRARY) { bottom ->
        Column(Modifier.fillMaxSize()) {
            OeziLibraryHeader(
                tabs = LibraryTab.visibleEntries,
                counts = mapOf(LibraryTab.ALL to 142, LibraryTab.STEAM to 131, LibraryTab.FAVORITES to 4, LibraryTab.LOCAL to 11),
                current = LibraryTab.ALL, onTab = {}, shown = items.size, searching = searching, query = if (searching) "kerbal" else "",
                onSearching = {}, onQuery = {}, onFilter = {}, onAdd = {}, onDown = {},
            )
            LibraryListPane(
                state = LibraryState(appInfoList = items, totalAppsInFilter = items.size, searchQuery = if (searching) "kerbal" else ""),
                listState = rememberLazyGridState(), currentLayout = pane, onPageChange = {}, onNavigate = {}, onRefresh = {}, bottomSpace = bottom,
            )
        }
    }

    @Composable
    private fun You(signedIn: Boolean = true) = Shell(OeziPlace.YOU) {
        OeziYouPage(
            profile = OeziProfile(if (signedIn) "OeziDev" else null, null, EPersonaState.Online, signedIn), isOffline = false,
            stores = listOf(OeziStore("GOG", true) {}, OeziStore("Epic Games", false) {}, OeziStore("Amazon Games", false) {}),
            bottomSpace = it, onState = {}, onSettings = {}, onThemes = {}, onRotate = {}, autoRotate = true,
            onGoOnline = {}, onGoOffline = {}, onLogout = {},
        )
    }

    @Composable
    private fun Game(installed: Boolean = true, downloading: Boolean = false, update: Boolean = false) = AppScreenContent(
        displayInfo = GameDisplayInfo(
            name = "Hearts of Iron IV", developer = "Paradox Development Studio", releaseDate = 1_465_171_200, heroImageUrl = null, iconUrl = null,
            gameId = 394360, appId = "STEAM_394360",
            installLocation = "/data/user/0/app.gamenative/Steam/steamapps/common/Hearts of Iron IV",
            sizeOnDisk = "3,4 GB", sizeFromStore = "3,4 GB", lastPlayedText = "Bugün", playtimeText = "128 saat",
            storeDetails = StoreGameDetails(description = "Bir ülkeyi yönet.", reviewPercentage = 90, reviewCount = 200_000, tags = listOf("Strateji")),
        ),
        downloadDisplayDetails = DownloadDisplayDetails(
            isInstalled = installed, isValidToDownload = true, isDownloading = downloading, downloadProgress = 0.43f,
            hasPartialDownload = false, isUpdatePending = update,
        ),
        onDownloadInstallClick = {}, onPauseResumeClick = {}, onDeleteDownloadClick = {}, onUpdateClick = {},
        optionsMenu = options,
    )

    private val options = listOf(
        AppOptionMenuType.EditContainer, AppOptionMenuType.RunContainer, AppOptionMenuType.CreateShortcut, AppOptionMenuType.AddToFavorites,
        AppOptionMenuType.VerifyFiles, AppOptionMenuType.MoveToExternalStorage, AppOptionMenuType.Uninstall, AppOptionMenuType.ForceCloudSync,
        AppOptionMenuType.StorePage,
    ).map { AppMenuOption(it, onClick = {}) }

    @Composable
    private fun Settings(page: SettingsPage?) = SettingsScreenContent(AppTheme.NIGHT, PaletteStyle.TonalSpot, {}, {}, {}, start = page)

    @Test fun home() = shot("20-ana-sayfa") { Home() }

    @Test fun homeEmpty() = shot("21-ana-sayfa-bos") { Home(emptyList(), signedIn = false) }

    @Test @Config(qualifiers = "tr-w832dp-h384dp-land-xhdpi")
    fun homeWide() = shot("22-ana-sayfa-yatay") { Home() }

    @Test @Config(qualifiers = "tr-w832dp-h384dp-land-xhdpi")
    fun homeWhileRunning() = shot("39-oyun-calisiyor") {
        OeziRunningFrame(games.first().name, games.first(), paused = false, onBack = {}, onClose = {}) { Home() }
    }

    @Test fun library() = shot("23-kutuphane") { Library(PaneType.GRID_CAPSULE) }

    @Test fun libraryRows() = shot("24-kutuphane-liste") { Library(PaneType.LIST) }

    @Test fun librarySearch() = shot("25-kutuphane-arama") { Library(PaneType.GRID_CAPSULE, searching = true, items = emptyList()) }

    @Test @Config(qualifiers = "tr-w832dp-h384dp-land-xhdpi")
    fun libraryWide() = shot("26-kutuphane-yatay") { Library(PaneType.GRID_CAPSULE) }

    @Test fun you() = shot("27-ben") { You() }

    @Test @Config(qualifiers = "de-w832dp-h384dp-land-xhdpi")
    fun youWide() = shot("28-ben-yatay") { You() }

    @Test fun game() = shot("29-oyun") { Game() }

    @Test @Config(qualifiers = "de-w384dp-h832dp-port-xhdpi")
    fun gameDownloading() = shot("30-oyun-iniyor") { Game(installed = false, downloading = true) }

    @Test @Config(qualifiers = "tr-w832dp-h384dp-land-xhdpi")
    fun gameWide() = shot("31-oyun-yatay") { Game(update = true) }

    @Test fun gameOptions() = shot("32-oyun-secenekler") { GameOptionsPanel(isOpen = true, onDismiss = {}, options = options) }

    @Test fun settings() = shot("33-ayarlar") { Settings(null) }

    @Test fun settingsLook() = shot("34-ayarlar-gorunum") { Settings(SettingsPage.LOOK) }

    @Test @Config(qualifiers = "de-w832dp-h384dp-land-xhdpi")
    fun settingsWide() = shot("35-ayarlar-yatay") { Settings(SettingsPage.GAMES) }

    @Composable
    private fun GameSettings() = ContainerConfigDialog(
        title = "Hearts of Iron IV",
        initialConfig = ContainerData(name = "Hearts of Iron IV", executablePath = "hoi4.exe"),
        onDismissRequest = {},
        onSave = {},
    )

    @Test fun gameSettings() = shot("36-oyun-ayarlari", dialog = true) { GameSettings() }

    @Test @Config(qualifiers = "de-w832dp-h384dp-land-xhdpi")
    fun gameSettingsWide() = shot("37-oyun-ayarlari-yatay", dialog = true) { GameSettings() }

    @Test fun behind() = shot("40-arka-plan", dialog = true) { OeziBehindDialog(onDone = {}) }

    @Test fun speed() = shot("41-hiz", dialog = true) {
        OeziSpeedDialog(facts = OeziGameFacts(64, "DirectX 11", marked = false), fast = false, fellBack = true, onFast = {}, onDone = {}) {
            SwitchLine(R.string.oezi_speed_map, stringResource(R.string.oezi_speed_map_changed, 9), on = true) {}
        }
    }

    @Test fun login() = shot("38-giris") {
        UserLoginScreenContent(
            snackBarHostState = remember { SnackbarHostState() }, connectionState = ConnectionState.CONNECTED, userLoginState = UserLoginState(),
            onUsername = {}, onPassword = {}, onShowLoginScreen = {}, onRememberSession = {}, onCredentialLogin = {}, onTwoFactorLogin = {},
            onQrRetry = {}, onSetTwoFactor = {}, onUseGuardTotp = {}, onRetryConnection = {}, onContinueOffline = {}, onLaunchGog = {},
            onLaunchEpic = {}, onLaunchAmazon = {},
        )
    }

    @Test
    fun installPlace() {
        fun place(path: String) = oeziInstallPlace(path, "app.gamenative", "Telefon", "Kart")
        assertEquals("Telefon › OeziPlay › Hearts of Iron IV", place("/data/user/0/app.gamenative/Steam/steamapps/common/Hearts of Iron IV"))
        assertEquals("Telefon › OeziPlay › Hades", place("/storage/emulated/0/Android/data/app.gamenative/files/Steam/steamapps/common/Hades/"))
        assertEquals("Kart › OeziPlay › Hades", place("/storage/1A2B-3C4D/Android/data/app.gamenative/files/Steam/steamapps/common/Hades"))
        assertEquals("Telefon › Oyunlar › Hades", place("/storage/emulated/0/Oyunlar/Hades"))
        assertEquals("Kart › Oyunlar › Hades", place("/storage/1A2B-3C4D/Oyunlar/Hades"))
    }
}
