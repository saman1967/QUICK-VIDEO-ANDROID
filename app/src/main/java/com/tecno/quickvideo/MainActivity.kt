package com.tecno.quickvideo

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.util.Locale

class MainActivity : AppCompatActivity() {
    private lateinit var status: TextView
    private lateinit var recordButton: Button
    private lateinit var stopButton: Button
    private lateinit var frontButton: Button
    private lateinit var backButton: Button
    private lateinit var voiceButton: Button
    private var useFrontCamera = true
    private var voiceActive = false
    private var pendingVoiceStart = false
    private var speechRecognizer: SpeechRecognizer? = null
    private val handler = Handler(Looper.getMainLooper())
    private val requestCode = 101
    private val restartListening = Runnable { if (voiceActive) startListeningNow() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildScreen()
        refreshCameraButtons()
        updateState()

        recordButton.setOnClickListener {
            if (hasCorePermissions()) startRecordingService() else {
                pendingVoiceStart = false
                requestNeededPermissions()
            }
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
        stopButton.setOnClickListener { stopAndSave() }
        voiceButton.setOnClickListener {
            if (voiceActive) stopVoiceControl()
            else if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                startVoiceControl()
            } else {
                pendingVoiceStart = true
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), requestCode)
            }
        }
    }

    private fun roundedButton(color: Int): GradientDrawable =
        GradientDrawable().apply { setColor(color); cornerRadius = 18f }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = android.view.Gravity.CENTER_HORIZONTAL
            setPadding(24, 24, 24, 24)
            setBackgroundColor(Color.rgb(16, 24, 39))
        }
        val title = TextView(this).apply {
            text = "QUICK VIDEO"; textSize = 29f; setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD; gravity = android.view.Gravity.CENTER
        }
        val subtitle = TextView(this).apply {
            text = "Simple video recording"; textSize = 14f; setTextColor(Color.LTGRAY)
            gravity = android.view.Gravity.CENTER; setPadding(0, 8, 0, 24)
        }
        val cameraLabel = TextView(this).apply {
            text = "SELECT CAMERA"; textSize = 13f; typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.LTGRAY); gravity = android.view.Gravity.CENTER; setPadding(0, 0, 0, 10)
        }
        status = TextView(this).apply {
            text = "Ready to record"; textSize = 16f; setTextColor(Color.WHITE)
            gravity = android.view.Gravity.CENTER; setPadding(8, 16, 8, 18)
        }
        frontButton = Button(this).apply {
            text = "FRONT CAMERA"; textSize = 13f; isAllCaps = false; setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD; minHeight = 58; stateListAnimator = null
        }
        backButton = Button(this).apply {
            text = "BACK CAMERA"; textSize = 13f; isAllCaps = false; setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD; minHeight = 58; stateListAnimator = null
        }
        val cameraRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = android.view.Gravity.CENTER
        }
        cameraRow.addView(frontButton, LinearLayout.LayoutParams(0, 60, 1f).apply { marginEnd = 6 })
        cameraRow.addView(backButton, LinearLayout.LayoutParams(0, 60, 1f).apply { marginStart = 6 })

        recordButton = Button(this).apply {
            text = "●   START VIDEO"; textSize = 19f; isAllCaps = false; setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD; minHeight = 70; stateListAnimator = null
            background = roundedButton(Color.rgb(198, 38, 50))
        }
        stopButton = Button(this).apply {
            text = "■   STOP & SAVE"; textSize = 17f; isAllCaps = false; setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD; minHeight = 62; stateListAnimator = null
            background = roundedButton(Color.rgb(65, 78, 96))
        }
        voiceButton = Button(this).apply {
            text = "🎙  VOICE CONTROL OFF"; textSize = 16f; isAllCaps = false
            setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD; minHeight = 60
            stateListAnimator = null; background = roundedButton(Color.rgb(25, 115, 95))
        }
        val voiceTitle = TextView(this).apply {
            text = "VOICE CONTROL – HOW TO USE"
            textSize = 14f; typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.rgb(120, 210, 255)); gravity = android.view.Gravity.CENTER
            setPadding(8, 16, 8, 6)
        }
        val voiceHelp = TextView(this).apply {
            text = "1. Tap the green VOICE CONTROL OFF button.\\n2. Allow Microphone permission when asked.\\n3. Wait for Listening for voice commands.\\n4. Say one command clearly:\\n   • Front Camera or Back Camera\\n   • Video On to start recording\\n   • Stop Video to stop and save\\n5. Tap VOICE CONTROL ON to turn listening OFF.\\n\\nKeep this app open while using voice commands."
            textSize = 13f; setTextColor(Color.WHITE); gravity = android.view.Gravity.START
            setPadding(14, 10, 14, 14)
            background = roundedButton(Color.rgb(34, 47, 67))
        }
        val note = TextView(this).apply {
            text = "Videos save to Phone Storage > Movies > QuickVideo. Recording remains visible through Android's notification and privacy indicators."
            textSize = 12f; setTextColor(Color.LTGRAY); gravity = android.view.Gravity.CENTER
            setPadding(8, 8, 8, 0)
        }
        root.addView(title)
        root.addView(subtitle)
        root.addView(cameraLabel)
        root.addView(cameraRow, LinearLayout.LayoutParams(-1, 60))
        root.addView(voiceButton, LinearLayout.LayoutParams(-1, 64).apply { topMargin = 16 })
        root.addView(voiceTitle)
        root.addView(voiceHelp, LinearLayout.LayoutParams(-1, -2))
        root.addView(status)
        root.addView(recordButton, LinearLayout.LayoutParams(-1, 70))
        root.addView(stopButton, LinearLayout.LayoutParams(-1, 62).apply { topMargin = 10 })
        root.addView(note)
        val scroll = ScrollView(this).apply {
            fillViewport = true
            addView(root)
        }
        setContentView(scroll)
    }

    private fun refreshCameraButtons() {
        frontButton.background = roundedButton(if (useFrontCamera) Color.rgb(25, 115, 190) else Color.rgb(55, 65, 80))
        backButton.background = roundedButton(if (!useFrontCamera) Color.rgb(25, 115, 190) else Color.rgb(55, 65, 80))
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

    private fun stopAndSave() {
        val i = Intent(this, RecordingService::class.java).setAction(RecordingService.ACTION_STOP)
        try {
            ContextCompat.startForegroundService(this, i)
            status.text = "Stopping and saving video…"
        } catch (e: Exception) {
            status.text = "Could not stop: ${e.localizedMessage ?: "service error"}"
        }
    }

    private fun startVoiceControl() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            status.text = "Voice recognition is not available on this phone."
            return
        }
        voiceActive = true
        voiceButton.text = "🎙  VOICE CONTROL ON"
        voiceButton.background = roundedButton(Color.rgb(20, 145, 90))
        status.text = "Listening for voice commands…"
        val listener = object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { }
            override fun onBeginningOfSpeech() { }
            override fun onRmsChanged(rmsdB: Float) { }
            override fun onBufferReceived(buffer: ByteArray?) { }
            override fun onEndOfSpeech() { }
            override fun onError(error: Int) { scheduleListeningRestart() }
            override fun onResults(results: Bundle?) {
                val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!spoken.isNullOrBlank()) handleVoiceCommand(spoken)
                scheduleListeningRestart()
            }
            override fun onPartialResults(partialResults: Bundle?) { }
            override fun onEvent(eventType: Int, params: Bundle?) { }
        }
        speechRecognizer = if (Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(this)) {
            SpeechRecognizer.createOnDeviceSpeechRecognizer(this)
        } else SpeechRecognizer.createSpeechRecognizer(this)
        speechRecognizer?.setRecognitionListener(listener)
        startListeningNow()
    }

    private fun startListeningNow() {
        if (!voiceActive) return
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
        try { speechRecognizer?.startListening(intent) } catch (_: Exception) { scheduleListeningRestart() }
    }

    private fun scheduleListeningRestart() {
        if (voiceActive) handler.postDelayed(restartListening, 650)
    }

    private fun handleVoiceCommand(raw: String) {
        val command = raw.lowercase(Locale.ROOT)
        when {
            command.contains("front camera") || command == "front" -> {
                useFrontCamera = true; refreshCameraButtons(); status.text = "Voice: Front camera selected"
            }
            command.contains("back camera") || command == "back" -> {
                useFrontCamera = false; refreshCameraButtons(); status.text = "Voice: Back camera selected"
            }
            command.contains("video on") || command.contains("start video") || command.contains("start recording") -> {
                if (hasCorePermissions()) startRecordingService() else status.text = "Allow camera and microphone permission first."
            }
            command.contains("stop video") || command.contains("stop recording") || command.contains("save video") -> stopAndSave()
        }
    }

    private fun stopVoiceControl() {
        voiceActive = false
        handler.removeCallbacks(restartListening)
        try { speechRecognizer?.cancel(); speechRecognizer?.destroy() } catch (_: Exception) { }
        speechRecognizer = null
        voiceButton.text = "🎙  VOICE CONTROL OFF"
        voiceButton.background = roundedButton(Color.rgb(25, 115, 95))
        status.text = "Voice control is off"
    }

    private fun updateState() {
        if (!hasCorePermissions()) status.text = "Allow Camera and Microphone to begin."
    }

    override fun onRequestPermissionsResult(code: Int, permissions: Array<out String>, results: IntArray) {
        super.onRequestPermissionsResult(code, permissions, results)
        if (code == requestCode) {
            if (pendingVoiceStart) {
                pendingVoiceStart = false
                if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) startVoiceControl()
                else status.text = "Microphone permission is required for voice control."
            } else if (hasCorePermissions()) startRecordingService()
            else status.text = "Camera and microphone permissions are required."
        }
    }

    override fun onDestroy() {
        stopVoiceControl()
        super.onDestroy()
    }
}
