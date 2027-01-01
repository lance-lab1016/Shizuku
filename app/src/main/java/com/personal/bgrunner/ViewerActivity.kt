package com.personal.bgrunner

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.Gravity
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.WindowManager
import android.widget.FrameLayout

class ViewerActivity : Activity(), SurfaceHolder.Callback {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Session.service == null) {
            startActivity(Intent(this, MainActivity::class.java))
            finish()
            return
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val view = GameView(this)
        view.holder.setFixedSize(DISPLAY_W, DISPLAY_H)
        view.holder.addCallback(this)
        setContentView(FrameLayout(this).apply {
            addView(
                view, FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    Gravity.CENTER
                )
            )
        })
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        try {
            Session.service?.attach(holder.surface)
        } catch (_: Exception) {
            finish()
        }
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, w: Int, h: Int) = Unit

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        try {
            Session.service?.detach()
        } catch (_: Exception) {
        }
    }

    private class GameView(context: Context) : SurfaceView(context) {
        override fun onMeasure(widthSpec: Int, heightSpec: Int) {
            val w = MeasureSpec.getSize(widthSpec)
            val h = MeasureSpec.getSize(heightSpec)
            if (w * DISPLAY_H > h * DISPLAY_W) {
                setMeasuredDimension(h * DISPLAY_W / DISPLAY_H, h)
            } else {
                setMeasuredDimension(w, w * DISPLAY_H / DISPLAY_W)
            }
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(event: MotionEvent): Boolean {
            Session.lastTouch = SystemClock.elapsedRealtime()
            try {
                Session.service?.touch(event, width, height)
            } catch (_: Exception) {
            }
            return true
        }
    }
}
