package com.personal.bgrunner

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.SystemClock
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import rikka.shizuku.Shizuku
import kotlin.concurrent.thread

class MainActivity : Activity() {

    private lateinit var status: TextView

    private val binderListener = Shizuku.OnBinderReceivedListener {
        runOnUiThread { connect() }
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        runOnUiThread { show("Shizuku died. Restart it and tap Connect.") }
    }

    private val permissionListener =
        Shizuku.OnRequestPermissionResultListener { _, result ->
            if (result == PackageManager.PERMISSION_GRANTED) {
                connect()
            } else {
                show("Permission denied. Tap Connect to retry.")
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        status = TextView(this).apply {
            textSize = 18f
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 48)
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(64, 64, 64, 64)
            addView(status)
            addView(button("Connect to Shizuku") { connect() })
            addView(button("Start Roblox") { startRoblox() })
            addView(button("View / control") { openViewer() })
            addView(button("Stop") { stopRoblox() })
        })

        requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 2)
        show("Starting...")
        Session.onChange = { runOnUiThread { refresh() } }
        Shizuku.addRequestPermissionResultListener(permissionListener)
        Shizuku.addBinderDeadListener(binderDeadListener)
        Shizuku.addBinderReceivedListenerSticky(binderListener)
    }

    override fun onResume() {
        super.onResume()
        if (Session.service == null) connect()
    }

    override fun onDestroy() {
        Shizuku.removeBinderReceivedListener(binderListener)
        Shizuku.removeBinderDeadListener(binderDeadListener)
        Shizuku.removeRequestPermissionResultListener(permissionListener)
        Session.onChange = null
        super.onDestroy()
    }

    private fun button(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        setOnClickListener { action() }
    }

    private fun show(message: String) = runOnUiThread { status.text = message }

    private fun connect() {
        if (!Shizuku.pingBinder()) {
            show("Shizuku not detected.\n\n1. Open the Shizuku app\n2. Make sure it says 'Shizuku is running'\n3. Come back and tap Connect")
        } else if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            show("Shizuku detected.\nRequesting permission...")
            Shizuku.requestPermission(1)
        } else {
            show("Shizuku OK.\nBinding display service...")
            Session.bind(this)
        }
    }

    private fun refresh() {
        val msg = when (Session.state) {
            Session.State.BINDING -> "Binding display service..."
            Session.State.CONNECTED -> {
                val running = try { Session.service?.isRunning } catch (e: Exception) { null }
                when (running) {
                    null -> "Connected.\nService not responding."
                    true -> "Roblox is running in the background."
                    false -> "Ready. Tap Start Roblox."
                }
            }
            Session.State.DISCONNECTED -> Session.error
                ?: "Disconnected. Tap Connect to Shizuku."
        }
        show(msg)
    }

    private fun startRoblox() {
        val service = Session.service
            ?: return show("Not connected. Tap Connect to Shizuku first.")
        val component = packageManager.getLaunchIntentForPackage(ROBLOX)?.component
            ?: return show("Roblox is not installed.")
        show("Starting...")
        thread {
            val error = try {
                service.start(component.flattenToString())
            } catch (e: Exception) {
                e.toString()
            }
            runOnUiThread {
                if (error.isEmpty()) {
                    Session.lastTouch = SystemClock.elapsedRealtime()
                    startForegroundService(Intent(this, KeepAliveService::class.java))
                    refresh()
                    openViewer()
                } else {
                    show("Could not start:\n$error")
                }
            }
        }
    }

    private fun openViewer() {
        if (Session.service == null) connect()
        else startActivity(Intent(this, ViewerActivity::class.java))
    }

    private fun stopRoblox() {
        stopService(Intent(this, KeepAliveService::class.java))
        val service = Session.service ?: return
        thread {
            try { service.stop() } catch (_: Exception) {}
            runOnUiThread { refresh() }
        }
    }
}
