package com.tecno.quickvideo

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.view.Gravity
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
    private lateinit var frontButton: Button
    private lateinit var backButton: Button
    private var useFrontCamera = true
    private val requestCode = 101

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildScreen()
        refreshCameraButtons()
        updateState()

        recordButton.setOnClickListener {
            if (hasCorePermissions()) startRecordingService() else requestNeededPermissions()
        }
        frontButton.setOnClickListener {
            useFrontCamera = true
            refreshCameraButtons()
            status.text = "Front camera selected"
        }
        backButton.setOnClickListener {
            useFrontCamera = false
            refreshCameraButtons()
            status.text = "Back camera selected"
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

    private fun roundedButton(color: Int): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = 18f
        }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(24, 40, 24, 28)
            setBackgroundColor(Color.rgb(16, 24, 39))
        }

        val title = TextView(this).apply {
            text = "QUICK VIDEO"
            textSize = 29f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }
        val subtitle = TextView(this).apply {
            text = "Simple video recording"
            textSize = 14f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 30)
        }
        val cameraLabel = TextView(this).apply {
            text = "SELECT CAMERA"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 10)
        }
        status = TextView(this).apply {
            text = "Ready to record"
            textSize = 16f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(8, 18, 8, 22)
        }

        frontButton = Button(this).apply {
            text = "FRONT CAMERA"
            textSize = 13f
            isAllCaps = false
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            minHeight = 58
            stateListAnimator = null
        }
        backButton = Button(this).apply {
            text = "BACK CAMERA"
            textSize = 13f
            isAllCaps = false
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            minHeight = 58
            stateListAnimator = null
        }
        val cameraRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        cameraRow.addView(frontButton, LinearLayout.LayoutParams(0, 60, 1f).apply { marginEnd = 6 })
        cameraRow.addView(backButton, LinearLayout.LayoutParams(0, 60, 1f).apply { marginStart = 6 })

        recordButton = Button(this).apply {
            text = "●   START VIDEO"
            textSize = 19f
            isAllCaps = false
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            minHeight = 70
            stateListAnimator = null
            background = roundedButton(Color.rgb(198, 38, 50))
        }
        stopButton = Button(this).apply {
            text = "■   STOP & SAVE"
            textSize = 17f
            isAllCaps = false
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            minHeight = 62
            stateListAnimator = null
            background = roundedButton(Color.rgb(65, 78, 96))
        }
        val note = TextView(this).apply {
            text = "Videos are saved in Phone Storage > Movies > QuickVideo. Android shows a recording notification and camera/microphone privacy indicators."
            textSize = 12f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
            setPadding(8, 26, 8, 0)
        }

        root.addView(title)
        root.addView(subtitle)
        root.addView(cameraLabel)
        root.addView(cameraRow, LinearLayout.LayoutParams(-1, 60))
        root.addView(status)
        root.addView(recordButton, LinearLayout.LayoutParams(-1, 70))
        root.addView(stopButton, LinearLayout.LayoutParams(-1, 62).apply { topMargin = 12 })
        root.addView(note)
        setContentView(root)
    }

    private fun refreshCameraButtons() {
        frontButton.background = roundedButton(
            if (useFrontCamera) Color.rgb(25, 115, 190) else Color.rgb(55, 65, 80)
        )
        backButton.background = roundedButton(
            if (!useFrontCamera) Color.rgb(25, 115, 190) else Color.rgb(55, 65, 80)
        )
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
        val i = Intent(this, RecordingService::class.java)
            .setAction(RecordingService.ACTION_START)
            .putExtra(RecordingService.EXTRA_USE_FRONT_CAMERA, useFrontCamera)
        try {
            ContextCompat.startForegroundService(this, i)
            status.text = "Starting ${if (useFrontCamera) "front" else "back"} camera…"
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
