package com.example.nothingaction

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.MediaStore
import android.provider.Settings
import android.view.Gravity
import android.view.KeyEvent
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class PillState(val text: String, val iconRes: Int? = null)

class ActionButtonService : AccessibilityService(), LifecycleOwner, SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = SavedStateRegistryController.create(this)

    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateRegistryController.savedStateRegistry

    override val lifecycle: Lifecycle
        get() = lifecycleRegistry

    private val serviceScope = CoroutineScope(Dispatchers.Main)

    private var windowManager: WindowManager? = null
    private var composeView: ComposeView? = null

    private var isDown = false
    private var handledAsLongPress = false
    private var longPressJob: Job? = null
    private var doublePressJob: Job? = null
    

    private var isTorchOn = false
    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            super.onTorchModeChanged(cameraId, enabled)
            isTorchOn = enabled
            
            // OPTIMIZATION: If the torch was toggled externally (not by our button press),
            // we can show the pill to sync the state.
            // (We handle the button press animation instantly in executeShortPress now).
        }
    }

    private var currentPillState = mutableStateOf<PillState?>(null)
    private var pillDismissJob: Job? = null
    
    private var mediaRecorder: android.media.MediaRecorder? = null
    private var isRecording = false

    private var layoutParams: WindowManager.LayoutParams? = null

    private val testBroadcastReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                "com.example.nothingaction.TEST_ANIM" -> {
                    // Force composeView to re-read the preferences in case they just changed the color in settings
                    currentPillState.value = null // reset first
                    showPill("TEST ACTION", android.R.drawable.ic_menu_edit)
                    vibrateClick()
                }
                "com.example.nothingaction.PREVIEW_OFFSET" -> {
                    val yOffset = intent.getIntExtra("y_offset", 140)
                    layoutParams?.let { params ->
                        params.y = yOffset
                        composeView?.let { view ->
                            try {
                                windowManager?.updateViewLayout(view, params)
                            } catch (e: Exception) { e.printStackTrace() }
                        }
                    }
                    showPill("ALIGNMENT", android.R.drawable.ic_menu_manage)
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)

        val filter = IntentFilter().apply {
            addAction("com.example.nothingaction.TEST_ANIM")
            addAction("com.example.nothingaction.PREVIEW_OFFSET")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(testBroadcastReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(testBroadcastReceiver, filter)
        }
        
        try {
            val cameraManager = getSystemService(Context.CAMERA_SERVICE) as CameraManager
            cameraManager.registerTorchCallback(torchCallback, Handler(Looper.getMainLooper()))
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        setupOverlay()
    }

    @SuppressLint("RtlHardcoded")
    private fun setupOverlay() {
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        val oledBlack = Color(0xFF000000)
        val cardDark = Color(0xFF121212)
        val borderGrey = Color(0xFF2A2A2A)
        val textWhite = Color(0xFFFFFFFF)
        val nothingRed = Color(0xFFD71921)

        composeView = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@ActionButtonService)
            setViewTreeSavedStateRegistryOwner(this@ActionButtonService)

            setContent {
                val state by currentPillState
                
                // Remember the last valid icon so it doesn't pop back to a default camera icon 
                // while the exit animation is still fading out!
                val lastIconState = androidx.compose.runtime.remember { 
                    androidx.compose.runtime.mutableIntStateOf(android.R.drawable.ic_menu_camera) 
                }
                androidx.compose.runtime.LaunchedEffect(state) {
                    state?.iconRes?.let { lastIconState.intValue = it }
                }

                // Dynamically read color and style
                val pillColorHex = ActionPrefs.getPillColor(this@ActionButtonService)
                val glowColor = Color(android.graphics.Color.parseColor(pillColorHex))
                val animStyle = ActionPrefs.getAnimationStyle(this@ActionButtonService)

                Box(
                    modifier = Modifier.wrapContentSize(),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    GlowingEdgePill(
                        isVisible = state != null,
                        iconRes = lastIconState.intValue,
                        glowColor = glowColor,
                        style = animStyle
                    )
                }
            }
        }

        layoutParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER_VERTICAL or Gravity.RIGHT
            y = ActionPrefs.getYOffset(this@ActionButtonService)
        }

        windowManager?.addView(composeView, layoutParams)
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        android.util.Log.d("ActionButtonService", "onKeyEvent: scanCode=${event.scanCode}, keyCode=${event.keyCode}, action=${event.action}")
        
        // 250 is the expected scanCode for Nothing Essential Key
        if (event.scanCode == 250 || event.keyCode == 250) {
            when (event.action) {
                KeyEvent.ACTION_DOWN -> {
                    if (!isDown) {
                        isDown = true
                        handledAsLongPress = false
                        
                        // Instant haptic feedback the millisecond the button is pressed down
                        vibrateTick()

                        longPressJob?.cancel()
                        longPressJob = serviceScope.launch {
                            delay(350) // Reduced from 450ms for snappier long-press
                            handledAsLongPress = true
                            executeLongPress()
                        }
                    }
                    return true
                }
                KeyEvent.ACTION_UP -> {
                    isDown = false
                    longPressJob?.cancel()

                    if (handledAsLongPress) {
                        handledAsLongPress = false
                        return true
                    }

                    if (doublePressJob?.isActive == true) {
                        doublePressJob?.cancel()
                        executeDoublePress()
                    } else {
                        val doubleAction = ActionPrefs.getAction(this, ActionPrefs.KEY_DOUBLE_PRESS, ActionPrefs.ActionType.CAMERA)
                        if (doubleAction == ActionPrefs.ActionType.NONE) {
                            // If double press is disabled, execute short press INSTANTLY with zero delay
                            executeShortPress()
                        } else {
                            // Give a slightly wider window (250ms) for double press so it's easier to trigger
                            doublePressJob = serviceScope.launch {
                                delay(250)
                                executeShortPress()
                            }
                        }
                    }
                    return true
                }
            }
        }
        return super.onKeyEvent(event)
    }

    private fun triggerAction(action: ActionPrefs.ActionType) {
        android.util.Log.d("ActionButtonService", "triggerAction: $action")
        if (action == ActionPrefs.ActionType.NONE) return

        vibrateClick() // Vibrate immediately

        // 1. Instantly trigger the animation on Main Thread
        when (action) {
            ActionPrefs.ActionType.FLASHLIGHT -> {
                val nextState = !isTorchOn
                showPill(if (nextState) "FLASHLIGHT ON" else "FLASHLIGHT OFF",
                         if (nextState) R.drawable.ic_flashlight_on else R.drawable.ic_flashlight_off)
            }
            ActionPrefs.ActionType.CAMERA -> showPill("CAMERA", android.R.drawable.ic_menu_camera)
            ActionPrefs.ActionType.SELFIE_CAMERA -> showPill("SELFIE CAM", android.R.drawable.ic_menu_camera)
            ActionPrefs.ActionType.VIDEO_MODE -> showPill("VIDEO MODE", android.R.drawable.ic_menu_camera)
            ActionPrefs.ActionType.VOICE_MEMO -> {
                if (isRecording) {
                    showPill("MEMO SAVED", android.R.drawable.ic_btn_speak_now)
                } else {
                    showPill("● REC MEMO", android.R.drawable.ic_btn_speak_now, persistent = true)
                }
            }
            ActionPrefs.ActionType.QR_SCANNER -> showPill("SCANNER", android.R.drawable.ic_menu_camera)
            ActionPrefs.ActionType.SCREENSHOT -> {
                // Screenshot pill will be shown inside the coroutine after the delay
            }
            ActionPrefs.ActionType.SUNLIGHT_BOOST -> showPill("SUNLIGHT", android.R.drawable.ic_menu_day)
            ActionPrefs.ActionType.AUTO_ROTATE -> showPill("ROTATE", android.R.drawable.ic_menu_always_landscape_portrait)
            ActionPrefs.ActionType.NOTIFICATIONS -> showPill("NOTIFICATIONS", android.R.drawable.ic_menu_sort_by_size)
            ActionPrefs.ActionType.LOCK_SCREEN -> showPill("LOCK", android.R.drawable.ic_lock_lock)
            ActionPrefs.ActionType.SPLIT_SCREEN -> showPill("SPLIT", android.R.drawable.ic_lock_lock)
            ActionPrefs.ActionType.PLAY_PAUSE -> showPill("MEDIA", android.R.drawable.ic_media_play)
            ActionPrefs.ActionType.OPEN_APP -> showPill("OPEN APP", android.R.drawable.sym_def_app_icon)
            ActionPrefs.ActionType.SOUND_PROFILE -> {
                try {
                    val nm = getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
                    val currentState = ActionPrefs.getSoundProfileState(this)

                    val nextState = when (currentState) {
                        ActionPrefs.SoundProfileState.RING -> ActionPrefs.SoundProfileState.VIBRATE
                        ActionPrefs.SoundProfileState.VIBRATE -> ActionPrefs.SoundProfileState.MUTE
                        ActionPrefs.SoundProfileState.MUTE -> ActionPrefs.SoundProfileState.RING
                    }

                    if (nextState == ActionPrefs.SoundProfileState.MUTE && !nm.isNotificationPolicyAccessGranted) {
                        showPill("GRANT DND ACCESS", android.R.drawable.ic_dialog_info)
                        // Trigger Settings Activity if permission is needed
                        val intent = Intent(android.provider.Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK
                        }
                        startActivity(intent)
                    } else {
                        // Show pill for next state and save it
                        when (nextState) {
                            ActionPrefs.SoundProfileState.VIBRATE -> showPill("VIBRATE", R.drawable.ic_vibrate)
                            ActionPrefs.SoundProfileState.MUTE -> showPill("MUTE", R.drawable.ic_mute)
                            ActionPrefs.SoundProfileState.RING -> showPill("RING", R.drawable.ic_ring)
                        }
                        ActionPrefs.setSoundProfileState(this, nextState)
                    }
                } catch (e: Exception) {
                    android.util.Log.e("ActionButtonService", "Error triggering sound profile", e)
                }
            }
            ActionPrefs.ActionType.NONE -> {}
        }

        // 2. Offload the heavy IPC work to IO Thread so animation doesn't lag!
        serviceScope.launch(Dispatchers.IO) {
            when (action) {
                ActionPrefs.ActionType.FLASHLIGHT -> toggleFlashlightSilent()
                ActionPrefs.ActionType.CAMERA -> launchCamera(0)
                ActionPrefs.ActionType.SELFIE_CAMERA -> launchCamera(1)
                ActionPrefs.ActionType.VIDEO_MODE -> launchVideoMode()
                ActionPrefs.ActionType.VOICE_MEMO -> toggleVoiceMemo()
                ActionPrefs.ActionType.QR_SCANNER -> launchQrScanner()
                ActionPrefs.ActionType.SCREENSHOT -> {
                    delay(150)
                    performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
                }
                ActionPrefs.ActionType.SUNLIGHT_BOOST -> toggleSunlightBoost()
                ActionPrefs.ActionType.AUTO_ROTATE -> toggleAutoRotate()
                ActionPrefs.ActionType.NOTIFICATIONS -> performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
                ActionPrefs.ActionType.LOCK_SCREEN -> performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
                ActionPrefs.ActionType.SPLIT_SCREEN -> performGlobalAction(GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN)
                ActionPrefs.ActionType.PLAY_PAUSE -> togglePlayPause()
                ActionPrefs.ActionType.OPEN_APP -> openSelectedApp()
                ActionPrefs.ActionType.SOUND_PROFILE -> toggleSoundModeSilent()
                ActionPrefs.ActionType.NONE -> {}
            }
        }
    }

    private fun executeShortPress() {
        val action = ActionPrefs.getAction(this, ActionPrefs.KEY_SHORT_PRESS, ActionPrefs.ActionType.FLASHLIGHT)
        triggerAction(action)
    }

    private fun executeDoublePress() {
        val action = ActionPrefs.getAction(this, ActionPrefs.KEY_DOUBLE_PRESS, ActionPrefs.ActionType.CAMERA)
        triggerAction(action)
    }

    private fun executeLongPress() {
        val action = ActionPrefs.getAction(this, ActionPrefs.KEY_LONG_PRESS, ActionPrefs.ActionType.SOUND_PROFILE)
        triggerAction(action)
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

    @SuppressLint("MissingPermission")
    private fun vibrateTick() {
        val intensity = ActionPrefs.getHapticIntensity(this)
        if (intensity == ActionPrefs.HapticIntensity.OFF) return

        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vibratorManager = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vibratorManager.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }

        if (vibrator.hasVibrator()) {
            val hasAmp = vibrator.hasAmplitudeControl()
            val effect = if (hasAmp) {
                when (intensity) {
                    ActionPrefs.HapticIntensity.LIGHT -> null
                    ActionPrefs.HapticIntensity.MEDIUM -> VibrationEffect.createOneShot(5, 80)
                    ActionPrefs.HapticIntensity.HEAVY -> VibrationEffect.createOneShot(8, 160)
                    else -> null
                }
            } else {
                val duration = when (intensity) {
                    ActionPrefs.HapticIntensity.LIGHT -> 0L
                    ActionPrefs.HapticIntensity.MEDIUM -> 5L
                    ActionPrefs.HapticIntensity.HEAVY -> 10L
                    else -> 0L
                }
                if (duration > 0) VibrationEffect.createOneShot(duration, VibrationEffect.DEFAULT_AMPLITUDE) else null
            }
            effect?.let { vibrator.vibrate(it) }
        }
    }

    private fun toggleFlashlightSilent() {
        try {
            val cameraManager = getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = cameraManager.cameraIdList.firstOrNull { id ->
                cameraManager.getCameraCharacteristics(id)
                    .get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            if (cameraId != null) {
                val newTorchState = !isTorchOn
                cameraManager.setTorchMode(cameraId, newTorchState)
            }
        } catch (e: Exception) {
            e.printStackTrace()
            // If the camera is hung (e.g., from another app), don't crash, but don't show the confusing "ERR" pill either.
            // We just silently fail and print stack trace so we don't spam the user with an error pill.
        }
    }

    private fun launchCamera(facing: Int) {
        val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            if (facing == 1) {
                putExtra("android.intent.extras.CAMERA_FACING", 1)
                putExtra("android.intent.extras.USE_FRONT_CAMERA", true)
            }
        }
        try {
            startActivity(intent)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun launchVideoMode() {
        val intent = Intent(MediaStore.INTENT_ACTION_VIDEO_CAMERA).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        try {
            startActivity(intent)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun launchQrScanner() {
        val i = Intent("com.google.android.apps.nbu.paisa.user.action.SCAN_QR")
        i.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        try { 
            startActivity(i) 
        } catch (e: Exception) {
            try { 
                startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("upi://pay")).apply { 
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK 
                }) 
            } catch(ex: Exception){}
        }
    }

    private fun toggleSunlightBoost() {
        val cr = contentResolver
        if (android.provider.Settings.System.canWrite(this)) {
            val current = android.provider.Settings.System.getInt(cr, android.provider.Settings.System.SCREEN_BRIGHTNESS, 100)
            val next = if (current > 150) 90 else 255
            android.provider.Settings.System.putInt(cr, android.provider.Settings.System.SCREEN_BRIGHTNESS, next)
        }
    }

    private fun toggleAutoRotate() {
        val cr = contentResolver
        if (android.provider.Settings.System.canWrite(this)) {
            val current = android.provider.Settings.System.getInt(cr, android.provider.Settings.System.ACCELEROMETER_ROTATION, 1)
            android.provider.Settings.System.putInt(cr, android.provider.Settings.System.ACCELEROMETER_ROTATION, if (current == 1) 0 else 1)
        }
    }

    private fun togglePlayPause() {
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE))
        audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE))
    }

    private fun openSelectedApp() {
        val pkg = ActionPrefs.getAppPackage(this, ActionPrefs.KEY_LONG_APP) // Fallback or logic based on current press can be complex, for now generic open
        if (pkg != null) {
            val intent = packageManager.getLaunchIntentForPackage(pkg)
            intent?.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            if (intent != null) startActivity(intent)
        }
    }

    private fun toggleVoiceMemo() {
        if (isRecording) {
            stopRecording()
        } else {
            startRecording()
        }
    }

    private fun startRecording() {
        if (androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            showPill("REQ MIC PERM", android.R.drawable.ic_dialog_info)
            return
        }
        try {
            val fileName = "${getExternalFilesDir(null)?.absolutePath}/memo_${System.currentTimeMillis()}.m4a"
            mediaRecorder = android.media.MediaRecorder().apply {
                setAudioSource(android.media.MediaRecorder.AudioSource.MIC)
                setOutputFormat(android.media.MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(android.media.MediaRecorder.AudioEncoder.AAC)
                setOutputFile(fileName)
                prepare()
                start()
            }
            isRecording = true
            showPill("● REC MEMO", android.R.drawable.ic_btn_speak_now, persistent = true)
        } catch (e: Exception) {
            e.printStackTrace()
            showPill("REC ERROR", android.R.drawable.ic_dialog_alert)
        }
    }

    private fun stopRecording() {
        try {
            mediaRecorder?.apply {
                stop()
                release()
            }
            mediaRecorder = null
            isRecording = false
            showPill("MEMO SAVED", android.R.drawable.ic_btn_speak_now)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun toggleSoundModeSilent() {
        try {
            val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val targetState = ActionPrefs.getSoundProfileState(this)
            
            when (targetState) {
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
                    val ringVol = audioManager.getStreamVolume(AudioManager.STREAM_RING)
                    if (ringVol == 0) {
                        val maxRing = audioManager.getStreamMaxVolume(AudioManager.STREAM_RING)
                        val maxNotif = audioManager.getStreamMaxVolume(AudioManager.STREAM_NOTIFICATION)
                        audioManager.setStreamVolume(AudioManager.STREAM_RING, (maxRing * 0.7).toInt(), 0)
                        audioManager.setStreamVolume(AudioManager.STREAM_NOTIFICATION, (maxNotif * 0.7).toInt(), 0)
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }



    private fun showPill(text: String, iconRes: Int? = null, persistent: Boolean = false) {
        android.util.Log.d("ActionButtonService", "showPill: text=$text, iconRes=$iconRes")
        currentPillState.value = PillState(text, iconRes)

        pillDismissJob?.cancel()
        if (!persistent) {
            val durationMs = ActionPrefs.getPillDuration(this).ms
            pillDismissJob = serviceScope.launch {
                delay(durationMs)
                currentPillState.value = null
            }
        }
    }

    override fun onAccessibilityEvent(event: android.view.accessibility.AccessibilityEvent?) {
        if (event?.eventType == android.view.accessibility.AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val packageName = event.packageName?.toString() ?: return

            if (INDIAN_PAYMENT_AND_BANK_PACKAGES.contains(packageName)) {
                // Show notification to easily re-enable
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    val channel = android.app.NotificationChannel(
                        "payment_pause", 
                        "Service Paused for Payment", 
                        android.app.NotificationManager.IMPORTANCE_HIGH
                    )
                    nm.createNotificationChannel(channel)
                }

                val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                }
                val pendingIntent = android.app.PendingIntent.getActivity(
                    this, 0, intent, android.app.PendingIntent.FLAG_IMMUTABLE
                )

                val notification = androidx.core.app.NotificationCompat.Builder(this, "payment_pause")
                    .setSmallIcon(android.R.drawable.ic_dialog_info)
                    .setContentTitle("Service paused for payment")
                    .setContentText("Tap to re-enable")
                    .setContentIntent(pendingIntent)
                    .setAutoCancel(true)
                    .build()

                nm.notify(1001, notification)

                // Self-disable to instantly unblock Google Pay and other bank apps
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    disableSelf()
                }
            }
        }
    }

    override fun onInterrupt() {
        // Not used
    }

    companion object {
        private val INDIAN_PAYMENT_AND_BANK_PACKAGES = setOf(
            "com.google.android.apps.nbu.paisa.user",
            "com.phonepe.app",
            "net.one97.paytm",
            "in.org.npci.upiapp",
            "in.amazon.mShop.android.shopping",
            "com.dreamplug.androidapp",
            "com.mobikwik_new",
            "com.freecharge.android",
            "com.naviapp",
            "money.super.payments",
            "com.tatadigital.tcp",
            "in.gokiwi.kiwitpap",
            "com.fampay.in",
            "com.myairtelapp",
            "com.jio.myjio",
            "com.samsung.android.spay",
            "com.samsung.android.spaymini",
            "com.sbi.lotusintouch",
            "com.sbi.upi",
            "com.snapwork.hdfc",
            "com.snapwork.hdfcbank",
            "com.enstage.wibmo.hdfc",
            "com.csam.icici.bank.imobile",
            "com.icicibank.pockets",
            "com.axis.mobile",
            "com.upi.axispay",
            "com.msf.kbank.mobile",
            "com.olive.kotak.upi",
            "com.bankofbaroda.mconnect",
            "com.bankofbaroda.upi",
            "com.fss.pnbpsp",
            "com.canarabank.mobility",
            "com.unionbank.ecommerce.mobile.android",
            "com.fss.idfcpsp",
            "com.YesBank",
            "com.mgs.induspsp",
            "com.upi.federalbank.org.lotza",
            "com.dbs.in.digitalbank",
            "com.rblbank.mobank",
            "com.epifi.paisa"
        )
    }

    override fun onDestroy() {
        super.onDestroy()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        serviceScope.cancel()
        unregisterReceiver(testBroadcastReceiver)
        try {
            val cameraManager = getSystemService(Context.CAMERA_SERVICE) as CameraManager
            cameraManager.unregisterTorchCallback(torchCallback)
        } catch (e: Exception) {
            e.printStackTrace()
        }
        composeView?.let {
            windowManager?.removeView(it)
        }
    }
}
