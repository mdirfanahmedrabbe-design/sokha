package com.irfan.sokha.service

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import kotlin.math.abs

/** Small draggable red STOP bubble shown over other apps while a session is active. */
object StopOverlay {
    private var root: View? = null

    private fun dp(context: Context, value: Int): Int = (value * context.resources.displayMetrics.density).toInt()

    fun show(context: Context, onStop: () -> Unit) {
        if (root != null) return
        if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(context)) return
        try {
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            val size = dp(context, 64)
            val container = FrameLayout(context)
            val button = TextView(context).apply {
                text = "STOP"
                setTextColor(Color.WHITE)
                textSize = 13f
                gravity = Gravity.CENTER
                typeface = Typeface.DEFAULT_BOLD
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(0xFFE53935.toInt())
                    setStroke(dp(context, 2), 0xFFFFDAD6.toInt())
                }
            }
            container.addView(button, FrameLayout.LayoutParams(size, size))
            val lp = WindowManager.LayoutParams(
                size + dp(context, 8),
                size + dp(context, 8),
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = dp(context, 8)
                y = dp(context, 140)
            }
            container.setOnTouchListener(object : View.OnTouchListener {
                private var startX = 0
                private var startY = 0
                private var downX = 0f
                private var downY = 0f
                private var moved = false

                override fun onTouch(v: View?, e: MotionEvent): Boolean {
                    when (e.action) {
                        MotionEvent.ACTION_DOWN -> {
                            startX = lp.x; startY = lp.y; downX = e.rawX; downY = e.rawY; moved = false
                            return true
                        }
                        MotionEvent.ACTION_MOVE -> {
                            val dx = e.rawX - downX
                            val dy = e.rawY - downY
                            if (abs(dx) > 14 || abs(dy) > 14) moved = true
                            if (moved) {
                                lp.x = startX + dx.toInt()
                                lp.y = startY + dy.toInt()
                                try { wm.updateViewLayout(container, lp) } catch (ex: Exception) { }
                            }
                            return true
                        }
                        MotionEvent.ACTION_UP -> {
                            if (!moved) {
                                try { onStop() } catch (ex: Exception) { }
                            }
                            return true
                        }
                    }
                    return false
                }
            })
            wm.addView(container, lp)
            root = container
        } catch (e: Exception) {
            root = null
        }
    }

    fun hide(context: Context) {
        val v = root ?: return
        root = null
        try {
            (context.getSystemService(Context.WINDOW_SERVICE) as WindowManager).removeView(v)
        } catch (e: Exception) {
            // Already removed.
        }
    }
}
