
package com.`as`.videorecorder

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.ContentValues
import android.content.Intent
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.IBinder
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.Surface
import android.view.WindowManager
import java.io.File

class RecordingService : Service() {

    companion object {
        const val ACTION_START = "com.as.videorecorder.START"
        const val ACTION_PAUSE = "com.as.videorecorder.PAUSE"
        const val ACTION_RESUME = "com.as.videorecorder.RESUME"
        const val ACTION_STOP = "com.as.videorecorder.STOP"

        const val EXTRA_RESULT_CODE = "resultCode"
        const val EXTRA_DATA = "data"

        private const val CHANNEL_ID = "as_recorder_channel"
        private const val NOTIFICATION_ID = 71
    }

    private var projection: MediaProjection? = null
    private var recorder: MediaRecorder? = null
    private var virtualDisplay: VirtualDisplay? = null

    private var outputUri: Uri? = null
    private var outputDescriptor: ParcelFileDescriptor? = null
    private var outputFile: File? = null

    private var isRecording = false
    private var recordingStarted = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {
        when (intent?.action) {

            ACTION_START -> startCapture(intent)

            ACTION_PAUSE -> {
                if (isRecording && Build.VERSION.SDK_INT >= 24) {
                    recorder?.pause()
                    isRecording = false
                }
            }

            ACTION_RESUME -> {
                if (!isRecording && recorder != null &&
                    Build.VERSION.SDK_INT >= 24
                ) {
                    recorder?.resume()
                    isRecording = true
                }
            }

            ACTION_STOP -> stopCapture()
        }

        return START_NOT_STICKY
    }

    private fun startCapture(intent: Intent) {
        createNotificationChannel()

        val notification = buildNotification()

        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        try {
            val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0)

            @Suppress("DEPRECATION")
            val data = if (Build.VERSION.SDK_INT >= 33) {
                intent.getParcelableExtra(
                    EXTRA_DATA,
                    Intent::class.java
                )
            } else {
                intent.getParcelableExtra(EXTRA_DATA)
            } ?: throw IllegalStateException("Missing permission data")

            val manager =
                getSystemService(MEDIA_PROJECTION_SERVICE)
                    as MediaProjectionManager

            projection = manager.getMediaProjection(resultCode, data)

            projection?.registerCallback(
                object : MediaProjection.Callback() {
                    override fun onStop() {
                        stopCapture()
                    }
                },
                android.os.Handler(mainLooper)
            )

            val metrics = DisplayMetrics()

            @Suppress("DEPRECATION")
            (getSystemService(WINDOW_SERVICE) as WindowManager)
                .defaultDisplay.getRealMetrics(metrics)

            val width = (metrics.widthPixels / 2) * 2
            val height = (metrics.heightPixels / 2) * 2
            val density = metrics.densityDpi

            val fileName =
                "AS_Record_${System.currentTimeMillis()}.mp4"

            if (Build.VERSION.SDK_INT >= 29) {
                val values = ContentValues().apply {
                    put(
                        MediaStore.MediaColumns.DISPLAY_NAME,
                        fileName
                    )
                    put(
                        MediaStore.MediaColumns.MIME_TYPE,
                        "video/mp4"
                    )
                    put(
                        MediaStore.MediaColumns.RELATIVE_PATH,
                        Environment.DIRECTORY_MOVIES +
                            "/AS Video Recorder"
                    )
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }

                outputUri = contentResolver.insert(
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                    values
                ) ?: throw IllegalStateException(
                    "Could not create video file"
                )

                outputDescriptor =
                    contentResolver.openFileDescriptor(
                        outputUri!!,
                        "w"
                    ) ?: throw IllegalStateException(
                        "Could not open video file"
                    )

            } else {
                val movies =
                    getExternalFilesDir(Environment.DIRECTORY_MOVIES)
                        ?: filesDir

                if (!movies.exists()) movies.mkdirs()

                outputFile = File(movies, fileName)
            }

            val mr = if (Build.VERSION.SDK_INT >= 31) {
                MediaRecorder(this)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }

            recorder = mr

            mr.setVideoSource(MediaRecorder.VideoSource.SURFACE)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)

            if (Build.VERSION.SDK_INT >= 29) {
                mr.setOutputFile(
                    outputDescriptor!!.fileDescriptor
                )
            } else {
                mr.setOutputFile(outputFile!!.absolutePath)
            }

            mr.setVideoEncoder(MediaRecorder.VideoEncoder.H264)
            mr.setVideoSize(width, height)
            mr.setVideoFrameRate(30)
            mr.setVideoEncodingBitRate(6_000_000)

            mr.prepare()

            val surface: Surface = mr.surface

            virtualDisplay = projection?.createVirtualDisplay(
                "ASVideoRecorder",
                width,
                height,
                density,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                surface,
                null,
                null
            )

            mr.start()

            recordingStarted = true
            isRecording = true

            // Show floating panel after recording starts
            if (Build.VERSION.SDK_INT < 23 ||
                Settings.canDrawOverlays(this)
            ) {
                startService(
                    Intent(this, FloatingService::class.java)
                )
            }

        } catch (e: Exception) {
            stopCapture()
        }
    }

    private fun stopCapture() {
        var savedSuccessfully = false

        try {
            if (recordingStarted) {
                recorder?.stop()
                savedSuccessfully = true
            }
        } catch (_: Exception) {
            savedSuccessfully = false
        }

        recordingStarted = false
        isRecording = false

        try {
            virtualDisplay?.release()
        } catch (_: Exception) {
        }
        virtualDisplay = null

        try {
            recorder?.reset()
            recorder?.release()
        } catch (_: Exception) {
        }
        recorder = null

        try {
            outputDescriptor?.close()
        } catch (_: Exception) {
        }
        outputDescriptor = null

        if (Build.VERSION.SDK_INT >= 29) {
            val uri = outputUri

            if (uri != null) {
                if (savedSuccessfully) {
                    try {
                        val values = ContentValues().apply {
                            put(MediaStore.MediaColumns.IS_PENDING, 0)
                        }
                        contentResolver.update(
                            uri,
                            values,
                            null,
                            null
                        )
                    } catch (_: Exception) {
                        contentResolver.delete(uri, null, null)
                    }
                } else {
                    contentResolver.delete(uri, null, null)
                }
            }
        } else if (!savedSuccessfully) {
            outputFile?.delete()
        }

        outputUri = null
        outputFile = null

        val oldProjection = projection
        projection = null

        try {
            oldProjection?.stop()
        } catch (_: Exception) {
        }

        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "AS Video Recorder",
                NotificationManager.IMPORTANCE_LOW
            )

            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val builder = if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            Notification.Builder(this)
        }

        return builder
            .setContentTitle("AS Video Recorder")
            .setContentText("Screen recording is active")
            .setSmallIcon(
                android.R.drawable.presence_video_online
            )
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        if (recorder != null || projection != null) {
            stopCapture()
        }
        super.onDestroy()
    }
}
