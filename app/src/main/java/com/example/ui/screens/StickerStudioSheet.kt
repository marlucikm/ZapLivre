package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.MusicTrack
import com.example.media.MediaStorageHelper
import com.example.media.StrokePath
import com.example.ui.components.InAppCameraDialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StickerStudioSheet(
    musicResults: List<MusicTrack> = emptyList(),
    isSearchingMusic: Boolean = false,
    musicSearchError: String? = null,
    onSearchMusic: (String) -> Unit = {},
    onDismiss: () -> Unit,
    onSaveImageSticker: (Uri?, String, Int, List<StrokePath>, MusicTrack?, Uri?, Long, Long, () -> Unit) -> Unit,
    onSaveVideoSticker: (Uri, String, Boolean, MusicTrack?, Uri?, Long, Long, () -> Unit) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var isVideoMode by remember { mutableStateOf(false) }
    var pickedPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var pickedVideoUri by remember { mutableStateOf<Uri?>(null) }
    var videoDurationMs by remember { mutableStateOf(0L) }
    var withAudio by remember { mutableStateOf(true) }
    var overlayText by remember { mutableStateOf("") }
    var showStickerCamera by remember { mutableStateOf(false) }
    var stickerCameraVideo by remember { mutableStateOf(false) }

    var selectedMusic by remember { mutableStateOf<MusicTrack?>(null) }
    var localAudioUri by remember { mutableStateOf<Uri?>(null) }
    var localAudioDurationMs by remember { mutableLongStateOf(30_000L) }
    var audioStartMs by remember { mutableLongStateOf(0L) }
    var audioEndMs by remember { mutableLongStateOf(30_000L) }
    var showMusicPicker by remember { mutableStateOf(false) }

    val audioFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            if (uri != null) {
                selectedMusic = null
                localAudioUri = uri
                val dur = MediaStorageHelper.getAudioDurationMs(context, uri).coerceAtLeast(5_000L)
                localAudioDurationMs = dur
                audioStartMs = 0L
                audioEndMs = dur.coerceAtMost(30_000L)
            }
        }
    )

    val palette = listOf(
        Color.White,
        Color(0xFF00C48C),
        Color(0xFFFFD54F),
        Color(0xFFFF5252),
        Color(0xFF40C4FF),
        Color.Black
    )
    var selectedColorIdx by remember { mutableIntStateOf(0) }
    val strokes = remember { mutableStateListOf<StrokePath>() }
    var activePoints by remember { mutableStateOf<List<Pair<Float, Float>>>(emptyList()) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                isVideoMode = false
                pickedPhotoUri = uri
            }
        }
    )

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                isVideoMode = true
                pickedVideoUri = uri
                videoDurationMs = MediaStorageHelper.getVideoDurationMs(context, uri)
            }
        }
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Estúdio de Figurinhas",
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = "Crie figurinhas com foto, texto, desenho ou vídeo de até 20s (com ou sem áudio).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilterChip(
                    selected = !isVideoMode,
                    onClick = { isVideoMode = false },
                    label = { Text("Foto / Desenho") },
                    leadingIcon = { Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
                FilterChip(
                    selected = isVideoMode,
                    onClick = { isVideoMode = true },
                    label = { Text("Vídeo (até 20s)") },
                    leadingIcon = { Icon(Icons.Filled.VideoLibrary, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (!isVideoMode) {
                // Interactive Sticker Canvas (Photo + Freehand Draw + Text Overlay)
                Box(
                    modifier = Modifier
                        .size(230.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color(0xFF0A5C47))
                        .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(24.dp))
                ) {
                    if (pickedPhotoUri != null) {
                        AsyncImage(
                            model = pickedPhotoUri,
                            contentDescription = "Foto da figurinha",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    }

                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(selectedColorIdx) {
                                detectDragGestures(
                                    onDragStart = { offset ->
                                        activePoints = listOf((offset.x / size.width) to (offset.y / size.height))
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        val nx = (change.position.x / size.width).coerceIn(0f, 1f)
                                        val ny = (change.position.y / size.height).coerceIn(0f, 1f)
                                        activePoints = activePoints + (nx to ny)
                                    },
                                    onDragEnd = {
                                        if (activePoints.size >= 2) {
                                            strokes.add(
                                                StrokePath(
                                                    points = activePoints,
                                                    colorInt = palette[selectedColorIdx].toArgb(),
                                                    strokeWidth = 10f
                                                )
                                            )
                                        }
                                        activePoints = emptyList()
                                    }
                                )
                            }
                    ) {
                        val all = strokes + if (activePoints.size >= 2) {
                            listOf(StrokePath(activePoints, palette[selectedColorIdx].toArgb(), 10f))
                        } else emptyList()

                        all.forEach { stroke ->
                            val path = Path()
                            stroke.points.forEachIndexed { idx, (nx, ny) ->
                                val pt = Offset(nx * size.width, ny * size.height)
                                if (idx == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
                            }
                            drawPath(
                                path = path,
                                color = Color(stroke.colorInt),
                                style = Stroke(width = 8f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }
                    }

                    if (overlayText.isNotBlank()) {
                        Text(
                            text = overlayText,
                            color = palette[selectedColorIdx],
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(12.dp)
                                .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.Brush, contentDescription = null, modifier = Modifier.size(18.dp))
                    palette.forEachIndexed { idx, col ->
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(col)
                                .border(
                                    width = if (selectedColorIdx == idx) 3.dp else 1.dp,
                                    color = if (selectedColorIdx == idx) MaterialTheme.colorScheme.primary else Color.Gray,
                                    shape = CircleShape
                                )
                                .clickable { selectedColorIdx = idx }
                        )
                    }
                    IconButton(onClick = { strokes.clear() }) {
                        Icon(Icons.Filled.DeleteSweep, contentDescription = "Limpar rabiscos")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            imagePicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (pickedPhotoUri == null) "Galeria" else "Trocar Foto")
                    }
                    OutlinedButton(
                        onClick = {
                            stickerCameraVideo = false
                            showStickerCamera = true
                        },
                        modifier = Modifier.weight(1f).testTag("sticker_take_photo_btn")
                    ) {
                        Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Tirar Foto")
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            videoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.VideoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (pickedVideoUri == null) "Galeria (20s)" else "Trocar Vídeo")
                    }
                    OutlinedButton(
                        onClick = {
                            stickerCameraVideo = true
                            showStickerCamera = true
                        },
                        modifier = Modifier.weight(1f).testTag("sticker_record_video_btn")
                    ) {
                        Icon(Icons.Filled.Videocam, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Gravar Vídeo")
                    }
                }

                if (pickedVideoUri != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    val secs = videoDurationMs / 1000.0
                    val tooLong = videoDurationMs > 20_000L
                    Text(
                        text = if (tooLong) {
                            "Vídeo muito longo (%.1fs). Escolha um vídeo de até 20 segundos.".format(secs)
                        } else {
                            "Duração do vídeo: %.1fs (OK)".format(secs)
                        },
                        color = if (tooLong) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (withAudio) Icons.Filled.VolumeUp else Icons.Filled.VolumeOff,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (withAudio) "Figurinha COM áudio" else "Figurinha SEM áudio")
                    }
                    Switch(checked = withAudio, onCheckedChange = { withAudio = it })
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Audio / Global Music Attachment for BOTH Photo and Video stickers!
            Text(
                text = "Som na figurinha (começa mutada na conversa):",
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { showMusicPicker = true },
                    modifier = Modifier.weight(1f).testTag("sticker_add_music_btn")
                ) {
                    Icon(Icons.Filled.MusicNote, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Música do Mundo")
                }
                OutlinedButton(
                    onClick = { audioFilePicker.launch(arrayOf("audio/*")) },
                    modifier = Modifier.weight(1f).testTag("sticker_add_local_audio_btn")
                ) {
                    Icon(Icons.Filled.AudioFile, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Áudio do Celular")
                }
            }

            if (selectedMusic != null) {
                Spacer(modifier = Modifier.height(8.dp))
                AudioTrimmerSection(
                    title = selectedMusic!!.title,
                    subtitle = selectedMusic!!.artist,
                    artworkUrl = selectedMusic!!.artworkUrl,
                    audioSourceUrl = selectedMusic!!.previewUrl,
                    totalDurationMs = 30_000L,
                    startMs = audioStartMs,
                    endMs = audioEndMs,
                    onRangeChange = { s, e -> audioStartMs = s; audioEndMs = e },
                    onRemove = {
                        selectedMusic = null
                        audioStartMs = 0L
                        audioEndMs = 30_000L
                    }
                )
            } else if (localAudioUri != null) {
                Spacer(modifier = Modifier.height(8.dp))
                AudioTrimmerSection(
                    title = "Áudio do celular selecionado",
                    audioSourceUrl = localAudioUri.toString(),
                    totalDurationMs = localAudioDurationMs,
                    startMs = audioStartMs,
                    endMs = audioEndMs,
                    onRangeChange = { s, e -> audioStartMs = s; audioEndMs = e },
                    onRemove = {
                        localAudioUri = null
                        audioStartMs = 0L
                        audioEndMs = 30_000L
                    }
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = overlayText,
                onValueChange = { overlayText = it.take(40) },
                label = { Text("Texto escrito na figurinha (opcional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = {
                    if (!isVideoMode) {
                        onSaveImageSticker(
                            pickedPhotoUri,
                            overlayText,
                            palette[selectedColorIdx].toArgb(),
                            strokes.toList(),
                            selectedMusic,
                            localAudioUri,
                            audioStartMs,
                            audioEndMs
                        ) { onDismiss() }
                    } else if (pickedVideoUri != null) {
                        onSaveVideoSticker(
                            pickedVideoUri!!,
                            overlayText,
                            withAudio,
                            selectedMusic,
                            localAudioUri,
                            audioStartMs,
                            audioEndMs
                        ) { onDismiss() }
                    }
                },
                enabled = !isVideoMode || (pickedVideoUri != null && videoDurationMs <= 20_000L),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_sticker_button")
            ) {
                Icon(Icons.Filled.Check, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Salvar Figurinha")
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showMusicPicker) {
        GlobalMusicPickerDialog(
            results = musicResults,
            isSearching = isSearchingMusic,
            error = musicSearchError,
            onSearch = onSearchMusic,
            onSelectTrack = { track ->
                localAudioUri = null
                selectedMusic = track
                audioStartMs = 0L
                audioEndMs = 30_000L
                showMusicPicker = false
            },
            onDismiss = { showMusicPicker = false }
        )
    }

    if (showStickerCamera) {
        InAppCameraDialog(
            confirmButtonLabel = "Usar na Figurinha",
            allowVideo = stickerCameraVideo,
            initialVideoMode = stickerCameraVideo,
            maxVideoSeconds = if (stickerCameraVideo) 20 else null,
            showCaptionField = false,
            onDismiss = { showStickerCamera = false },
            onMediaCaptured = { uri, isVid, _ ->
                showStickerCamera = false
                if (isVid) {
                    isVideoMode = true
                    pickedVideoUri = uri
                    videoDurationMs = MediaStorageHelper.getVideoDurationMs(context, uri)
                } else {
                    isVideoMode = false
                    pickedPhotoUri = uri
                }
            }
        )
    }
}
