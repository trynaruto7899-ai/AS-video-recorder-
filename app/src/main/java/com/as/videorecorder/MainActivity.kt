package com.`as`.videorecorder

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import android.graphics.Color
import android.view.Gravity
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat

class MainActivity : ComponentActivity() {

    private lateinit var status: TextView
    private var paused = false

    private val captureLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            val service = Intent(this, RecordingService::class.java).apply {
                action = RecordingService.ACTION_START
                putExtra(RecordingService.EXTRA_RESULT_CODE, result.resultCode)
                putExtra(RecordingService.EXTRA_DATA, result.data)
            }

            ContextCompat.startForegroundService(this, service)
            status.text = "Recording started"
        } else {
            status.text = "Screen capture permission not granted"
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = Color.rgb(8, 11, 18)
        window.navigationBarColor = Color.rgb(8, 11, 18)

        buildScreen()
        requestOptionalPermissions()
    }

    private fun requestOptionalPermissions() {
        val permissions = mutableListOf<String>()

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        if (permissions.isNotEmpty()) {
            requestPermissions(permissions.toTypedArray(), 10)
        }
    }

    private fun buildScreen() {
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(28, 42, 28, 28)
            setBackgroundColor(Color.rgb(8, 11, 18))
        }

        fun text(
            value: String,
            size: Float,
            color: Int,
            bold: Boolean = false
        ) = TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            gravity = Gravity.CENTER

            if (bold) {
                setTypeface(null, android.graphics.Typeface.BOLD)
            }
        }

        page.addView(
            text("AS VIDEO RECORDER", 25f, Color.rgb(0, 229, 255), true)
        )

        page.addView(
            text("NEON SCREEN CAPTURE", 12f, Color.LTGRAY).apply {
                setPadding(0, 8, 0, 42)
            }
        )

        page.addView(
            text("●", 54f, Color.rgb(0, 229, 255), true)
        )

        page.addView(
            text("Record your screen", 20f, Color.WHITE, true).apply {
                setPadding(0, 12, 0, 8)
            }
        )

        status = text("Ready to record", 14f, Color.LTGRAY).apply {
            setPadding(0, 8, 0, 28)
        }
        page.addView(status)

        val start = makeButton(
            "START RECORDING",
            Color.rgb(0, 150, 180)
        )

        start.setOnClickListener {
            val manager =
                getSystemService(MEDIA_PROJECTION_SERVICE)
                    as MediaProjectionManager

            captureLauncher.launch(
                manager.createScreenCaptureIntent()
            )
        }

        page.addView(start)

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        val pause = makeButton(
            "PAUSE",
            Color.rgb(115, 85, 30)
        )

        pause.setOnClickListener {
            paused = !paused

            sendControl(
                if (paused) RecordingService.ACTION_PAUSE
                else RecordingService.ACTION_RESUME
            )

            pause.text = if (paused) "RESUME" else "PAUSE"

            status.text =
                if (paused) "Recording paused"
                else "Recording resumed"
        }

        val stop = makeButton(
            "STOP",
            Color.rgb(150, 40, 60)
        )

        stop.setOnClickListener {
            sendControl(RecordingService.ACTION_STOP)

            stopService(
                Intent(this, FloatingService::class.java)
            )

            paused = false
            pause.text = "PAUSE"
            status.text = "Recording stopped"
        }

        controls.addView(
            pause,
            LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1f
            )
        )

        controls.addView(
            stop,
            LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1f
            )
        )

        page.addView(controls)

        val gallery = makeButton(
            "MY GALLERY",
            Color.rgb(0, 110, 125)
        )

        gallery.setOnClickListener {
            openGallery()
        }

        page.addView(gallery)

        page.addView(
            text("Your recorded videos", 12f, Color.GRAY).apply {
                setPadding(0, 20, 0, 0)
            }
        )

        setContentView(page)
    }

    private fun openGallery() {
        val videoList =
            mutableListOf<Pair<String, android.net.Uri>>()

        try {
            val collection =
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI

            val projection = arrayOf(
                MediaStore.Video.Media._ID,
                MediaStore.Video.Media.DISPLAY_NAME
            )

            val selection: String?
            val selectionArgs: Array<String>?

            if (Build.VERSION.SDK_INT >= 29) {
                selection =
                    "${MediaStore.MediaColumns.RELATIVE_PATH} = ?"

                selectionArgs = arrayOf(
                    Environment.DIRECTORY_MOVIES +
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
                "${MediaStore.Video.Media.DATE_ADDED} DESC"
            )?.use { cursor ->

                val idColumn = cursor.getColumnIndexOrThrow(
                    MediaStore.Video.Media._ID
                )

                val nameColumn = cursor.getColumnIndexOrThrow(
                    MediaStore.Video.Media.DISPLAY_NAME
                )

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idColumn)
                    val name = cursor.getString(nameColumn)

                    val uri =
                        android.content.ContentUris.withAppendedId(
                            collection,
                            id
                        )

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

                    val videoUri = videoList[which].second

                    val playIntent =
                        Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(videoUri, "video/mp4")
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
    ): Button =
        Button(this).apply {
            text = label
            textSize = 13f
            setTextColor(Color.WHITE)
            setBackgroundColor(color)
            isAllCaps = false

            val p = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )

            p.setMargins(6, 8, 6, 8)
            layoutParams = p
        }

    private fun sendControl(action: String) {
        startService(
            Intent(this, RecordingService::class.java)
                .setAction(action)
        )
    }
}
