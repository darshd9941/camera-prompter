package com.darsh.cameraprompter.ui

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.ViewSidebar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.darsh.cameraprompter.audio.VoiceTracker
import com.darsh.cameraprompter.data.PrompterAnchor
import com.darsh.cameraprompter.data.PrompterSettings
import com.darsh.cameraprompter.data.PrompterTextAlign
import com.darsh.cameraprompter.data.ScreenRotationMode
import com.darsh.cameraprompter.data.ScriptMatcher
import com.darsh.cameraprompter.data.ScrollMode
import com.darsh.cameraprompter.ui.theme.StudioAccent
import com.darsh.cameraprompter.ui.theme.StudioBackground
import com.darsh.cameraprompter.ui.theme.StudioLiveGreen
import com.darsh.cameraprompter.ui.theme.StudioRecordRed
import com.darsh.cameraprompter.ui.theme.StudioSurface
import com.darsh.cameraprompter.ui.theme.StudioTextMuted
import com.darsh.cameraprompter.ui.theme.StudioTextPrimary
import com.darsh.cameraprompter.ui.theme.StudioTextRead
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PrompterScreen(
    settings: PrompterSettings,
    hasCameraPermission: Boolean,
    hasMicPermission: Boolean,
    onUpdateSettings: (PrompterSettings) -> Unit,
    onEditScript: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val matcher = remember(settings.scriptText) { ScriptMatcher(settings.scriptText) }
    var currentWordIndex by remember(settings.scriptText) { mutableIntStateOf(0) }
    var isRunning by remember { mutableStateOf(false) }
    var countdown by remember { mutableIntStateOf(0) }
    var showSettings by remember { mutableStateOf(false) }

    // CameraX state
    var videoCapture by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    var activeRecording by remember { mutableStateOf<Recording?>(null) }
    var isRecording by remember { mutableStateOf(false) }
    var recordSeconds by remember { mutableLongStateOf(0L) }

    // Scroll + layout measurement state
    val scrollState = rememberScrollState()
    var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }
    var scrollAccumulator by remember { mutableFloatStateOf(0f) }

    // Voice tracker
    val voiceTracker = remember {
        VoiceTracker(context) { transcript ->
            val nextIdx = matcher.matchSpokenText(transcript, currentWordIndex)
            if (nextIdx > currentWordIndex) {
                currentWordIndex = nextIdx
            }
        }
    }
    val voiceStatus by voiceTracker.status.collectAsState()

    LaunchedEffect(settings.voiceSensitivity) {
        voiceTracker.updateSensitivity(settings.voiceSensitivity)
    }

    // Recording timer
    LaunchedEffect(isRecording) {
        if (isRecording) {
            recordSeconds = 0L
            while (isRecording) {
                delay(1000L)
                recordSeconds++
            }
        }
    }

    // Clean up voice tracker & recording on exit
    DisposableEffect(Unit) {
        onDispose {
            voiceTracker.stopAll()
            activeRecording?.stop()
            activeRecording = null
        }
    }

    // Start/stop voice tracking engine when running or mode changes
    LaunchedEffect(isRunning, settings.scrollMode, hasMicPermission) {
        if (!isRunning) {
            voiceTracker.stopAll()
            return@LaunchedEffect
        }
        when (settings.scrollMode) {
            ScrollMode.VOICE_MATCH -> {
                if (hasMicPermission) {
                    voiceTracker.startSpeechMatch()
                } else {
                    voiceTracker.stopAll()
                }
            }
            ScrollMode.VOICE_PACE -> {
                if (hasMicPermission) {
                    voiceTracker.startVoiceLevelMeter()
                } else {
                    voiceTracker.stopAll()
                }
            }
            ScrollMode.FIXED_SPEED -> {
                voiceTracker.stopAll()
            }
        }
    }

    // Smooth auto-scroll when active word advances in VOICE_MATCH mode
    LaunchedEffect(currentWordIndex, isRunning, settings.scrollMode, textLayoutResult) {
        if (settings.scrollMode != ScrollMode.VOICE_MATCH) return@LaunchedEffect
        val layout = textLayoutResult ?: return@LaunchedEffect
        val token = matcher.tokens.getOrNull(currentWordIndex) ?: return@LaunchedEffect
        val safeChar = token.startChar.coerceIn(0, (settings.scriptText.length - 1).coerceAtLeast(0))
        val line = layout.getLineForOffset(safeChar)
        val lineTop = layout.getLineTop(line)
        val targetScroll = (lineTop - with(density) { 12.dp.toPx() })
            .toInt()
            .coerceIn(0, scrollState.maxValue)
        if (kotlin.math.abs(scrollState.value - targetScroll) > 4) {
            scrollState.animateScrollTo(
                value = targetScroll,
                animationSpec = tween(durationMillis = 160)
            )
        }
    }

    // Continuous smooth scrolling loop for VOICE_PACE, FIXED_SPEED, or fallback when mic is busy
    LaunchedEffect(isRunning, settings.scrollMode, settings.wordsPerMinute, settings.fontSizeSp, voiceStatus.isSpeaking, voiceStatus.modeFallbackMessage) {
        if (!isRunning) return@LaunchedEffect
        val shouldSmoothScroll = when (settings.scrollMode) {
            ScrollMode.FIXED_SPEED -> true
            ScrollMode.VOICE_PACE -> voiceStatus.isSpeaking || !hasMicPermission || voiceStatus.modeFallbackMessage != null
            ScrollMode.VOICE_MATCH -> voiceStatus.modeFallbackMessage != null && !voiceStatus.isListening
        }
        if (!shouldSmoothScroll) return@LaunchedEffect

        // Compute actual measured words per line from rendered text layout so scroll speed matches WPM accurately
        val measuredLineCount = (textLayoutResult?.lineCount ?: 0).coerceAtLeast(1)
        val measuredWordsPerLine = if (textLayoutResult != null && matcher.wordCount > 0) {
            (matcher.wordCount.toFloat() / measuredLineCount.toFloat()).coerceIn(1.5f, 12f)
        } else {
            4.0f
        }
        val lineHeightPx = with(density) { (settings.fontSizeSp * settings.lineHeightMultiplier).sp.toPx() }
        val linesPerSecond = (settings.wordsPerMinute / 60f) / measuredWordsPerLine
        val pxPerSecond = lineHeightPx * linesPerSecond

        var lastFrame = System.currentTimeMillis()
        while (isRunning) {
            delay(16L)
            val now = System.currentTimeMillis()
            val dt = ((now - lastFrame) / 1000f).coerceIn(0f, 0.1f)
            lastFrame = now
            scrollAccumulator += pxPerSecond * dt
            val step = scrollAccumulator.toInt()
            if (step >= 1) {
                scrollAccumulator -= step
                val next = (scrollState.value + step).coerceAtMost(scrollState.maxValue)
                scrollState.scrollTo(next)
                if (next >= scrollState.maxValue && scrollState.maxValue > 0) {
                    isRunning = false
                }
            }
        }
    }

    fun startWithOptionalCountdown(afterStart: () -> Unit = {}) {
        if (settings.countdownSeconds > 0 && !isRunning) {
            scope.launch {
                for (i in settings.countdownSeconds downTo 1) {
                    countdown = i
                    delay(1000L)
                }
                countdown = 0
                isRunning = true
                afterStart()
            }
        } else {
            isRunning = true
            afterStart()
        }
    }

    fun toggleRecording() {
        val existing = activeRecording
        if (existing != null) {
            existing.stop()
            activeRecording = null
            isRecording = false
            return
        }
        val capture = videoCapture
        if (capture == null || !hasCameraPermission) {
            Toast.makeText(context, "Camera preview not ready", Toast.LENGTH_SHORT).show()
            return
        }

        val beginRecord: () -> Unit = {
            startVideoRecording(
                context = context,
                videoCapture = capture,
                withAudio = settings.recordAudioWithVideo && hasMicPermission,
                onStarted = { rec ->
                    activeRecording = rec
                    isRecording = true
                },
                onFinished = { uriMessage ->
                    activeRecording = null
                    isRecording = false
                    Toast.makeText(context, uriMessage, Toast.LENGTH_SHORT).show()
                }
            )
        }

        if (!isRunning) {
            startWithOptionalCountdown { beginRecord() }
        } else {
            beginRecord()
        }
    }

    // Build highlighted annotated script
    val annotatedScript = remember(settings.scriptText, currentWordIndex, settings.scrollMode) {
        buildAnnotatedString {
            append(settings.scriptText)
            if (settings.scrollMode == ScrollMode.VOICE_MATCH && matcher.tokens.isNotEmpty()) {
                val safeIdx = currentWordIndex.coerceIn(0, matcher.tokens.lastIndex)
                val activeToken = matcher.tokens[safeIdx]
                // Dim words already read
                if (activeToken.startChar > 0) {
                    addStyle(
                        style = SpanStyle(color = StudioTextRead),
                        start = 0,
                        end = activeToken.startChar
                    )
                }
                // Highlight current spoken word
                addStyle(
                    style = SpanStyle(
                        color = StudioAccent,
                        fontWeight = FontWeight.Bold
                    ),
                    start = activeToken.startChar,
                    end = activeToken.endChar.coerceAtMost(settings.scriptText.length)
                )
            }
        }
    }

    val micBarWidth by animateFloatAsState(
        targetValue = if (isRunning) voiceStatus.audioLevel else 0f,
        animationSpec = tween(durationMillis = 90),
        label = "micLevel"
    )

    val isSideAnchor = settings.anchor == PrompterAnchor.LEFT || settings.anchor == PrompterAnchor.RIGHT
    val cardAlignment = when (settings.anchor) {
        PrompterAnchor.TOP -> Alignment.TopCenter
        PrompterAnchor.BOTTOM -> Alignment.BottomCenter
        PrompterAnchor.LEFT -> Alignment.CenterStart
        PrompterAnchor.RIGHT -> Alignment.CenterEnd
        PrompterAnchor.CENTER -> Alignment.Center
    }
    val resolvedTextAlign = when (settings.textAlign) {
        PrompterTextAlign.START -> TextAlign.Start
        PrompterTextAlign.CENTER -> TextAlign.Center
        PrompterTextAlign.END -> TextAlign.End
    }
    val bgColor = if (settings.showCameraPreview) StudioBackground else Color(0xFF050508)
    val cardAlpha = if (settings.showCameraPreview) settings.overlayOpacity else 1f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
    ) {
        // 1. Optional front camera preview (OFF by default — zero camera access needed for external cameras like Osmo Nano)
        if (settings.showCameraPreview && hasCameraPermission) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    val previewView = PreviewView(ctx).apply {
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                    }
                    val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                    cameraProviderFuture.addListener({
                        try {
                            val cameraProvider = cameraProviderFuture.get()
                            val preview = Preview.Builder().build().also {
                                it.setSurfaceProvider(previewView.surfaceProvider)
                            }
                            val recorder = Recorder.Builder()
                                .setQualitySelector(QualitySelector.from(Quality.HD))
                                .build()
                            val vc = VideoCapture.withOutput(recorder)
                            videoCapture = vc

                            val selector = if (cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) {
                                CameraSelector.DEFAULT_FRONT_CAMERA
                            } else {
                                CameraSelector.DEFAULT_BACK_CAMERA
                            }
                            cameraProvider.unbindAll()
                            cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, vc)
                        } catch (_: Throwable) {
                        }
                    }, ContextCompat.getMainExecutor(ctx))
                    previewView
                }
            )
        }

        // 2. Flexible edge-anchored reading card (Top / Left / Right / Bottom / Center)
        val anchorPaddingModifier = when (settings.anchor) {
            PrompterAnchor.TOP -> Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(top = settings.topOffsetDp.dp)
                .padding(horizontal = settings.horizontalMarginDp.dp)
            PrompterAnchor.BOTTOM -> Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = (118f + settings.topOffsetDp).dp)
                .padding(horizontal = settings.horizontalMarginDp.dp)
            PrompterAnchor.LEFT -> Modifier
                .fillMaxWidth(settings.sidePanelWidthFraction)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(start = settings.topOffsetDp.dp, end = 8.dp, top = 8.dp, bottom = 118.dp)
            PrompterAnchor.RIGHT -> Modifier
                .fillMaxWidth(settings.sidePanelWidthFraction)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(end = settings.topOffsetDp.dp, start = 8.dp, top = 8.dp, bottom = 118.dp)
            PrompterAnchor.CENTER -> Modifier
                .fillMaxWidth()
                .padding(horizontal = settings.horizontalMarginDp.dp)
                .padding(bottom = 84.dp)
        }

        Column(
            modifier = Modifier
                .align(cardAlignment)
                .then(anchorPaddingModifier),
            horizontalAlignment = when (settings.anchor) {
                PrompterAnchor.LEFT -> Alignment.Start
                PrompterAnchor.RIGHT -> Alignment.End
                else -> Alignment.CenterHorizontally
            }
        ) {
            // Subtle eye-line status pill right next to the active edge
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.Black.copy(alpha = 0.65f))
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                val dotColor = when {
                    isRecording -> StudioRecordRed
                    isRunning && voiceStatus.isSpeaking -> StudioLiveGreen
                    isRunning -> StudioAccent
                    else -> StudioTextMuted
                }
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Text(
                    text = when {
                        isRecording -> "REC ${formatDuration(recordSeconds)}"
                        voiceStatus.modeFallbackMessage != null && isRunning -> voiceStatus.modeFallbackMessage!!
                        isRunning && settings.scrollMode == ScrollMode.VOICE_MATCH ->
                            if (voiceStatus.isSpeaking) "Listening • Word Match" else "Ready — speak to scroll"
                        isRunning && settings.scrollMode == ScrollMode.VOICE_PACE ->
                            if (voiceStatus.isSpeaking) "Speaking • Scrolling" else "Paused — waiting for voice"
                        isRunning -> "Auto-Scroll • ${settings.wordsPerMinute} WPM"
                        else -> "${settings.anchor.shortLabel} • ${settings.scrollMode.shortLabel}"
                    },
                    color = StudioTextPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Spacer(Modifier.height(6.dp))

            // Reading viewport box
            val boxHeightModifier = if (isSideAnchor) {
                Modifier.weight(1f)
            } else {
                Modifier.fillMaxHeight(settings.topBottomHeightFraction)
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(boxHeightModifier)
                    .clip(RoundedCornerShape(18.dp))
                    .background(bgColor.copy(alpha = cardAlpha))
                    .graphicsLayer {
                        scaleX = if (settings.mirrorHorizontal) -1f else 1f
                    }
            ) {
                // Active focus highlight band near top of reading window
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                        .height((settings.fontSizeSp * settings.lineHeightMultiplier + 8f).dp)
                        .background(StudioAccent.copy(alpha = 0.13f))
                )

                // Scrollable script text
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Text(
                        text = annotatedScript,
                        color = StudioTextPrimary,
                        fontSize = settings.fontSizeSp.sp,
                        lineHeight = (settings.fontSizeSp * settings.lineHeightMultiplier).sp,
                        textAlign = resolvedTextAlign,
                        onTextLayout = { textLayoutResult = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                    // Bottom breathing room so final lines can scroll up to the reading band
                    Spacer(Modifier.height(300.dp))
                }

                // Bottom fade gradient so upcoming text melts gracefully away
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(52.dp)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    bgColor.copy(alpha = (cardAlpha + 0.15f).coerceAtMost(1f))
                                )
                            )
                        )
                )
            }

            // Tiny live voice energy bar beneath reading window
            if (isRunning && hasMicPermission && settings.scrollMode != ScrollMode.FIXED_SPEED) {
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.45f)
                        .height(4.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.White.copy(alpha = 0.18f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(micBarWidth.coerceIn(0.04f, 1f))
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (voiceStatus.isSpeaking) StudioLiveGreen else StudioAccent)
                    )
                }
            }
        }

        // 3. Countdown overlay
        AnimatedVisibility(
            visible = countdown > 0,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.72f),
                shape = CircleShape,
                modifier = Modifier.size(120.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "$countdown",
                        color = StudioAccent,
                        fontSize = 56.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // 4. Bottom control dock
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Quick mode switcher + anchor edge + rotate + live WPM speed controls right on screen
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                Surface(
                    color = StudioSurface.copy(alpha = 0.90f),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.clickable {
                        val entries = ScrollMode.entries
                        val next = entries[(entries.indexOf(settings.scrollMode) + 1) % entries.size]
                        onUpdateSettings(settings.copy(scrollMode = next))
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = null,
                            tint = StudioAccent,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = settings.scrollMode.shortLabel,
                            color = StudioTextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                // One-tap edge anchor switcher (Top / Left / Right / Bottom / Center)
                Surface(
                    color = StudioSurface.copy(alpha = 0.90f),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.clickable {
                        val entries = PrompterAnchor.entries
                        val next = entries[(entries.indexOf(settings.anchor) + 1) % entries.size]
                        onUpdateSettings(settings.copy(anchor = next))
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ViewSidebar,
                            contentDescription = "Script side",
                            tint = StudioAccent,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = settings.anchor.shortLabel,
                            color = StudioTextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                // One-tap orientation rotation switcher (Auto / 0° / 180° / 90° / 270°)
                Surface(
                    color = StudioSurface.copy(alpha = 0.90f),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.clickable {
                        val entries = ScreenRotationMode.entries
                        val next = entries[(entries.indexOf(settings.rotationMode) + 1) % entries.size]
                        onUpdateSettings(settings.copy(rotationMode = next))
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ScreenRotation,
                            contentDescription = "Rotate screen",
                            tint = StudioAccent,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = settings.rotationMode.label,
                            color = StudioTextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                if (settings.scrollMode != ScrollMode.VOICE_MATCH) {
                    Surface(
                        color = StudioSurface.copy(alpha = 0.90f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "−",
                                color = StudioTextPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clickable {
                                        onUpdateSettings(
                                            settings.copy(
                                                wordsPerMinute = (settings.wordsPerMinute - 15).coerceIn(60, 400)
                                            )
                                        )
                                    }
                                    .padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                            Text(
                                text = "${settings.wordsPerMinute} WPM",
                                color = StudioAccent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "+",
                                color = StudioTextPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clickable {
                                        onUpdateSettings(
                                            settings.copy(
                                                wordsPerMinute = (settings.wordsPerMinute + 15).coerceIn(60, 400)
                                            )
                                        )
                                    }
                                    .padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            // Main icon controls row
            Surface(
                color = StudioSurface.copy(alpha = 0.90f),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    // Edit script
                    IconButton(onClick = {
                        isRunning = false
                        onEditScript()
                    }) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit script",
                            tint = StudioTextPrimary
                        )
                    }

                    // Restart to top
                    IconButton(onClick = {
                        currentWordIndex = 0
                        scrollAccumulator = 0f
                        scope.launch { scrollState.animateScrollTo(0) }
                    }) {
                        Icon(
                            imageVector = Icons.Rounded.Replay,
                            contentDescription = "Restart script",
                            tint = StudioTextPrimary
                        )
                    }

                    // Play / Pause main button
                    Surface(
                        color = if (isRunning) StudioAccent.copy(alpha = 0.25f) else StudioAccent,
                        shape = CircleShape,
                        modifier = Modifier
                            .size(58.dp)
                            .clickable {
                                if (isRunning) {
                                    isRunning = false
                                } else {
                                    startWithOptionalCountdown()
                                }
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isRunning) "Pause" else "Start",
                                tint = if (isRunning) StudioAccent else Color(0xFF031525),
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }

                    // Video record button
                    if (settings.showCameraPreview && hasCameraPermission) {
                        Surface(
                            color = if (isRecording) StudioRecordRed.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f),
                            shape = CircleShape,
                            modifier = Modifier
                                .size(48.dp)
                                .clickable { toggleRecording() }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isRecording) Icons.Rounded.Stop else Icons.Rounded.FiberManualRecord,
                                    contentDescription = if (isRecording) "Stop recording" else "Record video",
                                    tint = StudioRecordRed,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                    }

                    // Quick mirror toggle
                    IconButton(onClick = {
                        onUpdateSettings(settings.copy(mirrorHorizontal = !settings.mirrorHorizontal))
                    }) {
                        Icon(
                            imageVector = Icons.Rounded.Flip,
                            contentDescription = "Mirror text",
                            tint = if (settings.mirrorHorizontal) StudioAccent else StudioTextPrimary
                        )
                    }

                    // Settings sheet
                    IconButton(onClick = { showSettings = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Settings",
                            tint = StudioTextPrimary
                        )
                    }
                }
            }
        }
    }

    if (showSettings) {
        SettingsSheet(
            settings = settings,
            onUpdate = onUpdateSettings,
            onDismiss = { showSettings = false }
        )
    }
}

@SuppressLint("MissingPermission")
private fun startVideoRecording(
    context: Context,
    videoCapture: VideoCapture<Recorder>,
    withAudio: Boolean,
    onStarted: (Recording) -> Unit,
    onFinished: (String) -> Unit
) {
    val name = "Prompter_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
    val contentValues = ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, name)
        put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/CameraPrompter")
        }
    }
    val outputOptions = MediaStoreOutputOptions.Builder(
        context.contentResolver,
        MediaStore.Video.Media.EXTERNAL_CONTENT_URI
    ).setContentValues(contentValues).build()

    val pending = videoCapture.output.prepareRecording(context, outputOptions).apply {
        if (withAudio) withAudioEnabled()
    }
    val recording = pending.start(ContextCompat.getMainExecutor(context)) { event ->
        when (event) {
            is VideoRecordEvent.Finalize -> {
                if (!event.hasError()) {
                    onFinished("Saved to Movies/CameraPrompter")
                } else {
                    onFinished("Recording stopped (code ${event.error})")
                }
            }
        }
    }
    onStarted(recording)
}

private fun formatDuration(seconds: Long): String {
    val m = seconds / 60
    val s = seconds % 60
    return String.format(Locale.US, "%02d:%02d", m, s)
}
