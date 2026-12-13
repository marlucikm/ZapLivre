package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallMissed
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PhoneCallback
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.CallLogEntity
import com.example.data.local.ContactAliasEntity
import com.example.data.local.MessageEntity
import com.example.data.local.UserAccountEntity
import com.example.ui.components.InAppCameraDialog
import com.example.ui.components.UserAvatar
import com.example.ui.formatFixedTime
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.LiveGreen
import com.example.ui.theme.LocalAppTimeZone
import com.example.ui.theme.LocalZapStrings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallsTabScreen(
    myPhone: String,
    knownContacts: List<UserAccountEntity>,
    callLogs: List<CallLogEntity>,
    resolveName: (String) -> String,
    resolveAvatar: (String) -> String?,
    onStartCall: (String, Boolean) -> Unit,
    onSimulateIncomingCall: (String, Boolean) -> Unit
) {
    val timeZoneId = LocalAppTimeZone.current
    val strings = LocalZapStrings.current
    val others = knownContacts.filter { it.phoneNumber != myPhone }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text(strings.callsTab, style = MaterialTheme.typography.titleLarge) })
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (others.isNotEmpty()) {
                item {
                    Text("Ligar agora ou testar chamada recebida", style = MaterialTheme.typography.titleSmall)
                }
                items(others, key = { it.phoneNumber }) { acc ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UserAvatar(resolveAvatar(acc.phoneNumber), resolveName(acc.phoneNumber), size = 44.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(resolveName(acc.phoneNumber), style = MaterialTheme.typography.titleSmall)
                            Text(acc.phoneNumber, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { onSimulateIncomingCall(acc.phoneNumber, false) }) {
                            Icon(Icons.Filled.PhoneCallback, contentDescription = "Simular chamada recebida", tint = MaterialTheme.colorScheme.secondary)
                        }
                        IconButton(onClick = { onStartCall(acc.phoneNumber, false) }) {
                            Icon(Icons.Filled.Call, contentDescription = "Ligação de voz", tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = { onStartCall(acc.phoneNumber, true) }) {
                            Icon(Icons.Filled.Videocam, contentDescription = "Ligação de vídeo", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                item { HorizontalDivider() }
            }

            item {
                Text("Histórico de chamadas", style = MaterialTheme.typography.titleSmall)
            }

            if (callLogs.isEmpty()) {
                item {
                    Text(
                        text = "Nenhuma chamada registrada ainda.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                }
            } else {
                items(callLogs, key = { it.callId }) { log ->
                    val isOutgoing = log.callerNumber == myPhone
                    val peer = if (isOutgoing) log.calleeNumber else log.callerNumber
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UserAvatar(resolveAvatar(peer), resolveName(peer), size = 44.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(resolveName(peer), style = MaterialTheme.typography.titleSmall)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                val icon = when {
                                    log.status == "MISSED" || log.status == "DECLINED" -> Icons.AutoMirrored.Filled.CallMissed
                                    isOutgoing -> Icons.AutoMirrored.Filled.CallMade
                                    else -> Icons.AutoMirrored.Filled.CallReceived
                                }
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = if (log.status == "MISSED" || log.status == "DECLINED") CoralAlert else LiveGreen,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "${if (log.isVideo) "Vídeo" else "Voz"} • ${formatFixedTime(log.startedAtMillis, timeZoneId)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(onClick = { onStartCall(peer, log.isVideo) }) {
                            Icon(
                                if (log.isVideo) Icons.Filled.Videocam else Icons.Filled.Call,
                                contentDescription = "Ligar novamente",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsProfileScreen(
    activeAccount: UserAccountEntity,
    allAccounts: List<UserAccountEntity>,
    blockedContacts: List<ContactAliasEntity>,
    starredMessages: List<MessageEntity>,
    isDarkTheme: Boolean,
    appLanguage: String = "system",
    needsNotificationPermission: Boolean,
    needsOverlayPermission: Boolean,
    resolveName: (String) -> String,
    onBack: () -> Unit,
    onUpdateProfile: (String, String, Uri?, Boolean?) -> Unit,
    onSetNumberPassword: (String, String, String?, (Boolean, String?) -> Unit) -> Unit,
    onToggleDarkMode: (Boolean) -> Unit,
    onChangeLanguage: (String) -> Unit = {},
    onUnblockContact: (String) -> Unit,
    onSwitchAccount: (String) -> Unit,
    onCreateNewNumber: () -> Unit,
    onRequestNotifications: () -> Unit,
    onRequestOverlay: () -> Unit
) {
    BackHandler(onBack = onBack)

    val timeZoneId = LocalAppTimeZone.current
    val strings = LocalZapStrings.current

    var name by remember(activeAccount.phoneNumber) { mutableStateOf(activeAccount.publicName) }
    var bio by remember(activeAccount.phoneNumber) { mutableStateOf(activeAccount.bio) }
    var newAvatarUri by remember { mutableStateOf<Uri?>(null) }
    var showProfileCamera by remember { mutableStateOf(false) }
    var passwordTargetAccount by remember { mutableStateOf<UserAccountEntity?>(null) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { if (it != null) newAvatarUri = it }
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.settingsTitle) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.back)
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .clip(CircleShape)
                        .clickable {
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                ) {
                    UserAvatar(
                        avatarUri = newAvatarUri?.toString() ?: activeAccount.avatarUri,
                        name = activeAccount.publicName,
                        size = 76.dp
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(activeAccount.phoneNumber, style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                        OutlinedButton(
                            onClick = {
                                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                        ) {
                            Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Galeria")
                        }
                        OutlinedButton(
                            onClick = { showProfileCamera = true },
                            modifier = Modifier.testTag("settings_take_photo_btn")
                        ) {
                            Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Tirar Foto")
                        }
                    }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nome público (visto por quem não salvou)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = bio,
                onValueChange = { bio = it },
                label = { Text("Recado") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = { onUpdateProfile(name, bio, newAvatarUri, null) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.Check, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(strings.saveProfile)
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.WifiOff, contentDescription = null)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(strings.offlineMode, style = MaterialTheme.typography.titleSmall)
                        Text("Para testar envio com destinatário desconectado", style = MaterialTheme.typography.bodySmall)
                    }
                }
                Switch(
                    checked = activeAccount.isOfflineSimulated,
                    onCheckedChange = { offline ->
                        onUpdateProfile(name, bio, null, offline)
                    }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.DarkMode, contentDescription = null)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(strings.darkTheme, style = MaterialTheme.typography.titleSmall)
                }
                Switch(checked = isDarkTheme, onCheckedChange = onToggleDarkMode)
            }

            val activeHasPassword = !activeAccount.passwordHash.isNullOrBlank()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.Lock, contentDescription = null)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            if (activeHasPassword) "Alterar senha do número atual" else "Colocar senha no número atual",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            if (activeHasPassword) "Exige senha atual para alterar" else "Sem senha no momento — defina direto",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                OutlinedButton(
                    onClick = { passwordTargetAccount = activeAccount },
                    modifier = Modifier.testTag("settings_active_password_btn")
                ) {
                    Text(if (activeHasPassword) "Alterar" else "Colocar")
                }
            }

            // App Language Setting (starts with device language "system")
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Language, contentDescription = null)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(strings.appLanguageLabel, style = MaterialTheme.typography.titleSmall)
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(
                        "system" to strings.systemLanguageOption,
                        "pt" to "Português",
                        "en" to "English",
                        "es" to "Español"
                    ).forEach { (code, label) ->
                        FilterChip(
                            selected = appLanguage == code,
                            onClick = { onChangeLanguage(code) },
                            label = { Text(label) },
                            modifier = Modifier.testTag("lang_chip_$code")
                        )
                    }
                }
            }

            if (needsNotificationPermission || needsOverlayPermission) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Permissões de Chamada e Sobreposição", style = MaterialTheme.typography.titleSmall)
                        if (needsNotificationPermission) {
                            OutlinedButton(onClick = onRequestNotifications, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Filled.NotificationsActive, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Ativar Notificações")
                            }
                        }
                        if (needsOverlayPermission) {
                            OutlinedButton(onClick = onRequestOverlay, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Filled.Layers, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Ativar Sobreposição Automática")
                            }
                        }
                    }
                }
            }

            HorizontalDivider()

            Text("Contas / Números neste Aparelho", style = MaterialTheme.typography.titleMedium)
            allAccounts.forEach { acc ->
                val hasPassword = !acc.passwordHash.isNullOrBlank()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        .clickable { onSwitchAccount(acc.phoneNumber) }
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    UserAvatar(acc.avatarUri, acc.publicName, size = 38.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(acc.publicName, style = MaterialTheme.typography.titleSmall)
                        Text(acc.phoneNumber, style = MaterialTheme.typography.bodySmall)
                        if (acc.phoneNumber == activeAccount.phoneNumber) {
                            Text("Número ativo", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    OutlinedButton(
                        onClick = { passwordTargetAccount = acc },
                        modifier = Modifier.testTag("password_btn_${acc.phoneNumber}")
                    ) {
                        Icon(
                            Icons.Filled.Lock,
                            contentDescription = if (hasPassword) "Alterar senha" else "Definir senha",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (hasPassword) "Alterar Senha" else "Colocar Senha")
                    }
                }
            }

            OutlinedButton(
                onClick = onCreateNewNumber,
                modifier = Modifier.fillMaxWidth().testTag("settings_create_or_login_btn")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Criar ou Entrar com Número + Senha")
            }

            HorizontalDivider()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Star, contentDescription = null, tint = AmberWarn)
                Spacer(modifier = Modifier.width(8.dp))
                Text("${strings.starredMessagesTitle} (${starredMessages.size})", style = MaterialTheme.typography.titleMedium)
            }
            if (starredMessages.isEmpty()) {
                Text(
                    text = "Segure qualquer mensagem em uma conversa e toque em Favoritar para vê-la aqui.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                starredMessages.take(25).forEach { msg ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(resolveName(msg.senderNumber), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                Text(formatFixedTime(msg.createdAtMillis, timeZoneId), style = MaterialTheme.typography.labelSmall)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = msg.textContent.ifBlank { msg.fileName.orEmpty().ifBlank { msg.type } },
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (blockedContacts.isNotEmpty()) {
                HorizontalDivider()
                Text(strings.blockedContactsTitle, style = MaterialTheme.typography.titleMedium)
                blockedContacts.forEach { contact ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(contact.customSavedName.ifBlank { contact.targetNumber }, style = MaterialTheme.typography.titleSmall)
                            Text(contact.targetNumber, style = MaterialTheme.typography.bodySmall)
                        }
                        TextButton(onClick = { onUnblockContact(contact.targetNumber) }) {
                            Text(strings.unblock)
                        }
                    }
                }
            }
        }
    }

    passwordTargetAccount?.let { targetAcc ->
        var oldPass by remember(targetAcc.phoneNumber) { mutableStateOf("") }
        var showOldPass by remember { mutableStateOf(false) }
        var newPass by remember(targetAcc.phoneNumber) { mutableStateOf("") }
        var showPass by remember { mutableStateOf(false) }
        var passwordError by remember(targetAcc.phoneNumber) { mutableStateOf<String?>(null) }
        val alreadyProtected = !targetAcc.passwordHash.isNullOrBlank()

        AlertDialog(
            onDismissRequest = { passwordTargetAccount = null },
            title = {
                Text(
                    if (alreadyProtected) "Alterar senha de ${targetAcc.phoneNumber}"
                    else "Definir senha para ${targetAcc.phoneNumber}"
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (alreadyProtected) {
                            "Digite sua senha atual primeiro para alterar ou remover a senha deste número."
                        } else {
                            "Este número ainda não tem senha. Defina uma senha para proteger e permitir login em qualquer celular ou PC."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (alreadyProtected) {
                        OutlinedTextField(
                            value = oldPass,
                            onValueChange = {
                                oldPass = it
                                passwordError = null
                            },
                            label = { Text("Senha atual (obrigatória)") },
                            singleLine = true,
                            isError = passwordError != null,
                            visualTransformation = if (showOldPass) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showOldPass = !showOldPass }) {
                                    Icon(
                                        if (showOldPass) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                        contentDescription = "Mostrar senha atual"
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth().testTag("settings_old_password_input")
                        )
                    }
                    OutlinedTextField(
                        value = newPass,
                        onValueChange = {
                            newPass = it
                            passwordError = null
                        },
                        label = { Text(if (alreadyProtected) "Nova senha" else "Senha do número") },
                        singleLine = true,
                        visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showPass = !showPass }) {
                                Icon(
                                    if (showPass) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = "Mostrar senha"
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("settings_number_password_input")
                    )
                    if (passwordError != null) {
                        Text(
                            text = passwordError!!,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.testTag("settings_password_error")
                        )
                    }
                    if (alreadyProtected) {
                        TextButton(
                            enabled = oldPass.isNotEmpty(),
                            onClick = {
                                onSetNumberPassword(targetAcc.phoneNumber, "", oldPass) { ok, err ->
                                    if (ok) passwordTargetAccount = null
                                    else passwordError = err
                                }
                            }
                        ) {
                            Text(
                                "Remover senha atual",
                                color = if (oldPass.isNotEmpty()) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSetNumberPassword(
                            targetAcc.phoneNumber,
                            newPass,
                            if (alreadyProtected) oldPass else null
                        ) { ok, err ->
                            if (ok) passwordTargetAccount = null
                            else passwordError = err
                        }
                    },
                    enabled = newPass.isNotEmpty() && (!alreadyProtected || oldPass.isNotEmpty()),
                    modifier = Modifier.testTag("settings_save_password_btn")
                ) {
                    Text(if (alreadyProtected) "Alterar Senha" else "Salvar Senha")
                }
            },
            dismissButton = {
                TextButton(onClick = { passwordTargetAccount = null }) { Text("Cancelar") }
            }
        )
    }

    if (showProfileCamera) {
        InAppCameraDialog(
            confirmButtonLabel = "Usar Foto de Perfil",
            allowVideo = false,
            showCaptionField = false,
            onDismiss = { showProfileCamera = false },
            onMediaCaptured = { uri, _, _ ->
                showProfileCamera = false
                newAvatarUri = uri
            }
        )
    }
}
