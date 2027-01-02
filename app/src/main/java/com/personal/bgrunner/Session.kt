package com.personal.bgrunner

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.os.IBinder
import rikka.shizuku.Shizuku

object Session {
    enum class State { DISCONNECTED, BINDING, CONNECTED }

    @Volatile
    var state = State.DISCONNECTED
        private set

    var service: IDisplayService? = null
        private set

    var onChange: (() -> Unit)? = null

    @Volatile
    var lastTouch = 0L

    @Volatile
    var error: String? = null

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            service = IDisplayService.Stub.asInterface(binder)
            state = State.CONNECTED
            error = null
            onChange?.invoke()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            service = null
            state = State.DISCONNECTED
            error = "Display service disconnected."
            onChange?.invoke()
        }

        override fun onBindingDied(name: ComponentName?) {
            service = null
            state = State.DISCONNECTED
            error = "Binding died. Restart Shizuku and tap Connect."
            onChange?.invoke()
        }

        override fun onNullBinding(name: ComponentName?) {
            service = null
            state = State.DISCONNECTED
            error = "Null binding. Restart Shizuku and tap Connect."
            onChange?.invoke()
        }
    }

    fun bind(context: Context) {
        state = State.BINDING
        error = null
        onChange?.invoke()

        val args = Shizuku.UserServiceArgs(
            ComponentName(context.packageName, DisplayService::class.java.name)
        ).daemon(true).processNameSuffix("display").debuggable(false).version(1)

        try {
            Shizuku.bindUserService(args, connection)
        } catch (e: Exception) {
            state = State.DISCONNECTED
            error = "Bind error: ${e.message ?: e}"
            onChange?.invoke()
        }
    }
}
