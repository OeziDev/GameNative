/*
 * OeziPlay
 * Copyright (C) 2026 OeziDev
 *
 * This file is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, version 3 or later.
 */
package app.gamenative.ui.oezi

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.BatteryManager
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.viewinterop.AndroidView
import androidx.test.core.app.ApplicationProvider
import app.gamenative.PluviaApp
import app.gamenative.PrefManager
import app.gamenative.powercontrol.PowerManager
import app.gamenative.ui.component.PerformanceQuickMenuState
import app.gamenative.ui.component.QuickMenu
import app.gamenative.ui.component.QuickMenuAction
import app.gamenative.ui.component.dialog.createControlLayoutPreviewView
import app.gamenative.ui.components.BootingSplash
import app.gamenative.ui.theme.PluviaTheme
import com.winlator.widget.InputControlsView
import com.winlator.xserver.XKeycode
import org.json.JSONObject
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Draws the in-game screens the way a Galaxy S25 Ultra lays them out and saves them as pictures. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34], qualifiers = "tr-w832dp-h384dp-land-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OeziScreenshots {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val app: Application get() = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() {
        PrefManager.init(app)
        PowerManager.initialize(app)
        PowerManager.currentFps = 58f
        InputControlsView.setOeziStyle(true)
        battery(tempTenths = 368)
    }

    @Suppress("DEPRECATION")
    private fun battery(tempTenths: Int) = app.sendStickyBroadcast(
        Intent(Intent.ACTION_BATTERY_CHANGED)
            .putExtra(BatteryManager.EXTRA_LEVEL, 82)
            .putExtra(BatteryManager.EXTRA_SCALE, 100)
            .putExtra(BatteryManager.EXTRA_TEMPERATURE, tempTenths),
    )

    private fun shot(name: String, millis: Long = 2_500, before: () -> Unit = {}, content: @Composable () -> Unit) {
        compose.mainClock.autoAdvance = false
        compose.setContent { PluviaTheme { content() } }
        repeat(5) {
            compose.mainClock.advanceTimeBy(millis / 5)
            Thread.sleep(60)
        }
        val view = compose.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        // The overlay loads its buttons on the first draw
        compose.runOnUiThread { view.draw(Canvas(bitmap)) }
        compose.runOnUiThread { before() }
        compose.mainClock.advanceTimeBy(100)
        compose.runOnUiThread { view.draw(Canvas(bitmap)) }
        val file = File("build/oezi-screens/$name.png")
        file.parentFile?.mkdirs()
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Composable
    private fun Game(profile: Int? = 3, tune: (InputControlsView) -> Unit = {}, overlay: @Composable () -> Unit = {}) {
        Box(
            Modifier.fillMaxSize().background(
                Brush.linearGradient(listOf(Color(0xFF7FA7B8), Color(0xFFC8B48A), Color(0xFF4F6B3E))),
            ),
        ) {
            if (profile != null) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { context ->
                        val text = context.assets.open("inputcontrols/profiles/controls-$profile.icp").bufferedReader().readText()
                        createControlLayoutPreviewView(context, JSONObject(text)).also(tune)
                    },
                )
            }
            overlay()
        }
    }

    private fun performance() = PerformanceQuickMenuState(
        hudEnabled = true, fpsLimiterEnabled = true, fpsLimiterTarget = 45, fpsLimiterMax = 120,
    )

    @Composable
    private fun Menu(visible: Boolean) = QuickMenu(
        isVisible = visible,
        onDismiss = {},
        onItemSelected = { false },
        performance = performance(),
        activeToggleIds = setOf(QuickMenuAction.INPUT_CONTROLS),
    )

    @Test fun game() = shot("1-oyun", millis = 4_000) { Game { Menu(visible = false) } }

    private val sent = mutableListOf<String>()

    @Composable
    private fun Keyboard() {
        val recorder = remember {
            object : OeziKeySink {
                override fun press(key: XKeycode) { sent += "+${key.name.removePrefix("KEY_")}" }
                override fun release(key: XKeycode) { sent += "-${key.name.removePrefix("KEY_")}" }
                override fun type(codePoint: Int) { sent += String(Character.toChars(codePoint)) }
            }
        }
        Game(profile = null) { OeziKeyboardWindow(recorder) }
    }

    /** Real touches on the drawn keys, the way the thumbs of a player land on them. */
    @Test @Config(qualifiers = "de-w832dp-h384dp-land-xhdpi")
    fun keyboardTyping() {
        OeziPrefs.keyboardLayout = "de"
        OeziPrefs.keyboardSize = 1
        OeziPrefs.keyboardX = 0.5f
        OeziPrefs.keyboardY = 1f
        compose.setContent { PluviaTheme { Keyboard() } }
        fun tap(label: String) = compose.onNodeWithText(label, useUnmergedTree = true).performTouchInput { down(center); up() }
        listOf("Konsole", "x", "p", "_", "1", "ü").forEach(::tap)
        assertEquals("+GRAVE -GRAVE +X -X +P -P _ +1 -1 ü", sent.joinToString(" "))
        sent.clear()
        // Two fingers at once, and a finger that slides off its key keeps it down until it leaves
        compose.onNodeWithText("w", useUnmergedTree = true).performTouchInput { down(center); moveBy(Offset(0f, 300f)) }
        assertEquals("+W", sent.joinToString(" "))
        compose.onNodeWithText("w", useUnmergedTree = true).performTouchInput { up() }
        assertEquals("+W -W", sent.joinToString(" "))
        sent.clear()
        tap("!#+")
        tap("@")
        tap("ABC")
        tap("q")
        assertEquals("@ +Q -Q", sent.joinToString(" "))
        // The grip moves the window and the place is kept
        compose.onNodeWithContentDescription("Tastatur verschieben").performTouchInput {
            down(center)
            repeat(10) { moveBy(Offset(-30f, -20f)) }
            up()
        }
        compose.waitForIdle()
        assertTrue("${OeziPrefs.keyboardX} ${OeziPrefs.keyboardY}", OeziPrefs.keyboardX < 0.4f && OeziPrefs.keyboardY < 0.5f)
    }

    @Test @Config(qualifiers = "de-w832dp-h384dp-land-xhdpi")
    fun keyboard() = shot("12-klavye") {
        OeziPrefs.keyboardLayout = "de"
        OeziPrefs.keyboardSize = 1
        Keyboard()
    }

    /** The round button: a tap unfolds the short menu, a hold is the keyboard, and it goes wherever it is dragged. */
    @Test fun shortMenu() {
        OeziPrefs.menuOpen = false
        OeziPrefs.menuButtonX = 0.2f
        OeziPrefs.menuButtonY = 0.2f
        var keyboard = 0
        var menu = 0
        compose.setContent { PluviaTheme { Game(profile = null) { OeziFloatingMenu(true, { menu++ }, { keyboard++ }) } } }
        fun button() = compose.onNodeWithContentDescription("OeziPlay menüsü")
        button().performTouchInput { down(center); up() }
        compose.waitForIdle()
        assertTrue(OeziPrefs.menuOpen)
        compose.onNodeWithText("Klavye", useUnmergedTree = true).performTouchInput { down(center); up() }
        assertEquals("1 0", "$keyboard $menu")
        compose.onNodeWithText("Menü", useUnmergedTree = true).performTouchInput { down(center); up() }
        assertEquals("1 1", "$keyboard $menu")
        OeziRunning.opened(HEARTS_OF_IRON_4)
        compose.onNodeWithText("Ana sayfa", useUnmergedTree = true).performTouchInput { down(center); up() }
        assertTrue(OeziRunning.away)
        OeziRunning.ended()
        compose.onNodeWithText("Hileler", useUnmergedTree = true).performTouchInput { down(center); up() }
        assertTrue(OeziTrainer.open)
        OeziTrainer.close()
        // Held first and then dragged: it moves and opens nothing
        button().performTouchInput {
            down(center)
            advanceEventTime(900)
            repeat(10) { moveBy(Offset(100f, 40f)) }
            up()
        }
        compose.waitForIdle()
        // 1000 of 1576 free pixels to the side and 400 of 680 down, less the first few that only start the drag
        assertEquals(0.2f + 1000f / 1576f, OeziPrefs.menuButtonX, 0.04f)
        assertEquals(0.2f + 400f / 680f, OeziPrefs.menuButtonY, 0.04f)
        assertEquals("1 1", "$keyboard $menu")
        assertTrue(OeziPrefs.menuOpen)
        button().performTouchInput { down(center); up() }
        compose.waitForIdle()
        assertEquals(false, OeziPrefs.menuOpen)
    }

    @Test fun trainer() = shot("14-hileler") {
        OeziPrefs.menuOpen = true
        OeziPrefs.menuButtonX = 0.05f
        OeziPrefs.menuButtonY = 0.3f
        OeziPrefs.trainerPage = 0
        Game(profile = null) {
            OeziTrainerWindow(HEARTS_OF_IRON_4) {}
            OeziFloatingMenu(true, {}, {})
        }
    }

    @Test fun trainerInstant() {
        OeziPrefs.menuOpen = true
        OeziPrefs.menuButtonX = 0.95f
        OeziPrefs.menuButtonY = 0.1f
        OeziPrefs.trainerPage = 1
        OeziTrainer.on["instantconstruction"] = true
        Thread.sleep(500)
        shot("15-hileler-aninda") {
            Game(profile = null) {
                OeziTrainerWindow(HEARTS_OF_IRON_4) {}
                OeziFloatingMenu(true, {}, {})
            }
        }
        OeziTrainer.reset()
    }

    @Test @Config(qualifiers = "de-w832dp-h384dp-land-xhdpi")
    fun trainerWarGerman() = shot("16-hileler-de") {
        OeziPrefs.trainerPage = 2
        Game(profile = null) { OeziTrainerWindow(HEARTS_OF_IRON_4) {} }
    }

    /** From the home page: the open game is never started a second time, and another one has to wait. */
    @Test fun runningGame() {
        assertEquals("nothing open", false, OeziRunning.takes("STEAM_1"))
        OeziRunning.opened("STEAM_1")
        OeziRunning.leave()
        assertTrue(OeziRunning.away)
        assertTrue(OeziRunning.takes("STEAM_2"))
        assertTrue(OeziRunning.asked && OeziRunning.away)
        assertTrue(OeziRunning.takes("STEAM_1"))
        assertEquals("back in the game", "false false", "${OeziRunning.away} ${OeziRunning.asked}")
        var backs = 0
        compose.setContent {
            PluviaTheme { OeziRunningFrame("Oyun", null, paused = false, onBack = { backs++ }, onClose = {}) {} }
        }
        compose.onNodeWithText("Oyun çalışıyor", substring = true, useUnmergedTree = true).performTouchInput { down(center); up() }
        assertEquals(1, backs)
        OeziRunning.ended()
    }

    /** The choice between the two engines, with what each of them measured last. */
    @Test @Config(qualifiers = "tr-w384dp-h832dp-port-xhdpi")
    fun engine() {
        var own by mutableStateOf(false)
        compose.setContent {
            PluviaTheme {
                OeziEngineDialog(own, needsRestart = own, measured = { if (it) null else "Son ölçüm: 41 fps, Hearts of Iron IV" }, { own = it }, {})
            }
        }
        compose.onNodeWithText("Kapat").assertExists()
        compose.onNodeWithText("Oezi Motor (deneme)").performClick()
        compose.waitForIdle()
        assertTrue(own)
        compose.onNodeWithText("Yeniden başlat").assertExists()
    }

    /** A command that cannot be taken back asks once; the player's own ones are kept for the game. */
    @Test fun trainerButtons() {
        OeziPrefs.trainerPage = 1
        OeziPrefs.saveOwnCommands(HEARTS_OF_IRON_4, listOf(OeziOwnCommand("Almanya", "tag GER")))
        val ran = mutableListOf<String>()
        compose.setContent { PluviaTheme { Game(profile = null) { OeziTrainerWindow(HEARTS_OF_IRON_4) { ran += it } } } }
        fun tap(label: String) = compose.onNodeWithText(label, useUnmergedTree = true).performTouchInput { down(center); up() }
        tap("Hepsini araştır")
        assertEquals(emptyList<String>(), ran)
        tap("Hepsini araştır")
        tap("Kaynak")
        tap("Siyasi güç")
        tap("Benim")
        tap("Almanya")
        assertEquals(listOf("research all", "pp 1000", "tag GER"), ran)
    }

    @Test fun keyboardSmall() = shot("13-klavye-kucuk-tr") {
        OeziPrefs.keyboardLayout = "tr"
        OeziPrefs.keyboardSize = 0
        OeziPrefs.keyboardGlass = 1
        Keyboard()
    }

    @Test fun pressed() {
        lateinit var overlay: InputControlsView
        shot(
            name = "2-tuslar-basili",
            before = {
                overlay.setOverlayOpacity(0.55f)
                overlay.setControlScale(1.15f)
                // A selected toggle is drawn like a held button
                overlay.profile.elements
                    .filterIndexed { index, _ -> index in listOf(3, 6, 9, 11) }
                    .forEach { it.isSelected = true }
            },
        ) { Game(tune = { overlay = it }) }
    }

    @Test fun menuHome() = shot("3-menu") { Game { Menu(visible = true) } }

    /** Further down in the menu: how fast the game goes on behind other apps. */
    @Test fun menuBehind() {
        compose.setContent { PluviaTheme { Game { Menu(visible = true) } } }
        compose.waitForIdle()
        compose.onNodeWithText("Dondur").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(0, OeziPrefs.behindFps)
        compose.onNodeWithText("5 FPS").performClick()
        compose.waitForIdle()
        assertEquals(5, OeziPrefs.behindFps)
        val view = compose.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        compose.runOnUiThread { view.draw(Canvas(bitmap)) }
        File("build/oezi-screens/17-menu-arka-plan.png").apply { parentFile?.mkdirs() }
            .outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun menuHot() {
        battery(tempTenths = 441)
        shot("4-menu-sicak") { Game { Menu(visible = true) } }
    }

    @Test fun menuHud() {
        PrefManager.quickMenuLastTab = 0
        Thread.sleep(300)
        shot("5-menu-fps") { Game { Menu(visible = true) } }
    }

    @Test
    @Config(qualifiers = "tr-w384dp-h832dp-port-xhdpi")
    fun menuPortrait() = shot("6-menu-dik") { Game(profile = null) { Menu(visible = true) } }

    @Test fun splash() = shot("7-acilis") { BootingSplash(visible = true, text = "Oyun hazırlanıyor", progress = 0.42f) }

    /** The longest German tip on a phone screen, while the length of the step is not known. */
    @Test
    @Config(qualifiers = "de-w832dp-h384dp-land-xhdpi")
    fun splashLongTip() = shot("10-acilis-uzun-ipucu") {
        BootingSplash(visible = true, text = "Spiel wird gestartet", progress = -1f, onAbort = {}, firstTip = 14)
    }

    @Test
    @Config(qualifiers = "de-w832dp-h384dp-land-xhdpi")
    fun mouseSwitch() {
        try {
            shot("11-fare-dugmesi", millis = 4_000) {
                Game(tune = {
                    it.setContainerShooterMode(true)
                    PluviaApp.inputControlsView = it
                }) { Menu(visible = false) }
            }
        } finally {
            PluviaApp.inputControlsView = null
        }
    }

    @Test fun strategy() = shot("8-strateji-tuslari") { Game(profile = 1) }

    @Test fun shooter() = shot("9-nisanci-tuslari") { Game(profile = 4) }
}
