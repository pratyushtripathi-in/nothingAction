package com.example.nothingaction

import android.content.Context
import android.content.SharedPreferences

object ActionPrefs {
    private const val PREFS_NAME = "NothingActionPrefs"
    const val KEY_SHORT_PRESS = "short_press_action"
    const val KEY_DOUBLE_PRESS = "double_press_action"
    const val KEY_LONG_PRESS = "long_press_action"
    const val KEY_Y_OFFSET = "y_offset"
    const val KEY_HAPTIC = "haptic_intensity"
    const val KEY_SOUND_PROFILE_STATE = "sound_profile_state"
    const val KEY_SHORT_APP = "short_press_app"
    const val KEY_DOUBLE_APP = "double_press_app"
    const val KEY_LONG_APP = "long_press_app"
    const val KEY_PILL_COLOR = "pill_accent_color"

    const val KEY_ANIMATION_STYLE = "animation_style"
    const val KEY_HAPTIC_TYPE = "haptic_type_new"
    const val KEY_PILL_DURATION = "pill_duration"
    const val KEY_ESSENTIAL_SPACE_DISABLED = "essential_space_disabled"
    const val KEY_GUIDE_DISMISSED = "guide_dismissed"
    const val KEY_TUTORIAL_COMPLETED = "tutorial_completed"

    enum class SoundProfileState { RING, VIBRATE, MUTE }

    enum class AnimationStyle(val label: String) {
        EDGE_PILL("EDGE PILL"),
        MINIMAL_DOT("MINIMAL DOT")
    }

    enum class HapticType(val label: String) {
        OFF("OFF"),
        CRISP_TICK("CRISP TICK"),
        DOUBLE_PULSE("DOUBLE PULSE"),
        HEAVY_THUD("HEAVY THUD")
    }

    enum class PillDuration(val label: String, val ms: Long) {
        FAST("FAST (0.7s)", 700L),
        NORMAL("NORMAL (1.2s)", 1200L),
        LONG("LONG (2.5s)", 2500L)
    }

    enum class ActionCategory(val title: String) {
        ESSENTIALS("ESSENTIALS"),
        CAMERA("CAMERA"),
        SYSTEM("SYSTEM & DISPLAY"),
        MEDIA("MEDIA & APPS")
    }

    enum class ActionType(val label: String, val category: ActionCategory) {
        FLASHLIGHT("FLASHLIGHT", ActionCategory.ESSENTIALS),
        SOUND_PROFILE("SOUND PROFILE", ActionCategory.ESSENTIALS),
        VOICE_MEMO("VOICE MEMO", ActionCategory.ESSENTIALS),
        QR_SCANNER("QUICK QR", ActionCategory.ESSENTIALS),

        CAMERA("LAUNCH CAMERA", ActionCategory.CAMERA),
        SELFIE_CAMERA("SELFIE CAMERA", ActionCategory.CAMERA),
        VIDEO_MODE("VIDEO MODE", ActionCategory.CAMERA),

        SCREENSHOT("TAKE SCREENSHOT", ActionCategory.SYSTEM),
        SUNLIGHT_BOOST("SUNLIGHT BOOST", ActionCategory.SYSTEM),
        AUTO_ROTATE("AUTO-ROTATE", ActionCategory.SYSTEM),
        NOTIFICATIONS("NOTIFICATIONS", ActionCategory.SYSTEM),
        LOCK_SCREEN("LOCK SCREEN", ActionCategory.SYSTEM),
        SPLIT_SCREEN("SPLIT SCREEN", ActionCategory.SYSTEM),

        PLAY_PAUSE("PLAY / PAUSE", ActionCategory.MEDIA),
        OPEN_APP("OPEN APP", ActionCategory.MEDIA),
        NONE("DO NOTHING", ActionCategory.MEDIA)
    }

    private fun getPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun getAction(context: Context, key: String, defaultAction: ActionType): ActionType {
        val prefs = getPrefs(context)
        val actionName = prefs.getString(key, defaultAction.name) ?: defaultAction.name
        return try {
            ActionType.valueOf(actionName)
        } catch (e: Exception) {
            defaultAction
        }
    }

    fun setAction(context: Context, key: String, action: ActionType) {
        getPrefs(context).edit().putString(key, action.name).apply()
    }
    
    fun getAppPackage(context: Context, key: String): String? {
        return getPrefs(context).getString(key, null)
    }

    fun setAppPackage(context: Context, key: String, pkg: String) {
        getPrefs(context).edit().putString(key, pkg).apply()
    }

    fun getYOffset(context: Context): Int {
        return getPrefs(context).getInt(KEY_Y_OFFSET, 140)
    }

    fun setYOffset(context: Context, offset: Int) {
        getPrefs(context).edit().putInt(KEY_Y_OFFSET, offset).apply()
    }

    enum class HapticIntensity(val label: String) {
        OFF("OFF"),
        LIGHT("LIGHT"),
        MEDIUM("MEDIUM"),
        HEAVY("HEAVY")
    }

    fun getHapticIntensity(context: Context): HapticIntensity {
        val prefs = getPrefs(context)
        val hapticName = prefs.getString(KEY_HAPTIC, HapticIntensity.MEDIUM.name) ?: HapticIntensity.MEDIUM.name
        return try {
            HapticIntensity.valueOf(hapticName)
        } catch (e: Exception) {
            HapticIntensity.MEDIUM
        }
    }

    fun setHapticIntensity(context: Context, intensity: HapticIntensity) {
        getPrefs(context).edit().putString(KEY_HAPTIC, intensity.name).apply()
    }

    fun getPillColor(context: Context): String {
        return getPrefs(context).getString(KEY_PILL_COLOR, "#D71921") ?: "#D71921"
    }

    fun setPillColor(context: Context, colorHex: String) {
        getPrefs(context).edit().putString(KEY_PILL_COLOR, colorHex).apply()
    }

    fun getSoundProfileState(context: Context): SoundProfileState {
        val prefs = getPrefs(context)
        val stateName = prefs.getString(KEY_SOUND_PROFILE_STATE, SoundProfileState.RING.name) ?: SoundProfileState.RING.name
        return try {
            SoundProfileState.valueOf(stateName)
        } catch (e: Exception) {
            SoundProfileState.RING
        }
    }

    fun setSoundProfileState(context: Context, state: SoundProfileState) {
        getPrefs(context).edit().putString(KEY_SOUND_PROFILE_STATE, state.name).apply()
    }

    fun getAnimationStyle(context: Context): AnimationStyle {
        val prefs = getPrefs(context)
        val name = prefs.getString(KEY_ANIMATION_STYLE, AnimationStyle.EDGE_PILL.name) ?: AnimationStyle.EDGE_PILL.name
        return try { AnimationStyle.valueOf(name) } catch (e: Exception) { AnimationStyle.EDGE_PILL }
    }

    fun setAnimationStyle(context: Context, style: AnimationStyle) {
        getPrefs(context).edit().putString(KEY_ANIMATION_STYLE, style.name).apply()
    }

    fun getHapticType(context: Context): HapticType {
        val prefs = getPrefs(context)
        val name = prefs.getString(KEY_HAPTIC_TYPE, HapticType.CRISP_TICK.name) ?: HapticType.CRISP_TICK.name
        return try { HapticType.valueOf(name) } catch (e: Exception) { HapticType.CRISP_TICK }
    }

    fun setHapticType(context: Context, type: HapticType) {
        getPrefs(context).edit().putString(KEY_HAPTIC_TYPE, type.name).apply()
    }

    fun getPillDuration(context: Context): PillDuration {
        val prefs = getPrefs(context)
        val name = prefs.getString(KEY_PILL_DURATION, PillDuration.NORMAL.name) ?: PillDuration.NORMAL.name
        return try { PillDuration.valueOf(name) } catch (e: Exception) { PillDuration.NORMAL }
    }

    fun setPillDuration(context: Context, duration: PillDuration) {
        getPrefs(context).edit().putString(KEY_PILL_DURATION, duration.name).apply()
    }

    fun isEssentialSpaceDisabled(context: Context): Boolean {
        return getPrefs(context).getBoolean(KEY_ESSENTIAL_SPACE_DISABLED, false)
    }

    fun setEssentialSpaceDisabled(context: Context, disabled: Boolean) {
        getPrefs(context).edit().putBoolean(KEY_ESSENTIAL_SPACE_DISABLED, disabled).apply()
    }

    fun isGuideDismissed(context: Context): Boolean {
        return getPrefs(context).getBoolean(KEY_GUIDE_DISMISSED, false)
    }

    fun setGuideDismissed(context: Context, dismissed: Boolean) {
        getPrefs(context).edit().putBoolean(KEY_GUIDE_DISMISSED, dismissed).apply()
    }

    fun isTutorialCompleted(context: Context): Boolean {
        return getPrefs(context).getBoolean(KEY_TUTORIAL_COMPLETED, false)
    }

    fun setTutorialCompleted(context: Context, completed: Boolean) {
        getPrefs(context).edit().putBoolean(KEY_TUTORIAL_COMPLETED, completed).apply()
    }
}
