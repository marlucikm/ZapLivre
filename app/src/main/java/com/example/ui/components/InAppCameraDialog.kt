package com.example.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.LooksOne
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.example.media.MediaStorageHelper
import kotlinx.coroutines.delay
import java.io.File

@SuppressLint("MissingPermission")
@Composable
fun InAppCameraDialog(
    confirmPhotoLabel: String = "Enviar Foto",
    confirmVideoLabel: String = "Enviar Vídeo",
    confirmButtonLabel: String? = null,
    allowVideo: Boolean = true,
    initialVideoMode: Boolean = false,
    maxVideoSeconds: Int? = null,
    showCaptionField: Boolean = true,
    allowViewOnce: Boolean = false,
    onDismiss: () -> Unit,
    onMediaCaptured: (Uri, Boolean, String) -> Unit,
    onViewOnceCaptured: ((Uri, Boolean, String) -> Unit)? = null
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    var isVideoMode by remember { mutableStateOf(allowVideo && initialVideoMode) }
    var useFrontCamera by remember { mutableStateOf(false) }
    var flashEnabled by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }

    var isCapturingPhoto by remember { mutableStateOf(false) }
    var activeRecording by remember { mutableStateOf<Recording?>(null) }
    var isRecordingVideo by remember { mutableStateOf(false) }
    var recordingSeconds by remember { mutableIntStateOf(0) }

    var capturedUri by remember { mutableStateOf<Uri?>(null) }
    var capturedIsVideo by remember { mutableStateOf(false) }
    var caption by remember { mutableStateOf("") }
    var isViewOnce by remember { mutableStateOf(false) }

    var pendingSystemCamUri by remember { mutableStateOf<Uri?>(null) }
    var pendingSystemVidUri by remember { mutableStateOf<Uri?>(null) }

    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }

    val videoCapture = remember {
        val recorder = Recorder.Builder()
            .setQualitySelector(
                QualitySelector.from(
                    Quality.HD,
                    FallbackStrategy.lowerQualityOrHigherThan(Quality.SD)
                )
            )
            .build()
        VideoCapture.withOutput(recorder)
    }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
        onResult = { result ->
            hasCameraPermission = result[Manifest.permission.CAMERA] == true ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
            hasAudioPermission = result[Manifest.permission.RECORD_AUDIO] == true ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
            if (!hasCameraPermission) {
                cameraError = "Permissão de câmera negada. Ative para tirar fotos ou gravar vídeos."
            } else {
                cameraError = null
            }
        }
    )

    val systemCameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
        onResult = { success ->
            val uri = pendingSystemCamUri
            if (success && uri != null) {
                capturedUri = uri
                capturedIsVideo = false
            }
        }
    )

    val systemVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CaptureVideo(),
        onResult = { success ->
            val uri = pendingSystemVidUri
            if (success && uri != null) {
                capturedUri = uri
                capturedIsVideo = true
            }
        }
    )

    fun launchSystemCamera() {
        val (uri, _) = MediaStorageHelper.createTempCameraUri(context, "sys_cam", "jpg")
        pendingSystemCamUri = uri
        runCatching { systemCameraLauncher.launch(uri) }
            .onFailure { cameraError = "Nenhuma câmera disponível neste aparelho." }
    }

    fun launchSystemVideoRecorder() {
        val (uri, _) = MediaStorageHelper.createTempCameraUri(context, "sys_vid", "mp4")
        pendingSystemVidUri = uri
        runCatching { systemVideoLauncher.launch(uri) }
            .onFailure { cameraError = "Nenhum gravador de vídeo nativo disponível." }
    }

    fun stopVideoRecording() {
        activeRecording?.stop()
        activeRecording = null
        isRecordingVideo = false
    }

    fun startVideoRecording() {
        if (isRecordingVideo) return
        val (outUri, outFile: File) = MediaStorageHelper.createTempCameraUri(context, "zap_vid", "mp4")
        val outputOptions = FileOutputOptions.Builder(outFile).build()
        var pending = videoCapture.output.prepareRecording(context, outputOptions)
        if (hasAudioPermission) {
            pending = pending.withAudioEnabled()
        }
        recordingSeconds = 0
        isRecordingVideo = true
        activeRecording = pending.start(ContextCompat.getMainExecutor(context)) { event ->
            when (event) {
                is VideoRecordEvent.Finalize -> {
                    isRecordingVideo = false
                    activeRecording = null
                    if (!event.hasError()) {
                        capturedUri = event.outputResults.outputUri.takeIf { it != Uri.EMPTY } ?: outUri
                        capturedIsVideo = true
                    } else {
                        launchSystemVideoRecorder()
                    }
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        val needed = mutableListOf<String>()
        if (!hasCameraPermission) needed += Manifest.permission.CAMERA
        if (allowVideo && !hasAudioPermission) needed += Manifest.permission.RECORD_AUDIO
        if (needed.isNotEmpty()) {
            permLauncher.launch(needed.toTypedArray())
        }
    }

    LaunchedEffect(flashEnabled) {
        imageCapture.flashMode = if (flashEnabled) {
            ImageCapture.FLASH_MODE_ON
        } else {
            ImageCapture.FLASH_MODE_OFF
        }
    }

    LaunchedEffect(isRecordingVideo) {
        if (isRecordingVideo) {
            while (isRecordingVideo) {
                delay(1000L)
                recordingSeconds += 1
                if (maxVideoSeconds != null && recordingSeconds >= maxVideoSeconds) {
                    stopVideoRecording()
                    break
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { activeRecording?.stop() }
        }
    }

    Dialog(
        onDismissRequest = {
            stopVideoRecording()
            onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color.Black
        ) {
            val previewUri = capturedUri
            if (previewUri != null) {
                // Photo or Video Preview + Optional Caption
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding()
                ) {
                    if (capturedIsVideo) {
                        AndroidView(
                            factory = { ctx ->
                                VideoView(ctx).apply {
                                    setVideoURI(previewUri)
                                    setOnPreparedListener { mp ->
                                        mp.isLooping = true
                                        start()
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        AsyncImage(
                            model = previewUri,
                            contentDescription = "Foto capturada",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0x88000000))
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Fechar", tint = Color.White)
                        }
                        OutlinedButton(
                            onClick = { capturedUri = null },
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, tint = Color.White)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (capturedIsVideo) "Gravar Outro" else "Tirar Outra", color = Color.White)
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .background(Color(0xB3000000))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (showCaptionField) {
                            OutlinedTextField(
                                value = caption,
                                onValueChange = { caption = it },
                                placeholder = { Text("Adicione uma legenda...", color = Color.LightGray) },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedBorderColor = Color.White,
                                    unfocusedBorderColor = Color.Gray
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (allowViewOnce && onViewOnceCaptured != null) {
                            FilterChip(
                                selected = isViewOnce,
                                onClick = { isViewOnce = !isViewOnce },
                                label = {
                                    Text(
                                        if (isViewOnce) "1x Visualização Única ativada"
                                        else "Enviar em Visualização Única (1x)"
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        Icons.Filled.LooksOne,
                                        contentDescription = "Visualização única",
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = Color.White,
                                    selectedLeadingIconColor = Color.White,
                                    labelColor = Color.White,
                                    iconColor = Color.White
                                ),
                                modifier = Modifier.testTag("camera_view_once_chip")
                            )
                        }
                        Button(
                            onClick = {
                                if (isViewOnce && onViewOnceCaptured != null) {
                                    onViewOnceCaptured(previewUri, capturedIsVideo, caption.trim())
                                } else {
                                    onMediaCaptured(previewUri, capturedIsVideo, caption.trim())
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("camera_confirm_media_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                confirmButtonLabel
                                    ?: if (isViewOnce) "Enviar 1x Única"
                                    else if (capturedIsVideo) confirmVideoLabel
                                    else confirmPhotoLabel
                            )
                        }
                    }
                }
            } else {
                // Live CameraX Capture (Photo & Video modes)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding()
                ) {
                    if (hasCameraPermission && cameraError == null) {
                        val previewView = remember { PreviewView(context) }

                        DisposableEffect(useFrontCamera, isVideoMode) {
                            val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
                            val executor = ContextCompat.getMainExecutor(context)
                            cameraProviderFuture.addListener({
                                runCatching {
                                    val provider = cameraProviderFuture.get()
                                    val preview = Preview.Builder().build().also {
                                        it.surfaceProvider = previewView.surfaceProvider
                                    }
                                    val preferred = if (useFrontCamera) {
                                        CameraSelector.DEFAULT_FRONT_CAMERA
                                    } else {
                                        CameraSelector.DEFAULT_BACK_CAMERA
                                    }
                                    val fallback = if (useFrontCamera) {
                                        CameraSelector.DEFAULT_BACK_CAMERA
                                    } else {
                                        CameraSelector.DEFAULT_FRONT_CAMERA
                                    }
                                    val selector = when {
                                        provider.hasCamera(preferred) -> preferred
                                        provider.hasCamera(fallback) -> fallback
                                        else -> throw IllegalStateException("Nenhuma câmera detectada.")
                                    }
                                    provider.unbindAll()
                                    if (isVideoMode) {
                                        provider.bindToLifecycle(lifecycleOwner, selector, preview, videoCapture)
                                    } else {
                                        provider.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture)
                                    }
                                }.onFailure { err ->
                                    cameraError = err.message ?: "Não foi possível abrir a câmera interna."
                                }
                            }, executor)

                            onDispose {
                                runCatching {
                                    ProcessCameraProvider.getInstance(context).get().unbindAll()
                                }
                            }
                        }

                        AndroidView(
                            factory = { previewView },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                if (isVideoMode) Icons.Filled.Videocam else Icons.Filled.CameraAlt,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(56.dp)
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = cameraError ?: "Permita o acesso à câmera para tirar fotos ou gravar vídeos.",
                                color = Color.White,
                                style = MaterialTheme.typography.bodyLarge,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            if (!hasCameraPermission) {
                                Button(
                                    onClick = {
                                        val needed = if (allowVideo) {
                                            arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                                        } else {
                                            arrayOf(Manifest.permission.CAMERA)
                                        }
                                        permLauncher.launch(needed)
                                    }
                                ) {
                                    Text("Permitir Câmera")
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = ::launchSystemCamera) {
                                    Text("Tirar Foto Nativa", color = Color.White)
                                }
                                if (allowVideo) {
                                    OutlinedButton(onClick = ::launchSystemVideoRecorder) {
                                        Text("Gravar Vídeo Nativo", color = Color.White)
                                    }
                                }
                            }
                        }
                    }

                    // Top controls + Recording Timer
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                stopVideoRecording()
                                onDismiss()
                            },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0x88000000))
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Fechar câmera", tint = Color.White)
                        }

                        if (isRecordingVideo) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color(0xFFD32F2F)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Filled.FiberManualRecord,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    val timeStr = "%d:%02d".format(recordingSeconds / 60, recordingSeconds % 60)
                                    val limitStr = maxVideoSeconds?.let { " / %d:%02d".format(it / 60, it % 60) }.orEmpty()
                                    Text(
                                        text = "$timeStr$limitStr",
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!isVideoMode) {
                                IconButton(
                                    onClick = { flashEnabled = !flashEnabled },
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Color(0x88000000))
                                ) {
                                    Icon(
                                        if (flashEnabled) Icons.Filled.FlashOn else Icons.Filled.FlashOff,
                                        contentDescription = "Alternar flash",
                                        tint = if (flashEnabled) Color.Yellow else Color.White
                                    )
                                }
                            }
                            if (!isRecordingVideo) {
                                IconButton(
                                    onClick = { useFrontCamera = !useFrontCamera },
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Color(0x88000000))
                                ) {
                                    Icon(
                                        Icons.Filled.Cameraswitch,
                                        contentDescription = "Trocar câmera",
                                        tint = Color.White
                                    )
                                }
                            }
                        }
                    }

                    // Bottom Mode Switcher (Foto / Vídeo) + Shutter / Record Button
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .background(Color(0x99000000))
                            .padding(vertical = 14.dp, horizontal = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (allowVideo && !isRecordingVideo) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(bottom = 12.dp)
                            ) {
                                FilterChip(
                                    selected = !isVideoMode,
                                    onClick = { isVideoMode = false },
                                    label = { Text("Foto") },
                                    leadingIcon = { Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = Color.White,
                                        labelColor = Color.White
                                    ),
                                    modifier = Modifier.testTag("camera_mode_photo_chip")
                                )
                                FilterChip(
                                    selected = isVideoMode,
                                    onClick = { isVideoMode = true },
                                    label = { Text(if (maxVideoSeconds != null) "Vídeo (${maxVideoSeconds}s)" else "Vídeo") },
                                    leadingIcon = { Icon(Icons.Filled.Videocam, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = Color(0xFFD32F2F),
                                        selectedLabelColor = Color.White,
                                        labelColor = Color.White
                                    ),
                                    modifier = Modifier.testTag("camera_mode_video_chip")
                                )
                            }
                        }

                        if (hasCameraPermission && cameraError == null) {
                            if (!isVideoMode) {
                                // Photo shutter
                                Box(
                                    modifier = Modifier
                                        .size(74.dp)
                                        .clip(CircleShape)
                                        .border(4.dp, Color.White, CircleShape)
                                        .padding(6.dp)
                                        .clip(CircleShape)
                                        .background(if (isCapturingPhoto) Color.Gray else Color.White)
                                        .clickable(enabled = !isCapturingPhoto) {
                                            isCapturingPhoto = true
                                            val (outUri, outFile: File) = MediaStorageHelper.createTempCameraUri(
                                                context,
                                                "zap_photo",
                                                "jpg"
                                            )
                                            val outputOptions = ImageCapture.OutputFileOptions.Builder(outFile).build()
                                            imageCapture.takePicture(
                                                outputOptions,
                                                ContextCompat.getMainExecutor(context),
                                                object : ImageCapture.OnImageSavedCallback {
                                                    override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                                        isCapturingPhoto = false
                                                        capturedUri = outputFileResults.savedUri ?: outUri
                                                        capturedIsVideo = false
                                                    }

                                                    override fun onError(exception: ImageCaptureException) {
                                                        isCapturingPhoto = false
                                                        launchSystemCamera()
                                                    }
                                                }
                                            )
                                        }
                                        .testTag("camera_shutter_btn"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isCapturingPhoto) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(28.dp),
                                            color = Color.Black,
                                            strokeWidth = 3.dp
                                        )
                                    }
                                }
                            } else {
                                // Video record / stop button
                                Box(
                                    modifier = Modifier
                                        .size(74.dp)
                                        .clip(CircleShape)
                                        .border(4.dp, Color.White, CircleShape)
                                        .padding(8.dp)
                                        .clip(if (isRecordingVideo) RoundedCornerShape(10.dp) else CircleShape)
                                        .background(Color(0xFFE53935))
                                        .clickable {
                                            if (isRecordingVideo) stopVideoRecording() else startVideoRecording()
                                        }
                                        .testTag("camera_record_video_btn"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        if (isRecordingVideo) Icons.Filled.Stop else Icons.Filled.Videocam,
                                        contentDescription = if (isRecordingVideo) "Parar gravação" else "Gravar vídeo",
                                        tint = Color.White,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }

                            if (!isRecordingVideo) {
                                Spacer(modifier = Modifier.height(6.dp))
                                TextButton(
                                    onClick = {
                                        if (isVideoMode) launchSystemVideoRecorder() else launchSystemCamera()
                                    }
                                ) {
                                    Text(
                                        text = if (isVideoMode) "Ou usar gravador nativo do sistema" else "Ou usar câmera nativa do sistema",
                                        color = Color.LightGray
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
