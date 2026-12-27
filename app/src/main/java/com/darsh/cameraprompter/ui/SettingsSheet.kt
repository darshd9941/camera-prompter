package com.darsh.cameraprompter.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.darsh.cameraprompter.data.PrompterSettings
import com.darsh.cameraprompter.data.ScrollMode
import com.darsh.cameraprompter.ui.theme.StudioSurface
import com.darsh.cameraprompter.ui.theme.StudioTextMuted
import com.darsh.cameraprompter.ui.theme.StudioTextPrimary
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    settings: PrompterSettings,
    onUpdate: (PrompterSettings) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = StudioSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Prompter Settings",
                color = StudioTextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )

            // Scroll mode chips
            Text("Scroll Tracking Mode", color = StudioTextMuted, fontSize = 13.sp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ScrollMode.entries.forEach { mode ->
                    FilterChip(
                        selected = settings.scrollMode == mode,
                        onClick = { onUpdate(settings.copy(scrollMode = mode)) },
                        label = { Text(mode.shortLabel, fontSize = 12.sp) }
                    )
                }
            }

            SliderSetting(
                title = "Font Size",
                valueText = "${settings.fontSizeSp.roundToInt()} sp",
                value = settings.fontSizeSp,
                range = 16f..48f,
                onChange = { onUpdate(settings.copy(fontSizeSp = it)) }
            )

            SliderSetting(
                title = "Script Side Margins (Eye Focus Width)",
                valueText = "${settings.horizontalMarginDp.roundToInt()} dp",
                value = settings.horizontalMarginDp,
                range = 8f..88f,
                onChange = { onUpdate(settings.copy(horizontalMarginDp = it)) }
            )

            SliderSetting(
                title = "Top Eye-Line Offset (Under Lens)",
                valueText = "${settings.topOffsetDp.roundToInt()} dp",
                value = settings.topOffsetDp,
                range = 0f..140f,
                onChange = { onUpdate(settings.copy(topOffsetDp = it)) }
            )

            SliderSetting(
                title = "Backdrop Opacity",
                valueText = "${(settings.overlayOpacity * 100).roundToInt()}%",
                value = settings.overlayOpacity,
                range = 0.25f..1.0f,
                onChange = { onUpdate(settings.copy(overlayOpacity = it)) }
            )

            SliderSetting(
                title = "Voice Sensitivity (Voice Pace)",
                valueText = "${(settings.voiceSensitivity * 100).roundToInt()}%",
                value = settings.voiceSensitivity,
                range = 0.1f..1.0f,
                onChange = { onUpdate(settings.copy(voiceSensitivity = it)) }
            )

            SliderSetting(
                title = "Scroll Speed (Voice Pace / Fixed)",
                valueText = "${settings.wordsPerMinute} WPM",
                value = settings.wordsPerMinute.toFloat(),
                range = 60f..400f,
                onChange = { onUpdate(settings.copy(wordsPerMinute = it.roundToInt())) }
            )

            // Countdown selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Start Countdown", color = StudioTextPrimary, fontSize = 15.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0, 3, 5).forEach { sec ->
                        FilterChip(
                            selected = settings.countdownSeconds == sec,
                            onClick = { onUpdate(settings.copy(countdownSeconds = sec)) },
                            label = { Text(if (sec == 0) "Off" else "${sec}s") }
                        )
                    }
                }
            }

            ToggleSetting(
                title = "Show Front Camera Preview",
                subtitle = "Keep yourself framed behind the script",
                checked = settings.showCameraPreview,
                onChecked = { onUpdate(settings.copy(showCameraPreview = it)) }
            )

            ToggleSetting(
                title = "Mirror Text Horizontally",
                subtitle = "For physical glass beam-splitter rigs",
                checked = settings.mirrorHorizontal,
                onChecked = { onUpdate(settings.copy(mirrorHorizontal = it)) }
            )

            ToggleSetting(
                title = "Record Audio in Video",
                subtitle = "Turn off if your phone blocks mic sharing during voice tracking",
                checked = settings.recordAudioWithVideo,
                onChecked = { onUpdate(settings.copy(recordAudioWithVideo = it)) }
            )

            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun SliderSetting(
    title: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(title, color = StudioTextPrimary, fontSize = 14.sp)
            Text(valueText, color = StudioTextMuted, fontSize = 13.sp)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range
        )
    }
}

@Composable
private fun ToggleSetting(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChecked: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = StudioTextPrimary, fontSize = 15.sp)
            Text(subtitle, color = StudioTextMuted, fontSize = 12.sp)
        }
        Switch(checked = checked, onCheckedChange = onChecked)
    }
}
