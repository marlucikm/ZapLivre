package com.example.data

import com.example.data.local.CallLogEntity
import com.example.data.local.ChatEntity
import com.example.data.local.ContactAliasEntity
import com.example.data.local.MessageEntity
import com.example.data.local.QuickReplyEntity
import com.example.data.local.ScheduledMessageEntity
import com.example.data.local.SessionPreferences
import com.example.data.local.StickerEntity
import com.example.data.local.StoryEntity
import com.example.data.local.UserAccountEntity
import com.example.data.local.ZapDao
import com.example.data.model.CountryInfo
import com.example.data.model.JsonListCodec
import com.example.data.model.MessageStatus
import com.example.data.model.MessageType
import com.example.data.model.MusicTrack
import com.example.data.model.PollOption
import com.example.data.model.StoryAudienceMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import java.util.UUID

sealed class CreateNumberResult {
    data class Success(val account: UserAccountEntity) : CreateNumberResult()
    data class Error(val message: String) : CreateNumberResult()
}

sealed class LoginNumberResult {
    data class Success(val account: UserAccountEntity) : LoginNumberResult()
    data class Error(val message: String) : LoginNumberResult()
}

sealed class GroupActionResult {
    data object Success : GroupActionResult()
    data class Error(val message: String) : GroupActionResult()
}

class ZapRepository(
    private val dao: ZapDao,
    private val sessionPrefs: SessionPreferences
) {
    companion object {
        const val TEN_MINUTES_MS = 10 * 60 * 1000L
        const val TWENTY_FOUR_HOURS_MS = 24 * 60 * 60 * 1000L
        const val MAX_STICKER_VIDEO_MS = 20_000L
    }

    val activePhoneFlow: Flow<String?> = sessionPrefs.activePhoneFlow
    val darkModeFlow: Flow<Boolean?> = sessionPrefs.darkModeFlow
    val overlayPromptedFlow: Flow<Boolean> = sessionPrefs.overlayPromptedFlow
    val appLanguageFlow: Flow<String> = sessionPrefs.appLanguageFlow

    fun observeAllAccounts(): Flow<List<UserAccountEntity>> = dao.observeAllAccounts()
    fun observeAccount(phone: String): Flow<UserAccountEntity?> = dao.observeAccount(phone)
    fun observeContacts(ownerPhone: String): Flow<List<ContactAliasEntity>> = dao.observeContactsFor(ownerPhone)
    fun observeContactsWhoBlockedMe(myPhone: String): Flow<List<ContactAliasEntity>> = dao.observeContactsWhoBlockedMe(myPhone)
    fun observeAllChats(): Flow<List<ChatEntity>> = dao.observeAllChats()
    fun observeChat(chatId: String): Flow<ChatEntity?> = dao.observeChat(chatId)
    fun observeMessages(chatId: String): Flow<List<MessageEntity>> = dao.observeMessages(chatId)
    fun observeStarredMessages(phone: String): Flow<List<MessageEntity>> = dao.observeStarredMessages(phone)
    fun observeActiveStories(): Flow<List<StoryEntity>> = dao.observeActiveStories(System.currentTimeMillis())
    fun observeAllStickers(): Flow<List<StickerEntity>> = dao.observeAllStickers()
    fun observeCallLogs(phone: String): Flow<List<CallLogEntity>> = dao.observeCallLogsFor(phone)
    fun observeScheduledForChat(chatId: String, senderNumber: String): Flow<List<ScheduledMessageEntity>> =
        dao.observeScheduledForChat(chatId, senderNumber)
    fun observeQuickReplies(ownerNumber: String): Flow<List<QuickReplyEntity>> =
        dao.observeQuickReplies(ownerNumber)

    fun formatCanonicalPhone(countryCode: String, areaCode: String, rawNumber: String): String {
        val cleanArea = areaCode.filter { it.isDigit() }
        val cleanNum = rawNumber.filter { it.isDigit() }
        return "$countryCode $cleanArea $cleanNum".trim()
    }

    fun directChatId(phoneA: String, phoneB: String): String {
        val sorted = listOf(phoneA, phoneB).sorted()
        return "dm__${sorted[0]}__${sorted[1]}"
    }

    suspend fun setActiveAccount(phone: String) {
        sessionPrefs.setActivePhone(phone)
        val acc = dao.getAccount(phone)
        if (acc != null && !acc.isOfflineSimulated) {
            deliverPendingMessagesFor(phone)
        }
        dao.purgeExpiredMessages(System.currentTimeMillis())
    }

    suspend fun setDarkMode(enabled: Boolean) {
        sessionPrefs.setDarkMode(enabled)
    }

    suspend fun setAppLanguage(languageCode: String) {
        sessionPrefs.setAppLanguage(languageCode)
    }

    suspend fun markOverlayPrompted() {
        sessionPrefs.setOverlayPrompted()
    }

    suspend fun cleanupOrphanNonExistentNumbers(): Int {
        val validPhones = dao.getAllAccountPhones().toSet()
        if (validPhones.isEmpty()) return 0
        var removedCount = 0

        dao.getAllAliasesSnapshot().forEach { alias ->
            if (alias.ownerNumber !in validPhones || alias.targetNumber !in validPhones) {
                dao.deleteContactAlias(alias.ownerNumber, alias.targetNumber)
                removedCount++
            }
        }

        dao.getAllChatsSnapshot().forEach { chat ->
            if (!chat.isGroup) {
                if (chat.participant1 !in validPhones || chat.participant2 !in validPhones) {
                    dao.clearChatMessages(chat.chatId)
                    dao.deleteChat(chat.chatId)
                    removedCount++
                }
            } else {
                val origMembers = JsonListCodec.decodeStrings(chat.participantNumbersJson)
                val validMembers = origMembers.filter { it in validPhones }
                if (validMembers.isEmpty()) {
                    dao.clearChatMessages(chat.chatId)
                    dao.deleteChat(chat.chatId)
                    removedCount++
                } else if (validMembers.size != origMembers.size) {
                    val validAdmins = JsonListCodec.decodeStrings(chat.adminNumbersJson)
                        .filter { it in validPhones }
                        .toMutableList()
                    val newOwner = if (chat.ownerNumber in validPhones) chat.ownerNumber else validMembers.first()
                    if (newOwner !in validAdmins) validAdmins.add(0, newOwner)
                    dao.upsertChat(
                        chat.copy(
                            ownerNumber = newOwner,
                            participantNumbersJson = JsonListCodec.encodeOrderedStrings(validMembers),
                            adminNumbersJson = JsonListCodec.encodeOrderedStrings(validAdmins)
                        )
                    )
                    removedCount += (origMembers.size - validMembers.size)
                }
            }
        }
        return removedCount
    }

    suspend fun createVirtualNumber(
        country: CountryInfo,
        areaCode: String,
        localNumber: String,
        displayName: String,
        avatarUri: String?,
        rawPassword: String? = null
    ): CreateNumberResult {
        val cleanArea = areaCode.filter { it.isDigit() }
        val cleanLocal = localNumber.filter { it.isDigit() }
        val cleanName = displayName.trim()

        if (cleanArea.isEmpty()) {
            return CreateNumberResult.Error("Informe o DDD ou código de área (ex: 47, 81).")
        }
        if (cleanLocal.length < 4) {
            return CreateNumberResult.Error("Digite pelo menos 4 dígitos para o número virtual.")
        }
        if (cleanName.isEmpty()) {
            return CreateNumberResult.Error("Informe o nome que aparecerá no seu perfil.")
        }

        val fullPhone = formatCanonicalPhone(country.dialCode, cleanArea, cleanLocal)
        if (dao.countByPhone(fullPhone) > 0) {
            return CreateNumberResult.Error("Esse número virtual já existe! Use 'Entrar com Número + Senha' ou escolha outro número.")
        }

        val hashed = rawPassword?.takeIf { it.isNotEmpty() }?.let { PasswordHasher.hashPassword(it) }

        val account = UserAccountEntity(
            phoneNumber = fullPhone,
            countryCode = country.dialCode,
            countryName = country.name,
            areaCode = cleanArea,
            localNumber = cleanLocal,
            publicName = cleanName,
            avatarUri = avatarUri,
            createdAtMillis = System.currentTimeMillis(),
            passwordHash = hashed
        )
        dao.insertAccount(account)
        sessionPrefs.setActivePhone(fullPhone)
        return CreateNumberResult.Success(account)
    }

    suspend fun loginWithNumberAndPassword(
        country: CountryInfo,
        areaCode: String,
        localNumber: String,
        rawPassword: String
    ): LoginNumberResult {
        val cleanArea = areaCode.filter { it.isDigit() }
        val cleanLocal = localNumber.filter { it.isDigit() }
        if (cleanArea.isEmpty() || cleanLocal.length < 4) {
            return LoginNumberResult.Error("Preencha o DDD e todos os dígitos do número corretamente.")
        }
        val fullPhone = formatCanonicalPhone(country.dialCode, cleanArea, cleanLocal)
        val account = dao.getAccount(fullPhone)
            ?: return LoginNumberResult.Error("Número $fullPhone não encontrado neste aparelho.")

        if (account.passwordHash.isNullOrBlank()) {
            return LoginNumberResult.Error("Este número ainda não tem senha definida. Defina uma senha nas Configurações do número.")
        }
        if (!PasswordHasher.verifyPassword(rawPassword, account.passwordHash)) {
            return LoginNumberResult.Error("Senha incorreta para o número $fullPhone.")
        }

        sessionPrefs.setActivePhone(fullPhone)
        if (!account.isOfflineSimulated) {
            deliverPendingMessagesFor(fullPhone)
        }
        return LoginNumberResult.Success(account)
    }

    suspend fun setNumberPassword(
        phone: String,
        rawPassword: String,
        currentPassword: String? = null
    ): Result<Unit> {
        val account = dao.getAccount(phone) ?: return Result.failure(IllegalStateException("Número não encontrado."))
        if (!account.passwordHash.isNullOrBlank()) {
            if (currentPassword.isNullOrEmpty()) {
                return Result.failure(IllegalStateException("Digite a senha atual primeiro."))
            }
            if (!PasswordHasher.verifyPassword(currentPassword, account.passwordHash)) {
                return Result.failure(IllegalStateException("Senha atual incorreta."))
            }
        }
        if (rawPassword.isBlank()) {
            dao.updateAccount(account.copy(passwordHash = null))
            return Result.success(Unit)
        }
        val hashed = PasswordHasher.hashPassword(rawPassword)
        dao.updateAccount(account.copy(passwordHash = hashed))
        return Result.success(Unit)
    }

    suspend fun updateProfile(
        phone: String,
        newPublicName: String,
        newBio: String,
        newAvatarUri: String?,
        isOfflineSimulated: Boolean? = null
    ) {
        val current = dao.getAccount(phone) ?: return
        val updated = current.copy(
            publicName = newPublicName.trim().ifEmpty { current.publicName },
            bio = newBio.trim(),
            avatarUri = newAvatarUri ?: current.avatarUri,
            isOfflineSimulated = isOfflineSimulated ?: current.isOfflineSimulated
        )
        dao.updateAccount(updated)
        if (isOfflineSimulated == false) {
            deliverPendingMessagesFor(phone)
        }
    }

    suspend fun saveOrUpdateContactAlias(
        ownerNumber: String,
        targetNumber: String,
        customSavedName: String,
        isBlocked: Boolean? = null
    ): Result<Unit> {
        if (dao.getAccount(targetNumber) == null) {
            return Result.failure(IllegalStateException("O número $targetNumber não existe no ZapLivre. Só é possível adicionar números existentes."))
        }
        val existing = dao.getContactAlias(ownerNumber, targetNumber)
        val entry = ContactAliasEntity(
            id = "${ownerNumber}__${targetNumber}",
            ownerNumber = ownerNumber,
            targetNumber = targetNumber,
            customSavedName = customSavedName.trim(),
            isBlocked = isBlocked ?: existing?.isBlocked ?: false,
            updatedAtMillis = System.currentTimeMillis()
        )
        dao.upsertContactAlias(entry)
        return Result.success(Unit)
    }

    suspend fun setContactBlocked(ownerNumber: String, targetNumber: String, blocked: Boolean) {
        if (dao.getAccount(targetNumber) == null) return
        val existing = dao.getContactAlias(ownerNumber, targetNumber)
        val targetAcc = dao.getAccount(targetNumber)
        val entry = ContactAliasEntity(
            id = "${ownerNumber}__${targetNumber}",
            ownerNumber = ownerNumber,
            targetNumber = targetNumber,
            customSavedName = existing?.customSavedName ?: targetAcc?.publicName ?: targetNumber,
            isBlocked = blocked,
            updatedAtMillis = System.currentTimeMillis()
        )
        dao.upsertContactAlias(entry)
    }

    suspend fun blockAndClearChat(ownerNumber: String, targetNumber: String) {
        setContactBlocked(ownerNumber, targetNumber, true)
        val chatId = directChatId(ownerNumber, targetNumber)
        val msgs = dao.getUnreadMessagesForReader(chatId, ownerNumber) // ensure no dangling read checks
        // Hide all existing messages for ownerNumber and remove chat from chats history if cleared
        dao.clearChatMessages(chatId)
        dao.deleteChat(chatId)
    }

    suspend fun isBlockedBetween(sender: String, recipient: String): Boolean {
        val recipientBlockedSender = dao.getContactAlias(recipient, sender)?.isBlocked == true
        val senderBlockedRecipient = dao.getContactAlias(sender, recipient)?.isBlocked == true
        return recipientBlockedSender || senderBlockedRecipient
    }

    suspend fun getOrCreateDirectChat(currentNumber: String, targetNumber: String): Result<ChatEntity> {
        if (dao.getAccount(targetNumber) == null) {
            return Result.failure(IllegalStateException("O número $targetNumber não existe! Só é possível adicionar números que já existem."))
        }
        val chatId = directChatId(currentNumber, targetNumber)
        val existing = dao.getChat(chatId)
        if (existing != null) return Result.success(existing)
        val sorted = listOf(currentNumber, targetNumber).sorted()
        val created = ChatEntity(
            chatId = chatId,
            isGroup = false,
            title = "",
            participantNumbersJson = JsonListCodec.encodeOrderedStrings(sorted),
            participant1 = sorted[0],
            participant2 = sorted[1],
            lastMessageTimestamp = System.currentTimeMillis()
        )
        dao.upsertChat(created)
        return Result.success(created)
    }

    suspend fun lockChatWithPassword(chatId: String, rawPassword: String): Result<Unit> {
        val chat = dao.getChat(chatId) ?: return Result.failure(IllegalStateException("Conversa não encontrada."))
        if (rawPassword.isBlank()) {
            return Result.failure(IllegalStateException("Digite uma senha ou PIN para trancar a conversa."))
        }
        dao.upsertChat(chat.copy(isLocked = true, lockPasswordHash = PasswordHasher.hashPassword(rawPassword)))
        return Result.success(Unit)
    }

    suspend fun unlockChatWithPassword(chatId: String, rawPassword: String): Result<Unit> {
        val chat = dao.getChat(chatId) ?: return Result.failure(IllegalStateException("Conversa não encontrada."))
        if (!chat.isLocked) return Result.success(Unit)
        if (!PasswordHasher.verifyPassword(rawPassword, chat.lockPasswordHash)) {
            return Result.failure(IllegalStateException("Senha da conversa incorreta."))
        }
        dao.upsertChat(chat.copy(isLocked = false, lockPasswordHash = null))
        return Result.success(Unit)
    }

    suspend fun verifyChatPassword(chatId: String, rawPassword: String): Boolean {
        val chat = dao.getChat(chatId) ?: return false
        if (!chat.isLocked) return true
        return PasswordHasher.verifyPassword(rawPassword, chat.lockPasswordHash)
    }

    suspend fun updateChatPreferences(
        chatId: String,
        isPinned: Boolean? = null,
        isMuted: Boolean? = null,
        disappearingHours: Int? = null,
        wallpaperIndex: Int? = null
    ) {
        val chat = dao.getChat(chatId) ?: return
        dao.upsertChat(
            chat.copy(
                isPinned = isPinned ?: chat.isPinned,
                isMuted = isMuted ?: chat.isMuted,
                disappearingDurationHours = disappearingHours ?: chat.disappearingDurationHours,
                wallpaperIndex = wallpaperIndex ?: chat.wallpaperIndex
            )
        )
    }

    suspend fun clearChatHistory(chatId: String) {
        dao.clearChatMessages(chatId)
        dao.getChat(chatId)?.let { chat ->
            dao.upsertChat(chat.copy(lastMessagePreview = "Conversa limpa"))
        }
    }

    suspend fun createGroup(
        creatorNumber: String,
        title: String,
        rulesText: String,
        onlyAdminsCanSend: Boolean,
        avatarUri: String?,
        memberNumbers: List<String>
    ): ChatEntity {
        val validMembers = memberNumbers.filter { dao.getAccount(it) != null }
        val orderedMembers = (listOf(creatorNumber) + validMembers).distinct()
        val chatId = "grp__${UUID.randomUUID()}"
        val now = System.currentTimeMillis()
        val group = ChatEntity(
            chatId = chatId,
            isGroup = true,
            title = title.trim().ifEmpty { "Novo Grupo" },
            avatarUri = avatarUri,
            rulesText = rulesText.trim(),
            onlyAdminsCanSend = onlyAdminsCanSend,
            onlyAdminsCanEditInfo = true,
            ownerNumber = creatorNumber,
            adminNumbersJson = JsonListCodec.encodeOrderedStrings(listOf(creatorNumber)),
            participantNumbersJson = JsonListCodec.encodeOrderedStrings(orderedMembers),
            lastMessagePreview = "Grupo criado",
            lastMessageTimestamp = now
        )
        dao.upsertChat(group)
        dao.upsertMessage(
            MessageEntity(
                messageId = UUID.randomUUID().toString(),
                chatId = chatId,
                senderNumber = creatorNumber,
                type = MessageType.SYSTEM.name,
                textContent = "Grupo \"${group.title}\" criado por $creatorNumber",
                status = MessageStatus.READ_TWO_BLUE.name,
                createdAtMillis = now
            )
        )
        return group
    }

    suspend fun updateGroupInfo(
        chatId: String,
        actorNumber: String,
        newTitle: String,
        newRules: String,
        onlyAdminsCanSend: Boolean,
        onlyAdminsCanEditInfo: Boolean,
        newAvatarUri: String?
    ): GroupActionResult {
        val group = dao.getChat(chatId) ?: return GroupActionResult.Error("Grupo não encontrado.")
        val admins = JsonListCodec.decodeStrings(group.adminNumbersJson)
        val isAdminOrOwner = actorNumber == group.ownerNumber || actorNumber in admins
        if (group.onlyAdminsCanEditInfo && !isAdminOrOwner) {
            return GroupActionResult.Error("Somente administradores podem alterar as informações do grupo.")
        }
        dao.upsertChat(
            group.copy(
                title = newTitle.trim().ifEmpty { group.title },
                rulesText = newRules.trim(),
                onlyAdminsCanSend = onlyAdminsCanSend,
                onlyAdminsCanEditInfo = onlyAdminsCanEditInfo,
                avatarUri = newAvatarUri ?: group.avatarUri
            )
        )
        return GroupActionResult.Success
    }

    suspend fun promoteOrDemoteAdmin(
        chatId: String,
        actorNumber: String,
        targetNumber: String,
        makeAdmin: Boolean
    ): GroupActionResult {
        val group = dao.getChat(chatId) ?: return GroupActionResult.Error("Grupo não encontrado.")
        val admins = JsonListCodec.decodeStrings(group.adminNumbersJson).toMutableList()
        if (actorNumber != group.ownerNumber && actorNumber !in admins) {
            return GroupActionResult.Error("Apenas administradores podem gerenciar cargos.")
        }
        if (targetNumber == group.ownerNumber && !makeAdmin) {
            return GroupActionResult.Error("O dono principal do grupo não pode ser rebaixado ou banido.")
        }
        if (makeAdmin) {
            if (targetNumber !in admins) admins.add(targetNumber)
        } else {
            admins.remove(targetNumber)
        }
        dao.upsertChat(group.copy(adminNumbersJson = JsonListCodec.encodeOrderedStrings(admins)))
        return GroupActionResult.Success
    }

    suspend fun addGroupMember(chatId: String, actorNumber: String, targetNumber: String): GroupActionResult {
        if (dao.getAccount(targetNumber) == null) {
            return GroupActionResult.Error("Este número não existe no ZapLivre. Só é possível adicionar números existentes.")
        }
        val group = dao.getChat(chatId) ?: return GroupActionResult.Error("Grupo não encontrado.")
        val admins = JsonListCodec.decodeStrings(group.adminNumbersJson)
        if (actorNumber != group.ownerNumber && actorNumber !in admins) {
            return GroupActionResult.Error("Apenas administradores podem adicionar pessoas.")
        }
        val members = JsonListCodec.decodeStrings(group.participantNumbersJson).toMutableList()
        if (targetNumber !in members) {
            members.add(targetNumber)
            dao.upsertChat(group.copy(participantNumbersJson = JsonListCodec.encodeOrderedStrings(members)))
        }
        return GroupActionResult.Success
    }

    suspend fun removeGroupMember(chatId: String, actorNumber: String, targetNumber: String): GroupActionResult {
        val group = dao.getChat(chatId) ?: return GroupActionResult.Error("Grupo não encontrado.")
        if (targetNumber == group.ownerNumber) {
            return GroupActionResult.Error("O dono do grupo não pode ser removido ou banido! Ele só sai se quiser.")
        }
        val admins = JsonListCodec.decodeStrings(group.adminNumbersJson).toMutableList()
        if (actorNumber != group.ownerNumber && actorNumber !in admins) {
            return GroupActionResult.Error("Apenas administradores podem remover participantes.")
        }
        val members = JsonListCodec.decodeStrings(group.participantNumbersJson).toMutableList()
        members.remove(targetNumber)
        admins.remove(targetNumber)
        dao.upsertChat(
            group.copy(
                participantNumbersJson = JsonListCodec.encodeOrderedStrings(members),
                adminNumbersJson = JsonListCodec.encodeOrderedStrings(admins)
            )
        )
        return GroupActionResult.Success
    }

    suspend fun leaveGroup(chatId: String, actorNumber: String): GroupActionResult {
        val group = dao.getChat(chatId) ?: return GroupActionResult.Error("Grupo não encontrado.")
        val members = JsonListCodec.decodeStrings(group.participantNumbersJson).toMutableList()
        val admins = JsonListCodec.decodeStrings(group.adminNumbersJson).toMutableList()

        members.remove(actorNumber)
        admins.remove(actorNumber)

        var newOwner = group.ownerNumber
        var systemNote: String? = null

        if (actorNumber == group.ownerNumber && members.isNotEmpty()) {
            val nextOwner = if (admins.isEmpty()) members.first() else members.firstOrNull { it in admins } ?: members.first()
            newOwner = nextOwner
            if (nextOwner !in admins) admins.add(nextOwner)
            systemNote = "$actorNumber saiu. $nextOwner agora é o dono do grupo."
        }

        dao.upsertChat(
            group.copy(
                ownerNumber = newOwner,
                participantNumbersJson = JsonListCodec.encodeOrderedStrings(members),
                adminNumbersJson = JsonListCodec.encodeOrderedStrings(admins)
            )
        )
        if (systemNote != null) {
            val now = System.currentTimeMillis()
            dao.upsertMessage(
                MessageEntity(
                    messageId = UUID.randomUUID().toString(),
                    chatId = chatId,
                    senderNumber = newOwner,
                    type = MessageType.SYSTEM.name,
                    textContent = systemNote,
                    status = MessageStatus.READ_TWO_BLUE.name,
                    createdAtMillis = now
                )
            )
        }
        return GroupActionResult.Success
    }

    suspend fun setTypingState(chatId: String, senderNumber: String?) {
        dao.updateTyping(chatId, senderNumber)
    }

    suspend fun setRecordingState(chatId: String, senderNumber: String?) {
        dao.updateRecording(chatId, senderNumber)
    }

    suspend fun sendMessage(
        chatId: String,
        senderNumber: String,
        type: MessageType,
        textContent: String = "",
        mediaUri: String? = null,
        mediaDurationMs: Long = 0L,
        stickerHasAudio: Boolean = false,
        stickerOverlayText: String = "",
        linkUrl: String? = null,
        latitude: Double? = null,
        longitude: Double? = null,
        locationLabel: String? = null,
        liveLocationDurationMinutes: Int? = null,
        pollQuestion: String? = null,
        pollOptionTexts: List<String> = emptyList(),
        pollAllowMultiple: Boolean = false,
        replyTo: MessageEntity? = null,
        mentions: List<String> = emptyList(),
        fileName: String? = null,
        fileSizeBytes: Long = 0L,
        fileMimeType: String? = null,
        isForwarded: Boolean = false,
        isViewOnce: Boolean = false,
        stickerId: String? = null,
        stickerAudioUri: String? = null,
        stickerAudioTitle: String? = null,
        stickerAudioStartMs: Long = 0L,
        stickerAudioEndMs: Long = 0L
    ): Result<MessageEntity> {
        val chat = dao.getChat(chatId) ?: return Result.failure(IllegalStateException("Conversa não encontrada"))
        if (chat.isGroup) {
            val admins = JsonListCodec.decodeStrings(chat.adminNumbersJson)
            if (chat.onlyAdminsCanSend && senderNumber != chat.ownerNumber && senderNumber !in admins) {
                return Result.failure(IllegalStateException("Neste grupo, somente administradores podem enviar mensagens."))
            }
        } else {
            val other = if (chat.participant1 == senderNumber) chat.participant2 else chat.participant1
            if (isBlockedBetween(senderNumber, other)) {
                return Result.failure(IllegalStateException("Você ou o contato bloqueou esta conversa."))
            }
        }

        val now = System.currentTimeMillis()
        val messageId = UUID.randomUUID().toString()
        val pollJson = if (type == MessageType.POLL) {
            val options = pollOptionTexts.filter { it.isNotBlank() }.mapIndexed { idx, label ->
                PollOption(id = "opt_$idx", text = label.trim())
            }
            JsonListCodec.encodePollOptions(options)
        } else null

        val liveExpires = liveLocationDurationMinutes?.let { now + it * 60_000L }
        val disappearingExpires = if (chat.disappearingDurationHours > 0) {
            now + chat.disappearingDurationHours * 3600_000L
        } else null

        val preview = when (type) {
            MessageType.TEXT, MessageType.LINK -> textContent.ifBlank { linkUrl ?: "Link" }
            MessageType.IMAGE -> if (isViewOnce) "Foto (1x única)" else "Foto"
            MessageType.VIDEO -> if (isViewOnce) "Vídeo (1x único)" else "Vídeo"
            MessageType.AUDIO -> "Áudio"
            MessageType.DOCUMENT -> "Arquivo: ${fileName ?: "Documento"}"
            MessageType.STICKER -> "Figurinha"
            MessageType.LOCATION_FIXED -> "Localização"
            MessageType.LOCATION_LIVE -> "Localização em tempo real"
            MessageType.POLL -> "Enquete: ${pollQuestion.orEmpty()}"
            MessageType.SYSTEM -> textContent
        }

        val initialMsg = MessageEntity(
            messageId = messageId,
            chatId = chatId,
            senderNumber = senderNumber,
            type = type.name,
            textContent = textContent,
            mediaUri = mediaUri,
            mediaDurationMs = mediaDurationMs,
            stickerHasAudio = stickerHasAudio,
            stickerOverlayText = stickerOverlayText,
            linkUrl = linkUrl,
            linkTitle = linkUrl?.removePrefix("https://")?.removePrefix("http://")?.substringBefore("/"),
            latitude = latitude,
            longitude = longitude,
            locationLabel = locationLabel,
            liveLocationExpiresAtMillis = liveExpires,
            pollQuestion = pollQuestion,
            pollOptionsJson = pollJson,
            pollAllowMultiple = pollAllowMultiple,
            replyToMessageId = replyTo?.messageId,
            replyToSenderNumber = replyTo?.senderNumber,
            replyToPreview = replyTo?.let {
                when (it.type) {
                    MessageType.IMAGE.name -> "Foto"
                    MessageType.VIDEO.name -> "Vídeo"
                    MessageType.AUDIO.name -> "Áudio"
                    MessageType.DOCUMENT.name -> "Arquivo: ${it.fileName ?: "Documento"}"
                    MessageType.STICKER.name -> "Figurinha"
                    else -> it.textContent.ifBlank { "Mensagem" }
                }
            },
            mentionsJson = JsonListCodec.encodeStrings(mentions),
            status = MessageStatus.CLOCK.name,
            createdAtMillis = now,
            fileName = fileName,
            fileSizeBytes = fileSizeBytes,
            fileMimeType = fileMimeType,
            isForwarded = isForwarded,
            expiresAtMillis = disappearingExpires,
            isViewOnce = isViewOnce,
            viewOnceOpened = false,
            stickerId = stickerId,
            stickerAudioUri = stickerAudioUri,
            stickerAudioTitle = stickerAudioTitle,
            stickerAudioStartMs = stickerAudioStartMs,
            stickerAudioEndMs = stickerAudioEndMs
        )
        dao.upsertMessage(initialMsg)
        dao.upsertChat(
            chat.copy(
                lastMessagePreview = preview,
                lastMessageTimestamp = now,
                typingNumber = null,
                recordingNumber = null
            )
        )

        delay(180L)
        val sentMsg = initialMsg.copy(status = MessageStatus.SENT_ONE_TICK.name)
        dao.upsertMessage(sentMsg)

        val recipientsOnline = if (chat.isGroup) {
            val members = JsonListCodec.decodeStrings(chat.participantNumbersJson).filter { it != senderNumber }
            members.any { dao.getAccount(it)?.isOfflineSimulated == false }
        } else {
            val other = if (chat.participant1 == senderNumber) chat.participant2 else chat.participant1
            dao.getAccount(other)?.isOfflineSimulated == false
        }

        if (recipientsOnline) {
            delay(200L)
            val delivered = sentMsg.copy(status = MessageStatus.DELIVERED_TWO_GRAY.name)
            dao.upsertMessage(delivered)
            return Result.success(delivered)
        }
        return Result.success(sentMsg)
    }

    suspend fun forwardMessage(originalId: String, targetChatId: String, senderNumber: String): Result<MessageEntity> {
        val orig = dao.getMessage(originalId) ?: return Result.failure(IllegalStateException("Mensagem não encontrada."))
        val type = runCatching { MessageType.valueOf(orig.type) }.getOrDefault(MessageType.TEXT)
        return sendMessage(
            chatId = targetChatId,
            senderNumber = senderNumber,
            type = type,
            textContent = orig.textContent,
            mediaUri = orig.mediaUri,
            mediaDurationMs = orig.mediaDurationMs,
            stickerHasAudio = orig.stickerHasAudio,
            stickerOverlayText = orig.stickerOverlayText,
            linkUrl = orig.linkUrl,
            latitude = orig.latitude,
            longitude = orig.longitude,
            locationLabel = orig.locationLabel,
            fileName = orig.fileName,
            fileSizeBytes = orig.fileSizeBytes,
            fileMimeType = orig.fileMimeType,
            isForwarded = true,
            stickerId = orig.stickerId,
            stickerAudioUri = orig.stickerAudioUri,
            stickerAudioTitle = orig.stickerAudioTitle,
            stickerAudioStartMs = orig.stickerAudioStartMs,
            stickerAudioEndMs = orig.stickerAudioEndMs
        )
    }

    suspend fun toggleReaction(messageId: String, actorNumber: String, emoji: String) {
        val msg = dao.getMessage(messageId) ?: return
        val currentMap = JsonListCodec.decodeReactions(msg.reactionsJson).toMutableMap()
        val list = currentMap[emoji]?.toMutableList() ?: mutableListOf()
        if (actorNumber in list) list.remove(actorNumber) else list.add(actorNumber)
        if (list.isEmpty()) currentMap.remove(emoji) else currentMap[emoji] = list
        dao.upsertMessage(msg.copy(reactionsJson = JsonListCodec.encodeReactions(currentMap)))
    }

    suspend fun toggleStarMessage(messageId: String, actorNumber: String): Boolean {
        val msg = dao.getMessage(messageId) ?: return false
        val list = JsonListCodec.decodeStrings(msg.starredByJson).toMutableList()
        val nowStarred = if (actorNumber in list) {
            list.remove(actorNumber)
            false
        } else {
            list.add(actorNumber)
            true
        }
        dao.upsertMessage(msg.copy(starredByJson = JsonListCodec.encodeStrings(list)))
        return nowStarred
    }

    suspend fun togglePinMessage(messageId: String): Boolean {
        val msg = dao.getMessage(messageId) ?: return false
        val newPin = !msg.isPinned
        dao.upsertMessage(msg.copy(isPinned = newPin))
        return newPin
    }

    suspend fun markChatAsRead(chatId: String, readerNumber: String) {
        dao.purgeExpiredMessages(System.currentTimeMillis())
        val unread = dao.getUnreadMessagesForReader(chatId, readerNumber)
        unread.forEach { msg ->
            dao.upsertMessage(msg.copy(status = MessageStatus.READ_TWO_BLUE.name))
        }
    }

    private suspend fun deliverPendingMessagesFor(onlinePhone: String) {
        val pending = dao.getPendingOfflineMessages()
        pending.forEach { msg ->
            val chat = dao.getChat(msg.chatId) ?: return@forEach
            val participants = JsonListCodec.decodeStrings(chat.participantNumbersJson)
            if (onlinePhone in participants && msg.senderNumber != onlinePhone) {
                dao.upsertMessage(msg.copy(status = MessageStatus.DELIVERED_TWO_GRAY.name))
            }
        }
    }

    suspend fun editMessage(messageId: String, actorNumber: String, newText: String): Result<Unit> {
        val msg = dao.getMessage(messageId) ?: return Result.failure(IllegalStateException("Mensagem não encontrada."))
        if (msg.senderNumber != actorNumber) {
            return Result.failure(IllegalStateException("Você só pode editar suas próprias mensagens."))
        }
        if (msg.deletedForEveryone) {
            return Result.failure(IllegalStateException("Mensagem já foi apagada."))
        }
        if (System.currentTimeMillis() - msg.createdAtMillis > TEN_MINUTES_MS) {
            return Result.failure(IllegalStateException("O prazo de 10 minutos para editar expirou."))
        }
        val clean = newText.trim()
        if (clean.isEmpty()) return Result.failure(IllegalStateException("Mensagem não pode ficar vazia."))
        dao.upsertMessage(msg.copy(textContent = clean, editedAtMillis = System.currentTimeMillis()))
        val last = dao.getLastMessage(msg.chatId)
        if (last?.messageId == msg.messageId) {
            dao.getChat(msg.chatId)?.let { chat ->
                dao.upsertChat(chat.copy(lastMessagePreview = clean))
            }
        }
        return Result.success(Unit)
    }

    suspend fun deleteMessageForEveryone(messageId: String, actorNumber: String): Result<Unit> {
        val msg = dao.getMessage(messageId) ?: return Result.failure(IllegalStateException("Mensagem não encontrada."))
        if (msg.senderNumber != actorNumber) {
            return Result.failure(IllegalStateException("Você só pode apagar para todos as suas próprias mensagens."))
        }
        if (System.currentTimeMillis() - msg.createdAtMillis > TEN_MINUTES_MS) {
            return Result.failure(IllegalStateException("Passaram mais de 10 minutos! Agora você só pode apagar para você mesmo."))
        }
        dao.upsertMessage(
            msg.copy(
                deletedForEveryone = true,
                textContent = "Mensagem apagada",
                mediaUri = null,
                fileName = null
            )
        )
        val last = dao.getLastMessage(msg.chatId)
        if (last?.messageId == msg.messageId) {
            dao.getChat(msg.chatId)?.let { chat ->
                dao.upsertChat(chat.copy(lastMessagePreview = "Mensagem apagada"))
            }
        }
        return Result.success(Unit)
    }

    suspend fun deleteMessageForMe(messageId: String, actorNumber: String) {
        val msg = dao.getMessage(messageId) ?: return
        val hiddenFor = JsonListCodec.decodeStrings(msg.deletedForNumbersJson).toMutableList()
        if (actorNumber !in hiddenFor) hiddenFor.add(actorNumber)
        dao.upsertMessage(msg.copy(deletedForNumbersJson = JsonListCodec.encodeStrings(hiddenFor)))
    }

    suspend fun voteOnPoll(messageId: String, voterNumber: String, optionId: String) {
        val msg = dao.getMessage(messageId) ?: return
        val options = JsonListCodec.decodePollOptions(msg.pollOptionsJson)
        val updated = options.map { opt ->
            val currentVoters = opt.voters.toMutableList()
            if (opt.id == optionId) {
                if (voterNumber in currentVoters) currentVoters.remove(voterNumber) else currentVoters.add(voterNumber)
            } else if (!msg.pollAllowMultiple) {
                currentVoters.remove(voterNumber)
            }
            opt.copy(voters = currentVoters.distinct())
        }
        dao.upsertMessage(msg.copy(pollOptionsJson = JsonListCodec.encodePollOptions(updated)))
    }

    suspend fun createStory(
        authorNumber: String,
        mediaUri: String,
        isVideo: Boolean,
        caption: String,
        audienceMode: StoryAudienceMode,
        audienceNumbers: List<String>,
        musicTrack: MusicTrack? = null,
        musicStartMs: Long = 0L,
        musicEndMs: Long = 30_000L
    ) {
        val now = System.currentTimeMillis()
        dao.upsertStory(
            StoryEntity(
                storyId = UUID.randomUUID().toString(),
                authorNumber = authorNumber,
                mediaUri = mediaUri,
                isVideo = isVideo,
                caption = caption.trim(),
                audienceMode = audienceMode.name,
                audienceNumbersJson = JsonListCodec.encodeStrings(audienceNumbers),
                createdAtMillis = now,
                expiresAtMillis = now + TWENTY_FOUR_HOURS_MS,
                musicTitle = musicTrack?.title,
                musicArtist = musicTrack?.artist,
                musicPreviewUrl = musicTrack?.previewUrl,
                musicArtworkUrl = musicTrack?.artworkUrl,
                musicStartMs = musicStartMs.coerceAtLeast(0L),
                musicEndMs = musicEndMs.coerceAtLeast(musicStartMs + 1000L)
            )
        )
    }

    suspend fun markStoryViewed(storyId: String, viewerNumber: String) {
        val story = dao.getStory(storyId) ?: return
        val viewers = JsonListCodec.decodeStrings(story.viewedByJson).toMutableList()
        if (viewerNumber !in viewers) {
            viewers.add(viewerNumber)
            dao.upsertStory(story.copy(viewedByJson = JsonListCodec.encodeStrings(viewers)))
        }
    }

    suspend fun createSticker(
        creatorNumber: String,
        mediaUri: String,
        overlayText: String,
        isVideo: Boolean,
        durationMs: Long,
        hasAudio: Boolean,
        audioUri: String? = null,
        audioTitle: String? = null,
        audioStartMs: Long = 0L,
        audioEndMs: Long = 0L
    ): Result<StickerEntity> {
        if (isVideo && durationMs > MAX_STICKER_VIDEO_MS) {
            return Result.failure(IllegalStateException("Figurinhas em vídeo podem ter no máximo 20 segundos."))
        }
        val effectiveHasAudio = hasAudio || !audioUri.isNullOrBlank()
        val sticker = StickerEntity(
            stickerId = UUID.randomUUID().toString(),
            creatorNumber = creatorNumber,
            mediaUri = mediaUri,
            overlayText = overlayText.trim(),
            isVideo = isVideo,
            durationMs = durationMs.coerceAtMost(MAX_STICKER_VIDEO_MS),
            hasAudio = effectiveHasAudio,
            createdAtMillis = System.currentTimeMillis(),
            audioUri = audioUri,
            audioTitle = audioTitle,
            audioStartMs = audioStartMs.coerceAtLeast(0L),
            audioEndMs = audioEndMs,
            favoritedByJson = JsonListCodec.encodeStrings(listOf(creatorNumber))
        )
        dao.upsertSticker(sticker)
        return Result.success(sticker)
    }

    suspend fun toggleFavoriteSticker(
        stickerId: String?,
        mediaUri: String?,
        actorNumber: String
    ): Result<Boolean> {
        val existing = (stickerId?.let { dao.getSticker(it) })
            ?: (mediaUri?.let { dao.getStickerByMediaUri(it) })
            ?: return Result.failure(IllegalStateException("Figurinha não encontrada na galeria."))
        val favs = JsonListCodec.decodeStrings(existing.favoritedByJson).toMutableList()
        val added = if (actorNumber in favs) {
            favs.remove(actorNumber)
            false
        } else {
            favs.add(actorNumber)
            true
        }
        dao.upsertSticker(existing.copy(favoritedByJson = JsonListCodec.encodeStrings(favs)))
        return Result.success(added)
    }

    suspend fun saveCallLog(log: CallLogEntity) {
        dao.upsertCallLog(log)
    }

    suspend fun consumeViewOnceMedia(messageId: String): Result<MessageEntity> {
        val msg = dao.getMessage(messageId) ?: return Result.failure(IllegalStateException("Mídia não encontrada."))
        if (!msg.isViewOnce) return Result.success(msg)
        if (msg.viewOnceOpened) {
            return Result.failure(IllegalStateException("Esta mídia de visualização única já foi aberta e expirou."))
        }
        val updated = msg.copy(viewOnceOpened = true)
        dao.upsertMessage(updated)
        return Result.success(updated)
    }

    suspend fun sendBroadcastMessage(
        senderNumber: String,
        recipientNumbers: List<String>,
        textContent: String
    ): Result<Int> {
        val clean = textContent.trim()
        if (clean.isEmpty()) return Result.failure(IllegalStateException("Digite a mensagem da transmissão."))
        val validRecipients = recipientNumbers
            .distinct()
            .filter { it != senderNumber && dao.getAccount(it) != null }
        if (validRecipients.isEmpty()) {
            return Result.failure(IllegalStateException("Selecione pelo menos um número existente para transmitir."))
        }
        var sentCount = 0
        validRecipients.forEach { target ->
            val chat = getOrCreateDirectChat(senderNumber, target).getOrNull() ?: return@forEach
            val res = sendMessage(
                chatId = chat.chatId,
                senderNumber = senderNumber,
                type = MessageType.TEXT,
                textContent = clean
            )
            if (res.isSuccess) sentCount++
        }
        return Result.success(sentCount)
    }

    suspend fun scheduleMessage(
        chatId: String,
        senderNumber: String,
        textContent: String,
        scheduledForMillis: Long
    ): Result<ScheduledMessageEntity> {
        val clean = textContent.trim()
        if (clean.isEmpty()) return Result.failure(IllegalStateException("Digite o texto da mensagem agendada."))
        val item = ScheduledMessageEntity(
            scheduleId = UUID.randomUUID().toString(),
            chatId = chatId,
            senderNumber = senderNumber,
            textContent = clean,
            scheduledForMillis = scheduledForMillis,
            createdAtMillis = System.currentTimeMillis()
        )
        dao.upsertScheduledMessage(item)
        return Result.success(item)
    }

    suspend fun cancelScheduledMessage(scheduleId: String) {
        dao.deleteScheduledMessage(scheduleId)
    }

    suspend fun processDueScheduledMessages(): Int {
        val due = dao.getDueScheduledMessages(System.currentTimeMillis())
        var sent = 0
        due.forEach { item ->
            dao.deleteScheduledMessage(item.scheduleId)
            val urlMatch = Regex("(https?://\\S+|www\\.\\S+)").find(item.textContent)?.value
            val type = if (urlMatch != null) MessageType.LINK else MessageType.TEXT
            val res = sendMessage(
                chatId = item.chatId,
                senderNumber = item.senderNumber,
                type = type,
                textContent = item.textContent,
                linkUrl = urlMatch?.let { if (it.startsWith("http")) it else "https://$it" }
            )
            if (res.isSuccess) sent++
        }
        return sent
    }

    suspend fun saveQuickReply(ownerNumber: String, shortcut: String, messageText: String): Result<QuickReplyEntity> {
        val cleanShortcut = shortcut.trim().let { if (it.startsWith("/")) it else "/$it" }
            .replace(" ", "_")
            .lowercase()
        val cleanText = messageText.trim()
        if (cleanShortcut.length < 2 || cleanText.isEmpty()) {
            return Result.failure(IllegalStateException("Informe um atalho (ex: /pix) e o texto da resposta."))
        }
        val item = QuickReplyEntity(
            replyId = UUID.randomUUID().toString(),
            ownerNumber = ownerNumber,
            shortcut = cleanShortcut,
            messageText = cleanText,
            createdAtMillis = System.currentTimeMillis()
        )
        dao.upsertQuickReply(item)
        return Result.success(item)
    }

    suspend fun deleteQuickReply(replyId: String) {
        dao.deleteQuickReply(replyId)
    }
}
