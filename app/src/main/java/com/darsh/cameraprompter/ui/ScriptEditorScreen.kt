package com.darsh.cameraprompter.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.darsh.cameraprompter.data.PrompterSettings
import com.darsh.cameraprompter.ui.theme.StudioAccent
import com.darsh.cameraprompter.ui.theme.StudioBackground
import com.darsh.cameraprompter.ui.theme.StudioSurface
import com.darsh.cameraprompter.ui.theme.StudioSurfaceElevated
import com.darsh.cameraprompter.ui.theme.StudioTextMuted
import com.darsh.cameraprompter.ui.theme.StudioTextPrimary

@Composable
fun ScriptEditorScreen(
    settings: PrompterSettings,
    onScriptChange: (String) -> Unit,
    onStartPrompter: () -> Unit
) {
    val wordCount = remember(settings.scriptText) {
        settings.scriptText.trim().split(Regex("\\s+")).count { it.isNotBlank() }
    }
    val estSeconds = remember(wordCount, settings.wordsPerMinute) {
        if (wordCount == 0) 0 else ((wordCount * 60f) / settings.wordsPerMinute.coerceAtLeast(60)).toInt()
    }
    val estLabel = remember(estSeconds) {
        val m = estSeconds / 60
        val s = estSeconds % 60
        if (m > 0) "${m}m ${s}s" else "${s}s"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = StudioAccent.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Videocam,
                        contentDescription = null,
                        tint = StudioAccent,
                        modifier = Modifier.padding(8.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Camera Prompter",
                        color = StudioTextPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Voice-synced • Any side, any angle",
                        color = StudioTextMuted,
                        fontSize = 12.sp
                    )
                }
            }

            if (settings.scriptText.isNotEmpty()) {
                IconButton(onClick = { onScriptChange("") }) {
                    Icon(
                        imageVector = Icons.Rounded.Clear,
                        contentDescription = "Clear script",
                        tint = StudioTextMuted
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // Stats row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StatPill(label = "$wordCount words")
            StatPill(label = "~$estLabel read")
            StatPill(label = settings.scrollMode.shortLabel)
        }

        Spacer(Modifier.height(14.dp))

        // Script text editor
        OutlinedTextField(
            value = settings.scriptText,
            onValueChange = onScriptChange,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            placeholder = {
                Text(
                    "Paste or type your script here...\n\nThe prompter will position your text right under the front camera and move along as you speak.",
                    color = StudioTextMuted.copy(alpha = 0.7f),
                    lineHeight = 24.sp
                )
            },
            shape = RoundedCornerShape(18.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = StudioSurface,
                unfocusedContainerColor = StudioSurface,
                focusedBorderColor = StudioAccent.copy(alpha = 0.7f),
                unfocusedBorderColor = StudioSurfaceElevated,
                focusedTextColor = StudioTextPrimary,
                unfocusedTextColor = StudioTextPrimary,
                cursorColor = StudioAccent
            )
        )

        Spacer(Modifier.height(14.dp))

        // Bottom actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = { onScriptChange(PrompterSettings.DEFAULT_SCRIPT) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.height(54.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = StudioAccent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("Sample", color = StudioTextPrimary)
            }

            Button(
                onClick = onStartPrompter,
                enabled = settings.scriptText.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = StudioAccent),
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Open Prompter",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun StatPill(label: String) {
    Surface(
        color = StudioSurfaceElevated,
        shape = RoundedCornerShape(999.dp)
    ) {
        Text(
            text = label,
            color = StudioTextMuted,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}
