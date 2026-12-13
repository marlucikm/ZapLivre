package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.LooksOne
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.ScheduleSend
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.data.ZapRepository
import com.example.data.local.ChatEntity
import com.example.data.local.MessageEntity
import com.example.data.local.QuickReplyEntity
import com.example.data.local.ScheduledMessageEntity
import com.example.data.local.StickerEntity
import com.example.data.local.UserAccountEntity
import com.example.data.model.JsonListCodec
import com.example.data.model.MessageType
import com.example.data.model.MusicTrack
import com.example.media.AudioPlaybackState
import com.example.media.MediaStorageHelper
import com.example.media.StrokePath
import com.example.media.VoiceNoteRecorder
import com.example.ui.components.InAppCameraDialog
import com.example.ui.components.MessageBubbleItem
import com.example.ui.components.UserAvatar
import com.example.ui.formatDurationSeconds
import com.example.ui.formatFixedTime
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.LiveGreen
import com.example.ui.theme.LocalAppTimeZone
import com.example.ui.theme.LocalZapPalette
import com.example.ui.theme.LocalZapStrings
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ChatDetailScreen(
    chat: ChatEntity,
    messages: List<MessageEntity>,
    allChats: List<ChatEntity>,
    myPhone: String,
    allAccounts: List<UserAccountEntity>,
    stickers: List<StickerEntity>,
    scheduledMessages: List<ScheduledMessageEntity>,
    quickReplies: List<QuickReplyEntity>,
    audioState: AudioPlaybackState,
    voiceRecorder: VoiceNoteRecorder,
    isBlockedByMe: Boolean,
    isBlockedByPeer: Boolean = false,
    musicResults: List<MusicTrack> = emptyList(),
    isSearchingMusic: Boolean = false,
    musicSearchError: String? = null,
    onSearchMusic: (String) -> Unit = {},
    showBackButton: Boolean = true,
    resolveName: (String) -> String,
    resolveAvatar: (String) -> String?,
    onBack: () -> Unit,
    onOpenGroupInfo: () -> Unit,
    onSaveContactAlias: (String, String) -> Unit,
    onToggleBlock: (String, Boolean) -> Unit,
    onBlockAndClearChat: (String) -> Unit = {},
    onStartCall: (String, Boolean) -> Unit,
    onSimulateIncomingCall: (String, Boolean) -> Unit,
    onTypingChange: (Boolean) -> Unit,
    onRecordingChange: (Boolean) -> Unit,
    onSendText: (String, MessageEntity?, List<String>) -> Unit,
    onSendMedia: (Uri, Boolean, String, MessageEntity?, Boolean, Boolean) -> Unit,
    onOpenViewOnce: (String, (MessageEntity) -> Unit) -> Unit,
    onSendDocumentOrAudio: (Uri, Boolean, MessageEntity?) -> Unit,
    onSendVoice: (String, Long, MessageEntity?) -> Unit,
    onSendSticker: (StickerEntity, MessageEntity?) -> Unit,
    onToggleFavoriteSticker: (String?, String?) -> Unit = { _, _ -> },
    onSendLocation: (Double, Double, String, Int?, MessageEntity?) -> Unit,
    onSendPoll: (String, List<String>, Boolean, MessageEntity?) -> Unit,
    onVotePoll: (String, String) -> Unit,
    onToggleReaction: (String, String) -> Unit,
    onToggleStar: (String) -> Unit,
    onTogglePinMessage: (String) -> Unit,
    onForwardMessage: (String, String) -> Unit,
    onUpdateChatPrefs: (Boolean?, Boolean?, Int?, Int?) -> Unit,
    onLockChat: (String) -> Unit,
    onUnlockChat: (String) -> Unit,
    onScheduleMessage: (String, Long) -> Unit,
    onCancelScheduled: (String) -> Unit,
    onSaveQuickReply: (String, String) -> Unit,
    onDeleteQuickReply: (String) -> Unit,
    onClearChat: () -> Unit,
    onEditMessage: (String, String) -> Unit,
    onDeleteForEveryone: (String) -> Unit,
    onDeleteForMe: (String) -> Unit,
    onToggleAudio: (String, String) -> Unit,
    onSeekAudio: (String, Int) -> Unit,
    onRewindOrForwardAudio: (String, String, Int) -> Unit,
    onCycleAudioSpeed: () -> Unit,
    onCreateImageSticker: (Uri?, String, Int, List<StrokePath>, MusicTrack?, Uri?, Long, Long, () -> Unit) -> Unit,
    onCreateVideoSticker: (Uri, String, Boolean, MusicTrack?, Uri?, Long, Long, () -> Unit) -> Unit,
    onShowMessage: (String) -> Unit
) {
    if (showBackButton) {
        BackHandler(onBack = onBack)
    }

    val context = LocalContext.current
    val palette = LocalZapPalette.current
    val timeZoneId = LocalAppTimeZone.current
    val strings = LocalZapStrings.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val otherPhone = remember(chat, myPhone) {
        if (chat.isGroup) "" else if (chat.participant1 == myPhone) chat.participant2 else chat.participant1
    }
    val isBlockedEitherWay = !chat.isGroup && (isBlockedByMe || isBlockedByPeer)
    val chatTitle = if (chat.isGroup) chat.title else resolveName(otherPhone)
    val chatAvatar = if (chat.isGroup) chat.avatarUri else resolveAvatar(otherPhone)

    val admins = JsonListCodec.decodeStrings(chat.adminNumbersJson)
    val participants = JsonListCodec.decodeStrings(chat.participantNumbersJson)
    val canSendInGroup = !chat.isGroup || !chat.onlyAdminsCanSend || myPhone == chat.ownerNumber || myPhone in admins

    val wallpaperColor = when (chat.wallpaperIndex) {
        1 -> Color(0xFF0A2E25)
        2 -> Color(0xFFF3ECE0)
        3 -> Color(0xFF152534)
        4 -> Color(0xFFF4E6EA)
        else -> palette.chatWallpaper
    }

    var inputText by remember { mutableStateOf("") }
    var replyingTo by remember { mutableStateOf<MessageEntity?>(null) }
    var editingMessage by remember { mutableStateOf<MessageEntity?>(null) }
    var selectedMessageForMenu by remember { mutableStateOf<MessageEntity?>(null) }
    var tappedStickerMessage by remember { mutableStateOf<MessageEntity?>(null) }
    var messageToForward by remember { mutableStateOf<MessageEntity?>(null) }
    val mentionedNumbers = remember { mutableStateListOf<String>() }

    var showMoreMenu by remember { mutableStateOf(false) }
    var showAttachSheet by remember { mutableStateOf(false) }
    var showLocationDialog by remember { mutableStateOf(false) }
    var showPollDialog by remember { mutableStateOf(false) }
    var showStickerPicker by remember { mutableStateOf(false) }
    var showStickerStudio by remember { mutableStateOf(false) }
    var showSaveAliasDialog by remember { mutableStateOf(false) }
    var showDisappearingDialog by remember { mutableStateOf(false) }
    var showWallpaperDialog by remember { mutableStateOf(false) }
    var showInAppCamera by remember { mutableStateOf(false) }
    var cameraStartVideo by remember { mutableStateOf(false) }
    var showLockChatDialog by remember { mutableStateOf(false) }
    var showScheduleDialog by remember { mutableStateOf(false) }
    var showQuickRepliesDialog by remember { mutableStateOf(false) }
    var viewOnceMediaToShow by remember { mutableStateOf<MessageEntity?>(null) }
    var fullscreenImageUri by remember { mutableStateOf<String?>(null) }

    var isRecordingAudio by remember { mutableStateOf(false) }
    var recordingElapsedMs by remember { mutableLongStateOf(0L) }

    var pendingPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var pendingVideoUri by remember { mutableStateOf<Uri?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                onSendMedia(uri, false, "", replyingTo, false, false)
                replyingTo = null
            }
        }
    )

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                onSendMedia(uri, true, "", replyingTo, false, false)
                replyingTo = null
            }
        }
    )

    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            if (uri != null) {
                onSendDocumentOrAudio(uri, false, replyingTo)
                replyingTo = null
            }
        }
    )

    val phoneAudioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            if (uri != null) {
                onSendDocumentOrAudio(uri, true, replyingTo)
                replyingTo = null
            }
        }
    )

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
        onResult = { success ->
            val uri = pendingPhotoUri
            if (success && uri != null) {
                onSendMedia(uri, false, "", replyingTo, false, false)
                replyingTo = null
            }
        }
    )

    val captureVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CaptureVideo(),
        onResult = { success ->
            val uri = pendingVideoUri
            if (success && uri != null) {
                onSendMedia(uri, true, "", replyingTo, false, false)
                replyingTo = null
            }
        }
    )

    val cameraPermForPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            if (granted) {
                val (uri, _) = MediaStorageHelper.createTempCameraUri(context, "cam_img", "jpg")
                pendingPhotoUri = uri
                takePictureLauncher.launch(uri)
            } else {
                onShowMessage("Permissão de câmera negada.")
            }
        }
    )

    val cameraPermForVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            if (granted) {
                val (uri, _) = MediaStorageHelper.createTempCameraUri(context, "cam_vid", "mp4")
                pendingVideoUri = uri
                captureVideoLauncher.launch(uri)
            } else {
                onShowMessage("Permissão de câmera negada.")
            }
        }
    )

    fun startVoiceCapture() {
        val started = voiceRecorder.startRecording(scope)
        if (started) {
            isRecordingAudio = true
            recordingElapsedMs = 0L
            onRecordingChange(true)
        } else {
            onShowMessage("Não foi possível iniciar o microfone.")
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            if (granted) startVoiceCapture()
            else onShowMessage("Permissão de microfone necessária para enviar áudio.")
        }
    )

    fun submitInputText() {
        val text = inputText
        if (text.isBlank()) return
        if (editingMessage != null) {
            onEditMessage(editingMessage!!.messageId, text)
            editingMessage = null
        } else {
            onSendText(text, replyingTo, mentionedNumbers.toList())
            replyingTo = null
            mentionedNumbers.clear()
        }
        inputText = ""
        onTypingChange(false)
    }

    LaunchedEffect(isRecordingAudio) {
        while (isRecordingAudio) {
            delay(200L)
            recordingElapsedMs += 200L
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val pinnedMessage = remember(messages) {
        messages.lastOrNull { it.isPinned && !it.deletedForEveryone }
    }

    val mentionQuery = remember(inputText) {
        val lastAt = inputText.lastIndexOf('@')
        if (lastAt >= 0 && !inputText.substring(lastAt).contains(' ')) {
            inputText.substring(lastAt + 1)
        } else null
    }
    val mentionCandidates = remember(mentionQuery, participants, otherPhone) {
        if (mentionQuery == null) emptyList()
        else {
            val pool = if (chat.isGroup) participants else listOf(otherPhone)
            pool.filter { it != myPhone }.filter { phone ->
                resolveName(phone).contains(mentionQuery, ignoreCase = true) || phone.contains(mentionQuery)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                navigationIcon = {
                    if (showBackButton) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back_btn")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                        }
                    }
                },
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (chat.isGroup) onOpenGroupInfo()
                                else showSaveAliasDialog = true
                            }
                    ) {
                        UserAvatar(
                            avatarUri = chatAvatar,
                            name = chatTitle,
                            size = 40.dp,
                            isGroup = chat.isGroup,
                            isBlocked = isBlockedEitherWay
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = chatTitle,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val peerRecording = chat.recordingNumber != null && chat.recordingNumber != myPhone
                            val peerTyping = chat.typingNumber != null && chat.typingNumber != myPhone
                            when {
                                peerRecording -> {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Filled.Mic, contentDescription = null, tint = LiveGreen, modifier = Modifier.size(13.dp))
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text("gravando áudio...", style = MaterialTheme.typography.labelSmall, color = LiveGreen)
                                    }
                                }
                                peerTyping -> {
                                    Text("digitando...", style = MaterialTheme.typography.labelSmall, color = LiveGreen)
                                }
                                chat.isGroup -> {
                                    Text("${participants.size} participantes", style = MaterialTheme.typography.labelSmall, color = palette.subtleText)
                                }
                                else -> {
                                    Text(otherPhone, style = MaterialTheme.typography.labelSmall, color = palette.subtleText)
                                }
                            }
                        }
                    }
                },
                actions = {
                    if (!chat.isGroup) {
                        IconButton(
                            onClick = { onStartCall(otherPhone, false) },
                            modifier = Modifier.testTag("voice_call_btn")
                        ) {
                            Icon(Icons.Filled.Call, contentDescription = "Ligação de voz")
                        }
                        IconButton(
                            onClick = { onStartCall(otherPhone, true) },
                            modifier = Modifier.testTag("video_call_btn")
                        ) {
                            Icon(Icons.Filled.Videocam, contentDescription = "Ligação de vídeo")
                        }
                    } else {
                        IconButton(onClick = onOpenGroupInfo) {
                            Icon(Icons.Filled.Group, contentDescription = "Regras e membros")
                        }
                    }
                    Box {
                        IconButton(onClick = { showMoreMenu = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "Mais opções")
                        }
                        DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("Criar Enquete") },
                                leadingIcon = { Icon(Icons.Filled.Poll, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    showPollDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Agendar Mensagem") },
                                leadingIcon = { Icon(Icons.Filled.ScheduleSend, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    showScheduleDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Respostas Rápidas (/)") },
                                leadingIcon = { Icon(Icons.Filled.Bolt, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    showQuickRepliesDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(if (chat.isLocked) "Destrancar conversa" else "Trancar conversa com senha") },
                                leadingIcon = {
                                    Icon(
                                        if (chat.isLocked) Icons.Filled.LockOpen else Icons.Filled.Lock,
                                        contentDescription = null
                                    )
                                },
                                onClick = {
                                    showMoreMenu = false
                                    showLockChatDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(if (chat.isPinned) "Desafixar conversa" else "Fixar conversa no topo") },
                                leadingIcon = { Icon(Icons.Filled.PushPin, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    onUpdateChatPrefs(!chat.isPinned, null, null, null)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(if (chat.isMuted) "Ativar notificações" else "Silenciar conversa") },
                                leadingIcon = { Icon(Icons.Filled.NotificationsOff, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    onUpdateChatPrefs(null, !chat.isMuted, null, null)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Mensagens temporárias") },
                                leadingIcon = { Icon(Icons.Filled.Timer, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    showDisappearingDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Papel de parede") },
                                leadingIcon = { Icon(Icons.Filled.Wallpaper, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    showWallpaperDialog = true
                                }
                            )
                            if (!chat.isGroup) {
                                DropdownMenuItem(
                                    text = { Text("Salvar / Editar nome") },
                                    leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        showSaveAliasDialog = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(if (isBlockedByMe) strings.unblock else strings.blockContact) },
                                    leadingIcon = { Icon(Icons.Filled.Block, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        onToggleBlock(otherPhone, !isBlockedByMe)
                                    }
                                )
                                if (!isBlockedByMe) {
                                    DropdownMenuItem(
                                        text = { Text(strings.blockAndDeleteChat, color = MaterialTheme.colorScheme.error) },
                                        leadingIcon = { Icon(Icons.Filled.DeleteSweep, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                        onClick = {
                                            showMoreMenu = false
                                            onBlockAndClearChat(otherPhone)
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Simular chamada recebida (Voz)") },
                                    leadingIcon = { Icon(Icons.Filled.Call, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        onSimulateIncomingCall(otherPhone, false)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Simular chamada recebida (Vídeo)") },
                                    leadingIcon = { Icon(Icons.Filled.Videocam, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        onSimulateIncomingCall(otherPhone, true)
                                    }
                                )
                            } else {
                                DropdownMenuItem(
                                    text = { Text("Dados, Regras e Admins") },
                                    leadingIcon = { Icon(Icons.Filled.Group, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        onOpenGroupInfo()
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Limpar conversa", color = MaterialTheme.colorScheme.error) },
                                leadingIcon = { Icon(Icons.Filled.DeleteSweep, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                onClick = {
                                    showMoreMenu = false
                                    onClearChat()
                                }
                            )
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(wallpaperColor)
                .padding(padding)
                .imePadding()
                .navigationBarsPadding()
        ) {
            if (pinnedMessage != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    tonalElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val idx = messages.indexOfFirst { it.messageId == pinnedMessage.messageId }
                            if (idx >= 0) scope.launch { listState.animateScrollToItem(idx) }
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.PushPin, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Fixada: ${pinnedMessage.textContent.ifBlank { pinnedMessage.fileName ?: pinnedMessage.type }}",
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { onTogglePinMessage(pinnedMessage.messageId) }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Filled.Close, contentDescription = "Desafixar", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            if (chat.disappearingDurationHours > 0) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Mensagens temporárias ativas (${chat.disappearingDurationHours}h)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                    )
                }
            }

            if (scheduledMessages.isNotEmpty()) {
                val nextScheduled = scheduledMessages.first()
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.9f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.ScheduleSend,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Agendada (${formatFixedTime(nextScheduled.scheduledForMillis, timeZoneId)}): \"${nextScheduled.textContent}\"",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { onCancelScheduled(nextScheduled.scheduleId) },
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Cancelar agendamento", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items(messages, key = { it.messageId }) { msg ->
                    MessageBubbleItem(
                        message = msg,
                        myPhone = myPhone,
                        isMine = msg.senderNumber == myPhone,
                        isGroup = chat.isGroup,
                        senderName = resolveName(msg.senderNumber),
                        audioState = audioState,
                        resolveName = resolveName,
                        onSwipeReply = {
                            editingMessage = null
                            replyingTo = it
                        },
                        onLongPress = { selectedMessageForMenu = it },
                        onJumpToMessage = { targetId ->
                            val idx = messages.indexOfFirst { it.messageId == targetId }
                            if (idx >= 0) scope.launch { listState.animateScrollToItem(idx) }
                        },
                        onToggleReaction = onToggleReaction,
                        onToggleAudio = onToggleAudio,
                        onSeekAudio = onSeekAudio,
                        onRewindOrForwardAudio = onRewindOrForwardAudio,
                        onCycleAudioSpeed = onCycleAudioSpeed,
                        onVotePoll = onVotePoll,
                        onOpenImagePreview = { fullscreenImageUri = it },
                        onOpenViewOnce = { clickedMsg ->
                            onOpenViewOnce(clickedMsg.messageId) { consumed ->
                                viewOnceMediaToShow = consumed
                            }
                        },
                        onClickSticker = { clickedSticker ->
                            tappedStickerMessage = clickedSticker
                        }
                    )
                }
            }

            if (inputText.startsWith("/")) {
                val matchingQuickReplies = remember(inputText, quickReplies) {
                    val q = inputText.trim().lowercase()
                    quickReplies.filter { it.shortcut.startsWith(q) }
                }
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(matchingQuickReplies, key = { it.replyId }) { qr ->
                        AssistChip(
                            onClick = { inputText = qr.messageText },
                            leadingIcon = { Icon(Icons.Filled.Bolt, contentDescription = null, modifier = Modifier.size(15.dp)) },
                            label = { Text("${qr.shortcut}: ${qr.messageText.take(20)}") }
                        )
                    }
                    item {
                        AssistChip(
                            onClick = { showQuickRepliesDialog = true },
                            label = { Text("+ Gerenciar atalhos") }
                        )
                    }
                }
            }

            if (mentionCandidates.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(mentionCandidates, key = { it }) { phone ->
                        val name = resolveName(phone).removePrefix("~").replace(" ", "_")
                        AssistChip(
                            onClick = {
                                val lastAt = inputText.lastIndexOf('@')
                                if (lastAt >= 0) {
                                    inputText = inputText.substring(0, lastAt) + "@$name "
                                    mentionedNumbers.add(phone)
                                }
                            },
                            label = { Text("@$name") }
                        )
                    }
                }
            }

            if (replyingTo != null || editingMessage != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (editingMessage != null) "Editando mensagem (até 10 min)"
                                else "Respondendo a ${resolveName(replyingTo!!.senderNumber)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = (editingMessage ?: replyingTo)?.textContent.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = {
                            val wasEditing = editingMessage != null
                            replyingTo = null
                            editingMessage = null
                            if (wasEditing) inputText = ""
                        }) {
                            Icon(Icons.Filled.Close, contentDescription = "Cancelar")
                        }
                    }
                }
            }

            if (!canSendInGroup) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Somente administradores podem enviar mensagens neste grupo.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else if (!chat.isGroup && isBlockedByMe) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = strings.blockedYouBanner,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { onToggleBlock(otherPhone, false) },
                            modifier = Modifier.testTag("unblock_in_chat_btn")
                        ) {
                            Text(strings.unblock)
                        }
                    }
                }
            } else if (!chat.isGroup && isBlockedByPeer) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = strings.blockedByPeerBanner,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else if (isRecordingAudio) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                scope.launch {
                                    voiceRecorder.stopRecording(cancel = true)
                                    isRecordingAudio = false
                                    onRecordingChange(false)
                                }
                            }
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = "Cancelar áudio", tint = CoralAlert)
                        }
                        Icon(Icons.Filled.Mic, contentDescription = null, tint = CoralAlert)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Gravando áudio... ${formatDurationSeconds(recordingElapsedMs)}",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                scope.launch {
                                    val result = voiceRecorder.stopRecording(cancel = false)
                                    isRecordingAudio = false
                                    onRecordingChange(false)
                                    if (result != null) {
                                        onSendVoice(result.first, result.second, replyingTo)
                                        replyingTo = null
                                    } else {
                                        onShowMessage("Grave ao menos 0,2s para enviar áudio.")
                                    }
                                }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .testTag("send_voice_btn")
                        ) {
                            Icon(Icons.Filled.Stop, contentDescription = "Parar e enviar áudio", tint = Color.White)
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(26.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        ) {
                            IconButton(
                                onClick = { showStickerPicker = true },
                                modifier = Modifier.testTag("sticker_tray_btn")
                            ) {
                                Icon(Icons.Filled.EmojiEmotions, contentDescription = "Figurinhas")
                            }
                            OutlinedTextField(
                                value = inputText,
                                onValueChange = { text ->
                                    inputText = text
                                    onTypingChange(text.isNotBlank())
                                },
                                placeholder = { Text("Mensagem ou @menção...") },
                                maxLines = 4,
                                modifier = Modifier
                                    .weight(1f)
                                    .onPreviewKeyEvent { keyEvent ->
                                        if (keyEvent.type == KeyEventType.KeyDown &&
                                            keyEvent.key == Key.Enter &&
                                            !keyEvent.isShiftPressed
                                        ) {
                                            submitInputText()
                                            true
                                        } else {
                                            false
                                        }
                                    }
                                    .testTag("chat_message_input"),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Color.Transparent,
                                    unfocusedBorderColor = Color.Transparent
                                )
                            )
                            IconButton(
                                onClick = {
                                    cameraStartVideo = false
                                    showInAppCamera = true
                                },
                                modifier = Modifier.testTag("quick_camera_btn")
                            ) {
                                Icon(Icons.Filled.CameraAlt, contentDescription = "Tirar foto ou gravar vídeo")
                            }
                            IconButton(
                                onClick = { showAttachSheet = true },
                                modifier = Modifier.testTag("attach_btn")
                            ) {
                                Icon(Icons.Filled.AttachFile, contentDescription = "Anexar arquivo ou mídia")
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    if (inputText.isNotBlank()) {
                        IconButton(
                            onClick = ::submitInputText,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .testTag("send_message_btn")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Enviar",
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    } else {
                        IconButton(
                            onClick = {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) startVoiceCapture()
                                else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .testTag("record_voice_btn")
                        ) {
                            Icon(
                                Icons.Filled.Mic,
                                contentDescription = "Gravar áudio",
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
            }
        }
    }

    // Long-press Message Actions + Reactions + Star + Pin + Forward
    selectedMessageForMenu?.let { msg ->
        val within10Min = System.currentTimeMillis() - msg.createdAtMillis <= ZapRepository.TEN_MINUTES_MS
        val isMine = msg.senderNumber == myPhone && !msg.deletedForEveryone
        val canEdit = isMine && within10Min && (msg.type == MessageType.TEXT.name || msg.type == MessageType.LINK.name)
        val canDeleteForAll = isMine && within10Min
        val quickEmojis = listOf("👍", "❤️", "😂", "😮", "😢", "🙏", "🔥")

        AlertDialog(
            onDismissRequest = { selectedMessageForMenu = null },
            title = { Text("Opções da Mensagem") },
            text = {
                Column {
                    if (!msg.deletedForEveryone) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            quickEmojis.forEach { emoji ->
                                Text(
                                    text = emoji,
                                    fontSize = 24.sp,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable {
                                            onToggleReaction(msg.messageId, emoji)
                                            selectedMessageForMenu = null
                                        }
                                        .padding(6.dp)
                                )
                            }
                        }
                    }

                    TextButton(
                        onClick = {
                            replyingTo = msg
                            editingMessage = null
                            selectedMessageForMenu = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Responder") }

                    if (!msg.deletedForEveryone) {
                        TextButton(
                            onClick = {
                                messageToForward = msg
                                selectedMessageForMenu = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Encaminhar") }

                        TextButton(
                            onClick = {
                                onToggleStar(msg.messageId)
                                selectedMessageForMenu = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            val starred = myPhone in JsonListCodec.decodeStrings(msg.starredByJson)
                            Text(if (starred) "Remover dos Favoritos" else "Favoritar (Estrela)")
                        }

                        TextButton(
                            onClick = {
                                onTogglePinMessage(msg.messageId)
                                selectedMessageForMenu = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (msg.isPinned) "Desafixar do topo" else "Fixar no topo")
                        }
                    }

                    if (canEdit) {
                        TextButton(
                            onClick = {
                                editingMessage = msg
                                replyingTo = null
                                inputText = msg.textContent
                                selectedMessageForMenu = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Editar mensagem") }
                    }

                    TextButton(
                        onClick = {
                            onDeleteForMe(msg.messageId)
                            selectedMessageForMenu = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Apagar para mim") }

                    if (canDeleteForAll) {
                        TextButton(
                            onClick = {
                                onDeleteForEveryone(msg.messageId)
                                selectedMessageForMenu = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Apagar para todos", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedMessageForMenu = null }) { Text("Fechar") }
            }
        )
    }

    // Forward Message Dialog
    messageToForward?.let { msg ->
        AlertDialog(
            onDismissRequest = { messageToForward = null },
            title = { Text("Encaminhar para...") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    allChats.forEach { targetChat ->
                        val label = if (targetChat.isGroup) targetChat.title else {
                            val other = if (targetChat.participant1 == myPhone) targetChat.participant2 else targetChat.participant1
                            resolveName(other)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                .clickable {
                                    onForwardMessage(msg.messageId, targetChat.chatId)
                                    messageToForward = null
                                }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            UserAvatar(
                                avatarUri = if (targetChat.isGroup) targetChat.avatarUri else resolveAvatar(
                                    if (targetChat.participant1 == myPhone) targetChat.participant2 else targetChat.participant1
                                ),
                                name = label,
                                size = 36.dp,
                                isGroup = targetChat.isGroup
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(label, style = MaterialTheme.typography.titleSmall)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { messageToForward = null }) { Text("Cancelar") }
            }
        )
    }

    // Rich Attach Sheet (Photo, Camera, Video, Record Video, Document, Phone Audio up to 180MB, Location, Poll, Stickers)
    if (showAttachSheet) {
        ModalBottomSheet(onDismissRequest = { showAttachSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Enviar Mídia, Arquivo ou Recurso", style = MaterialTheme.typography.titleLarge)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AttachOption(Icons.Filled.Image, "Galeria") {
                        showAttachSheet = false
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                    AttachOption(Icons.Filled.CameraAlt, "Tirar Foto") {
                        showAttachSheet = false
                        cameraStartVideo = false
                        showInAppCamera = true
                    }
                    AttachOption(Icons.Filled.Videocam, "Vídeo") {
                        showAttachSheet = false
                        videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                    }
                    AttachOption(Icons.Filled.Videocam, "Gravar Vídeo") {
                        showAttachSheet = false
                        cameraStartVideo = true
                        showInAppCamera = true
                    }
                    AttachOption(Icons.Filled.Description, "Arquivo") {
                        showAttachSheet = false
                        documentPicker.launch(arrayOf("*/*"))
                    }
                    AttachOption(Icons.Filled.AudioFile, "Áudio 180MB") {
                        showAttachSheet = false
                        phoneAudioPicker.launch(arrayOf("audio/*"))
                    }
                    AttachOption(Icons.Filled.LocationOn, "Localização") {
                        showAttachSheet = false
                        showLocationDialog = true
                    }
                    AttachOption(Icons.Filled.Poll, "Enquete") {
                        showAttachSheet = false
                        showPollDialog = true
                    }
                    AttachOption(Icons.Filled.EmojiEmotions, "Figurinhas") {
                        showAttachSheet = false
                        showStickerPicker = true
                    }
                    AttachOption(Icons.Filled.LooksOne, "Foto/Vídeo 1x") {
                        showAttachSheet = false
                        cameraStartVideo = false
                        showInAppCamera = true
                    }
                    AttachOption(Icons.Filled.ScheduleSend, "Agendar") {
                        showAttachSheet = false
                        showScheduleDialog = true
                    }
                    AttachOption(Icons.Filled.Bolt, "Atalhos /") {
                        showAttachSheet = false
                        showQuickRepliesDialog = true
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showInAppCamera) {
        InAppCameraDialog(
            allowVideo = true,
            initialVideoMode = cameraStartVideo,
            showCaptionField = true,
            allowViewOnce = true,
            onDismiss = { showInAppCamera = false },
            onMediaCaptured = { uri, isVid, caption ->
                showInAppCamera = false
                onSendMedia(uri, isVid, caption, replyingTo, false, false)
                replyingTo = null
            },
            onViewOnceCaptured = { uri, isVid, caption ->
                showInAppCamera = false
                onSendMedia(uri, isVid, caption, replyingTo, false, true)
                replyingTo = null
            }
        )
    }

    if (showLocationDialog) {
        LocationPickerDialog(
            onDismiss = { showLocationDialog = false },
            onSendLocation = { lat, lon, label, mins ->
                showLocationDialog = false
                onSendLocation(lat, lon, label, mins, replyingTo)
                replyingTo = null
            }
        )
    }

    if (showPollDialog) {
        CreatePollDialog(
            onDismiss = { showPollDialog = false },
            onCreatePoll = { q, opts, multi ->
                showPollDialog = false
                onSendPoll(q, opts, multi, replyingTo)
                replyingTo = null
            }
        )
    }

    if (showStickerPicker) {
        StickerPickerSheet(
            stickers = stickers,
            myPhone = myPhone,
            onDismiss = { showStickerPicker = false },
            onSelectSticker = { stk ->
                showStickerPicker = false
                onSendSticker(stk, replyingTo)
                replyingTo = null
            },
            onToggleFavoriteSticker = { stickerId ->
                onToggleFavoriteSticker(stickerId, null)
            },
            onOpenStickerStudio = {
                showStickerPicker = false
                showStickerStudio = true
            }
        )
    }

    if (showStickerStudio) {
        StickerStudioSheet(
            musicResults = musicResults,
            isSearchingMusic = isSearchingMusic,
            musicSearchError = musicSearchError,
            onSearchMusic = onSearchMusic,
            onDismiss = { showStickerStudio = false },
            onSaveImageSticker = onCreateImageSticker,
            onSaveVideoSticker = onCreateVideoSticker
        )
    }

    tappedStickerMessage?.let { stkMsg ->
        val matchingGallerySticker = stickers.find {
            (stkMsg.stickerId != null && it.stickerId == stkMsg.stickerId) ||
                (!stkMsg.mediaUri.isNullOrBlank() && it.mediaUri == stkMsg.mediaUri)
        }
        val isFav = matchingGallerySticker?.let {
            myPhone in JsonListCodec.decodeStrings(it.favoritedByJson)
        } == true

        AlertDialog(
            onDismissRequest = { tappedStickerMessage = null },
            title = { Text(strings.stickersTitle) },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!stkMsg.mediaUri.isNullOrBlank()) {
                        AsyncImage(
                            model = stkMsg.mediaUri,
                            contentDescription = "Figurinha",
                            modifier = Modifier
                                .size(170.dp)
                                .clip(RoundedCornerShape(18.dp)),
                            contentScale = ContentScale.Fit
                        )
                    }
                    if (!stkMsg.stickerAudioTitle.isNullOrBlank()) {
                        Text(
                            text = "🎵 ${stkMsg.stickerAudioTitle}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Button(
                        onClick = {
                            onToggleFavoriteSticker(stkMsg.stickerId, stkMsg.mediaUri)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("toggle_favorite_sticker_dialog_btn")
                    ) {
                        Icon(
                            if (isFav) Icons.Filled.Star else Icons.Filled.StarBorder,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isFav) strings.removeFromFavorites else strings.addToFavorites)
                    }
                    if (matchingGallerySticker != null && !isBlockedEitherWay && canSendInGroup) {
                        OutlinedButton(
                            onClick = {
                                tappedStickerMessage = null
                                onSendSticker(matchingGallerySticker, replyingTo)
                                replyingTo = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Enviar novamente nesta conversa")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { tappedStickerMessage = null }) { Text(strings.close) }
            }
        )
    }

    if (showDisappearingDialog) {
        AlertDialog(
            onDismissRequest = { showDisappearingDialog = false },
            title = { Text("Mensagens Temporárias") },
            text = {
                Column {
                    listOf(0 to "Desligado", 24 to "24 horas", 168 to "7 dias").forEach { (hours, label) ->
                        TextButton(
                            onClick = {
                                onUpdateChatPrefs(null, null, hours, null)
                                showDisappearingDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(label) }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDisappearingDialog = false }) { Text("Fechar") }
            }
        )
    }

    if (showWallpaperDialog) {
        AlertDialog(
            onDismissRequest = { showWallpaperDialog = false },
            title = { Text("Papel de Parede da Conversa") },
            text = {
                Column {
                    listOf(
                        0 to "Padrão ZapLivre",
                        1 to "Esmeralda Noturno",
                        2 to "Areia Clara",
                        3 to "Oceano Profundo",
                        4 to "Rosa Suave"
                    ).forEach { (idx, label) ->
                        TextButton(
                            onClick = {
                                onUpdateChatPrefs(null, null, null, idx)
                                showWallpaperDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(label) }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showWallpaperDialog = false }) { Text("Fechar") }
            }
        )
    }

    if (showSaveAliasDialog && !chat.isGroup) {
        var aliasInput by remember { mutableStateOf(resolveName(otherPhone).removePrefix("~")) }
        AlertDialog(
            onDismissRequest = { showSaveAliasDialog = false },
            title = { Text("Salvar Contato como Quiser") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Número: $otherPhone", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = aliasInput,
                        onValueChange = { aliasInput = it },
                        label = { Text("Nome salvo na sua agenda") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (aliasInput.isNotBlank()) {
                            onSaveContactAlias(otherPhone, aliasInput)
                        }
                        showSaveAliasDialog = false
                    }
                ) { Text("Salvar") }
            },
            dismissButton = {
                TextButton(onClick = { showSaveAliasDialog = false }) { Text("Cancelar") }
            }
        )
    }

    fullscreenImageUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { fullscreenImageUri = null },
            text = {
                AsyncImage(
                    model = uri,
                    contentDescription = "Foto ampliada",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(380.dp)
                        .clip(RoundedCornerShape(14.dp)),
                    contentScale = ContentScale.Fit
                )
            },
            confirmButton = {
                TextButton(onClick = { fullscreenImageUri = null }) { Text("Fechar") }
            }
        )
    }

    viewOnceMediaToShow?.let { onceMsg ->
        AlertDialog(
            onDismissRequest = { viewOnceMediaToShow = null },
            title = { Text("Visualização Única (1x)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (onceMsg.type == MessageType.VIDEO.name && !onceMsg.mediaUri.isNullOrBlank()) {
                        AndroidView(
                            factory = { ctx ->
                                VideoView(ctx).apply {
                                    setVideoURI(Uri.parse(onceMsg.mediaUri))
                                    setOnPreparedListener { mp ->
                                        mp.isLooping = true
                                        start()
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(340.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                    } else if (!onceMsg.mediaUri.isNullOrBlank()) {
                        AsyncImage(
                            model = onceMsg.mediaUri,
                            contentDescription = "Mídia de visualização única",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(340.dp)
                                .clip(RoundedCornerShape(14.dp)),
                            contentScale = ContentScale.Fit
                        )
                    }
                    if (onceMsg.textContent.isNotBlank()) {
                        Text(onceMsg.textContent, style = MaterialTheme.typography.bodyMedium)
                    }
                    Text(
                        text = "Esta mídia só pode ser aberta esta vez e sumirá ao fechar.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(onClick = { viewOnceMediaToShow = null }) { Text("Fechar") }
            }
        )
    }

    if (showLockChatDialog) {
        var pin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showLockChatDialog = false },
            title = { Text(if (chat.isLocked) "Destrancar Conversa" else "Trancar Conversa") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (chat.isLocked) {
                            "Digite a senha atual desta conversa para destrancá-la."
                        } else {
                            "Defina um PIN ou senha para esconder as prévias e proteger esta conversa."
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = pin,
                        onValueChange = { pin = it },
                        label = { Text("Senha / PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (chat.isLocked) onUnlockChat(pin) else onLockChat(pin)
                        showLockChatDialog = false
                    },
                    enabled = pin.isNotBlank()
                ) {
                    Text(if (chat.isLocked) "Destrancar" else "Trancar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLockChatDialog = false }) { Text("Cancelar") }
            }
        )
    }

    if (showScheduleDialog) {
        var schedText by remember(showScheduleDialog) { mutableStateOf(inputText) }
        var delaySeconds by remember { mutableLongStateOf(60L) }
        AlertDialog(
            onDismissRequest = { showScheduleDialog = false },
            title = { Text("Agendar Mensagem") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = schedText,
                        onValueChange = { schedText = it },
                        label = { Text("Mensagem a enviar") },
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Enviar automaticamente em:", style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            10L to "10 seg",
                            60L to "1 min",
                            300L to "5 min",
                            1800L to "30 min",
                            3600L to "1 hora"
                        ).forEach { (secs, label) ->
                            val selected = delaySeconds == secs
                            AssistChip(
                                onClick = { delaySeconds = secs },
                                label = {
                                    Text(
                                        text = if (selected) "✓ $label" else label,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onScheduleMessage(schedText, delaySeconds)
                        if (schedText == inputText) inputText = ""
                        showScheduleDialog = false
                    },
                    enabled = schedText.isNotBlank()
                ) {
                    Text("Agendar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showScheduleDialog = false }) { Text("Cancelar") }
            }
        )
    }

    if (showQuickRepliesDialog) {
        var newShortcut by remember { mutableStateOf("/") }
        var newReplyText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showQuickRepliesDialog = false },
            title = { Text("Respostas Rápidas (/)") },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = "Crie atalhos como /pix ou /endereco e digite / no chat para usar.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = newShortcut,
                        onValueChange = { newShortcut = it },
                        label = { Text("Atalho (ex: /pix)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newReplyText,
                        onValueChange = { newReplyText = it },
                        label = { Text("Texto da resposta") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onSaveQuickReply(newShortcut, newReplyText)
                            newShortcut = "/"
                            newReplyText = ""
                        },
                        enabled = newShortcut.trim().length >= 2 && newReplyText.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Salvar Atalho")
                    }
                    quickReplies.forEach { qr ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                                .clickable {
                                    inputText = qr.messageText
                                    showQuickRepliesDialog = false
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(qr.shortcut, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                Text(qr.messageText, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                            IconButton(onClick = { onDeleteQuickReply(qr.replyId) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Remover atalho", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showQuickRepliesDialog = false }) { Text("Fechar") }
            }
        )
    }
}

@Composable
private fun AttachOption(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.primary)
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}
