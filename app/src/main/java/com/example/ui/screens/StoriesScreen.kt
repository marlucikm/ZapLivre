package com.example.ui.screens

import android.media.MediaPlayer
import android.net.Uri
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.local.StoryEntity
import com.example.data.local.UserAccountEntity
import com.example.data.model.JsonListCodec
import com.example.data.model.MusicTrack
import com.example.data.model.StoryAudienceMode
import com.example.ui.components.InAppCameraDialog
import com.example.ui.components.UserAvatar
import com.example.ui.formatFixedTime
import com.example.ui.theme.LiveGreen
import com.example.ui.theme.LocalAppTimeZone
import com.example.ui.theme.LocalZapStrings
import com.example.ui.theme.MintElectric
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoriesScreen(
    myPhone: String,
    knownContacts: List<UserAccountEntity>,
    stories: List<StoryEntity>,
    musicResults: List<MusicTrack>,
    isSearchingMusic: Boolean,
    musicSearchError: String?,
    onSearchMusic: (String) -> Unit,
    resolveName: (String) -> String,
    resolveAvatar: (String) -> String?,
    onCreateStory: (Uri, Boolean, String, StoryAudienceMode, List<String>, MusicTrack?, Long, Long) -> Unit,
    onMarkStoryViewed: (String) -> Unit
) {
    val timeZoneId = LocalAppTimeZone.current
    val strings = LocalZapStrings.current
    var showCreateDialog by remember { mutableStateOf(false) }
    var viewingAuthorStories by remember { mutableStateOf<List<StoryEntity>?>(null) }

    val groupedByAuthor = remember(stories) {
        stories.groupBy { it.authorNumber }
    }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text(strings.storiesTab, style = MaterialTheme.typography.titleLarge) })
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_story_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Postar Story")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (groupedByAuthor.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 64.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                Icons.Filled.Visibility,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text("Nenhum story ativo", style = MaterialTheme.typography.titleMedium)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Poste fotos ou vídeos com qualquer música lançada no mundo e escolha quem pode ver.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(groupedByAuthor.entries.toList(), key = { it.key }) { (author, authorStories) ->
                    val latest = authorStories.first()
                    val allViewed = authorStories.all { myPhone in JsonListCodec.decodeStrings(it.viewedByJson) }
                    val isMine = author == myPhone

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .clickable { viewingAuthorStories = authorStories.reversed() }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(60.dp)
                                .border(
                                    width = 2.5.dp,
                                    color = if (allViewed) Color.Gray else LiveGreen,
                                    shape = CircleShape
                                )
                                .padding(3.dp)
                        ) {
                            UserAvatar(
                                avatarUri = resolveAvatar(author),
                                name = resolveName(author),
                                size = 54.dp
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isMine) "Meu Story (${authorStories.size})" else resolveName(author),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Atualizado às ${formatFixedTime(latest.createdAtMillis, timeZoneId)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (!latest.musicTitle.isNullOrBlank()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.MusicNote, contentDescription = null, modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.primary)
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = "${latest.musicTitle} • ${latest.musicArtist.orEmpty()}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (isMine && latest.audienceMode != StoryAudienceMode.ALL_CONTACTS.name) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(12.dp), tint = MaterialTheme.colorScheme.secondary)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (latest.audienceMode == StoryAudienceMode.SELECTED_ONLY.name)
                                            "Somente pessoas selecionadas" else "Com contatos ocultados",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateStoryDialog(
            myPhone = myPhone,
            knownContacts = knownContacts,
            musicResults = musicResults,
            isSearchingMusic = isSearchingMusic,
            musicSearchError = musicSearchError,
            onSearchMusic = onSearchMusic,
            resolveName = resolveName,
            onDismiss = { showCreateDialog = false },
            onPublish = { uri, isVideo, caption, mode, selected, track, startMs, endMs ->
                showCreateDialog = false
                onCreateStory(uri, isVideo, caption, mode, selected, track, startMs, endMs)
            }
        )
    }

    viewingAuthorStories?.let { list ->
        StoryViewerDialog(
            stories = list,
            myPhone = myPhone,
            resolveName = resolveName,
            onMarkViewed = onMarkStoryViewed,
            onDismiss = { viewingAuthorStories = null }
        )
    }
}

@Composable
private fun CreateStoryDialog(
    myPhone: String,
    knownContacts: List<UserAccountEntity>,
    musicResults: List<MusicTrack>,
    isSearchingMusic: Boolean,
    musicSearchError: String?,
    onSearchMusic: (String) -> Unit,
    resolveName: (String) -> String,
    onDismiss: () -> Unit,
    onPublish: (Uri, Boolean, String, StoryAudienceMode, List<String>, MusicTrack?, Long, Long) -> Unit
) {
    var pickedUri by remember { mutableStateOf<Uri?>(null) }
    var isVideo by remember { mutableStateOf(false) }
    var caption by remember { mutableStateOf("") }
    var audienceMode by remember { mutableStateOf(StoryAudienceMode.ALL_CONTACTS) }
    val selectedNumbers = remember { mutableStateListOf<String>() }
    var selectedTrack by remember { mutableStateOf<MusicTrack?>(null) }
    var musicStartMs by remember { mutableLongStateOf(0L) }
    var musicEndMs by remember { mutableLongStateOf(30_000L) }
    var showMusicPicker by remember { mutableStateOf(false) }
    var showStoryCamera by remember { mutableStateOf(false) }
    var storyCameraStartVideo by remember { mutableStateOf(false) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { if (it != null) { pickedUri = it; isVideo = false } }
    )
    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { if (it != null) { pickedUri = it; isVideo = true } }
    )

    val others = knownContacts.filter { it.phoneNumber != myPhone }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Novo Story") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Galeria")
                    }
                    OutlinedButton(
                        onClick = {
                            storyCameraStartVideo = false
                            showStoryCamera = true
                        },
                        modifier = Modifier.weight(1f).testTag("story_take_photo_btn")
                    ) {
                        Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Tirar Foto")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.VideoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Vídeo")
                    }
                    OutlinedButton(
                        onClick = {
                            storyCameraStartVideo = true
                            showStoryCamera = true
                        },
                        modifier = Modifier.weight(1f).testTag("story_record_video_btn")
                    ) {
                        Icon(Icons.Filled.Videocam, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Gravar Vídeo")
                    }
                }

                if (pickedUri != null) {
                    Text(
                        text = if (isVideo) "Vídeo selecionado!" else "Foto pronta para publicar!",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                // Global Music Button!
                OutlinedButton(
                    onClick = { showMusicPicker = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("story_add_music_btn")
                ) {
                    Icon(Icons.Filled.MusicNote, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = selectedTrack?.let { "${it.title} - ${it.artist}" }
                            ?: "Colocar Qualquer Música do Mundo",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (selectedTrack != null) {
                    AudioTrimmerSection(
                        title = selectedTrack!!.title,
                        subtitle = selectedTrack!!.artist,
                        artworkUrl = selectedTrack!!.artworkUrl,
                        audioSourceUrl = selectedTrack!!.previewUrl,
                        totalDurationMs = 30_000L,
                        startMs = musicStartMs,
                        endMs = musicEndMs,
                        onRangeChange = { s, e ->
                            musicStartMs = s
                            musicEndMs = e
                        },
                        onRemove = {
                            selectedTrack = null
                            musicStartMs = 0L
                            musicEndMs = 30_000L
                        }
                    )
                }

                OutlinedTextField(
                    value = caption,
                    onValueChange = { caption = it },
                    label = { Text("Legenda (opcional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Quem pode ver:", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = audienceMode == StoryAudienceMode.ALL_CONTACTS,
                        onClick = { audienceMode = StoryAudienceMode.ALL_CONTACTS },
                        label = { Text("Todos") }
                    )
                    FilterChip(
                        selected = audienceMode == StoryAudienceMode.SELECTED_ONLY,
                        onClick = { audienceMode = StoryAudienceMode.SELECTED_ONLY },
                        label = { Text("Selecionados") }
                    )
                    FilterChip(
                        selected = audienceMode == StoryAudienceMode.EXCLUDE,
                        onClick = { audienceMode = StoryAudienceMode.EXCLUDE },
                        label = { Text("Exceto") }
                    )
                }

                if (audienceMode != StoryAudienceMode.ALL_CONTACTS) {
                    if (others.isEmpty()) {
                        Text("Nenhum outro contato criado ainda.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        others.forEach { acc ->
                            val checked = acc.phoneNumber in selectedNumbers
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (checked) selectedNumbers.remove(acc.phoneNumber)
                                        else selectedNumbers.add(acc.phoneNumber)
                                    },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { c ->
                                        if (c) selectedNumbers.add(acc.phoneNumber)
                                        else selectedNumbers.remove(acc.phoneNumber)
                                    }
                                )
                                Text(resolveName(acc.phoneNumber))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    pickedUri?.let {
                        onPublish(
                            it,
                            isVideo,
                            caption,
                            audienceMode,
                            selectedNumbers.toList(),
                            selectedTrack,
                            musicStartMs,
                            musicEndMs
                        )
                    }
                },
                enabled = pickedUri != null,
                modifier = Modifier.testTag("publish_story_btn")
            ) {
                Text("Publicar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )

    if (showMusicPicker) {
        GlobalMusicPickerDialog(
            results = musicResults,
            isSearching = isSearchingMusic,
            error = musicSearchError,
            onSearch = onSearchMusic,
            onSelectTrack = { track ->
                selectedTrack = track
                musicStartMs = 0L
                musicEndMs = 30_000L
                showMusicPicker = false
            },
            onDismiss = { showMusicPicker = false }
        )
    }

    if (showStoryCamera) {
        InAppCameraDialog(
            confirmButtonLabel = "Usar no Story",
            allowVideo = true,
            initialVideoMode = storyCameraStartVideo,
            showCaptionField = true,
            onDismiss = { showStoryCamera = false },
            onMediaCaptured = { uri, isVid, cap ->
                showStoryCamera = false
                pickedUri = uri
                isVideo = isVid
                if (cap.isNotBlank()) caption = cap
            }
        )
    }
}

@Composable
private fun StoryViewerDialog(
    stories: List<StoryEntity>,
    myPhone: String,
    resolveName: (String) -> String,
    onMarkViewed: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val timeZoneId = LocalAppTimeZone.current
    var index by remember { mutableIntStateOf(0) }
    val current = stories.getOrNull(index) ?: return
    var musicMuted by remember { mutableStateOf(false) }
    val musicPlayer = remember { MediaPlayer() }
    var musicReady by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { musicPlayer.stop(); musicPlayer.release() }
        }
    }

    LaunchedEffect(current.storyId, current.musicPreviewUrl, current.musicStartMs, current.musicEndMs) {
        onMarkViewed(current.storyId)
        musicReady = false
        runCatching { musicPlayer.stop(); musicPlayer.reset() }
        val url = current.musicPreviewUrl
        val startMs = current.musicStartMs.toInt().coerceAtLeast(0)
        val endMs = current.musicEndMs.toInt()
        if (!url.isNullOrBlank()) {
            runCatching {
                musicPlayer.setDataSource(url)
                musicPlayer.setOnPreparedListener { mp ->
                    if (startMs > 0) runCatching { mp.seekTo(startMs) }
                    mp.isLooping = true
                    val v = if (musicMuted) 0f else 1f
                    mp.setVolume(v, v)
                    mp.start()
                    musicReady = true
                }
                musicPlayer.prepareAsync()
            }
        }
        val elapsedLimitMs = if (!url.isNullOrBlank() && endMs > startMs) {
            (endMs - startMs).toLong().coerceIn(5000L, 15_000L)
        } else 8000L

        if (!current.isVideo) {
            val startTick = System.currentTimeMillis()
            while (System.currentTimeMillis() - startTick < elapsedLimitMs) {
                delay(200L)
                if (musicReady && endMs > startMs + 500 && musicPlayer.isPlaying && musicPlayer.currentPosition >= endMs) {
                    runCatching { musicPlayer.seekTo(startMs) }
                }
            }
            if (index < stories.lastIndex) index++ else onDismiss()
        } else {
            while (true) {
                delay(200L)
                if (musicReady && endMs > startMs + 500 && musicPlayer.isPlaying && musicPlayer.currentPosition >= endMs) {
                    runCatching { musicPlayer.seekTo(startMs) }
                }
            }
        }
    }

    LaunchedEffect(musicMuted) {
        val v = if (musicMuted) 0f else 1f
        runCatching { musicPlayer.setVolume(v, v) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BackHandler(onBack = onDismiss)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .safeDrawingPadding()
        ) {
            if (current.isVideo) {
                AndroidView(
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            setVideoURI(Uri.parse(current.mediaUri))
                            setOnCompletionListener {
                                if (index < stories.lastIndex) index++ else onDismiss()
                            }
                            start()
                        }
                    },
                    update = { view ->
                        view.setVideoURI(Uri.parse(current.mediaUri))
                        view.start()
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                AsyncImage(
                    model = current.mediaUri,
                    contentDescription = current.caption,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit
                )
            }

            Row(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .clickable { if (index > 0) index-- }
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .clickable { if (index < stories.lastIndex) index++ else onDismiss() }
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(12.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    stories.forEachIndexed { idx, _ ->
                        LinearProgressIndicator(
                            progress = { if (idx <= index) 1f else 0f },
                            modifier = Modifier
                                .weight(1f)
                                .height(3.dp),
                            color = Color.White,
                            trackColor = Color.White.copy(alpha = 0.35f)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(resolveName(current.authorNumber), color = Color.White, style = MaterialTheme.typography.titleMedium)
                        Text(formatFixedTime(current.createdAtMillis, timeZoneId), color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.labelSmall)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Fechar story", tint = Color.White)
                    }
                }

                if (!current.musicTitle.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        color = Color.Black.copy(alpha = 0.58f),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.widthIn(max = 220.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!current.musicArtworkUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = current.musicArtworkUrl,
                                    contentDescription = current.musicTitle,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            } else {
                                Icon(Icons.Filled.MusicNote, contentDescription = null, tint = MintElectric, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                            }
                            Text(
                                text = "${current.musicTitle} • ${current.musicArtist.orEmpty()}",
                                color = Color.White,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (!current.musicPreviewUrl.isNullOrBlank()) {
                                Spacer(modifier = Modifier.width(4.dp))
                                IconButton(onClick = { musicMuted = !musicMuted }, modifier = Modifier.size(22.dp)) {
                                    Icon(
                                        if (musicMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                                        contentDescription = "Som da música",
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (current.caption.isNotBlank() || current.authorNumber == myPhone) {
                Surface(
                    color = Color.Black.copy(alpha = 0.55f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (current.caption.isNotBlank()) {
                            Text(current.caption, color = Color.White, style = MaterialTheme.typography.bodyLarge)
                        }
                        if (current.authorNumber == myPhone) {
                            val viewersCount = JsonListCodec.decodeStrings(current.viewedByJson).count { it != myPhone }
                            Text(
                                text = "Visualizado por $viewersCount",
                                color = Color.White.copy(alpha = 0.75f),
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
