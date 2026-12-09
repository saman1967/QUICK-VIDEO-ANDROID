package com.tecno.quickvideo

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.provider.MediaStore
import androidx.camera.core.CameraSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class RecordingService : LifecycleService() {
    companion object {
        const val ACTION_START = "com.tecno.quickvideo.START"
        const val ACTION_STOP = "com.tecno.quickvideo.STOP"
        const val EXTRA_USE_FRONT_CAMERA = "use_front_camera"
        private const val CHANNEL_ID = "quick_video_recording"
        private const val NOTIFICATION_ID = 7001
    }
    private var recording: Recording? = null
    private var useFrontCamera = true
    private var stopRequested = false
    private var startRequested = false
    private var cameraProvider: ProcessCameraProvider? = null
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onCreate() { super.onCreate(); createNotificationChannel() }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_STOP -> requestStopRecording()
            ACTION_START, null -> if (!startRequested && recording == null) {
                useFrontCamera = intent?.getBooleanExtra(EXTRA_USE_FRONT_CAMERA, true) ?: true
                stopRequested = false
                startRequested = true
                beginForegroundAndRecording()
            }
        }
        return START_NOT_STICKY
    }

    private fun beginForegroundAndRecording() {
        val n = buildNotification("Preparing camera…")
        if (Build.VERSION.SDK_INT >= 29) startForeground(
            NOTIFICATION_ID, n,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        ) else startForeground(NOTIFICATION_ID, n)

        try {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "QuickVideo:Recording").apply {
                setReferenceCounted(false); acquire(4 * 60 * 60 * 1000L)
            }
        } catch (_: Exception) { }

        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            if (stopRequested) return@addListener
            try {
                val provider = future.get()
                if (stopRequested) return@addListener
                cameraProvider = provider
                val recorder = Recorder.Builder().setQualitySelector(
                    QualitySelector.fromOrderedList(
                        listOf(Quality.HD, Quality.SD),
                        androidx.camera.video.FallbackStrategy.lowerQualityOrHigherThan(Quality.SD)
                    )
                ).build()
                val capture = VideoCapture.withOutput(recorder)
                provider.unbindAll()
                val selector = if (useFrontCamera) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
                if (!provider.hasCamera(selector)) throw IllegalStateException("Selected camera is not available on this phone")
                provider.bindToLifecycle(this, selector, capture)
                startMediaRecording(capture)
            } catch (e: Exception) {
                updateNotification("Camera unavailable: ${e.localizedMessage ?: "device error"}")
                cleanupAndStop()
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun startMediaRecording(capture: VideoCapture<Recorder>) {
        val filename = "QUICK_VIDEO_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date()) + ".mp4"
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, filename)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= 29) put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/QuickVideo")
        }
        val output = MediaStoreOutputOptions.Builder(contentResolver, MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
            .setContentValues(values).build()
        var pending = capture.output.prepareRecording(this, output)
        if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            pending = pending.withAudioEnabled()
        }
        recording = pending.start(ContextCompat.getMainExecutor(this)) { event ->
            when (event) {
                is VideoRecordEvent.Start -> updateNotification("Recording • Front camera + audio")
                is VideoRecordEvent.Finalize -> {
                    recording = null
                    updateNotification(if (event.hasError()) "Recording error: ${event.error}" else "Video saved in Movies/QuickVideo")
                    cleanupAndStop()
                }
            }
        }
    }

    private fun buildNotification(message: String): Notification {
        val stop = Intent(this, RecordingService::class.java).setAction(ACTION_STOP)
        val stopPending = PendingIntent.getService(this, 22, stop,
            PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0)
        val open = Intent(this, MainActivity::class.java)
        val openPending = PendingIntent.getActivity(this, 23, open,
            PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0)
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.presence_video_online)
            .setContentTitle("QUICK VIDEO")
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$message\nTap STOP & SAVE to finish recording."))
            .setSubText("Recording controls")
            .setContentIntent(openPending)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOnlyAlertOnce(true)
            .setAutoCancel(false)
            .setOngoing(true)
            .addAction(android.R.drawable.ic_media_pause, "STOP & SAVE", stopPending)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
    }

    private fun updateNotification(message: String) {
        (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(NOTIFICATION_ID, buildNotification(message))
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val c = NotificationChannel(CHANNEL_ID, "Quick Video Recording", NotificationManager.IMPORTANCE_LOW)
            c.description = "Shows when Quick Video is recording"
            (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(c)
        }
    }

    private fun requestStopRecording() {
        stopRequested = true
        val active = recording
        if (active != null) {
            updateNotification("Stopping and saving video…")
            try { active.stop() } catch (_: Exception) { cleanupAndStop() }
        } else cleanupAndStop()
    }

    private fun cleanupAndStop() {
        stopRequested = true
        try { cameraProvider?.unbindAll() } catch (_: Exception) { }
        try { wakeLock?.let { if (it.isHeld) it.release() } } catch (_: Exception) { }
        wakeLock = null; recording = null; startRequested = false
        stopForeground(STOP_FOREGROUND_REMOVE); stopSelf()
    }

    override fun onDestroy() {
        try { recording?.stop() } catch (_: Exception) { }
        try { cameraProvider?.unbindAll() } catch (_: Exception) { }
        try { wakeLock?.let { if (it.isHeld) it.release() } } catch (_: Exception) { }
        super.onDestroy()
    }

    override fun onBind(intent: Intent): IBinder? = super.onBind(intent)
}
