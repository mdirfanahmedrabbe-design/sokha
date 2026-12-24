package com.irfan.sokha.service

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import com.irfan.sokha.data.SokhaPrefs

object TouchGuardOverlay {
    private var root: View? = null

    fun show(context: Context, onHandControl: () -> Unit) {
        if (root != null) return
        if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(context)) return
        val sp = SokhaPrefs(context)
        if (!sp.touchBlockEnabled) return
        try {
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            val view = View(context).apply {
                setBackgroundColor(0x01000000)
            }
            val lp = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                if (SokhaAccessibilityService.instance != null) WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
                else WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
                PixelFormat.TRANSLUCENT
            )
            view.setOnTouchListener { _, event ->
                true
            }
            wm.addView(view, lp)
            root = view
        } catch (e: Exception) {
            root = null
        }
    }

    fun hide(context: Context) {
        val v = root ?: return
        root = null
        try {
            (context.getSystemService(Context.WINDOW_SERVICE) as WindowManager).removeView(v)
        } catch (e: Exception) { }
    }

    fun isShowing(): Boolean = root != null
}
