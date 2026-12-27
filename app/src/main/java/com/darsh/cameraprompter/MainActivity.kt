package com.darsh.cameraprompter

import android.Manifest
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.darsh.cameraprompter.data.PrompterSettings
import com.darsh.cameraprompter.data.ScreenRotationMode
import com.darsh.cameraprompter.data.SettingsStore
import com.darsh.cameraprompter.ui.PrompterScreen
import com.darsh.cameraprompter.ui.ScriptEditorScreen
import com.darsh.cameraprompter.ui.theme.CameraPrompterTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val store = SettingsStore(this)

        setContent {
            CameraPrompterTheme {
                var settings by remember { mutableStateOf(store.load()) }
                var inPrompter by remember { mutableStateOf(false) }

                var hasCamera by remember {
                    mutableStateOf(
                        ContextCompat.checkSelfPermission(
                            this,
                            Manifest.permission.CAMERA
                        ) == PackageManager.PERMISSION_GRANTED
                    )
                }
                var hasMic by remember {
                    mutableStateOf(
                        ContextCompat.checkSelfPermission(
                            this,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                    )
                }

                val permissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestMultiplePermissions()
                ) { results ->
                    hasCamera = results[Manifest.permission.CAMERA] ?: hasCamera
                    hasMic = results[Manifest.permission.RECORD_AUDIO] ?: hasMic
                }

                // Apply manual or auto screen orientation so the phone can sit sideways / flipped behind an external camera
                LaunchedEffect(settings.rotationMode) {
                    requestedOrientation = when (settings.rotationMode) {
                        ScreenRotationMode.AUTO -> ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
                        ScreenRotationMode.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                        ScreenRotationMode.REVERSE_PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_REVERSE_PORTRAIT
                        ScreenRotationMode.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                        ScreenRotationMode.REVERSE_LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
                    }
                }

                // Only request microphone by default; camera permission is only requested if the user explicitly turns on camera preview
                LaunchedEffect(inPrompter, settings.showCameraPreview) {
                    if (inPrompter) {
                        val toRequest = buildList {
                            if (!hasMic) add(Manifest.permission.RECORD_AUDIO)
                            if (settings.showCameraPreview && !hasCamera) add(Manifest.permission.CAMERA)
                        }.toTypedArray()
                        if (toRequest.isNotEmpty()) {
                            permissionLauncher.launch(toRequest)
                        }
                    }
                }

                val updateSettings: (PrompterSettings) -> Unit = { updated ->
                    settings = updated
                    store.save(updated)
                }

                if (inPrompter) {
                    PrompterScreen(
                        settings = settings,
                        hasCameraPermission = hasCamera,
                        hasMicPermission = hasMic,
                        onUpdateSettings = updateSettings,
                        onEditScript = { inPrompter = false }
                    )
                } else {
                    ScriptEditorScreen(
                        settings = settings,
                        onScriptChange = { updateSettings(settings.copy(scriptText = it)) },
                        onStartPrompter = { inPrompter = true }
                    )
                }
            }
        }
    }
}
