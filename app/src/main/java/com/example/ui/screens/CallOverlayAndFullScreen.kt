package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BluetoothAudio
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.ScreenShare
import androidx.compose.material.icons.filled.StopScreenShare
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.calls.ActiveCallState
import com.example.calls.AudioRoute
import com.example.calls.CallCoordinator
import com.example.calls.CallPhase
import com.example.ui.components.UserAvatar
import com.example.ui.formatDurationSeconds
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.LiveGreen
import com.example.ui.theme.MintElectric
import com.example.ui.theme.ObsidianCanvas
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun ActiveCallFullScreen(
    callState: ActiveCallState,
    onRequestScreenShare: () -> Unit,
    onStopScreenShare: () -> Unit,
    onMinimize: () -> Unit
) {
    BackHandler { onMinimize() }

    val context = LocalContext.current
    var elapsedMs by remember { mutableLongStateOf(0L) }
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }

    val camPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            hasCameraPermission = granted
            if (granted && !callState.isVideo) {
                CallCoordinator.toggleVideo()
            }
        }
    )

    LaunchedEffect(callState.phase, callState.connectedAtMillis) {
        while (callState.isActiveOrRinging) {
            val base = if (callState.connectedAtMillis > 0L) callState.connectedAtMillis else callState.startedAtMillis
            elapsedMs = (System.currentTimeMillis() - base).coerceAtLeast(0L)
            delay(500L)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(EmeraldDeep, ObsidianCanvas))
            )
            .safeDrawingPadding()
    ) {
        // Peer Feed (Video or Profile Photo when Voice!)
        if (callState.isVideo || callState.isPeerCameraOn) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 140.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    UserAvatar(
                        avatarUri = callState.peerAvatarUri,
                        name = callState.peerName,
                        size = 136.dp
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = callState.peerName.ifBlank { callState.peerNumber },
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White
                    )
                    Text(
                        text = if (callState.phase == CallPhase.RINGING_OUTGOING) "Chamando..."
                        else formatDurationSeconds(elapsedMs),
                        style = MaterialTheme.typography.titleMedium,
                        color = MintElectric
                    )
                    if (callState.isScreenSharing) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            color = LiveGreen.copy(alpha = 0.25f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = "Você está compartilhando sua tela",
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                // Local CameraX PiP Preview in corner when camera is ON!
                if (callState.isVideo && hasCameraPermission) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 64.dp, end = 16.dp)
                            .size(width = 110.dp, height = 154.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .border(2.dp, MintElectric, RoundedCornerShape(16.dp))
                    ) {
                        LocalCameraPreview(modifier = Modifier.fillMaxSize())
                    }
                }
            }
        } else {
            // Voice call: prominently shows contact profile photo!
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(top = 84.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                UserAvatar(
                    avatarUri = callState.peerAvatarUri,
                    name = callState.peerName,
                    size = 148.dp,
                    modifier = Modifier.border(3.dp, MintElectric.copy(alpha = 0.7f), CircleShape)
                )
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = callState.peerName.ifBlank { callState.peerNumber },
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = when {
                        callState.phase == CallPhase.RINGING_OUTGOING -> "Chamando..."
                        callState.isScreenSharing -> "Compartilhando tela • ${formatDurationSeconds(elapsedMs)}"
                        else -> formatDurationSeconds(elapsedMs)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = MintElectric
                )
            }
        }

        // Top Minimize button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onMinimize,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .testTag("minimize_call_btn")
            ) {
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Minimizar chamada", tint = Color.White)
            }
            if (callState.isMuted) {
                Surface(color = CoralAlert.copy(alpha = 0.85f), shape = RoundedCornerShape(12.dp)) {
                    Text(
                        "Microfone silenciado",
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // Bottom Controls Dock
        Surface(
            color = Color(0xCC111B21),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    CallControlTile(
                        icon = if (callState.isMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                        label = if (callState.isMuted) "Sem som" else "Mudo",
                        active = callState.isMuted,
                        onClick = { CallCoordinator.toggleMute() }
                    )
                    CallControlTile(
                        icon = if (callState.isVideo) Icons.Filled.Videocam else Icons.Filled.VideocamOff,
                        label = if (callState.isVideo) "Câm ON" else "Vídeo",
                        active = callState.isVideo,
                        onClick = {
                            if (!callState.isVideo && !hasCameraPermission) {
                                camPermLauncher.launch(Manifest.permission.CAMERA)
                            } else {
                                CallCoordinator.toggleVideo()
                            }
                        }
                    )
                    CallControlTile(
                        icon = Icons.Filled.VolumeUp,
                        label = "Viva-voz",
                        active = callState.audioRoute == AudioRoute.SPEAKER,
                        onClick = {
                            val next = if (callState.audioRoute == AudioRoute.SPEAKER) AudioRoute.EARPIECE else AudioRoute.SPEAKER
                            CallCoordinator.setAudioRoute(next)
                        }
                    )
                    CallControlTile(
                        icon = if (callState.audioRoute == AudioRoute.BLUETOOTH) Icons.Filled.BluetoothAudio else Icons.Filled.Hearing,
                        label = "Fone",
                        active = callState.audioRoute == AudioRoute.BLUETOOTH,
                        onClick = {
                            val next = if (callState.audioRoute == AudioRoute.BLUETOOTH) AudioRoute.EARPIECE else AudioRoute.BLUETOOTH
                            CallCoordinator.setAudioRoute(next)
                        }
                    )
                    CallControlTile(
                        icon = if (callState.isScreenSharing) Icons.Filled.StopScreenShare else Icons.Filled.ScreenShare,
                        label = if (callState.isScreenSharing) "Parar Tela" else "Tela",
                        active = callState.isScreenSharing,
                        onClick = {
                            if (callState.isScreenSharing) onStopScreenShare() else onRequestScreenShare()
                        }
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                FilledIconButton(
                    onClick = { CallCoordinator.hangUp() },
                    modifier = Modifier
                        .size(64.dp)
                        .testTag("hang_up_call_btn"),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = CoralAlert,
                        contentColor = Color.White
                    )
                ) {
                    Icon(Icons.Filled.CallEnd, contentDescription = "Desligar", modifier = Modifier.size(30.dp))
                }
            }
        }
    }
}

@Composable
private fun CallControlTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(50.dp)
                .clip(CircleShape)
                .background(if (active) MintElectric else Color.White.copy(alpha = 0.14f))
        ) {
            Icon(
                icon,
                contentDescription = label,
                tint = if (active) Color(0xFF002116) else Color.White
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(label, color = Color.White, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
fun LocalCameraPreview(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    AndroidView(
        factory = { ctx ->
            val previewView = PreviewView(ctx)
            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
            cameraProviderFuture.addListener({
                runCatching {
                    val provider = cameraProviderFuture.get()
                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                    val selector = CameraSelector.DEFAULT_FRONT_CAMERA
                    provider.unbindAll()
                    provider.bindToLifecycle(lifecycleOwner, selector, preview)
                }
            }, ContextCompat.getMainExecutor(ctx))
            previewView
        },
        modifier = modifier
    )
}

/**
 * Draggable in-app floating call window showing BOTH peer feed and self camera/audio feed.
 * Tapping the window reveals Mute, Camera, Expand, and Hang Up controls.
 */
@Composable
fun InAppFloatingCallWidget(
    callState: ActiveCallState,
    onExpand: () -> Unit,
    onDismissToBannerOnly: () -> Unit
) {
    val context = LocalContext.current
    val hasCam = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    var offsetX by remember { mutableFloatStateOf(24f) }
    var offsetY by remember { mutableFloatStateOf(160f) }
    var showControls by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color(0xEE111B21),
        shadowElevation = 10.dp,
        modifier = Modifier
            .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
            .border(1.5.dp, MintElectric, RoundedCornerShape(20.dp))
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    offsetX += dragAmount.x
                    offsetY += dragAmount.y
                }
            }
            .clickable { showControls = !showControls }
            .padding(10.dp)
            .testTag("in_app_floating_call")
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                // Peer Feed
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(74.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF1F2C34))
                        .padding(6.dp)
                ) {
                    UserAvatar(callState.peerAvatarUri, callState.peerName, size = 38.dp)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = callState.peerName.take(9),
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1
                    )
                }
                // Local Feed (camera or voice indicator)
                Box(
                    modifier = Modifier
                        .size(width = 64.dp, height = 68.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (callState.isVideo) Color(0xFF0A5C47) else Color(0xFF24343D)),
                    contentAlignment = Alignment.Center
                ) {
                    if (callState.isVideo && hasCam) {
                        LocalCameraPreview(modifier = Modifier.fillMaxSize())
                    } else {
                        Text(
                            text = if (callState.isVideo) "Você\nCâm" else "Você\nVoz",
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }

            AnimatedVisibility(visible = showControls) {
                Row(
                    modifier = Modifier.padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(onClick = { CallCoordinator.toggleMute() }, modifier = Modifier.size(34.dp)) {
                        Icon(
                            if (callState.isMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                            contentDescription = "Silenciar",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = { CallCoordinator.toggleVideo() }, modifier = Modifier.size(34.dp)) {
                        Icon(
                            if (callState.isVideo) Icons.Filled.Videocam else Icons.Filled.VideocamOff,
                            contentDescription = "Câmera",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onExpand, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Filled.OpenInFull, contentDescription = "Expandir", tint = MintElectric, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDismissToBannerOnly, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = "Ocultar janela", tint = Color.Gray, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { CallCoordinator.hangUp() }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Filled.CallEnd, contentDescription = "Desligar", tint = CoralAlert, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

/**
 * Compact non-intrusive incoming call banner when user is actively inside the app (e.g. gaming/chatting).
 */
@Composable
fun InAppIncomingCallBanner(callState: ActiveCallState) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color(0xF5111B21),
        shadowElevation = 12.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .border(1.5.dp, MintElectric, RoundedCornerShape(20.dp))
            .testTag("in_app_incoming_banner")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            UserAvatar(callState.peerAvatarUri, callState.peerName, size = 40.dp)
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = callState.peerName.ifBlank { callState.peerNumber },
                    color = Color.White,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (callState.isVideo) "Chamada de vídeo" else "Chamada de voz",
                    color = MintElectric,
                    style = MaterialTheme.typography.labelSmall
                )
            }
            Button(
                onClick = { CallCoordinator.declineIncomingCall() },
                colors = ButtonDefaults.buttonColors(containerColor = CoralAlert),
                shape = CircleShape
            ) {
                Icon(Icons.Filled.CallEnd, contentDescription = "Recusar", modifier = Modifier.size(18.dp))
            }
            Spacer(modifier = Modifier.width(6.dp))
            Button(
                onClick = { CallCoordinator.acceptIncomingCall() },
                colors = ButtonDefaults.buttonColors(containerColor = LiveGreen, contentColor = Color(0xFF002116)),
                shape = CircleShape
            ) {
                Icon(
                    if (callState.isVideo) Icons.Filled.Videocam else Icons.Filled.Call,
                    contentDescription = "Atender",
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
