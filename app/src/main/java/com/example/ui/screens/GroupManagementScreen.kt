package com.example.ui.screens

import android.net.Uri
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
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.ChatEntity
import com.example.data.local.UserAccountEntity
import com.example.data.model.JsonListCodec
import com.example.ui.components.InAppCameraDialog
import com.example.data.model.SUPPORTED_COUNTRIES
import com.example.ui.components.ExactPhoneEntryFields
import com.example.ui.components.UserAvatar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateGroupDialog(
    myPhone: String,
    knownContacts: List<UserAccountEntity>,
    resolveName: (String) -> String,
    onDismiss: () -> Unit,
    onCreateGroup: (String, String, Boolean, Uri?, List<String>) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var rules by remember { mutableStateOf("Respeito entre todos os membros.") }
    var onlyAdminsSend by remember { mutableStateOf(false) }
    var avatarUri by remember { mutableStateOf<Uri?>(null) }
    var showGroupCamera by remember { mutableStateOf(false) }
    val selectedMembers = remember { mutableStateListOf<String>() }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { if (it != null) avatarUri = it }
    )

    val otherAccounts = knownContacts.filter { it.phoneNumber != myPhone }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Criar Novo Grupo") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .clickable {
                                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (avatarUri != null) {
                            AsyncImage(
                                model = avatarUri,
                                contentDescription = "Foto do grupo",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Icon(Icons.Filled.AddAPhoto, contentDescription = "Foto do grupo", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Nome do grupo") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Galeria")
                    }
                    OutlinedButton(
                        onClick = { showGroupCamera = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Tirar Foto")
                    }
                }

                OutlinedTextField(
                    value = rules,
                    onValueChange = { rules = it },
                    label = { Text("Regras do grupo") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Somente admins enviam msg", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = onlyAdminsSend, onCheckedChange = { onlyAdminsSend = it })
                }

                Text("Selecionar participantes:", style = MaterialTheme.typography.labelLarge)
                if (otherAccounts.isEmpty()) {
                    Text(
                        "Crie outro número virtual para adicionar ao grupo ou crie o grupo só com você e adicione depois.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    otherAccounts.forEach { acc ->
                        val checked = acc.phoneNumber in selectedMembers
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (checked) selectedMembers.remove(acc.phoneNumber)
                                    else selectedMembers.add(acc.phoneNumber)
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    if (isChecked) selectedMembers.add(acc.phoneNumber)
                                    else selectedMembers.remove(acc.phoneNumber)
                                }
                            )
                            Text("${resolveName(acc.phoneNumber)} (${acc.phoneNumber})")
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onCreateGroup(title, rules, onlyAdminsSend, avatarUri, selectedMembers.toList())
                },
                modifier = Modifier.testTag("confirm_create_group")
            ) {
                Text("Criar Grupo")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )

    if (showGroupCamera) {
        InAppCameraDialog(
            confirmButtonLabel = "Usar Foto do Grupo",
            allowVideo = false,
            showCaptionField = false,
            onDismiss = { showGroupCamera = false },
            onMediaCaptured = { uri, _, _ ->
                showGroupCamera = false
                avatarUri = uri
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupManagementScreen(
    group: ChatEntity,
    myPhone: String,
    knownContacts: List<UserAccountEntity>,
    resolveName: (String) -> String,
    resolveAvatar: (String) -> String?,
    onBack: () -> Unit,
    onUpdateSettings: (String, String, Boolean, Boolean, Uri?) -> Unit,
    onToggleAdmin: (String, Boolean) -> Unit,
    onAddMember: (String, () -> Unit, (String) -> Unit) -> Unit,
    onRemoveMember: (String) -> Unit,
    onLeaveGroup: () -> Unit
) {
    val members = JsonListCodec.decodeStrings(group.participantNumbersJson)
    val admins = JsonListCodec.decodeStrings(group.adminNumbersJson)
    val isOwner = myPhone == group.ownerNumber
    val isAdmin = isOwner || myPhone in admins
    val canEditInfo = !group.onlyAdminsCanEditInfo || isAdmin

    var title by remember(group.title) { mutableStateOf(group.title) }
    var rules by remember(group.rulesText) { mutableStateOf(group.rulesText) }
    var onlyAdminsSend by remember(group.onlyAdminsCanSend) { mutableStateOf(group.onlyAdminsCanSend) }
    var onlyAdminsEdit by remember(group.onlyAdminsCanEditInfo) { mutableStateOf(group.onlyAdminsCanEditInfo) }
    var newAvatarUri by remember { mutableStateOf<Uri?>(null) }
    var showEditGroupCamera by remember { mutableStateOf(false) }
    var showAddMemberDialog by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { if (it != null) newAvatarUri = it }
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Dados e Regras do Grupo") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .clickable(enabled = canEditInfo) {
                                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                    ) {
                        UserAvatar(
                            avatarUri = newAvatarUri?.toString() ?: group.avatarUri,
                            name = group.title,
                            size = 72.dp,
                            isGroup = true
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        enabled = canEditInfo,
                        label = { Text("Nome do grupo") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (canEditInfo) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                        ) {
                            Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Foto da Galeria")
                        }
                        OutlinedButton(onClick = { showEditGroupCamera = true }) {
                            Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Tirar Foto")
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = rules,
                    onValueChange = { rules = it },
                    enabled = canEditInfo,
                    label = { Text("Regras do grupo") },
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Somente admins enviam mensagens", style = MaterialTheme.typography.titleSmall)
                        Text("Membros comuns ficam em modo leitura", style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(
                        checked = onlyAdminsSend,
                        enabled = isAdmin,
                        onCheckedChange = { onlyAdminsSend = it }
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Somente admins editam nome/regras", style = MaterialTheme.typography.titleSmall)
                        Text("Protege foto, nome e regras do grupo", style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(
                        checked = onlyAdminsEdit,
                        enabled = isAdmin,
                        onCheckedChange = { onlyAdminsEdit = it }
                    )
                }
            }

            if (canEditInfo) {
                item {
                    Button(
                        onClick = {
                            onUpdateSettings(title, rules, onlyAdminsSend, onlyAdminsEdit, newAvatarUri)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Salvar Configurações do Grupo")
                    }
                }
            }

            item {
                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Participantes (${members.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                    if (isAdmin) {
                        OutlinedButton(onClick = { showAddMemberDialog = true }) {
                            Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Adicionar")
                        }
                    }
                }
                Text(
                    text = "O dono principal não pode ser banido nem removido por outros admins. Se ele sair, a liderança passa ao próximo admin ou ao 1º membro adicionado.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            items(members, key = { it }) { memberPhone ->
                val memberIsOwner = memberPhone == group.ownerNumber
                val memberIsAdmin = memberIsOwner || memberPhone in admins
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    UserAvatar(
                        avatarUri = resolveAvatar(memberPhone),
                        name = resolveName(memberPhone),
                        size = 42.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(resolveName(memberPhone), style = MaterialTheme.typography.titleSmall)
                        Text(memberPhone, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    if (memberIsOwner) {
                        AssistChip(
                            onClick = {},
                            label = { Text("Dono") },
                            leadingIcon = { Icon(Icons.Filled.Shield, contentDescription = null, modifier = Modifier.size(14.dp)) }
                        )
                    } else if (memberIsAdmin) {
                        AssistChip(
                            onClick = {},
                            label = { Text("Admin") },
                            leadingIcon = { Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(14.dp)) }
                        )
                    }

                    if (isAdmin && !memberIsOwner && memberPhone != myPhone) {
                        IconButton(onClick = { onToggleAdmin(memberPhone, !memberIsAdmin) }) {
                            Icon(
                                Icons.Filled.AdminPanelSettings,
                                contentDescription = if (memberIsAdmin) "Remover admin" else "Tornar admin",
                                tint = if (memberIsAdmin) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onRemoveMember(memberPhone) }) {
                            Icon(
                                Icons.Filled.PersonRemove,
                                contentDescription = "Remover do grupo",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = onLeaveGroup,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 24.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Sair do Grupo")
                }
            }
        }
    }

    if (showAddMemberDialog) {
        val candidates = knownContacts.filter { it.phoneNumber !in members }
        var selectedCountry by remember { mutableStateOf(SUPPORTED_COUNTRIES.first()) }
        var areaCode by remember { mutableStateOf("") }
        var localNumber by remember { mutableStateOf("") }
        var addError by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showAddMemberDialog = false },
            title = { Text("Adicionar Participante") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Digite o número completo exato da pessoa:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    ExactPhoneEntryFields(
                        selectedCountry = selectedCountry,
                        onCountryChange = {
                            selectedCountry = it
                            addError = null
                        },
                        areaCode = areaCode,
                        onAreaCodeChange = {
                            areaCode = it
                            addError = null
                        },
                        localNumber = localNumber,
                        onLocalNumberChange = {
                            localNumber = it
                            addError = null
                        }
                    )
                    if (addError != null) {
                        Text(
                            text = addError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    Button(
                        onClick = {
                            val cleanDdd = areaCode.filter { it.isDigit() }
                            val cleanNum = localNumber.filter { it.isDigit() }
                            if (cleanDdd.isEmpty() || cleanNum.length < 4) {
                                addError = "Preencha o DDD e o número completo."
                            } else {
                                val full = "${selectedCountry.dialCode} $cleanDdd $cleanNum"
                                onAddMember(
                                    full,
                                    { showAddMemberDialog = false },
                                    { err -> addError = err }
                                )
                            }
                        },
                        enabled = areaCode.isNotBlank() && localNumber.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Adicionar Número")
                    }

                    if (candidates.isNotEmpty()) {
                        HorizontalDivider()
                        Text("Seus contatos salvos:", style = MaterialTheme.typography.labelLarge)
                        candidates.forEach { acc ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onAddMember(
                                            acc.phoneNumber,
                                            { showAddMemberDialog = false },
                                            { err -> addError = err }
                                        )
                                    }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                UserAvatar(acc.avatarUri, acc.publicName, size = 36.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(resolveName(acc.phoneNumber), style = MaterialTheme.typography.titleSmall)
                                    Text(acc.phoneNumber, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAddMemberDialog = false }) { Text("Fechar") }
            }
        )
    }

    if (showEditGroupCamera) {
        InAppCameraDialog(
            confirmButtonLabel = "Usar Foto do Grupo",
            allowVideo = false,
            showCaptionField = false,
            onDismiss = { showEditGroupCamera = false },
            onMediaCaptured = { uri, _, _ ->
                showEditGroupCamera = false
                newAvatarUri = uri
            }
        )
    }
}
