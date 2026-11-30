
package com.`as`.videorecorder

import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class FloatingService : Service() {

    private lateinit var windowManager: WindowManager
    private var panel: LinearLayout? = null
    private var paused = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {
        if (panel == null) {
            showPanel()
        }
        return START_NOT_STICKY
    }

    private fun showPanel() {

        if (Build.VERSION.SDK_INT >= 23 &&
            !Settings.canDrawOverlays(this)
        ) {
            stopSelf()
            return
        }

        windowManager =
            getSystemService(WINDOW_SERVICE) as WindowManager

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(12, 10, 12, 10)
            setBackgroundColor(Color.rgb(8, 20, 32))
        }

        val heading = TextView(this).apply {
            text = "AS VIDEO RECORDER"
            textSize = 16f
            setTextColor(Color.rgb(0, 229, 255))
            setPadding(8, 8, 8, 14)
            gravity = Gravity.CENTER
        }

        layout.addView(heading)

        fun addButton(
            label: String,
            action: () -> Unit
        ): Button {
            val button = Button(this).apply {
                text = label
                setTextColor(Color.WHITE)
                setBackgroundColor(Color.rgb(0, 100, 125))
                isAllCaps = false
                setOnClickListener {
                    action()
                }
            }

            layout.addView(button)
            return button
        }

        addButton("SCREENSHOT") {
            Toast.makeText(
                this,
                "Screenshot feature is not ready yet",
                Toast.LENGTH_SHORT
            ).show()
        }

        val pauseButton = addButton("PAUSE") {
            if (!paused) {
                sendControl(RecordingService.ACTION_PAUSE)
                paused = true
                Toast.makeText(
                    this,
                    "Recording paused",
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                sendControl(RecordingService.ACTION_RESUME)
                paused = false
                Toast.makeText(
                    this,
                    "Recording resumed",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        pauseButton.setOnClickListener {
            if (!paused) {
                sendControl(RecordingService.ACTION_PAUSE)
                paused = true
                pauseButton.text = "RESUME"
                Toast.makeText(
                    this,
                    "Recording paused",
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                sendControl(RecordingService.ACTION_RESUME)
                paused = false
                pauseButton.text = "PAUSE"
                Toast.makeText(
                    this,
                    "Recording resumed",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        addButton("STOP RECORDING") {
            sendControl(RecordingService.ACTION_STOP)
            paused = false
            pauseButton.text = "PAUSE"

            Toast.makeText(
                this,
                "Recording stopped. Floating panel remains.",
                Toast.LENGTH_LONG
            ).show()
        }

        panel = layout

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= 26) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = 15
            y = 150
        }

        windowManager.addView(layout, params)
    }

    private fun sendControl(action: String) {
        val intent = Intent(
            this,
            RecordingService::class.java
        ).apply {
            this.action = action
        }

        startService(intent)
    }

    override fun onDestroy() {
        panel?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {
            }
        }

        panel = null
        super.onDestroy()
    }
}
