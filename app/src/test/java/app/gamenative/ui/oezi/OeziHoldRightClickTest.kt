/*
 * OeziPlay
 * Copyright (C) 2026 OeziDev
 *
 * This file is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, version 3 or later.
 */
package app.gamenative.ui.oezi

import android.app.Activity
import android.app.Application
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import app.gamenative.data.TouchGestureConfig
import com.winlator.widget.TouchpadView
import com.winlator.xserver.InputDeviceManagerButtonReleaseTest
import com.winlator.xserver.Pointer
import com.winlator.xserver.ScreenInfo
import com.winlator.xserver.XServer
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

/** One finger held still clicks right, in the trackpad mode and in the touchscreen mode. A tap stays a left click. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34], shadows = [InputDeviceManagerButtonReleaseTest.HeadlessDrawable::class])
class OeziHoldRightClickTest {
    /** What the game got, in order: "+RIGHT" for a button that goes down, "-RIGHT" for one that comes up. */
    private val clicks = mutableListOf<String>()

    private fun pad(touchscreen: Boolean): TouchpadView {
        val server = XServer(ScreenInfo(1280, 720), false)
        server.renderer = mockk(relaxed = true)
        server.pointer.addOnPointerMotionListener(object : Pointer.OnPointerMotionListener {
            override fun onPointerButtonPress(button: Pointer.Button) {
                clicks += "+" + button.name.removePrefix("BUTTON_")
            }

            override fun onPointerButtonRelease(button: Pointer.Button) {
                clicks += "-" + button.name.removePrefix("BUTTON_")
            }
        })
        // On a page, because a view that is on none keeps its delayed work for later
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val pad = TouchpadView(activity, server, false)
        activity.setContentView(pad)
        pad.setTouchscreenMode(touchscreen)
        pad.setGestureConfig(TouchGestureConfig.compatibilityDefaults())
        TouchpadView.setHoldRightClick(true)
        pass(50)
        clicks.clear()
        return pad
    }

    private fun TouchpadView.touch(action: Int, x: Float) {
        val now = SystemClock.uptimeMillis()
        val event = MotionEvent.obtain(now, now, action, x, 200f, 0)
        onTouchEvent(event)
        event.recycle()
    }

    private fun pass(ms: Long) = shadowOf(Looper.getMainLooper()).idleFor(ms, TimeUnit.MILLISECONDS)

    private fun TouchpadView.hold() {
        touch(MotionEvent.ACTION_DOWN, 100f)
        pass(600)
        // A tap is told from a hold by the real clock, which does not move with the one above
        Thread.sleep(TouchpadView.MAX_TAP_MILLISECONDS + 50L)
        touch(MotionEvent.ACTION_UP, 100f)
        pass(600)
    }

    @Test fun `holding clicks right on the trackpad`() {
        pad(touchscreen = false).hold()
        assertEquals(listOf("+RIGHT", "-RIGHT"), clicks)
    }

    @Test fun `holding clicks right on the touchscreen`() {
        pad(touchscreen = true).hold()
        assertEquals(listOf("+RIGHT", "-RIGHT"), clicks)
    }

    @Test fun `a short tap still clicks left`() {
        for (touchscreen in listOf(false, true)) {
            val pad = pad(touchscreen)
            pad.touch(MotionEvent.ACTION_DOWN, 100f)
            pass(80)
            pad.touch(MotionEvent.ACTION_UP, 100f)
            pass(600)
            assertEquals("touchscreen $touchscreen", listOf("+LEFT", "-LEFT"), clicks)
        }
    }

    @Test fun `a moving finger and the switch off do not click right`() {
        for (touchscreen in listOf(false, true)) {
            val pad = pad(touchscreen)
            pad.touch(MotionEvent.ACTION_DOWN, 100f)
            pad.touch(MotionEvent.ACTION_MOVE, 250f)
            pass(600)
            pad.touch(MotionEvent.ACTION_UP, 250f)
            pass(600)
            TouchpadView.setHoldRightClick(false)
            pad.hold()
            assertEquals("touchscreen $touchscreen", emptyList<String>(), clicks.filter { "RIGHT" in it })
        }
    }
}
