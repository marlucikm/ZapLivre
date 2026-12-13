package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ChatEntity
import com.example.data.local.ContactAliasEntity
import com.example.data.local.UserAccountEntity
import com.example.data.model.SUPPORTED_COUNTRIES
import com.example.ui.components.ExactPhoneEntryFields
import com.example.ui.components.PermissionOnboardingCard
import com.example.ui.components.UserAvatar
import com.example.ui.formatFixedTime
import com.example.ui.theme.LocalAppTimeZone
import com.example.ui.theme.LocalZapPalette
import com.example.ui.theme.LocalZapStrings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatsListScreen(
    activeAccount: UserAccountEntity,
    allAccounts: List<UserAccountEntity>,
    knownContacts: List<UserAccountEntity> = emptyList(),
    chats: List<ChatEntity>,
    contactsMap: Map<String, ContactAliasEntity> = emptyMap(),
    blockedByPeers: Set<String> = emptySet(),
    needsNotificationPermission: Boolean,
    needsOverlayPermission: Boolean,
    onRequestNotifications: () -> Unit,
    onRequestOverlay: () -> Unit,
    resolveName: (String) -> String,
    resolveAvatar: (String) -> String?,
    onOpenChat: (String) -> Unit,
    onStartDirectChat: (String, String, () -> Unit, (String) -> Unit) -> Unit,
    onSaveContactAlias: (String, String) -> Unit,
    onUnblockContact: (String) -> Unit = {},
    onCreateGroup: (String, String, Boolean, android.net.Uri?, List<String>) -> Unit,
    onSwitchAccount: (String) -> Unit,
    onCreateAnotherNumber: () -> Unit,
    onOpenSettings: () -> Unit,
    onSendBroadcast: (List<String>, String, () -> Unit) -> Unit,
    onVerifyChatPassword: (String, String, (Boolean) -> Unit) -> Unit
) {
    val palette = LocalZapPalette.current
    val timeZoneId = LocalAppTimeZone.current
    val strings = LocalZapStrings.current
    var searchQuery by remember { mutableStateOf("") }
    var showLockedOnly by remember { mutableStateOf(false) }
    var showNewChatDialog by remember { mutableStateOf(false) }
    var showCreateGroupDialog by remember { mutableStateOf(false) }
    var showBroadcastDialog by remember { mutableStateOf(false) }
    var showAccountSwitcher by remember { mutableStateOf(false) }
    var lockedChatPendingUnlock by remember { mutableStateOf<ChatEntity?>(null) }

    val blockedByMeContacts = remember(contactsMap) {
        contactsMap.values.filter { it.isBlocked }
    }

    val matchingBlockedContacts = remember(blockedByMeContacts, searchQuery, allAccounts) {
        val q = searchQuery.trim()
        if (q.isBlank()) emptyList()
        else blockedByMeContacts.filter { alias ->
            val acc = allAccounts.find { it.phoneNumber == alias.targetNumber }
            alias.targetNumber.contains(q, ignoreCase = true) ||
                alias.customSavedName.contains(q, ignoreCase = true) ||
                (acc?.publicName?.contains(q, ignoreCase = true) == true)
        }
    }

    val filteredChats = remember(chats, searchQuery, showLockedOnly, activeAccount.phoneNumber, contactsMap) {
        // Hide chats with people you blocked from normal listing and normal search results
        val unblockedBase = chats.filter { chat ->
            if (chat.isGroup) true
            else {
                val other = if (chat.participant1 == activeAccount.phoneNumber) chat.participant2 else chat.participant1
                contactsMap[other]?.isBlocked != true
            }
        }
        val base = if (showLockedOnly) unblockedBase.filter { it.isLocked } else unblockedBase
        if (searchQuery.isBlank()) base
        else base.filter { chat ->
            val title = if (chat.isGroup) chat.title else {
                val other = if (chat.participant1 == activeAccount.phoneNumber) chat.participant2 else chat.participant1
                resolveName(other)
            }
            val searchablePreview = if (chat.isLocked) "" else chat.lastMessagePreview
            title.contains(searchQuery, ignoreCase = true) ||
                searchablePreview.contains(searchQuery, ignoreCase = true)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("ZapLivre", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "${activeAccount.publicName} • ${activeAccount.phoneNumber}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                ),
                actions = {
                    IconButton(
                        onClick = { showAccountSwitcher = true },
                        modifier = Modifier.testTag("switch_account_btn")
                    ) {
                        Icon(Icons.Filled.SwapHoriz, contentDescription = "Alternar número")
                    }
                    IconButton(
                        onClick = { showBroadcastDialog = true },
                        modifier = Modifier.testTag("broadcast_btn")
                    ) {
                        Icon(Icons.Filled.Campaign, contentDescription = "Lista de transmissão")
                    }
                    IconButton(
                        onClick = { showCreateGroupDialog = true },
                        modifier = Modifier.testTag("create_group_btn")
                    ) {
                        Icon(Icons.Filled.GroupAdd, contentDescription = "Criar grupo")
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("open_settings_btn")
                    ) {
                        Icon(Icons.Filled.Settings, contentDescription = "Perfil e configurações")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showNewChatDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("new_chat_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Nova conversa")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            PermissionOnboardingCard(
                needsNotifications = needsNotificationPermission,
                needsOverlay = needsOverlayPermission,
                onRequestNotifications = onRequestNotifications,
                onRequestOverlay = onRequestOverlay
            )

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(strings.searchChatsPlaceholder) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag("search_chats_input")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = !showLockedOnly,
                    onClick = { showLockedOnly = false },
                    label = { Text("${strings.allFilter} (${chats.size})") }
                )
                FilterChip(
                    selected = showLockedOnly,
                    onClick = { showLockedOnly = true },
                    leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("${strings.lockedFilter} (${chats.count { it.isLocked }})") }
                )
            }

            if (filteredChats.isEmpty() && matchingBlockedContacts.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Filled.PersonAdd,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(54.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Nenhuma conversa ainda",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Toque em + para iniciar uma conversa, criar outro número virtual para testar ou montar um grupo.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(filteredChats, key = { it.chatId }) { chat ->
                        val otherPhone = if (chat.participant1 == activeAccount.phoneNumber) chat.participant2 else chat.participant1
                        val isBlockedEitherWay = !chat.isGroup && (otherPhone in blockedByPeers || contactsMap[otherPhone]?.isBlocked == true)
                        val title = if (chat.isGroup) chat.title else resolveName(otherPhone)
                        val avatar = if (chat.isGroup) chat.avatarUri else resolveAvatar(otherPhone)

                        val isRecording = chat.recordingNumber != null && chat.recordingNumber != activeAccount.phoneNumber
                        val isTyping = chat.typingNumber != null && chat.typingNumber != activeAccount.phoneNumber

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (chat.isLocked) {
                                        lockedChatPendingUnlock = chat
                                    } else {
                                        onOpenChat(chat.chatId)
                                    }
                                }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            UserAvatar(
                                avatarUri = avatar,
                                name = title,
                                size = 52.dp,
                                isGroup = chat.isGroup,
                                isBlocked = isBlockedEitherWay
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (chat.isLocked) {
                                        Icon(
                                            Icons.Filled.Lock,
                                            contentDescription = "Conversa trancada",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(15.dp).padding(end = 2.dp)
                                        )
                                    }
                                    if (chat.isPinned) {
                                        Icon(
                                            Icons.Filled.PushPin,
                                            contentDescription = "Conversa fixada",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(15.dp).padding(end = 2.dp)
                                        )
                                    }
                                    if (chat.isMuted) {
                                        Icon(
                                            Icons.Filled.NotificationsOff,
                                            contentDescription = "Silenciada",
                                            tint = palette.subtleText,
                                            modifier = Modifier.size(15.dp).padding(end = 4.dp)
                                        )
                                    }
                                    Text(
                                        text = formatFixedTime(chat.lastMessageTimestamp, timeZoneId),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.subtleText
                                    )
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                if (chat.isLocked) {
                                    Text(
                                        text = "🔒 Conversa trancada (toque e digite a senha)",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontStyle = FontStyle.Italic,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                } else if (isRecording) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Filled.Mic,
                                            contentDescription = "Gravando áudio",
                                            tint = palette.liveGreen,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "gravando áudio...",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.liveGreen,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                } else if (isTyping) {
                                    Text(
                                        text = "digitando...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.liveGreen,
                                        fontStyle = FontStyle.Italic,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                } else {
                                    Text(
                                        text = chat.lastMessagePreview.ifBlank { "Toque para conversar" },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 80.dp),
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                        )
                    }

                    if (matchingBlockedContacts.isNotEmpty()) {
                        item {
                            Text(
                                text = strings.blockedContactsTitle,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                            )
                        }
                        items(matchingBlockedContacts, key = { "blocked_${it.targetNumber}" }) { blocked ->
                            val displayName = resolveName(blocked.targetNumber)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                UserAvatar(
                                    avatarUri = null,
                                    name = displayName,
                                    size = 46.dp,
                                    isBlocked = true
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(displayName, style = MaterialTheme.typography.titleSmall)
                                    Text(blocked.targetNumber, style = MaterialTheme.typography.bodySmall, color = palette.subtleText)
                                }
                                OutlinedButton(
                                    onClick = { onUnblockContact(blocked.targetNumber) },
                                    modifier = Modifier.testTag("unblock_from_search_${blocked.targetNumber}")
                                ) {
                                    Text(strings.unblock)
                                }
                            }
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 74.dp),
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNewChatDialog) {
        NewChatOrSaveContactDialog(
            defaultCountryCode = activeAccount.countryCode,
            onDismiss = { showNewChatDialog = false },
            onStartChat = { targetPhone, optionalCustomAlias, onError ->
                onStartDirectChat(
                    targetPhone,
                    optionalCustomAlias,
                    { showNewChatDialog = false },
                    onError
                )
            }
        )
    }

    if (showBroadcastDialog) {
        BroadcastDialog(
            myPhone = activeAccount.phoneNumber,
            knownContacts = knownContacts,
            resolveName = resolveName,
            onDismiss = { showBroadcastDialog = false },
            onSendBroadcast = { recipients, text ->
                onSendBroadcast(recipients, text) {
                    showBroadcastDialog = false
                }
            }
        )
    }

    lockedChatPendingUnlock?.let { lockedChat ->
        var pinInput by remember(lockedChat.chatId) { mutableStateOf("") }
        var pinError by remember(lockedChat.chatId) { mutableStateOf<String?>(null) }
        val otherPhone = if (lockedChat.participant1 == activeAccount.phoneNumber) lockedChat.participant2 else lockedChat.participant1
        val chatTitle = if (lockedChat.isGroup) lockedChat.title else resolveName(otherPhone)

        AlertDialog(
            onDismissRequest = { lockedChatPendingUnlock = null },
            title = { Text("Conversa Trancada") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Digite a senha ou PIN para abrir \"$chatTitle\":",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = {
                            pinInput = it
                            pinError = null
                        },
                        label = { Text("Senha da conversa") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (pinError != null) {
                        Text(
                            text = pinError!!,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onVerifyChatPassword(lockedChat.chatId, pinInput) { ok ->
                            if (ok) {
                                lockedChatPendingUnlock = null
                                onOpenChat(lockedChat.chatId)
                            } else {
                                pinError = "Senha incorreta."
                            }
                        }
                    },
                    enabled = pinInput.isNotBlank()
                ) {
                    Text("Abrir")
                }
            },
            dismissButton = {
                TextButton(onClick = { lockedChatPendingUnlock = null }) { Text("Cancelar") }
            }
        )
    }

    if (showCreateGroupDialog) {
        CreateGroupDialog(
            myPhone = activeAccount.phoneNumber,
            knownContacts = knownContacts,
            resolveName = resolveName,
            onDismiss = { showCreateGroupDialog = false },
            onCreateGroup = { title, rules, onlyAdmins, avatar, members ->
                showCreateGroupDialog = false
                onCreateGroup(title, rules, onlyAdmins, avatar, members)
            }
        )
    }

    if (showAccountSwitcher) {
        AlertDialog(
            onDismissRequest = { showAccountSwitcher = false },
            title = { Text("Seus Números Virtuais") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Troque de número sem login para testar conversas, chamadas e regras de grupo.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    allAccounts.forEach { acc ->
                        val isCurrent = acc.phoneNumber == activeAccount.phoneNumber
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSwitchAccount(acc.phoneNumber)
                                    showAccountSwitcher = false
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                UserAvatar(acc.avatarUri, acc.publicName, size = 40.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(acc.publicName, style = MaterialTheme.typography.titleSmall)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(acc.phoneNumber, style = MaterialTheme.typography.bodySmall)
                                        if (acc.passwordHash != null) {
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Icon(
                                                Icons.Filled.Lock,
                                                contentDescription = "Protegido com senha",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    }
                                }
                                if (isCurrent) {
                                    AssistChip(onClick = {}, label = { Text("Ativo") })
                                }
                            }
                        }
                    }
                    Button(
                        onClick = {
                            showAccountSwitcher = false
                            onCreateAnotherNumber()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("+ Criar ou Entrar com Número + Senha")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAccountSwitcher = false }) { Text("Fechar") }
            }
        )
    }
}

@Composable
private fun NewChatOrSaveContactDialog(
    defaultCountryCode: String,
    onDismiss: () -> Unit,
    onStartChat: (String, String, (String) -> Unit) -> Unit
) {
    val initialCountry = remember(defaultCountryCode) {
        SUPPORTED_COUNTRIES.firstOrNull { it.dialCode == defaultCountryCode } ?: SUPPORTED_COUNTRIES.first()
    }
    var selectedCountry by remember { mutableStateOf(initialCountry) }
    var areaCode by remember { mutableStateOf("") }
    var localNumber by remember { mutableStateOf("") }
    var aliasName by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Adicionar Novo Número") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Digite o país, DDD e o número completo exato da pessoa. Nenhum número ou conta de terceiros é exibido por segurança.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                ExactPhoneEntryFields(
                    selectedCountry = selectedCountry,
                    onCountryChange = {
                        selectedCountry = it
                        errorMessage = null
                    },
                    areaCode = areaCode,
                    onAreaCodeChange = {
                        areaCode = it
                        errorMessage = null
                    },
                    localNumber = localNumber,
                    onLocalNumberChange = {
                        localNumber = it
                        errorMessage = null
                    }
                )

                if (areaCode.isNotBlank() || localNumber.isNotBlank()) {
                    Text(
                        text = "Número: ${selectedCountry.dialCode} $areaCode $localNumber".trim(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                OutlinedTextField(
                    value = aliasName,
                    onValueChange = { aliasName = it },
                    label = { Text("Nome que você quer salvar (opcional)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_contact_alias_input")
                )

                if (errorMessage != null) {
                    Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("new_contact_error")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanDdd = areaCode.filter { it.isDigit() }
                    val cleanNum = localNumber.filter { it.isDigit() }
                    when {
                        cleanDdd.isEmpty() -> errorMessage = "Informe o DDD completo."
                        cleanNum.length < 4 -> errorMessage = "Informe o número completo com todos os dígitos."
                        else -> {
                            val fullPhone = "${selectedCountry.dialCode} $cleanDdd $cleanNum"
                            onStartChat(fullPhone, aliasName.trim()) { err ->
                                errorMessage = err
                            }
                        }
                    }
                },
                enabled = areaCode.isNotBlank() && localNumber.isNotBlank(),
                modifier = Modifier.testTag("new_contact_confirm_btn")
            ) {
                Text("Conversar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
private fun BroadcastDialog(
    myPhone: String,
    knownContacts: List<UserAccountEntity>,
    resolveName: (String) -> String,
    onDismiss: () -> Unit,
    onSendBroadcast: (List<String>, String) -> Unit
) {
    val candidates = remember(knownContacts, myPhone) {
        knownContacts.filter { it.phoneNumber != myPhone }
    }
    val selectedNumbers = remember { mutableStateListOf<String>() }
    var messageText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Lista de Transmissão") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Envie o mesmo aviso de uma vez só para vários contatos cadastrados.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (candidates.isEmpty()) {
                    Text(
                        text = "Crie ou entre em outros números para montar uma lista de transmissão.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                } else {
                    candidates.forEach { acc ->
                        val checked = acc.phoneNumber in selectedNumbers
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    if (checked) selectedNumbers.remove(acc.phoneNumber)
                                    else selectedNumbers.add(acc.phoneNumber)
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    if (isChecked) selectedNumbers.add(acc.phoneNumber)
                                    else selectedNumbers.remove(acc.phoneNumber)
                                }
                            )
                            Column {
                                Text(resolveName(acc.phoneNumber), style = MaterialTheme.typography.titleSmall)
                                Text(acc.phoneNumber, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = messageText,
                        onValueChange = { messageText = it },
                        label = { Text("Mensagem da transmissão") },
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSendBroadcast(selectedNumbers.toList(), messageText) },
                enabled = selectedNumbers.isNotEmpty() && messageText.isNotBlank()
            ) {
                Text("Transmitir (${selectedNumbers.size})")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
