package com.adskipper.app.service

import android.annotation.SuppressLint
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.IBinder
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import android.widget.Toast
import com.adskipper.app.R

class FloatingPickerService : Service() {

    companion object {
        fun start(context: Context) {
            context.startService(Intent(context, FloatingPickerService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, FloatingPickerService::class.java))
        }
    }

    private lateinit var windowManager: WindowManager
    private var floatingView: View? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        showFloatingBar()
    }

    @SuppressLint("ClickableViewAccessibility", "InflateParams")
    private fun showFloatingBar() {
        val view = LayoutInflater.from(this).inflate(R.layout.layout_floating_picker, null)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 48
            y = 320
        }

        var initialX = 0
        var initialY = 0
        var touchX = 0f
        var touchY = 0f

        view.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = initialX + (event.rawX - touchX).toInt()
                    params.y = initialY + (event.rawY - touchY).toInt()
                    windowManager.updateViewLayout(view, params)
                    true
                }
                else -> false
            }
        }

        view.findViewById<TextView>(R.id.btnCaptureNode).setOnClickListener {
            val acc = SkipAdAccessibilityService.instance
            if (acc == null) {
                Toast.makeText(this, "请先开启无障碍服务", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val rule = acc.captureCurrentSkipCandidate()
            if (rule != null) {
                Toast.makeText(
                    this,
                    "已采集规则：${rule.appName} (${rule.packageName})",
                    Toast.LENGTH_LONG
                ).show()
            } else {
                Toast.makeText(this, "请切换到目标软件的开屏广告页再点击采集", Toast.LENGTH_SHORT).show()
            }
        }

        view.findViewById<TextView>(R.id.btnCloseFloating).setOnClickListener {
            stopSelf()
        }

        floatingView = view
        windowManager.addView(view, params)
    }

    override fun onDestroy() {
        floatingView?.let { windowManager.removeView(it) }
        floatingView = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
