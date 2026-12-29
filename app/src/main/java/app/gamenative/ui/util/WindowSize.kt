// Changed for OeziPlay by OeziDev, 2026.
package app.gamenative.ui.util

import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.DisposableEffect
import android.view.InputDevice
import android.os.Looper
import android.os.Handler
import android.hardware.input.InputManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.gamenative.PrefManager

/**
 * Window width size classes based on Material Design 3 guidelines.
 * https://m3.material.io/foundations/layout/applying-layout/window-size-classes
 */
enum class WindowWidthClass {
    COMPACT,  // < 600dp
    MEDIUM,   // 600-840dp
    EXPANDED, // > 840dp
}

@Composable
fun rememberWindowWidthClass(): WindowWidthClass {
    val configuration = LocalConfiguration.current
    return remember(configuration.screenWidthDp) {
        when {
            configuration.screenWidthDp < 600 -> WindowWidthClass.COMPACT
            configuration.screenWidthDp < 840 -> WindowWidthClass.MEDIUM
            else -> WindowWidthClass.EXPANDED
        }
    }
}

@Composable
fun rememberScreenWidthDp(): Int {
    val configuration = LocalConfiguration.current
    return configuration.screenWidthDp
}

@Composable
fun shouldShowGamepadUI(): Boolean {
    if (!PrefManager.showGamepadHints) {
        return false
    }
    // The hints name controller buttons, so they only show while one is connected
    return rememberGamepadConnected() && rememberWindowWidthClass() != WindowWidthClass.COMPACT
}

@Composable
private fun rememberGamepadConnected(): Boolean {
    val context = LocalContext.current
    fun connected() = InputDevice.getDeviceIds().any { id ->
        val sources = InputDevice.getDevice(id)?.takeUnless { it.isVirtual }?.sources ?: 0
        sources and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD ||
            sources and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK
    }
    var present by remember { mutableStateOf(connected()) }
    DisposableEffect(context) {
        val manager = context.getSystemService(InputManager::class.java)
        val listener = object : InputManager.InputDeviceListener {
            override fun onInputDeviceAdded(deviceId: Int) { present = connected() }
            override fun onInputDeviceRemoved(deviceId: Int) { present = connected() }
            override fun onInputDeviceChanged(deviceId: Int) { present = connected() }
        }
        manager?.registerInputDeviceListener(listener, Handler(Looper.getMainLooper()))
        onDispose { manager?.unregisterInputDeviceListener(listener) }
    }
    return present
}

/** Room the hint bar takes at the bottom, so nothing hides behind it. */
@Composable
internal fun gamepadHintSpace(): Dp = if (shouldShowGamepadUI()) 52.dp else 0.dp

@Composable
fun adaptivePanelWidth(preferredWidth: Dp, maxWidthPercent: Float = 0.85f): Dp {
    val screenWidthDp = rememberScreenWidthDp()
    val maxWidth = (screenWidthDp * maxWidthPercent).dp
    return minOf(preferredWidth, maxWidth)
}

object AdaptivePadding {
    @Composable
    fun horizontal(): Dp = when (rememberWindowWidthClass()) {
        WindowWidthClass.COMPACT -> 12.dp
        WindowWidthClass.MEDIUM -> 16.dp
        WindowWidthClass.EXPANDED -> 20.dp
    }

    @Composable
    fun gridSpacing(): Dp = when (rememberWindowWidthClass()) {
        WindowWidthClass.COMPACT -> 8.dp
        WindowWidthClass.MEDIUM -> 10.dp
        WindowWidthClass.EXPANDED -> 12.dp
    }
}

object AdaptiveHeroHeight {
    @Composable
    fun get(): Dp = when (rememberWindowWidthClass()) {
        WindowWidthClass.COMPACT -> 200.dp
        WindowWidthClass.MEDIUM -> 300.dp
        WindowWidthClass.EXPANDED -> 420.dp
    }
}
