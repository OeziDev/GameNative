/*
 * OeziPlay
 * Copyright (C) 2026 OeziDev
 *
 * This file is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, version 3 or later.
 */
package app.gamenative.ui.oezi

import android.app.Application
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import androidx.test.core.app.ApplicationProvider
import app.gamenative.data.TouchGestureConfig
import com.winlator.widget.TouchpadView
import com.winlator.xserver.Pointer
import com.winlator.xserver.ScreenInfo
import com.winlator.xserver.XServer
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

/** One finger held still clicks right, in the trackpad mode and in the touchscreen mode. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class OeziHoldRightClickTest {
    private val xServer = mockk<XServer>(relaxed = true) {
        every { effectiveScreenInfo } returns ScreenInfo(1280, 720)
        every { isRelativeMouseMovement } returns false
        // A mock is made without its constructor, so its fields are empty
        XServer::class.java.getDeclaredField("pointer").apply { isAccessible = true }.set(this, Pointer(this))
    }

    private fun pad(touchscreen: Boolean) = TouchpadView(ApplicationProvider.getApplicationContext(), xServer, false).apply {
        setTouchscreenMode(touchscreen)
        setGestureConfig(TouchGestureConfig.compatibilityDefaults())
        TouchpadView.setHoldRightClick(true)
    }

    private fun TouchpadView.touch(action: Int, x: Float) {
        val now = SystemClock.uptimeMillis()
        val event = MotionEvent.obtain(now, now, action, x, 300f, 0)
        onTouchEvent(event)
        event.recycle()
    }

    private fun pass(ms: Long) = shadowOf(Looper.getMainLooper()).idleFor(ms, TimeUnit.MILLISECONDS)

    private fun rightClicks(times: Int) {
        verify(exactly = times) { xServer.injectPointerButtonPress(Pointer.Button.BUTTON_RIGHT) }
        verify(exactly = times) { xServer.injectPointerButtonRelease(Pointer.Button.BUTTON_RIGHT) }
    }

    private fun holds(touchscreen: Boolean) {
        val pad = pad(touchscreen)
        pad.touch(MotionEvent.ACTION_DOWN, 200f)
        pass(600)
        pad.touch(MotionEvent.ACTION_UP, 200f)
        pass(600)
        rightClicks(1)
        verify(exactly = 0) { xServer.injectPointerButtonPress(Pointer.Button.BUTTON_LEFT) }
    }

    @Test fun `holding clicks right on the trackpad`() = holds(touchscreen = false)

    @Test fun `holding clicks right on the touchscreen`() = holds(touchscreen = true)

    @Test fun `a short tap, a moving finger and the switch off do not click right`() {
        for (touchscreen in listOf(false, true)) {
            val pad = pad(touchscreen)
            pad.touch(MotionEvent.ACTION_DOWN, 200f)
            pass(80)
            pad.touch(MotionEvent.ACTION_UP, 200f)
            pass(600)
            pad.touch(MotionEvent.ACTION_DOWN, 200f)
            pad.touch(MotionEvent.ACTION_MOVE, 400f)
            pass(600)
            pad.touch(MotionEvent.ACTION_UP, 400f)
            pass(600)
            TouchpadView.setHoldRightClick(false)
            pad.touch(MotionEvent.ACTION_DOWN, 200f)
            pass(600)
            pad.touch(MotionEvent.ACTION_UP, 200f)
            pass(600)
        }
        rightClicks(0)
    }
}
