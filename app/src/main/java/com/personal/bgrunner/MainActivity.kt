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

    private val binderListener = Shizuku.OnBinderReceivedListener { connect() }
    private val permissionListener =
        Shizuku.OnRequestPermissionResultListener { _, result ->
            if (result == PackageManager.PERMISSION_GRANTED) connect()
            else show("Shizuku permission was denied.")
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
            addView(button("Start Roblox") { startRoblox() })
            addView(button("View / control") { openViewer() })
            addView(button("Stop") { stopRoblox() })
        })

        requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 2)
        show("Waiting for Shizuku. Make sure it is running.")
        Session.onChange = { runOnUiThread { refresh() } }
        Shizuku.addRequestPermissionResultListener(permissionListener)
        Shizuku.addBinderReceivedListenerSticky(binderListener)
    }

    override fun onDestroy() {
        Shizuku.removeBinderReceivedListener(binderListener)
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
            show("Shizuku is not running. Open Shizuku and start it.")
        } else if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            Shizuku.requestPermission(1)
        } else {
            Session.bind(this)
        }
    }

    private fun refresh() {
        val running = try {
            Session.service?.isRunning
        } catch (e: Exception) {
            null
        }
        show(
            when (running) {
                null -> "Disconnected from Shizuku."
                true -> "Roblox is running in the background."
                false -> "Ready."
            }
        )
    }

    private fun startRoblox() {
        val service = Session.service ?: return connect()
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
            try {
                service.stop()
            } catch (_: Exception) {
            }
            runOnUiThread { refresh() }
        }
    }
}
