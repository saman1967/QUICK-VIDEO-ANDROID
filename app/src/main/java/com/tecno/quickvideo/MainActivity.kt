package com.tecno.quickvideo

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {
    private lateinit var status: TextView
    private lateinit var recordButton: Button
    private lateinit var stopButton: Button
    private val requestCode = 101

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildScreen()
        updateState()
        recordButton.setOnClickListener {
            if (hasCorePermissions()) startRecordingService() else requestNeededPermissions()
        }
        stopButton.setOnClickListener {
            val i = Intent(this, RecordingService::class.java).setAction(RecordingService.ACTION_STOP)
            try {
                ContextCompat.startForegroundService(this, i)
                status.text = "Stopping and saving video…"
            } catch (e: Exception) {
                status.text = "Could not stop: ${e.localizedMessage ?: "service error"}"
            }
        }
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 48, 28, 28)
            setBackgroundColor(android.graphics.Color.rgb(16, 24, 39))
            gravity = android.view.Gravity.CENTER_HORIZONTAL
        }
        val title = TextView(this).apply {
            text = "QUICK VIDEO"; textSize = 30f
            setTextColor(android.graphics.Color.WHITE)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        val subtitle = TextView(this).apply {
            text = "One Touch • Front Camera • Audio"; textSize = 14f
            setTextColor(android.graphics.Color.LTGRAY); setPadding(0, 12, 0, 42)
        }
        status = TextView(this).apply {
            text = "Ready"; textSize = 17f
            setTextColor(android.graphics.Color.WHITE); setPadding(0, 0, 0, 28)
        }
        recordButton = Button(this).apply {
            text = "START RECORDING"; textSize = 17f; isAllCaps = false
            setTextColor(android.graphics.Color.WHITE)
            setBackgroundTintList(android.content.res.ColorStateList.valueOf(android.graphics.Color.rgb(190, 35, 45)))
        }
        stopButton = Button(this).apply {
            text = "STOP & SAVE"; textSize = 16f; isAllCaps = false
            setTextColor(android.graphics.Color.WHITE)
            setBackgroundTintList(android.content.res.ColorStateList.valueOf(android.graphics.Color.rgb(65, 75, 90)))
        }
        val note = TextView(this).apply {
            text = "Android displays a recording notification and camera/microphone privacy indicators while recording."
            textSize = 12f; setTextColor(android.graphics.Color.LTGRAY); setPadding(0, 36, 0, 0)
        }
        root.addView(title); root.addView(subtitle); root.addView(status)
        root.addView(recordButton, LinearLayout.LayoutParams(-1, 58))
        val p = LinearLayout.LayoutParams(-1, 54); p.topMargin = 12
        root.addView(stopButton, p); root.addView(note)
        setContentView(root)
    }

    private fun hasCorePermissions(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED &&
        ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    private fun requestNeededPermissions() {
        val p = mutableListOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= 33) p.add(Manifest.permission.POST_NOTIFICATIONS)
        ActivityCompat.requestPermissions(this, p.toTypedArray(), requestCode)
    }

    private fun startRecordingService() {
        val i = Intent(this, RecordingService::class.java).setAction(RecordingService.ACTION_START)
        try {
            ContextCompat.startForegroundService(this, i)
            status.text = "Starting recording…"
        } catch (e: Exception) {
            status.text = "Could not start: ${e.localizedMessage ?: "device restriction"}"
        }
    }

    private fun updateState() {
        if (!hasCorePermissions()) status.text = "Allow Camera and Microphone to begin."
    }

    override fun onRequestPermissionsResult(code: Int, permissions: Array<out String>, results: IntArray) {
        super.onRequestPermissionsResult(code, permissions, results)
        if (code == requestCode) {
            if (hasCorePermissions()) startRecordingService()
            else status.text = "Camera and microphone permissions are required."
        }
    }
}
