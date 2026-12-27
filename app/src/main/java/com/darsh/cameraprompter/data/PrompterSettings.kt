package com.darsh.cameraprompter.data

import android.content.Context
import android.content.SharedPreferences

enum class ScrollMode(val label: String, val shortLabel: String) {
    VOICE_MATCH("Voice Word-Match", "Voice Match"),
    VOICE_PACE("Voice-Activated Pace", "Voice Pace"),
    FIXED_SPEED("Steady Auto-Scroll", "Fixed")
}

data class PrompterSettings(
    val scriptText: String = DEFAULT_SCRIPT,
    val fontSizeSp: Float = 26f,
    val horizontalMarginDp: Float = 28f,
    val topOffsetDp: Float = 18f,
    val lineHeightMultiplier: Float = 1.38f,
    val overlayOpacity: Float = 0.72f,
    val scrollMode: ScrollMode = ScrollMode.VOICE_MATCH,
    val wordsPerMinute: Int = 175,
    val voiceSensitivity: Float = 0.45f,
    val mirrorHorizontal: Boolean = false,
    val showCameraPreview: Boolean = true,
    val countdownSeconds: Int = 3,
    val recordAudioWithVideo: Boolean = true
) {
    companion object {
        const val DEFAULT_SCRIPT = """Hey everyone, welcome back to the channel!
Today I want to show you something really cool that helps you look straight into the camera while reading your script naturally.

Instead of scrolling at a fixed speed and forcing your eyes to race down the screen, this prompter listens to your voice in real time.

When you pause to take a breath or emphasize a point, it waits right there with you. As soon as you keep speaking, the words glide smoothly up so your eyes stay locked right near the lens.

Give it a try! Read at your own pace, speed up, or stop for a second and watch how it follows along."""
    }
}

class SettingsStore(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("camera_prompter_prefs", Context.MODE_PRIVATE)

    fun load(): PrompterSettings {
        val modeName = prefs.getString("scroll_mode", ScrollMode.VOICE_MATCH.name)
        val mode = ScrollMode.entries.firstOrNull { it.name == modeName } ?: ScrollMode.VOICE_MATCH
        return PrompterSettings(
            scriptText = prefs.getString("script_text", PrompterSettings.DEFAULT_SCRIPT)
                ?: PrompterSettings.DEFAULT_SCRIPT,
            fontSizeSp = prefs.getFloat("font_size_sp", 26f).coerceIn(16f, 52f),
            horizontalMarginDp = prefs.getFloat("horizontal_margin_dp", 28f).coerceIn(8f, 96f),
            topOffsetDp = prefs.getFloat("top_offset_dp", 18f).coerceIn(0f, 160f),
            lineHeightMultiplier = prefs.getFloat("line_height_mult", 1.38f).coerceIn(1.1f, 2.0f),
            overlayOpacity = prefs.getFloat("overlay_opacity", 0.72f).coerceIn(0.25f, 1.0f),
            scrollMode = mode,
            wordsPerMinute = prefs.getInt("wpm", 175).coerceIn(60, 400),
            voiceSensitivity = prefs.getFloat("voice_sensitivity", 0.45f).coerceIn(0.1f, 1.0f),
            mirrorHorizontal = prefs.getBoolean("mirror_h", false),
            showCameraPreview = prefs.getBoolean("show_camera", true),
            countdownSeconds = prefs.getInt("countdown_sec", 3).coerceIn(0, 5),
            recordAudioWithVideo = prefs.getBoolean("record_audio", true)
        )
    }

    fun save(settings: PrompterSettings) {
        prefs.edit()
            .putString("script_text", settings.scriptText)
            .putFloat("font_size_sp", settings.fontSizeSp)
            .putFloat("horizontal_margin_dp", settings.horizontalMarginDp)
            .putFloat("top_offset_dp", settings.topOffsetDp)
            .putFloat("line_height_mult", settings.lineHeightMultiplier)
            .putFloat("overlay_opacity", settings.overlayOpacity)
            .putString("scroll_mode", settings.scrollMode.name)
            .putInt("wpm", settings.wordsPerMinute)
            .putFloat("voice_sensitivity", settings.voiceSensitivity)
            .putBoolean("mirror_h", settings.mirrorHorizontal)
            .putBoolean("show_camera", settings.showCameraPreview)
            .putInt("countdown_sec", settings.countdownSeconds)
            .putBoolean("record_audio", settings.recordAudioWithVideo)
            .apply()
    }
}
