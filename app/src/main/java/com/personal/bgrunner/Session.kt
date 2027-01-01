package com.personal.bgrunner

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.os.IBinder
import rikka.shizuku.Shizuku

object Session {
    var service: IDisplayService? = null
        private set
    var onChange: (() -> Unit)? = null

    @Volatile
    var lastTouch = 0L

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            service = IDisplayService.Stub.asInterface(binder)
            onChange?.invoke()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            service = null
            onChange?.invoke()
        }
    }

    fun bind(context: Context) {
        val args = Shizuku.UserServiceArgs(
            ComponentName(context.packageName, DisplayService::class.java.name)
        ).daemon(true).processNameSuffix("display").debuggable(false).version(1)
        Shizuku.bindUserService(args, connection)
    }
}
