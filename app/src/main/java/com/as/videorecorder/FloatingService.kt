
package com.`as`.videorecorder

import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import kotlin.math.abs

class FloatingService : Service() {

    private lateinit var windowManager: WindowManager
    private var root: LinearLayout? = null
    private var paused = false

    private lateinit var icon: TextView
    private lateinit var params: WindowManager.LayoutParams

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {
        if (root == null) {
            showFloatingIcon()
        }
        return START_NOT_STICKY
    }

    private fun showFloatingIcon() {

        if (Build.VERSION.SDK_INT >= 23 &&
            !Settings.canDrawOverlays(this)
        ) {
            stopSelf()
            return
        }

        windowManager =
            getSystemService(WINDOW_SERVICE) as WindowManager

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(8, 8, 8, 8)
            background = GradientDrawable().apply {
                setColor(Color.rgb(10, 20, 35))
                cornerRadius = 22f
                setStroke(2, Color.rgb(0, 229, 255))
            }
        }

        root = container

        icon = TextView(this).apply {
            text = "AS"
            textSize = 18f
            setTextColor(Color.rgb(0, 229, 255))
            gravity = Gravity.CENTER
            setPadding(12, 12, 12, 12)
        }

        container.addView(icon)

        val menu = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(4, 4, 4, 4)
        }

        container.addView(menu)

        fun addButton(
            label: String,
            action: () -> Unit
        ): Button {

            val button = Button(this).apply {
                text = label
                textSize = 12f
                isAllCaps = false
                setTextColor(Color.WHITE)
                setBackgroundColor(Color.rgb(0, 100, 125))
                setOnClickListener { action() }
            }

            menu.addView(
                button,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            )

            return button
        }

        // START RECORDING
        addButton("START RECORDING") {

            val intent = Intent(
                this,
                MainActivity::class.java
            ).apply {
                action = MainActivity.ACTION_REQUEST_RECORDING

                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
                )
            }

            try {
                startActivity(intent)
                menu.visibility = View.GONE
            } catch (e: Exception) {
                Toast.makeText(
                    this,
                    "Unable to open recording screen",
                    Toast.LENGTH_LONG
                ).show()
            }
        }

        // PAUSE / RESUME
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

        // Update button label
        pauseButton.setOnClickListener {
            if (!paused) {
                sendControl(RecordingService.ACTION_PAUSE)
                paused = true
                pauseButton.text = "RESUME"
            } else {
                sendControl(RecordingService.ACTION_RESUME)
                paused = false
                pauseButton.text = "PAUSE"
            }
        }

        // STOP RECORDING
        addButton("STOP RECORDING") {
            sendControl(RecordingService.ACTION_STOP)

            paused = false

            Toast.makeText(
                this,
                "Recording stopped",
                Toast.LENGTH_SHORT
            ).show()

            stopSelf()
        }

        // CLOSE MENU
        addButton("CLOSE MENU") {
            menu.visibility = View.GONE
        }

        params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= 26)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 20
            y = 150
        }

        try {
            windowManager.addView(container, params)
        } catch (e: Exception) {
            root = null
            stopSelf()
            return
        }

        icon.setOnTouchListener(object : View.OnTouchListener {

            private var startX = 0
            private var startY = 0
            private var touchX = 0f
            private var touchY = 0f
            private var moved = false

            override fun onTouch(
                view: View,
                event: MotionEvent
            ): Boolean {

                when (event.action) {

                    MotionEvent.ACTION_DOWN -> {
                        startX = params.x
                        startY = params.y
                        touchX = event.rawX
                        touchY = event.rawY
                        moved = false
                        return true
                    }

                    MotionEvent.ACTION_MOVE -> {
                        val dx = (event.rawX - touchX).toInt()
                        val dy = (event.rawY - touchY).toInt()

                        if (abs(dx) > 5 || abs(dy) > 5) {
                            moved = true
                        }

                        if (moved) {
                            params.x = startX + dx
                            params.y = startY + dy

                            try {
                                windowManager.updateViewLayout(
                                    container,
                                    params
                                )
                            } catch (_: Exception) {
                            }
                        }
                        return true
                    }

                    MotionEvent.ACTION_UP -> {
                        if (!moved) {
                            menu.visibility =
                                if (menu.visibility == View.VISIBLE)
                                    View.GONE
                                else
                                    View.VISIBLE
                        }
                        return true
                    }
                }

                return true
            }
        })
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
        super.onDestroy()

        root?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {
            }
        }

        root = null
    }
}
