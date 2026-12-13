package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.media.MediaPlayer
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.data.local.StickerEntity
import com.example.data.model.JsonListCodec
import com.example.data.model.MusicTrack
import com.example.ui.formatDurationSeconds
import com.example.ui.theme.LocalZapStrings
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LocationPickerDialog(
    onDismiss: () -> Unit,
    onSendLocation: (lat: Double, lon: Double, label: String, liveMinutes: Int?) -> Unit
) {
    val context = LocalContext.current
    var isLive by remember { mutableStateOf(false) }
    var selectedMinutes by remember { mutableStateOf(60) }
    var customLabel by remember { mutableStateOf("Minha localização atual") }
    var coords by remember { mutableStateOf(-26.9194 to -49.0661) }
    var statusNote by remember { mutableStateOf("Pronto para enviar localização.") }

    @SuppressLint("MissingPermission")
    fun fetchDeviceLocation() {
        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!hasFine && !hasCoarse) return

        val client = LocationServices.getFusedLocationProviderClient(context)
        client.lastLocation.addOnSuccessListener { loc ->
            if (loc != null) {
                coords = loc.latitude to loc.longitude
                statusNote = "GPS real: %.4f, %.4f".format(loc.latitude, loc.longitude)
            } else {
                val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
                val netLoc = runCatching { lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER) }.getOrNull()
                if (netLoc != null) {
                    coords = netLoc.latitude to netLoc.longitude
                    statusNote = "GPS: %.4f, %.4f".format(netLoc.latitude, netLoc.longitude)
                }
            }
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
        onResult = { grants ->
            if (grants.values.any { it }) {
                fetchDeviceLocation()
            } else {
                statusNote = "Permissão negada; usando localização padrão."
            }
        }
    )

    val liveDurations = listOf(
        60 to "1 hora",
        120 to "2 horas",
        300 to "5 horas",
        480 to "8 horas"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Enviar Localização") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        val hasPerm = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasPerm) {
                            fetchDeviceLocation()
                        } else {
                            permLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.MyLocation, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Obter GPS do Aparelho")
                }

                Text(statusNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                OutlinedTextField(
                    value = customLabel,
                    onValueChange = { customLabel = it },
                    label = { Text("Descrição / Local") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Localização em tempo real", style = MaterialTheme.typography.titleSmall)
                    Switch(checked = isLive, onCheckedChange = { isLive = it })
                }

                if (isLive) {
                    Text("Duração do compartilhamento:", style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        liveDurations.forEach { (mins, label) ->
                            FilterChip(
                                selected = selectedMinutes == mins,
                                onClick = { selectedMinutes = mins },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSendLocation(
                        coords.first,
                        coords.second,
                        customLabel.ifBlank { "Localização" },
                        if (isLive) selectedMinutes else null
                    )
                },
                modifier = Modifier.testTag("confirm_send_location")
            ) {
                Icon(Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (isLive) "Compartilhar ao Vivo" else "Enviar Fixa")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
fun CreatePollDialog(
    onDismiss: () -> Unit,
    onCreatePoll: (question: String, options: List<String>, allowMultiple: Boolean) -> Unit
) {
    var question by remember { mutableStateOf("") }
    val options = remember { mutableStateListOf("", "") }
    var allowMultiple by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Criar Enquete") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = question,
                    onValueChange = { question = it },
                    label = { Text("Pergunta") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                options.forEachIndexed { idx, value ->
                    OutlinedTextField(
                        value = value,
                        onValueChange = { options[idx] = it },
                        label = { Text("Opção ${idx + 1}") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (options.size < 5) {
                    TextButton(onClick = { options.add("") }) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Adicionar opção")
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Permitir várias respostas", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = allowMultiple, onCheckedChange = { allowMultiple = it })
                }
            }
        },
        confirmButton = {
            val validOptions = options.map { it.trim() }.filter { it.isNotEmpty() }
            Button(
                onClick = { onCreatePoll(question, validOptions, allowMultiple) },
                enabled = question.isNotBlank() && validOptions.size >= 2,
                modifier = Modifier.testTag("confirm_send_poll")
            ) {
                Text("Enviar Enquete")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StickerPickerSheet(
    stickers: List<StickerEntity>,
    myPhone: String = "",
    onDismiss: () -> Unit,
    onSelectSticker: (StickerEntity) -> Unit,
    onToggleFavoriteSticker: (String) -> Unit = {},
    onOpenStickerStudio: () -> Unit
) {
    val strings = LocalZapStrings.current
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = All, 1 = Favorites
    val favoriteStickers = remember(stickers, myPhone) {
        stickers.filter { myPhone in JsonListCodec.decodeStrings(it.favoritedByJson) }
    }
    val visibleStickers = if (selectedTab == 1) favoriteStickers else stickers

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(strings.stickersTitle, style = MaterialTheme.typography.titleLarge)
                Button(
                    onClick = onOpenStickerStudio,
                    modifier = Modifier.testTag("open_sticker_studio_btn")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Criar Figurinha")
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    label = { Text("${strings.stickersAllTab} (${stickers.size})") },
                    modifier = Modifier.testTag("stickers_tab_all")
                )
                FilterChip(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    leadingIcon = { Icon(Icons.Filled.Star, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("${strings.stickersFavoritesTab} (${favoriteStickers.size})") },
                    modifier = Modifier.testTag("stickers_tab_favorites")
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (visibleStickers.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (selectedTab == 1) {
                            "Nenhuma figurinha favoritada ainda. Toque em uma figurinha ou na estrela para salvar aqui!"
                        } else {
                            "Nenhuma figurinha ainda. Toque em 'Criar Figurinha' para fazer com foto, música ou vídeo até 20s!"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                ) {
                    items(visibleStickers, key = { it.stickerId }) { stk ->
                        val isFav = myPhone in JsonListCodec.decodeStrings(stk.favoritedByJson)
                        Box(
                            modifier = Modifier
                                .size(96.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { onSelectSticker(stk) },
                            contentAlignment = Alignment.Center
                        ) {
                            AsyncImage(
                                model = stk.mediaUri,
                                contentDescription = stk.overlayText.ifBlank { "Figurinha" },
                                modifier = Modifier.matchParentSize(),
                                contentScale = ContentScale.Crop
                            )
                            IconButton(
                                onClick = { onToggleFavoriteSticker(stk.stickerId) },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(3.dp)
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.55f))
                            ) {
                                Icon(
                                    imageVector = if (isFav) Icons.Filled.Star else Icons.Filled.StarBorder,
                                    contentDescription = if (isFav) strings.removeFromFavorites else strings.addToFavorites,
                                    tint = if (isFav) Color(0xFFFFD54F) else Color.White,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                            if (stk.isVideo || !stk.audioUri.isNullOrBlank()) {
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(4.dp)
                                        .background(
                                            MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                            RoundedCornerShape(6.dp)
                                        )
                                        .padding(horizontal = 4.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (stk.isVideo) {
                                        Text("${stk.durationMs / 1000}s", style = MaterialTheme.typography.labelSmall)
                                    }
                                    if (stk.hasAudio || !stk.audioUri.isNullOrBlank()) {
                                        if (stk.isVideo) Spacer(modifier = Modifier.width(2.dp))
                                        Icon(
                                            if (!stk.audioUri.isNullOrBlank()) Icons.Filled.MusicNote else Icons.Filled.VolumeUp,
                                            contentDescription = null,
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
fun AudioTrimmerSection(
    title: String,
    subtitle: String? = null,
    artworkUrl: String? = null,
    audioSourceUrl: String?,
    totalDurationMs: Long,
    startMs: Long,
    endMs: Long,
    onRangeChange: (Long, Long) -> Unit,
    onRemove: () -> Unit
) {
    val context = LocalContext.current
    val effectiveTotalMs = totalDurationMs.coerceAtLeast(5_000L)
    val clampedStart = startMs.coerceIn(0L, (effectiveTotalMs - 1000L).coerceAtLeast(0L))
    val clampedEnd = endMs.coerceIn((clampedStart + 1000L).coerceAtMost(effectiveTotalMs), effectiveTotalMs)
    var isPreviewing by remember { mutableStateOf(false) }

    LaunchedEffect(isPreviewing, audioSourceUrl, clampedStart, clampedEnd) {
        if (!isPreviewing || audioSourceUrl.isNullOrBlank()) return@LaunchedEffect
        val mp = MediaPlayer()
        try {
            if (audioSourceUrl.startsWith("http")) {
                mp.setDataSource(audioSourceUrl)
            } else {
                mp.setDataSource(context, Uri.parse(audioSourceUrl))
            }
            val prepared = kotlinx.coroutines.CompletableDeferred<Unit>()
            mp.setOnPreparedListener {
                if (clampedStart > 0) runCatching { it.seekTo(clampedStart.toInt()) }
                it.start()
                prepared.complete(Unit)
            }
            mp.setOnCompletionListener { isPreviewing = false }
            mp.setOnErrorListener { _, _, _ ->
                isPreviewing = false
                prepared.complete(Unit)
                true
            }
            mp.prepareAsync()
            prepared.await()
            while (isPreviewing) {
                delay(200L)
                if (mp.isPlaying && mp.currentPosition >= clampedEnd.toInt()) {
                    runCatching { mp.seekTo(clampedStart.toInt()) }
                }
            }
        } catch (_: Exception) {
            isPreviewing = false
        } finally {
            runCatching {
                if (mp.isPlaying) mp.stop()
                mp.release()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (!artworkUrl.isNullOrBlank()) {
                AsyncImage(
                    model = artworkUrl,
                    contentDescription = title,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(6.dp))
                )
                Spacer(modifier = Modifier.width(8.dp))
            } else {
                Icon(Icons.Filled.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(6.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (!subtitle.isNullOrBlank()) {
                    Text(subtitle, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (!audioSourceUrl.isNullOrBlank()) {
                IconButton(onClick = { isPreviewing = !isPreviewing }, modifier = Modifier.size(32.dp)) {
                    Icon(
                        if (isPreviewing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = "Testar trecho",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            IconButton(
                onClick = {
                    isPreviewing = false
                    onRemove()
                },
                modifier = Modifier.size(32.dp)
            ) {
                Icon(Icons.Filled.Close, contentDescription = "Remover som")
            }
        }

        Text(
            text = "Recorte: ${formatDurationSeconds(clampedStart)} até ${formatDurationSeconds(clampedEnd)}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold
        )
        RangeSlider(
            value = (clampedStart / 1000f)..(clampedEnd / 1000f),
            onValueChange = { range ->
                val newStart = (range.start * 1000L).toLong().coerceAtLeast(0L)
                val newEnd = (range.endInclusive * 1000L).toLong().coerceAtLeast(newStart + 1000L)
                onRangeChange(newStart, newEnd.coerceAtMost(effectiveTotalMs))
            },
            valueRange = 0f..(effectiveTotalMs / 1000f).coerceAtLeast(5f),
            modifier = Modifier.testTag("audio_trim_slider")
        )
    }
}

@Composable
fun GlobalMusicPickerDialog(
    results: List<MusicTrack>,
    isSearching: Boolean,
    error: String?,
    onSearch: (String) -> Unit,
    onSelectTrack: (MusicTrack) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var previewingTrackId by remember { mutableStateOf<String?>(null) }
    val previewPlayer = remember { MediaPlayer() }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { previewPlayer.stop(); previewPlayer.release() }
        }
    }

    fun togglePreview(track: MusicTrack) {
        val url = track.previewUrl ?: return
        if (previewingTrackId == track.trackId) {
            runCatching { previewPlayer.stop(); previewPlayer.reset() }
            previewingTrackId = null
        } else {
            runCatching {
                previewPlayer.reset()
                previewPlayer.setDataSource(url)
                previewPlayer.setOnPreparedListener { it.start() }
                previewPlayer.setOnCompletionListener { previewingTrackId = null }
                previewPlayer.prepareAsync()
                previewingTrackId = track.trackId
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Buscar Qualquer Música Lançada") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = { Text("Música ou artista (ex: Anitta, Coldplay...)") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("music_search_input")
                    )
                    IconButton(
                        onClick = { onSearch(query) },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                            .testTag("music_search_btn")
                    ) {
                        Icon(Icons.Filled.Search, contentDescription = "Buscar música", tint = Color.White)
                    }
                }

                if (isSearching) {
                    Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else if (error != null) {
                    Text(error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(270.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(results, key = { it.trackId }) { track ->
                        val isPlaying = previewingTrackId == track.trackId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                                .clickable { onSelectTrack(track) }
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (track.artworkUrl != null) {
                                AsyncImage(
                                    model = track.artworkUrl,
                                    contentDescription = track.title,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(8.dp)),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Filled.MusicNote, contentDescription = null)
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(track.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(track.artist, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (track.previewUrl != null) {
                                IconButton(onClick = { togglePreview(track) }) {
                                    Icon(
                                        if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                        contentDescription = "Ouvir prévia",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Fechar") }
        }
    )
}
