package com.personal.bgrunner

import android.content.AttributionSource
import android.content.Context
import android.content.ContextWrapper
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.hardware.input.InputManager
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.util.DisplayMetrics
import android.util.Log
import android.view.InputDevice
import android.view.InputEvent
import android.view.MotionEvent
import android.view.Surface
import kotlin.math.min
import kotlin.system.exitProcess

const val DISPLAY_W = 1280
const val DISPLAY_H = 720
const val ROBLOX = "com.roblox.client"

/** Started by Shizuku, so this runs with shell permissions in its own process. */
class DisplayService(context: Context) : IDisplayService.Stub() {

    private val shell = ShellContext(context)
    private var display: VirtualDisplay? = null
    private var sink: ImageReader? = null
    private val sinkThread = HandlerThread("sink").apply { start() }

    private val inputManager = shell.getSystemService(InputManager::class.java)
    private val inject = InputManager::class.java.getMethod(
        "injectInputEvent", InputEvent::class.java, Int::class.javaPrimitiveType
    )
    private val setDisplayId = InputEvent::class.java.getMethod(
        "setDisplayId", Int::class.javaPrimitiveType
    )

    @Synchronized
    override fun start(component: String): String = try {
        val target = display ?: createDisplay().also { display = it }
        val output = exec(
            "/system/bin/am", "start", "-S",
            "--display", target.display.displayId.toString(),
            "-n", component
        )
        if ("Error" in output || "Exception" in output) output else ""
    } catch (e: Throwable) {
        Log.e("BgRunner", "start failed", e)
        (e.cause ?: e).toString()
    }

    private fun createDisplay(): VirtualDisplay {
        // Discards frames while hidden. Without a surface the display turns off.
        val reader = ImageReader.newInstance(DISPLAY_W, DISPLAY_H, PixelFormat.RGBA_8888, 3)
        reader.setOnImageAvailableListener(
            { it.acquireLatestImage()?.close() }, Handler(sinkThread.looper)
        )
        sink = reader

        val constructor = DisplayManager::class.java.getDeclaredConstructor(Context::class.java)
        constructor.isAccessible = true
        val manager = constructor.newInstance(shell)

        val flags = (1 shl 0) or  // public
            (1 shl 3) or          // own content only
            (1 shl 6) or          // supports touch
            (1 shl 8) or          // destroy content on removal
            (1 shl 10) or         // trusted
            (1 shl 14)            // own focus
        return manager.createVirtualDisplay(
            "RobloxBackground", DISPLAY_W, DISPLAY_H, 240, reader.surface, flags
        ) ?: error("Android refused to create the virtual display")
    }

    @Synchronized
    override fun stop() {
        exec("/system/bin/am", "force-stop", ROBLOX)
        display?.release()
        display = null
        sink?.close()
        sink = null
    }

    @Synchronized
    override fun attach(surface: Surface) {
        display?.surface = surface
    }

    @Synchronized
    override fun detach() {
        display?.surface = sink?.surface
    }

    @Synchronized
    override fun isRunning(): Boolean = display != null

    @Synchronized
    override fun touch(event: MotionEvent, viewWidth: Int, viewHeight: Int) {
        val target = display?.display ?: return
        if (viewWidth <= 0 || viewHeight <= 0) return

        // Account for letterboxing if Roblox rotates the display.
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        target.getRealMetrics(metrics)
        val scale = min(
            DISPLAY_W.toFloat() / metrics.widthPixels,
            DISPLAY_H.toFloat() / metrics.heightPixels
        )
        val offsetX = (DISPLAY_W - metrics.widthPixels * scale) / 2
        val offsetY = (DISPLAY_H - metrics.heightPixels * scale) / 2

        val count = event.pointerCount
        val props = Array(count) { i ->
            MotionEvent.PointerProperties().also { event.getPointerProperties(i, it) }
        }
        val coords = Array(count) { i ->
            MotionEvent.PointerCoords().also {
                event.getPointerCoords(i, it)
                it.x = (it.x * DISPLAY_W / viewWidth - offsetX) / scale
                it.y = (it.y * DISPLAY_H / viewHeight - offsetY) / scale
            }
        }
        val out = MotionEvent.obtain(
            event.downTime, event.eventTime, event.action, count, props, coords,
            0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0
        )
        try {
            setDisplayId.invoke(out, target.displayId)
            inject.invoke(inputManager, out, 0)
        } catch (e: Exception) {
            Log.e("BgRunner", "touch failed", e)
        } finally {
            out.recycle()
        }
    }

    override fun destroy() {
        stop()
        exitProcess(0)
    }

    private fun exec(vararg command: String): String {
        val process = ProcessBuilder(*command).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().readText()
        process.waitFor()
        return output
    }

    private class ShellContext(base: Context) : ContextWrapper(base) {
        override fun getPackageName(): String = "com.android.shell"
        override fun getOpPackageName(): String = "com.android.shell"
        override fun getApplicationContext(): Context = this
        override fun getAttributionSource(): AttributionSource =
            AttributionSource.Builder(Process.SHELL_UID)
                .setPackageName("com.android.shell")
                .build()
    }
}
