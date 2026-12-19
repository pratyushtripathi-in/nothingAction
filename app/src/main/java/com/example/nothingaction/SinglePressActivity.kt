package com.example.nothingaction

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.graphics.drawable.ColorDrawable
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.MediaStore
import android.provider.Settings
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

class SinglePressActivity : ComponentActivity() {

    private var isRecording = false
    private var mediaRecorder: MediaRecorder? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Make window 100% transparent and non-dimming so GPay and banking apps are NEVER blocked!
        window.setBackgroundDrawable(ColorDrawable(AndroidColor.TRANSPARENT))
        window.setDimAmount(0f)
        window.setFlags(
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        )

        // If ActionButtonService is running, let it handle the action to avoid double execution.
        if (isAccessibilityServiceEnabled(this)) {
            finish()
            overridePendingTransition(0, 0)
            return
        }

        val actionTypeName = intent.getStringExtra("action_type")
        val action = if (actionTypeName != null) {
            try { ActionPrefs.ActionType.valueOf(actionTypeName) } catch (e: Exception) { ActionPrefs.ActionType.FLASHLIGHT }
        } else {
            ActionPrefs.getAction(this, ActionPrefs.KEY_SHORT_PRESS, ActionPrefs.ActionType.FLASHLIGHT)
        }

        vibrateClick()

        var pillText by mutableStateOf("")
        var pillIconRes by mutableStateOf<Int?>(null)
        var shouldShowPill by mutableStateOf(true)

        // Determine action execution & pill UI
        when (action) {
            ActionPrefs.ActionType.FLASHLIGHT -> {
                val isOn = toggleFlashlight()
                pillText = if (isOn) "FLASHLIGHT ON" else "FLASHLIGHT OFF"
                pillIconRes = if (isOn) R.drawable.ic_flashlight_on else R.drawable.ic_flashlight_off
            }
            ActionPrefs.ActionType.CAMERA -> {
                pillText = "CAMERA"
                pillIconRes = android.R.drawable.ic_menu_camera
                launchCamera(0)
            }
            ActionPrefs.ActionType.SELFIE_CAMERA -> {
                pillText = "SELFIE CAM"
                pillIconRes = android.R.drawable.ic_menu_camera
                launchCamera(1)
            }
            ActionPrefs.ActionType.VIDEO_MODE -> {
                pillText = "VIDEO MODE"
                pillIconRes = android.R.drawable.ic_menu_camera
                launchVideoMode()
            }
            ActionPrefs.ActionType.SOUND_PROFILE -> {
                val nextState = cycleSoundProfile()
                pillText = when (nextState) {
                    ActionPrefs.SoundProfileState.VIBRATE -> "VIBRATE"
                    ActionPrefs.SoundProfileState.MUTE -> "MUTE"
                    ActionPrefs.SoundProfileState.RING -> "RING"
                }
                pillIconRes = when (nextState) {
                    ActionPrefs.SoundProfileState.VIBRATE -> R.drawable.ic_vibrate
                    ActionPrefs.SoundProfileState.MUTE -> R.drawable.ic_mute
                    ActionPrefs.SoundProfileState.RING -> R.drawable.ic_ring
                }
            }
            ActionPrefs.ActionType.VOICE_MEMO -> {
                if (androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    pillText = "NEED MIC PERM"
                    pillIconRes = android.R.drawable.ic_dialog_alert
                } else {
                    toggleVoiceMemo()
                    pillText = if (isRecording) "● REC MEMO" else "MEMO SAVED"
                    pillIconRes = android.R.drawable.ic_btn_speak_now
                }
            }
            ActionPrefs.ActionType.QR_SCANNER -> {
                pillText = "QR SCANNER"
                pillIconRes = android.R.drawable.ic_menu_camera
                launchQrScanner()
            }
            ActionPrefs.ActionType.SUNLIGHT_BOOST -> {
                if (!Settings.System.canWrite(this)) {
                    pillText = "NEED PERMISSION"
                    pillIconRes = android.R.drawable.ic_dialog_alert
                    val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
                        data = android.net.Uri.parse("package:$packageName")
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                    startActivity(intent)
                } else {
                    toggleSunlightBoost()
                    pillText = "SUNLIGHT BOOST"
                    pillIconRes = android.R.drawable.ic_menu_day
                }
            }
            ActionPrefs.ActionType.AUTO_ROTATE -> {
                if (!Settings.System.canWrite(this)) {
                    pillText = "NEED PERMISSION"
                    pillIconRes = android.R.drawable.ic_dialog_alert
                    val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
                        data = android.net.Uri.parse("package:$packageName")
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                    startActivity(intent)
                } else {
                    toggleAutoRotate()
                    pillText = "AUTO-ROTATE"
                    pillIconRes = android.R.drawable.ic_menu_always_landscape_portrait
                }
            }
            ActionPrefs.ActionType.PLAY_PAUSE -> {
                togglePlayPause()
                pillText = "MEDIA"
                pillIconRes = android.R.drawable.ic_media_play
            }
            ActionPrefs.ActionType.OPEN_APP -> {
                openSelectedApp()
                pillText = "OPEN APP"
                pillIconRes = android.R.drawable.sym_def_app_icon
            }
            ActionPrefs.ActionType.SCREENSHOT,
            ActionPrefs.ActionType.NOTIFICATIONS,
            ActionPrefs.ActionType.LOCK_SCREEN,
            ActionPrefs.ActionType.SPLIT_SCREEN -> {
                pillText = "NEED ACCESSIBILITY"
                pillIconRes = android.R.drawable.ic_dialog_alert
            }
            ActionPrefs.ActionType.NONE -> {
                finish()
                overridePendingTransition(0, 0)
                return
            }
        }

        val yOffsetPx = ActionPrefs.getYOffset(this)
        val pillDuration = ActionPrefs.getPillDuration(this).ms
        val pillColorHex = ActionPrefs.getPillColor(this)
        val glowColor = Color(android.graphics.Color.parseColor(pillColorHex))
        val animStyle = ActionPrefs.getAnimationStyle(this)

        setContent {
            var isVisible by remember { mutableStateOf(shouldShowPill) }

            LaunchedEffect(Unit) {
                delay(pillDuration)
                isVisible = false
                delay(300) // Allow exit animation to finish
                finish()
                overridePendingTransition(0, 0)
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .offset { IntOffset(0, yOffsetPx) },
                contentAlignment = Alignment.CenterEnd
            ) {
                GlowingEdgePill(
                    isVisible = isVisible,
                    iconRes = pillIconRes ?: android.R.drawable.ic_menu_camera,
                    glowColor = glowColor,
                    style = animStyle
                )
            }
        }
    }

    private fun toggleFlashlight(): Boolean {
        return try {
            val cameraManager = getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = cameraManager.cameraIdList.firstOrNull { id ->
                cameraManager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            if (cameraId != null) {
                val isCurrentlyOn = ActionPrefs.getAction(this, "torch_state", ActionPrefs.ActionType.NONE) == ActionPrefs.ActionType.FLASHLIGHT
                val newState = !isCurrentlyOn
                cameraManager.setTorchMode(cameraId, newState)
                ActionPrefs.setAction(this, "torch_state", if (newState) ActionPrefs.ActionType.FLASHLIGHT else ActionPrefs.ActionType.NONE)
                newState
            } else false
        } catch (e: Exception) {
            false
        }
    }

    private fun cycleSoundProfile(): ActionPrefs.SoundProfileState {
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val currentState = ActionPrefs.getSoundProfileState(this)
        val nextState = when (currentState) {
            ActionPrefs.SoundProfileState.RING -> ActionPrefs.SoundProfileState.VIBRATE
            ActionPrefs.SoundProfileState.VIBRATE -> ActionPrefs.SoundProfileState.MUTE
            ActionPrefs.SoundProfileState.MUTE -> ActionPrefs.SoundProfileState.RING
        }

        try {
            when (nextState) {
                ActionPrefs.SoundProfileState.VIBRATE -> {
                    audioManager.ringerMode = AudioManager.RINGER_MODE_VIBRATE
                }
                ActionPrefs.SoundProfileState.MUTE -> {
                    val nm = getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
                    if (nm.isNotificationPolicyAccessGranted) {
                        audioManager.ringerMode = AudioManager.RINGER_MODE_SILENT
                        audioManager.setStreamVolume(AudioManager.STREAM_RING, 0, 0)
                        audioManager.setStreamVolume(AudioManager.STREAM_NOTIFICATION, 0, 0)
                    }
                }
                ActionPrefs.SoundProfileState.RING -> {
                    audioManager.ringerMode = AudioManager.RINGER_MODE_NORMAL
                    val maxRing = audioManager.getStreamMaxVolume(AudioManager.STREAM_RING)
                    val maxNotif = audioManager.getStreamMaxVolume(AudioManager.STREAM_NOTIFICATION)
                    audioManager.setStreamVolume(AudioManager.STREAM_RING, (maxRing * 0.7).toInt(), 0)
                    audioManager.setStreamVolume(AudioManager.STREAM_NOTIFICATION, (maxNotif * 0.7).toInt(), 0)
                }
            }
            ActionPrefs.setSoundProfileState(this, nextState)
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return nextState
    }

    private fun launchCamera(facing: Int) {
        val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (facing == 1) {
                putExtra("android.intent.extras.CAMERA_FACING", 1)
                putExtra("android.intent.extras.USE_FRONT_CAMERA", true)
            }
        }
        try { startActivity(intent) } catch (e: Exception) {
            try { startActivity(Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK }) } catch (ex: Exception) {}
        }
    }

    private fun launchVideoMode() {
        val intent = Intent(MediaStore.INTENT_ACTION_VIDEO_CAMERA).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        try { startActivity(intent) } catch (e: Exception) {
            try { startActivity(Intent(MediaStore.ACTION_VIDEO_CAPTURE).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK }) } catch (ex: Exception) {}
        }
    }

    private fun launchQrScanner() {
        try {
            startActivity(Intent("com.google.android.apps.nbu.paisa.user.action.SCAN_QR").apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP })
        } catch (e: Exception) {
            try { startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("upi://pay")).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK }) } catch (ex: Exception) {}
        }
    }

    private fun toggleSunlightBoost() {
        try {
            val cr = contentResolver
            val current = Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS, 100)
            Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS, if (current > 150) 90 else 255)
        } catch (e: Exception) { e.printStackTrace() }
    }

    private fun toggleAutoRotate() {
        try {
            val cr = contentResolver
            val current = Settings.System.getInt(cr, Settings.System.ACCELEROMETER_ROTATION, 1)
            Settings.System.putInt(cr, Settings.System.ACCELEROMETER_ROTATION, if (current == 1) 0 else 1)
        } catch (e: Exception) { e.printStackTrace() }
    }

    private fun togglePlayPause() {
        try {
            val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE))
            audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE))
        } catch (e: Exception) { e.printStackTrace() }
    }

    private fun openSelectedApp() {
        try {
            val pkg = ActionPrefs.getAppPackage(this, ActionPrefs.KEY_SHORT_APP)
            if (pkg != null) {
                packageManager.getLaunchIntentForPackage(pkg)?.let {
                    it.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    startActivity(it)
                    return
                }
            }
            startActivity(Intent(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER); flags = Intent.FLAG_ACTIVITY_NEW_TASK })
        } catch (e: Exception) { e.printStackTrace() }
    }

    private fun toggleVoiceMemo() {
        if (isRecording) {
            try { mediaRecorder?.apply { stop(); release() }; mediaRecorder = null; isRecording = false } catch (e: Exception) {}
        } else {
            if (androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                try {
                    val fileName = "${getExternalFilesDir(null)?.absolutePath}/memo_${System.currentTimeMillis()}.m4a"
                    mediaRecorder = MediaRecorder().apply {
                        setAudioSource(MediaRecorder.AudioSource.MIC)
                        setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                        setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                        setOutputFile(fileName)
                        prepare()
                        start()
                    }
                    isRecording = true
                } catch (e: Exception) { e.printStackTrace() }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun vibrateClick() {
        val hapticType = ActionPrefs.getHapticType(this)
        if (hapticType == ActionPrefs.HapticType.OFF) return

        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vibratorManager = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vibratorManager.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }

        if (vibrator.hasVibrator()) {
            val effect = when (hapticType) {
                ActionPrefs.HapticType.CRISP_TICK -> VibrationEffect.createOneShot(15, 200)
                ActionPrefs.HapticType.DOUBLE_PULSE -> {
                    VibrationEffect.createWaveform(longArrayOf(0, 15, 30, 15), intArrayOf(0, 200, 0, 200), -1)
                }
                ActionPrefs.HapticType.HEAVY_THUD -> VibrationEffect.createOneShot(45, 255)
                ActionPrefs.HapticType.OFF -> null
            }
            effect?.let { vibrator.vibrate(it) }
        }
    }
}