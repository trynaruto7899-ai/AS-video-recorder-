package com.`as`.videorecorder

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.graphics.Color
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat

class MainActivity : ComponentActivity() {

    private lateinit var status: TextView
    private var paused = false

    companion object {
        const val ACTION_REQUEST_RECORDING =
            "com.as.videorecorder.REQUEST_RECORDING"
    }

    private val captureLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->

        if (result.resultCode == Activity.RESULT_OK &&
            result.data != null
        ) {
            val service = Intent(
                this,
                RecordingService::class.java
            ).apply {
                action = RecordingService.ACTION_START
                putExtra(
                    RecordingService.EXTRA_RESULT_CODE,
                    result.resultCode
                )
                putExtra(
                    RecordingService.EXTRA_DATA,
                    result.data
                )
            }

            ContextCompat.startForegroundService(this, service)
            status.text = "Recording started"
            paused = false

        } else {
            status.text = "Permission not granted"
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = Color.rgb(8, 11, 18)
        window.navigationBarColor = Color.rgb(8, 11, 18)

        buildScreen()
        requestOptionalPermissions()
        handleRecordingRequest(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleRecordingRequest(intent)
    }

    private fun handleRecordingRequest(intent: Intent?) {
        if (intent?.action == ACTION_REQUEST_RECORDING) {
            intent.action = null
            requestScreenRecording()
        }
    }

    private fun requestOptionalPermissions() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                10
            )
        }
    }

    private fun buildScreen() {

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(24, 35, 24, 25)
            setBackgroundColor(Color.rgb(8, 11, 18))
        }

        fun makeText(
            value: String,
            size: Float,
            color: Int,
            bold: Boolean = false
        ): TextView {
            return TextView(this).apply {
                text = value
                textSize = size
                setTextColor(color)
                gravity = Gravity.CENTER

                if (bold) {
                    setTypeface(
                        null,
                        android.graphics.Typeface.BOLD
                    )
                }
            }
        }

        page.addView(
            makeText(
                "AS VIDEO RECORDER",
                25f,
                Color.rgb(0, 229, 255),
                true
            )
        )

        page.addView(
            makeText(
                "NEON SCREEN CAPTURE",
                12f,
                Color.LTGRAY
            ).apply {
                setPadding(0, 8, 0, 25)
            }
        )

        page.addView(
            makeText(
                "●",
                55f,
                Color.rgb(0, 229, 255),
                true
            )
        )

        page.addView(
            makeText(
                "Record your screen",
                20f,
                Color.WHITE,
                true
            ).apply {
                setPadding(0, 12, 0, 8)
            }
        )

        status = makeText(
            "Ready to record",
            14f,
            Color.LTGRAY
        ).apply {
            setPadding(0, 8, 0, 20)
        }

        page.addView(status)

        val start = makeButton(
            "START RECORDING",
            Color.rgb(0, 130, 160)
        )

        start.setOnClickListener {
            requestScreenRecording()
        }

        page.addView(start)

        val pause = makeButton(
            "PAUSE",
            Color.rgb(115, 85, 30)
        )

        pause.setOnClickListener {
            sendControl(RecordingService.ACTION_PAUSE)
            paused = true
            status.text = "Recording paused"
        }

        page.addView(pause)

        val resume = makeButton(
            "RESUME",
            Color.rgb(0, 110, 90)
        )

        resume.setOnClickListener {
            sendControl(RecordingService.ACTION_RESUME)
            paused = false
            status.text = "Recording resumed"
        }

        page.addView(resume)

        val stop = makeButton(
            "STOP RECORDING",
            Color.rgb(150, 40, 60)
        )

        stop.setOnClickListener {
            sendControl(RecordingService.ACTION_STOP)
            paused = false
            status.text = "Recording stopped"
        }

        page.addView(stop)

        val showFloating = makeButton(
            "SHOW FLOATING ICON",
            Color.rgb(0, 110, 160)
        )

        showFloating.setOnClickListener {
            showFloatingIcon()
        }

        page.addView(showFloating)

        val hideFloating = makeButton(
            "TURN OFF FLOATING ICON",
            Color.rgb(100, 55, 65)
        )

        hideFloating.setOnClickListener {
            stopService(
                Intent(this, FloatingService::class.java)
            )

            status.text = "Floating icon turned off"
            Toast.makeText(
                this,
                "Floating icon removed",
                Toast.LENGTH_SHORT
            ).show()
        }

        page.addView(hideFloating)

        val gallery = makeButton(
            "MY GALLERY",
            Color.rgb(0, 110, 125)
        )

        gallery.setOnClickListener {
            openGallery()
        }

        page.addView(gallery)

        page.addView(
            makeText(
                "Your recorded videos",
                12f,
                Color.GRAY
            ).apply {
                setPadding(0, 18, 0, 0)
            }
        )

        setContentView(page)
    }

    private fun requestScreenRecording() {
        val manager =
            getSystemService(MEDIA_PROJECTION_SERVICE)
                as MediaProjectionManager

        captureLauncher.launch(
            manager.createScreenCaptureIntent()
        )
    }

    private fun showFloatingIcon() {

        if (Build.VERSION.SDK_INT >= 23 &&
            !Settings.canDrawOverlays(this)
        ) {
            val permissionIntent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )

            startActivity(permissionIntent)

            Toast.makeText(
                this,
                "Allow display over other apps, then tap SHOW again",
                Toast.LENGTH_LONG
            ).show()

            return
        }

        ContextCompat.startForegroundService(
            this,
            Intent(this, FloatingService::class.java)
        )

        status.text = "Floating icon enabled"
    }

    private fun sendControl(action: String) {
        val serviceIntent = Intent(
            this,
            RecordingService::class.java
        ).apply {
            this.action = action
        }

        startService(serviceIntent)
    }

    private fun openGallery() {

        val videoList =
            mutableListOf<Pair<String, Uri>>()

        try {
            val collection =
                android.provider.MediaStore.Video.Media
                    .EXTERNAL_CONTENT_URI

            val projection = arrayOf(
                android.provider.MediaStore.Video.Media._ID,
                android.provider.MediaStore.Video.Media.DISPLAY_NAME
            )

            val selection: String?
            val selectionArgs: Array<String>?

            if (Build.VERSION.SDK_INT >= 29) {
                selection =
                    "${android.provider.MediaStore.MediaColumns.RELATIVE_PATH} = ?"

                selectionArgs = arrayOf(
                    android.os.Environment.DIRECTORY_MOVIES +
                        "/AS Video Recorder/"
                )
            } else {
                selection = null
                selectionArgs = null
            }

            contentResolver.query(
                collection,
                projection,
                selection,
                selectionArgs,
                "${android.provider.MediaStore.Video.Media.DATE_ADDED} DESC"
            )?.use { cursor ->

                val idColumn = cursor.getColumnIndexOrThrow(
                    android.provider.MediaStore.Video.Media._ID
                )

                val nameColumn = cursor.getColumnIndexOrThrow(
                    android.provider.MediaStore.Video.Media.DISPLAY_NAME
                )

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idColumn)
                    val name = cursor.getString(nameColumn)

                    val uri =
                        android.content.ContentUris
                            .withAppendedId(collection, id)

                    videoList.add(Pair(name, uri))
                }
            }

            if (videoList.isEmpty()) {
                Toast.makeText(
                    this,
                    "No saved videos found yet",
                    Toast.LENGTH_LONG
                ).show()
                return
            }

            val names =
                videoList.map { it.first }.toTypedArray()

            android.app.AlertDialog.Builder(this)
                .setTitle("AS Video Recorder - Gallery")
                .setItems(names) { _, which ->

                    val playIntent = Intent(
                        Intent.ACTION_VIEW
                    ).apply {
                        setDataAndType(
                            videoList[which].second,
                            "video/mp4"
                        )
                        addFlags(
                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )
                    }

                    try {
                        startActivity(playIntent)
                    } catch (_: Exception) {
                        Toast.makeText(
                            this,
                            "No video player found",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
                .setNegativeButton("Close", null)
                .show()

        } catch (e: Exception) {
            Toast.makeText(
                this,
                "Gallery error: ${e.message}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun makeButton(
        label: String,
        color: Int
    ): Button {
        return Button(this).apply {
            text = label
            textSize = 13f
            setTextColor(Color.WHITE)
            setBackgroundColor(color)
            isAllCaps = false

            val params = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )

            params.setMargins(5, 5, 5, 5)
            layoutParams = params
        }
    }
}
