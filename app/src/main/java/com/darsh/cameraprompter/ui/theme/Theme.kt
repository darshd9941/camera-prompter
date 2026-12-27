package com.darsh.cameraprompter.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val StudioBackground = Color(0xFF0A0A0F)
val StudioSurface = Color(0xFF131722)
val StudioSurfaceElevated = Color(0xFF1C2333)
val StudioAccent = Color(0xFF38BDF8)
val StudioRecordRed = Color(0xFFEF4444)
val StudioLiveGreen = Color(0xFF22C55E)
val StudioTextPrimary = Color(0xFFF8FAFC)
val StudioTextRead = Color(0xFF64748B)
val StudioTextMuted = Color(0xFF94A3B8)

private val DarkColors = darkColorScheme(
    primary = StudioAccent,
    onPrimary = Color(0xFF031525),
    secondary = StudioLiveGreen,
    error = StudioRecordRed,
    background = StudioBackground,
    onBackground = StudioTextPrimary,
    surface = StudioSurface,
    onSurface = StudioTextPrimary,
    surfaceVariant = StudioSurfaceElevated,
    onSurfaceVariant = StudioTextMuted
)

@Composable
fun CameraPrompterTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColors,
        content = content
    )
}
