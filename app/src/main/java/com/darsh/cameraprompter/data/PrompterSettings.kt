package com.darsh.cameraprompter.data

import android.content.Context
import android.content.SharedPreferences

enum class ScrollMode(val label: String, val shortLabel: String) {
    VOICE_MATCH("Voice Word-Match", "Voice Match"),
    VOICE_PACE("Voice-Activated Pace", "Voice Pace"),
    FIXED_SPEED("Steady Auto-Scroll", "Fixed")
}

enum class PrompterAnchor(val label: String, val shortLabel: String) {
    TOP("Top Edge", "Top"),
    LEFT("Left Side", "Left"),
    RIGHT("Right Side", "Right"),
    BOTTOM("Bottom Edge", "Bottom"),
    CENTER("Center", "Center")
}

enum class ScreenRotationMode(val label: String) {
    AUTO("Auto"),
    PORTRAIT("0°"),
    REVERSE_PORTRAIT("180°"),
    LANDSCAPE("90°"),
    REVERSE_LANDSCAPE("270°")
}

enum class PrompterTextAlign(val label: String) {
    START("Left"),
    CENTER("Center"),
    END("Right")
}

data class PrompterSettings(
    val scriptText: String = DEFAULT_SCRIPT,
    val fontSizeSp: Float = 26f,
    val horizontalMarginDp: Float = 24f,
    val topOffsetDp: Float = 16f,
    val lineHeightMultiplier: Float = 1.38f,
    val overlayOpacity: Float = 0.92f,
    val scrollMode: ScrollMode = ScrollMode.VOICE_MATCH,
    val wordsPerMinute: Int = 175,
    val voiceSensitivity: Float = 0.45f,
    val mirrorHorizontal: Boolean = false,
    val showCameraPreview: Boolean = false,
    val countdownSeconds: Int = 3,
    val recordAudioWithVideo: Boolean = true,
    val anchor: PrompterAnchor = PrompterAnchor.TOP,
    val sidePanelWidthFraction: Float = 0.56f,
    val topBottomHeightFraction: Float = 0.48f,
    val rotationMode: ScreenRotationMode = ScreenRotationMode.AUTO,
    val textAlign: PrompterTextAlign = PrompterTextAlign.START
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

        val anchorName = prefs.getString("anchor", PrompterAnchor.TOP.name)
        val anchor = PrompterAnchor.entries.firstOrNull { it.name == anchorName } ?: PrompterAnchor.TOP

        val rotName = prefs.getString("rotation_mode", ScreenRotationMode.AUTO.name)
        val rot = ScreenRotationMode.entries.firstOrNull { it.name == rotName } ?: ScreenRotationMode.AUTO

        val alignName = prefs.getString("text_align", PrompterTextAlign.START.name)
        val align = PrompterTextAlign.entries.firstOrNull { it.name == alignName } ?: PrompterTextAlign.START

        return PrompterSettings(
            scriptText = prefs.getString("script_text", PrompterSettings.DEFAULT_SCRIPT)
                ?: PrompterSettings.DEFAULT_SCRIPT,
            fontSizeSp = prefs.getFloat("font_size_sp", 26f).coerceIn(16f, 52f),
            horizontalMarginDp = prefs.getFloat("horizontal_margin_dp", 24f).coerceIn(4f, 96f),
            topOffsetDp = prefs.getFloat("top_offset_dp", 16f).coerceIn(0f, 160f),
            lineHeightMultiplier = prefs.getFloat("line_height_mult", 1.38f).coerceIn(1.1f, 2.0f),
            overlayOpacity = prefs.getFloat("overlay_opacity", 0.92f).coerceIn(0.25f, 1.0f),
            scrollMode = mode,
            wordsPerMinute = prefs.getInt("wpm", 175).coerceIn(60, 400),
            voiceSensitivity = prefs.getFloat("voice_sensitivity", 0.45f).coerceIn(0.1f, 1.0f),
            mirrorHorizontal = prefs.getBoolean("mirror_h", false),
            showCameraPreview = prefs.getBoolean("show_camera", false),
            countdownSeconds = prefs.getInt("countdown_sec", 3).coerceIn(0, 5),
            recordAudioWithVideo = prefs.getBoolean("record_audio", true),
            anchor = anchor,
            sidePanelWidthFraction = prefs.getFloat("side_width_frac", 0.56f).coerceIn(0.32f, 1.0f),
            topBottomHeightFraction = prefs.getFloat("tb_height_frac", 0.48f).coerceIn(0.28f, 0.85f),
            rotationMode = rot,
            textAlign = align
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
            .putString("anchor", settings.anchor.name)
            .putFloat("side_width_frac", settings.sidePanelWidthFraction)
            .putFloat("tb_height_frac", settings.topBottomHeightFraction)
            .putString("rotation_mode", settings.rotationMode.name)
            .putString("text_align", settings.textAlign.name)
            .apply()
    }
}
