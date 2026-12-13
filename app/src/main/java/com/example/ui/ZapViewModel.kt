package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ZapLivreApp
import com.example.calls.CallCoordinator
import com.example.calls.CallNotificationHelper
import com.example.calls.CallStartResult
import com.example.data.CreateNumberResult
import com.example.data.GroupActionResult
import com.example.data.LoginNumberResult
import com.example.data.MusicSearchRepository
import com.example.data.local.CallLogEntity
import com.example.data.local.ChatEntity
import com.example.data.local.ContactAliasEntity
import com.example.data.local.MessageEntity
import com.example.data.local.QuickReplyEntity
import com.example.data.local.ScheduledMessageEntity
import com.example.data.local.StickerEntity
import com.example.data.local.StoryEntity
import com.example.data.local.UserAccountEntity
import com.example.data.model.CountryInfo
import com.example.data.model.JsonListCodec
import com.example.data.model.MessageType
import com.example.data.model.MusicTrack
import com.example.data.model.StoryAudienceMode
import com.example.data.model.timeZoneForCountry
import com.example.media.AudioPlaybackManager
import com.example.media.FileImportResult
import com.example.media.MediaStorageHelper
import com.example.media.StrokePath
import com.example.media.VoiceNoteRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalCoroutinesApi::class)
class ZapViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as ZapLivreApp
    private val repo = app.repository
    private val musicRepo = MusicSearchRepository()

    val audioPlayback = AudioPlaybackManager(application, viewModelScope)
    val voiceRecorder = VoiceNoteRecorder(application)

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastEvents = _toastEvents.asSharedFlow()

    private val _musicResults = MutableStateFlow<List<MusicTrack>>(emptyList())
    val musicResults: StateFlow<List<MusicTrack>> = _musicResults.asStateFlow()

    private val _isSearchingMusic = MutableStateFlow(false)
    val isSearchingMusic: StateFlow<Boolean> = _isSearchingMusic.asStateFlow()

    private val _musicSearchError = MutableStateFlow<String?>(null)
    val musicSearchError: StateFlow<String?> = _musicSearchError.asStateFlow()

    val activePhone: StateFlow<String?> = repo.activePhoneFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val darkModeOverride: StateFlow<Boolean?> = repo.darkModeFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val appLanguage: StateFlow<String> = repo.appLanguageFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, "system")

    val overlayPrompted: StateFlow<Boolean> = repo.overlayPromptedFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val allAccounts: StateFlow<List<UserAccountEntity>> = repo.observeAllAccounts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeAccount: StateFlow<UserAccountEntity?> = activePhone
        .flatMapLatest { phone ->
            if (phone.isNullOrBlank()) flowOf(null) else repo.observeAccount(phone)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val activeTimeZoneId: StateFlow<String> = activeAccount
        .map { acc ->
            if (acc == null) TimeZone.getDefault().id
            else timeZoneForCountry(acc.countryCode, acc.areaCode)
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, "America/Sao_Paulo")

    val contacts: StateFlow<List<ContactAliasEntity>> = activePhone
        .flatMapLatest { phone ->
            if (phone.isNullOrBlank()) flowOf(emptyList()) else repo.observeContacts(phone)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val contactsMap: StateFlow<Map<String, ContactAliasEntity>> = contacts
        .map { list -> list.associateBy { it.targetNumber } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val blockedByPeers: StateFlow<Set<String>> = activePhone
        .flatMapLatest { phone ->
            if (phone.isNullOrBlank()) flowOf(emptySet())
            else repo.observeContactsWhoBlockedMe(phone).map { list -> list.map { it.ownerNumber }.toSet() }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val allChatsForActiveUser: StateFlow<List<ChatEntity>> = combine(
        repo.observeAllChats(),
        activePhone
    ) { chats, phone ->
        if (phone.isNullOrBlank()) emptyList()
        else chats.filter { chat ->
            val members = JsonListCodec.decodeStrings(chat.participantNumbersJson)
            phone in members
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val knownContactAccounts: StateFlow<List<UserAccountEntity>> = combine(
        allAccounts,
        activePhone,
        contactsMap,
        allChatsForActiveUser
    ) { accounts, myPhone, cMap, chats ->
        if (myPhone.isNullOrBlank()) emptyList()
        else {
            val chatPeers = chats.flatMap { chat ->
                if (chat.isGroup) JsonListCodec.decodeStrings(chat.participantNumbersJson)
                else listOf(chat.participant1, chat.participant2)
            }.toSet()
            val knownPhones = (cMap.keys + chatPeers) - myPhone
            accounts.filter { it.phoneNumber in knownPhones }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val starredMessages: StateFlow<List<MessageEntity>> = activePhone
        .flatMapLatest { phone ->
            if (phone.isNullOrBlank()) flowOf(emptyList()) else repo.observeStarredMessages(phone)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeStories: StateFlow<List<StoryEntity>> = combine(
        repo.observeActiveStories(),
        activePhone,
        contactsMap,
        blockedByPeers
    ) { stories, myPhone, cMap, peersBlockingMe ->
        if (myPhone.isNullOrBlank()) emptyList()
        else stories.filter { story ->
            if (story.authorNumber == myPhone) return@filter true
            val blocked = (cMap[story.authorNumber]?.isBlocked == true) || (story.authorNumber in peersBlockingMe)
            if (blocked) return@filter false
            val audience = JsonListCodec.decodeStrings(story.audienceNumbersJson)
            when (story.audienceMode) {
                StoryAudienceMode.SELECTED_ONLY.name -> myPhone in audience
                StoryAudienceMode.EXCLUDE.name -> myPhone !in audience
                else -> true
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val stickers: StateFlow<List<StickerEntity>> = repo.observeAllStickers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val callLogs: StateFlow<List<CallLogEntity>> = activePhone
        .flatMapLatest { phone ->
            if (phone.isNullOrBlank()) flowOf(emptyList()) else repo.observeCallLogs(phone)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedChatId = MutableStateFlow<String?>(null)
    val selectedChatId: StateFlow<String?> = _selectedChatId.asStateFlow()

    val selectedChat: StateFlow<ChatEntity?> = _selectedChatId
        .flatMapLatest { id ->
            if (id.isNullOrBlank()) flowOf(null) else repo.observeChat(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val selectedChatMessages: StateFlow<List<MessageEntity>> = combine(
        _selectedChatId.flatMapLatest { id ->
            if (id.isNullOrBlank()) flowOf(emptyList()) else repo.observeMessages(id)
        },
        activePhone
    ) { msgs, myPhone ->
        if (myPhone.isNullOrBlank()) emptyList()
        else msgs.filter { msg ->
            val hiddenFor = JsonListCodec.decodeStrings(msg.deletedForNumbersJson)
            myPhone !in hiddenFor
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val selectedChatScheduled: StateFlow<List<ScheduledMessageEntity>> = combine(
        _selectedChatId,
        activePhone
    ) { chatId, phone -> chatId to phone }
        .flatMapLatest { (chatId, phone) ->
            if (chatId.isNullOrBlank() || phone.isNullOrBlank()) flowOf(emptyList())
            else repo.observeScheduledForChat(chatId, phone)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val quickReplies: StateFlow<List<QuickReplyEntity>> = activePhone
        .flatMapLatest { phone ->
            if (phone.isNullOrBlank()) flowOf(emptyList()) else repo.observeQuickReplies(phone)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            runCatching { repo.cleanupOrphanNonExistentNumbers() }
        }
        viewModelScope.launch {
            while (isActive) {
                runCatching { repo.processDueScheduledMessages() }
                delay(2000L)
            }
        }
    }

    fun emitMessage(text: String) {
        _toastEvents.tryEmit(text)
    }

    fun openChat(chatId: String) {
        _selectedChatId.value = chatId
        val myPhone = activePhone.value ?: return
        viewModelScope.launch {
            repo.markChatAsRead(chatId, myPhone)
        }
    }

    fun closeChat() {
        val id = _selectedChatId.value
        val myPhone = activePhone.value
        if (id != null && myPhone != null) {
            viewModelScope.launch {
                repo.setTypingState(id, null)
                repo.setRecordingState(id, null)
            }
        }
        audioPlayback.stop()
        _selectedChatId.value = null
    }

    fun createVirtualNumber(
        country: CountryInfo,
        areaCode: String,
        localNumber: String,
        displayName: String,
        pickedAvatarUri: Uri?,
        rawPassword: String? = null,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            val savedAvatar = pickedAvatarUri?.let {
                MediaStorageHelper.copyUriToInternalFile(app, it, "avatar", "jpg")
            }
            when (val res = repo.createVirtualNumber(country, areaCode, localNumber, displayName, savedAvatar, rawPassword)) {
                is CreateNumberResult.Success -> onSuccess()
                is CreateNumberResult.Error -> onError(res.message)
            }
        }
    }

    fun loginWithNumberAndPassword(
        country: CountryInfo,
        areaCode: String,
        localNumber: String,
        password: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            when (val res = repo.loginWithNumberAndPassword(country, areaCode, localNumber, password)) {
                is LoginNumberResult.Success -> onSuccess()
                is LoginNumberResult.Error -> onError(res.message)
            }
        }
    }

    fun setNumberPassword(
        phone: String,
        rawPassword: String,
        currentPassword: String? = null,
        onResult: (Boolean, String?) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            repo.setNumberPassword(phone, rawPassword, currentPassword)
                .onSuccess {
                    _toastEvents.tryEmit(
                        if (rawPassword.isBlank()) "Senha removida do número $phone"
                        else "Senha definida com segurança para $phone!"
                    )
                    onResult(true, null)
                }
                .onFailure {
                    val err = it.message ?: "Erro ao alterar senha"
                    _toastEvents.tryEmit(err)
                    onResult(false, err)
                }
        }
    }

    fun switchAccount(phoneNumber: String) {
        viewModelScope.launch {
            repo.setActiveAccount(phoneNumber)
            _toastEvents.tryEmit("Conectado ao número $phoneNumber")
        }
    }

    fun setDarkMode(enabled: Boolean) {
        viewModelScope.launch { repo.setDarkMode(enabled) }
    }

    fun setAppLanguage(languageCode: String) {
        viewModelScope.launch {
            repo.setAppLanguage(languageCode)
            _toastEvents.tryEmit("Idioma atualizado!")
        }
    }

    fun markOverlayPrompted() {
        viewModelScope.launch { repo.markOverlayPrompted() }
    }

    fun updateProfile(
        newPublicName: String,
        newBio: String,
        newAvatarPickedUri: Uri?,
        isOfflineSimulated: Boolean? = null
    ) {
        val phone = activePhone.value ?: return
        viewModelScope.launch {
            val savedUri = newAvatarPickedUri?.let {
                MediaStorageHelper.copyUriToInternalFile(app, it, "avatar", "jpg")
            }
            repo.updateProfile(phone, newPublicName, newBio, savedUri, isOfflineSimulated)
            _toastEvents.tryEmit("Perfil atualizado!")
        }
    }

    fun saveContactAlias(targetNumber: String, customName: String) {
        val myPhone = activePhone.value ?: return
        viewModelScope.launch {
            repo.saveOrUpdateContactAlias(myPhone, targetNumber, customName)
                .onSuccess { _toastEvents.tryEmit("Contato salvo como \"$customName\"") }
                .onFailure { _toastEvents.tryEmit(it.message ?: "Número não existe") }
        }
    }

    fun toggleBlockContact(targetNumber: String, block: Boolean) {
        val myPhone = activePhone.value ?: return
        viewModelScope.launch {
            repo.setContactBlocked(myPhone, targetNumber, block)
            _toastEvents.tryEmit(if (block) "Contato bloqueado" else "Contato desbloqueado")
        }
    }

    fun blockAndClearChat(targetNumber: String) {
        val myPhone = activePhone.value ?: return
        viewModelScope.launch {
            repo.blockAndClearChat(myPhone, targetNumber)
            closeChat()
            _toastEvents.tryEmit("Contato bloqueado e conversa apagada do histórico")
        }
    }

    fun isBlockedAnyDirection(targetNumber: String): Boolean {
        return (contactsMap.value[targetNumber]?.isBlocked == true) || (targetNumber in blockedByPeers.value)
    }

    fun startDirectChat(
        targetNumber: String,
        optionalAlias: String = "",
        onReady: (String) -> Unit,
        onError: (String) -> Unit = {}
    ) {
        val myPhone = activePhone.value ?: return
        if (targetNumber == myPhone) {
            val msg = "Você não pode adicionar seu próprio número."
            _toastEvents.tryEmit(msg)
            onError(msg)
            return
        }
        viewModelScope.launch {
            repo.getOrCreateDirectChat(myPhone, targetNumber)
                .onSuccess { chat ->
                    if (optionalAlias.isNotBlank()) {
                        repo.saveOrUpdateContactAlias(myPhone, targetNumber, optionalAlias)
                    }
                    onReady(chat.chatId)
                }
                .onFailure {
                    val err = it.message ?: "Este número não existe no ZapLivre."
                    _toastEvents.tryEmit(err)
                    onError(err)
                }
        }
    }

    fun lockChatWithPassword(chatId: String, rawPassword: String) {
        viewModelScope.launch {
            repo.lockChatWithPassword(chatId, rawPassword)
                .onSuccess { _toastEvents.tryEmit("Conversa trancada com senha!") }
                .onFailure { _toastEvents.tryEmit(it.message ?: "Erro ao trancar conversa") }
        }
    }

    fun unlockChatWithPassword(chatId: String, rawPassword: String) {
        viewModelScope.launch {
            repo.unlockChatWithPassword(chatId, rawPassword)
                .onSuccess { _toastEvents.tryEmit("Conversa destrancada!") }
                .onFailure { _toastEvents.tryEmit(it.message ?: "Senha incorreta") }
        }
    }

    fun verifyChatPassword(chatId: String, rawPassword: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            onResult(repo.verifyChatPassword(chatId, rawPassword))
        }
    }

    fun updateChatPreferences(
        chatId: String,
        isPinned: Boolean? = null,
        isMuted: Boolean? = null,
        disappearingHours: Int? = null,
        wallpaperIndex: Int? = null
    ) {
        viewModelScope.launch {
            repo.updateChatPreferences(chatId, isPinned, isMuted, disappearingHours, wallpaperIndex)
        }
    }

    fun clearChatHistory(chatId: String) {
        viewModelScope.launch {
            repo.clearChatHistory(chatId)
            _toastEvents.tryEmit("Mensagens da conversa limpas.")
        }
    }

    fun sendBroadcastMessage(recipientNumbers: List<String>, textContent: String, onDone: () -> Unit) {
        val myPhone = activePhone.value ?: return
        viewModelScope.launch {
            repo.sendBroadcastMessage(myPhone, recipientNumbers, textContent)
                .onSuccess { count ->
                    _toastEvents.tryEmit("Transmissão enviada para $count contato(s)!")
                    onDone()
                }
                .onFailure { _toastEvents.tryEmit(it.message ?: "Erro na transmissão") }
        }
    }

    fun scheduleMessage(chatId: String, textContent: String, delaySeconds: Long) {
        val myPhone = activePhone.value ?: return
        viewModelScope.launch {
            val targetTime = System.currentTimeMillis() + delaySeconds.coerceAtLeast(5L) * 1000L
            repo.scheduleMessage(chatId, myPhone, textContent, targetTime)
                .onSuccess { _toastEvents.tryEmit("Mensagem agendada!") }
                .onFailure { _toastEvents.tryEmit(it.message ?: "Erro ao agendar") }
        }
    }

    fun cancelScheduledMessage(scheduleId: String) {
        viewModelScope.launch {
            repo.cancelScheduledMessage(scheduleId)
            _toastEvents.tryEmit("Agendamento cancelado.")
        }
    }

    fun saveQuickReply(shortcut: String, messageText: String) {
        val myPhone = activePhone.value ?: return
        viewModelScope.launch {
            repo.saveQuickReply(myPhone, shortcut, messageText)
                .onSuccess { _toastEvents.tryEmit("Resposta rápida salva!") }
                .onFailure { _toastEvents.tryEmit(it.message ?: "Erro ao salvar atalho") }
        }
    }

    fun deleteQuickReply(replyId: String) {
        viewModelScope.launch { repo.deleteQuickReply(replyId) }
    }

    fun createGroup(
        title: String,
        rulesText: String,
        onlyAdminsCanSend: Boolean,
        avatarUri: Uri?,
        memberNumbers: List<String>,
        onReady: (String) -> Unit
    ) {
        val myPhone = activePhone.value ?: return
        viewModelScope.launch {
            val savedAvatar = avatarUri?.let {
                MediaStorageHelper.copyUriToInternalFile(app, it, "group", "jpg")
            }
            val group = repo.createGroup(myPhone, title, rulesText, onlyAdminsCanSend, savedAvatar, memberNumbers)
            onReady(group.chatId)
        }
    }

    fun updateGroupSettings(
        chatId: String,
        title: String,
        rulesText: String,
        onlyAdminsCanSend: Boolean,
        onlyAdminsCanEdit: Boolean,
        avatarUri: Uri?
    ) {
        val myPhone = activePhone.value ?: return
        viewModelScope.launch {
            val savedAvatar = avatarUri?.let {
                MediaStorageHelper.copyUriToInternalFile(app, it, "group", "jpg")
            }
            when (val res = repo.updateGroupInfo(chatId, myPhone, title, rulesText, onlyAdminsCanSend, onlyAdminsCanEdit, savedAvatar)) {
                GroupActionResult.Success -> _toastEvents.tryEmit("Grupo atualizado!")
                is GroupActionResult.Error -> _toastEvents.tryEmit(res.message)
            }
        }
    }

    fun toggleGroupAdmin(chatId: String, targetNumber: String, makeAdmin: Boolean) {
        val myPhone = activePhone.value ?: return
        viewModelScope.launch {
            when (val res = repo.promoteOrDemoteAdmin(chatId, myPhone, targetNumber, makeAdmin)) {
                GroupActionResult.Success -> _toastEvents.tryEmit(if (makeAdmin) "Promovido a admin" else "Removido de admin")
                is GroupActionResult.Error -> _toastEvents.tryEmit(res.message)
            }
        }
    }

    fun addGroupMember(
        chatId: String,
        targetNumber: String,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        val myPhone = activePhone.value ?: return
        viewModelScope.launch {
            when (val res = repo.addGroupMember(chatId, myPhone, targetNumber)) {
                GroupActionResult.Success -> {
                    _toastEvents.tryEmit("Participante adicionado")
                    onSuccess()
                }
                is GroupActionResult.Error -> {
                    _toastEvents.tryEmit(res.message)
                    onError(res.message)
                }
            }
        }
    }

    fun removeGroupMember(chatId: String, targetNumber: String) {
        val myPhone = activePhone.value ?: return
        viewModelScope.launch {
            when (val res = repo.removeGroupMember(chatId, myPhone, targetNumber)) {
                GroupActionResult.Success -> _toastEvents.tryEmit("Participante removido")
                is GroupActionResult.Error -> _toastEvents.tryEmit(res.message)
            }
        }
    }

    fun leaveGroup(chatId: String, onLeft: () -> Unit) {
        val myPhone = activePhone.value ?: return
        viewModelScope.launch {
            when (val res = repo.leaveGroup(chatId, myPhone)) {
                GroupActionResult.Success -> {
                    _toastEvents.tryEmit("Você saiu do grupo")
                    onLeft()
                }
                is GroupActionResult.Error -> _toastEvents.tryEmit(res.message)
            }
        }
    }

    fun setTyping(chatId: String, isTyping: Boolean) {
        val myPhone = activePhone.value ?: return
        viewModelScope.launch {
            repo.setTypingState(chatId, if (isTyping) myPhone else null)
        }
    }

    fun setRecording(chatId: String, isRecording: Boolean) {
        val myPhone = activePhone.value ?: return
        viewModelScope.launch {
            repo.setRecordingState(chatId, if (isRecording) myPhone else null)
        }
    }

    fun sendTextOrLinkMessage(
        chatId: String,
        text: String,
        replyTo: MessageEntity?,
        mentions: List<String>
    ) {
        val myPhone = activePhone.value ?: return
        val clean = text.trim()
        if (clean.isEmpty()) return
        val urlMatch = Regex("(https?://\\S+|www\\.\\S+)").find(clean)?.value
        val type = if (urlMatch != null) MessageType.LINK else MessageType.TEXT
        val normalizedUrl = urlMatch?.let { if (it.startsWith("http")) it else "https://$it" }

        viewModelScope.launch {
            val res = repo.sendMessage(
                chatId = chatId,
                senderNumber = myPhone,
                type = type,
                textContent = clean,
                linkUrl = normalizedUrl,
                replyTo = replyTo,
                mentions = mentions
            )
            res.onSuccess { msg ->
                notifyRecipientsIfNeeded(chatId, myPhone, msg.textContent)
            }.onFailure { err ->
                _toastEvents.tryEmit(err.message ?: "Erro ao enviar mensagem")
            }
        }
    }

    fun sendPhotoOrVideoMessage(
        chatId: String,
        uri: Uri,
        isVideo: Boolean,
        caption: String,
        replyTo: MessageEntity?,
        alreadyInternalFile: Boolean = false,
        isViewOnce: Boolean = false
    ) {
        val myPhone = activePhone.value ?: return
        viewModelScope.launch {
            val stored = if (alreadyInternalFile) {
                uri.toString()
            } else {
                MediaStorageHelper.copyUriToInternalFile(
                    app, uri,
                    if (isVideo) "vid" else "img",
                    if (isVideo) "mp4" else "jpg"
                )
            }
            if (stored == null) {
                _toastEvents.tryEmit("Não foi possível salvar a mídia.")
                return@launch
            }
            val duration = if (isVideo) MediaStorageHelper.getVideoDurationMs(app, Uri.parse(stored)) else 0L
            val res = repo.sendMessage(
                chatId = chatId,
                senderNumber = myPhone,
                type = if (isVideo) MessageType.VIDEO else MessageType.IMAGE,
                textContent = caption.trim(),
                mediaUri = stored,
                mediaDurationMs = duration,
                replyTo = replyTo,
                isViewOnce = isViewOnce
            )
            res.onFailure { _toastEvents.tryEmit(it.message ?: "Erro ao enviar mídia") }
        }
    }

    fun openViewOnceMedia(messageId: String, onReadyToView: (MessageEntity) -> Unit) {
        viewModelScope.launch {
            repo.consumeViewOnceMedia(messageId)
                .onSuccess { consumedMsg -> onReadyToView(consumedMsg) }
                .onFailure { _toastEvents.tryEmit(it.message ?: "Mídia única já foi aberta.") }
        }
    }

    fun sendDocumentOrPhoneAudio(
        chatId: String,
        uri: Uri,
        asAudioMessage: Boolean,
        replyTo: MessageEntity?
    ) {
        val myPhone = activePhone.value ?: return
        viewModelScope.launch {
            val imported = withContext(Dispatchers.IO) {
                MediaStorageHelper.importFileWithSizeLimit(app, uri, MediaStorageHelper.MAX_AUDIO_BYTES)
            }
            when (imported) {
                is FileImportResult.Error -> _toastEvents.tryEmit(imported.message)
                is FileImportResult.Success -> {
                    val info = imported.info
                    if (asAudioMessage) {
                        val durMs = withContext(Dispatchers.IO) {
                            MediaStorageHelper.getAudioDurationMs(app, Uri.parse(info.internalUri))
                        }
                        repo.sendMessage(
                            chatId = chatId,
                            senderNumber = myPhone,
                            type = MessageType.AUDIO,
                            textContent = info.fileName,
                            mediaUri = info.internalUri,
                            mediaDurationMs = durMs,
                            fileName = info.fileName,
                            fileSizeBytes = info.sizeBytes,
                            fileMimeType = info.mimeType,
                            replyTo = replyTo
                        ).onFailure { _toastEvents.tryEmit(it.message ?: "Erro ao enviar áudio") }
                    } else {
                        repo.sendMessage(
                            chatId = chatId,
                            senderNumber = myPhone,
                            type = MessageType.DOCUMENT,
                            textContent = info.fileName,
                            mediaUri = info.internalUri,
                            fileName = info.fileName,
                            fileSizeBytes = info.sizeBytes,
                            fileMimeType = info.mimeType,
                            replyTo = replyTo
                        ).onFailure { _toastEvents.tryEmit(it.message ?: "Erro ao enviar arquivo") }
                    }
                }
            }
        }
    }

    fun sendVoiceMessage(chatId: String, fileUri: String, durationMs: Long, replyTo: MessageEntity?) {
        val myPhone = activePhone.value ?: return
        viewModelScope.launch {
            val res = repo.sendMessage(
                chatId = chatId,
                senderNumber = myPhone,
                type = MessageType.AUDIO,
                mediaUri = fileUri,
                mediaDurationMs = durationMs,
                replyTo = replyTo
            )
            res.onFailure { _toastEvents.tryEmit(it.message ?: "Erro ao enviar áudio") }
        }
    }

    fun sendStickerMessage(chatId: String, sticker: StickerEntity, replyTo: MessageEntity?) {
        val myPhone = activePhone.value ?: return
        viewModelScope.launch {
            val res = repo.sendMessage(
                chatId = chatId,
                senderNumber = myPhone,
                type = MessageType.STICKER,
                mediaUri = sticker.mediaUri,
                mediaDurationMs = sticker.durationMs,
                stickerHasAudio = sticker.hasAudio,
                stickerOverlayText = sticker.overlayText,
                replyTo = replyTo,
                stickerId = sticker.stickerId,
                stickerAudioUri = sticker.audioUri,
                stickerAudioTitle = sticker.audioTitle,
                stickerAudioStartMs = sticker.audioStartMs,
                stickerAudioEndMs = sticker.audioEndMs
            )
            res.onFailure { _toastEvents.tryEmit(it.message ?: "Erro ao enviar figurinha") }
        }
    }

    fun sendLocationMessage(
        chatId: String,
        latitude: Double,
        longitude: Double,
        label: String,
        liveDurationMinutes: Int?,
        replyTo: MessageEntity?
    ) {
        val myPhone = activePhone.value ?: return
        viewModelScope.launch {
            val res = repo.sendMessage(
                chatId = chatId,
                senderNumber = myPhone,
                type = if (liveDurationMinutes != null) MessageType.LOCATION_LIVE else MessageType.LOCATION_FIXED,
                latitude = latitude,
                longitude = longitude,
                locationLabel = label,
                liveLocationDurationMinutes = liveDurationMinutes,
                replyTo = replyTo
            )
            res.onFailure { _toastEvents.tryEmit(it.message ?: "Erro ao enviar localização") }
        }
    }

    fun sendPollMessage(
        chatId: String,
        question: String,
        options: List<String>,
        allowMultiple: Boolean,
        replyTo: MessageEntity?
    ) {
        val myPhone = activePhone.value ?: return
        viewModelScope.launch {
            val res = repo.sendMessage(
                chatId = chatId,
                senderNumber = myPhone,
                type = MessageType.POLL,
                pollQuestion = question.trim(),
                pollOptionTexts = options,
                pollAllowMultiple = allowMultiple,
                replyTo = replyTo
            )
            res.onFailure { _toastEvents.tryEmit(it.message ?: "Erro ao enviar enquete") }
        }
    }

    fun votePoll(messageId: String, optionId: String) {
        val myPhone = activePhone.value ?: return
        viewModelScope.launch {
            repo.voteOnPoll(messageId, myPhone, optionId)
        }
    }

    fun toggleReaction(messageId: String, emoji: String) {
        val myPhone = activePhone.value ?: return
        viewModelScope.launch {
            repo.toggleReaction(messageId, myPhone, emoji)
        }
    }

    fun toggleStarMessage(messageId: String) {
        val myPhone = activePhone.value ?: return
        viewModelScope.launch {
            val starred = repo.toggleStarMessage(messageId, myPhone)
            _toastEvents.tryEmit(if (starred) "Adicionada às favoritas" else "Removida das favoritas")
        }
    }

    fun togglePinMessage(messageId: String) {
        viewModelScope.launch {
            val pinned = repo.togglePinMessage(messageId)
            _toastEvents.tryEmit(if (pinned) "Mensagem fixada no topo" else "Mensagem desfixada")
        }
    }

    fun forwardMessage(messageId: String, targetChatId: String) {
        val myPhone = activePhone.value ?: return
        viewModelScope.launch {
            repo.forwardMessage(messageId, targetChatId, myPhone)
                .onSuccess { _toastEvents.tryEmit("Mensagem encaminhada!") }
                .onFailure { _toastEvents.tryEmit(it.message ?: "Erro ao encaminhar") }
        }
    }

    fun editMessage(messageId: String, newText: String) {
        val myPhone = activePhone.value ?: return
        viewModelScope.launch {
            repo.editMessage(messageId, myPhone, newText)
                .onSuccess { _toastEvents.tryEmit("Mensagem editada") }
                .onFailure { _toastEvents.tryEmit(it.message ?: "Não foi possível editar") }
        }
    }

    fun deleteMessageForEveryone(messageId: String) {
        val myPhone = activePhone.value ?: return
        viewModelScope.launch {
            repo.deleteMessageForEveryone(messageId, myPhone)
                .onSuccess { _toastEvents.tryEmit("Apagada para todos") }
                .onFailure { _toastEvents.tryEmit(it.message ?: "Não foi possível apagar") }
        }
    }

    fun deleteMessageForMe(messageId: String) {
        val myPhone = activePhone.value ?: return
        viewModelScope.launch {
            repo.deleteMessageForMe(messageId, myPhone)
            _toastEvents.tryEmit("Apagada para você")
        }
    }

    fun searchGlobalMusic(query: String) {
        viewModelScope.launch {
            _isSearchingMusic.value = true
            _musicSearchError.value = null
            musicRepo.searchSongs(query)
                .onSuccess { list ->
                    _musicResults.value = list
                    if (list.isEmpty() && query.isNotBlank()) {
                        _musicSearchError.value = "Nenhuma música encontrada para \"$query\"."
                    }
                }
                .onFailure { err ->
                    _musicSearchError.value = err.message ?: "Sem conexão para buscar músicas."
                }
            _isSearchingMusic.value = false
        }
    }

    fun createStory(
        pickedUri: Uri,
        isVideo: Boolean,
        caption: String,
        audienceMode: StoryAudienceMode,
        selectedNumbers: List<String>,
        musicTrack: MusicTrack? = null,
        musicStartMs: Long = 0L,
        musicEndMs: Long = 30_000L
    ) {
        val myPhone = activePhone.value ?: return
        viewModelScope.launch {
            val stored = MediaStorageHelper.copyUriToInternalFile(
                app, pickedUri,
                if (isVideo) "story_v" else "story_i",
                if (isVideo) "mp4" else "jpg"
            )
            if (stored == null) {
                _toastEvents.tryEmit("Erro ao salvar mídia do story.")
                return@launch
            }
            repo.createStory(
                authorNumber = myPhone,
                mediaUri = stored,
                isVideo = isVideo,
                caption = caption,
                audienceMode = audienceMode,
                audienceNumbers = selectedNumbers,
                musicTrack = musicTrack,
                musicStartMs = musicStartMs,
                musicEndMs = musicEndMs
            )
            _toastEvents.tryEmit("Story publicado!")
        }
    }

    fun markStoryViewed(storyId: String) {
        val myPhone = activePhone.value ?: return
        viewModelScope.launch {
            repo.markStoryViewed(storyId, myPhone)
        }
    }

    fun createImageSticker(
        baseImageUri: Uri?,
        overlayText: String,
        textColorInt: Int,
        strokes: List<StrokePath>,
        musicTrack: MusicTrack? = null,
        localAudioUri: Uri? = null,
        audioStartMs: Long = 0L,
        audioEndMs: Long = 30_000L,
        onDone: () -> Unit
    ) {
        val myPhone = activePhone.value ?: return
        viewModelScope.launch {
            val rendered = MediaStorageHelper.renderStickerBitmapToFile(
                app, baseImageUri, overlayText, textColorInt, strokes
            )
            if (rendered == null) {
                _toastEvents.tryEmit("Erro ao gerar figurinha.")
                return@launch
            }
            var resolvedAudioUri: String? = null
            var resolvedAudioTitle: String? = null
            if (musicTrack != null) {
                resolvedAudioUri = musicTrack.previewUrl
                resolvedAudioTitle = "${musicTrack.title} • ${musicTrack.artist}"
            } else if (localAudioUri != null) {
                when (val imported = withContext(Dispatchers.IO) {
                    MediaStorageHelper.importFileWithSizeLimit(app, localAudioUri, MediaStorageHelper.MAX_AUDIO_BYTES)
                }) {
                    is FileImportResult.Error -> {
                        _toastEvents.tryEmit(imported.message)
                        return@launch
                    }
                    is FileImportResult.Success -> {
                        resolvedAudioUri = imported.info.internalUri
                        resolvedAudioTitle = imported.info.fileName
                    }
                }
            }
            val hasSound = !resolvedAudioUri.isNullOrBlank()
            repo.createSticker(
                creatorNumber = myPhone,
                mediaUri = rendered,
                overlayText = overlayText,
                isVideo = false,
                durationMs = 0L,
                hasAudio = hasSound,
                audioUri = resolvedAudioUri,
                audioTitle = resolvedAudioTitle,
                audioStartMs = audioStartMs,
                audioEndMs = if (hasSound) audioEndMs.coerceAtLeast(audioStartMs + 1000L) else 0L
            )
                .onSuccess {
                    _toastEvents.tryEmit("Figurinha criada!")
                    onDone()
                }
                .onFailure { _toastEvents.tryEmit(it.message ?: "Erro") }
        }
    }

    fun createVideoSticker(
        videoUri: Uri,
        overlayText: String,
        withAudio: Boolean,
        musicTrack: MusicTrack? = null,
        localAudioUri: Uri? = null,
        audioStartMs: Long = 0L,
        audioEndMs: Long = 30_000L,
        onDone: () -> Unit
    ) {
        val myPhone = activePhone.value ?: return
        viewModelScope.launch {
            val durMs = MediaStorageHelper.getVideoDurationMs(app, videoUri)
            if (durMs > 20_000L) {
                _toastEvents.tryEmit("O vídeo da figurinha deve ter no máximo 20 segundos (esse tem ${durMs / 1000}s).")
                return@launch
            }
            val stored = MediaStorageHelper.copyUriToInternalFile(app, videoUri, "stk_vid", "mp4")
            if (stored == null) {
                _toastEvents.tryEmit("Erro ao salvar figurinha de vídeo.")
                return@launch
            }
            var resolvedAudioUri: String? = null
            var resolvedAudioTitle: String? = null
            if (musicTrack != null) {
                resolvedAudioUri = musicTrack.previewUrl
                resolvedAudioTitle = "${musicTrack.title} • ${musicTrack.artist}"
            } else if (localAudioUri != null) {
                when (val imported = withContext(Dispatchers.IO) {
                    MediaStorageHelper.importFileWithSizeLimit(app, localAudioUri, MediaStorageHelper.MAX_AUDIO_BYTES)
                }) {
                    is FileImportResult.Error -> {
                        _toastEvents.tryEmit(imported.message)
                        return@launch
                    }
                    is FileImportResult.Success -> {
                        resolvedAudioUri = imported.info.internalUri
                        resolvedAudioTitle = imported.info.fileName
                    }
                }
            }
            val effectiveAudio = withAudio || !resolvedAudioUri.isNullOrBlank()
            repo.createSticker(
                creatorNumber = myPhone,
                mediaUri = stored,
                overlayText = overlayText,
                isVideo = true,
                durationMs = durMs,
                hasAudio = effectiveAudio,
                audioUri = resolvedAudioUri,
                audioTitle = resolvedAudioTitle,
                audioStartMs = audioStartMs,
                audioEndMs = if (!resolvedAudioUri.isNullOrBlank()) audioEndMs.coerceAtLeast(audioStartMs + 1000L) else 0L
            )
                .onSuccess {
                    _toastEvents.tryEmit("Figurinha de vídeo criada!")
                    onDone()
                }
                .onFailure { _toastEvents.tryEmit(it.message ?: "Erro") }
        }
    }

    fun toggleFavoriteSticker(stickerId: String?, mediaUri: String? = null) {
        val myPhone = activePhone.value ?: return
        viewModelScope.launch {
            repo.toggleFavoriteSticker(stickerId, mediaUri, myPhone)
                .onSuccess { added ->
                    _toastEvents.tryEmit(if (added) "Figurinha salva nas Favoritas!" else "Removida das Favoritas")
                }
                .onFailure { _toastEvents.tryEmit(it.message ?: "Erro ao favoritar figurinha") }
        }
    }

    fun startCall(targetNumber: String, isVideo: Boolean) {
        val me = activeAccount.value ?: return
        val targetAcc = allAccounts.value.find { it.phoneNumber == targetNumber }
        val alias = contactsMap.value[targetNumber]
        val displayName = alias?.customSavedName?.takeIf { it.isNotBlank() }
            ?: targetAcc?.let { "~${it.publicName}" }
            ?: targetNumber
        val blocked = (alias?.isBlocked == true) || (targetNumber in blockedByPeers.value)

        when (val res = CallCoordinator.startOutgoingCall(
            callerNumber = me.phoneNumber,
            callerName = me.publicName,
            callerAvatarUri = if (blocked) null else me.avatarUri,
            calleeNumber = targetNumber,
            calleeName = displayName,
            calleeAvatarUri = if (blocked) null else targetAcc?.avatarUri,
            isVideo = isVideo,
            isBlocked = blocked
        )) {
            CallStartResult.Started -> Unit
            is CallStartResult.Blocked -> _toastEvents.tryEmit(res.reason)
        }
    }

    fun simulateIncomingCallFrom(targetNumber: String, isVideo: Boolean) {
        val me = activeAccount.value ?: return
        val targetAcc = allAccounts.value.find { it.phoneNumber == targetNumber }
        val alias = contactsMap.value[targetNumber]
        val displayName = alias?.customSavedName?.takeIf { it.isNotBlank() }
            ?: targetAcc?.let { "~${it.publicName}" }
            ?: targetNumber
        val blocked = isBlockedAnyDirection(targetNumber)
        if (blocked) {
            _toastEvents.tryEmit("Ligação bloqueada.")
            return
        }

        when (val res = CallCoordinator.triggerIncomingCall(
            fromNumber = targetNumber,
            fromName = displayName,
            fromAvatarUri = targetAcc?.avatarUri,
            toNumber = me.phoneNumber,
            toName = me.publicName,
            toAvatarUri = me.avatarUri,
            isVideo = isVideo
        )) {
            CallStartResult.Started -> Unit
            is CallStartResult.Blocked -> _toastEvents.tryEmit(res.reason)
        }
    }

    fun resolveName(targetNumber: String): String {
        if (targetNumber == activePhone.value) return "Você"
        val alias = contactsMap.value[targetNumber]?.customSavedName
        if (!alias.isNullOrBlank()) return alias
        val acc = allAccounts.value.find { it.phoneNumber == targetNumber }
        return acc?.let { "~${it.publicName}" } ?: targetNumber
    }

    fun resolveAvatar(targetNumber: String): String? {
        if (isBlockedAnyDirection(targetNumber)) return null
        return allAccounts.value.find { it.phoneNumber == targetNumber }?.avatarUri
    }

    private fun notifyRecipientsIfNeeded(chatId: String, senderNumber: String, preview: String) {
        val senderName = allAccounts.value.find { it.phoneNumber == senderNumber }?.publicName ?: senderNumber
        CallNotificationHelper.showMessageNotification(app, chatId, senderName, preview)
    }
}

fun formatFixedTime(millis: Long, timeZoneId: String = TimeZone.getDefault().id): String {
    if (millis <= 0L) return ""
    val fmt = SimpleDateFormat("HH:mm", Locale.getDefault()).apply {
        timeZone = TimeZone.getTimeZone(timeZoneId)
    }
    return fmt.format(Date(millis))
}

fun formatDurationSeconds(ms: Long): String {
    val totalSecs = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSecs / 60
    val secs = totalSecs % 60
    return "%d:%02d".format(mins, secs)
}
