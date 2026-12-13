package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.calls.ActiveCallState
import com.example.data.model.MessageStatus
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardType
import com.example.data.model.CountryInfo
import com.example.data.model.SUPPORTED_COUNTRIES
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.LiveGreen
import com.example.ui.theme.LocalZapPalette

@Composable
fun UserAvatar(
    avatarUri: String?,
    name: String,
    size: Dp = 48.dp,
    isGroup: Boolean = false,
    isBlocked: Boolean = false,
    modifier: Modifier = Modifier
) {
    val showSilhouette = isBlocked || avatarUri.isNullOrBlank()
    val circleColor = when {
        showSilhouette -> Color(0xFFD6DBE0)
        isGroup -> MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(circleColor),
        contentAlignment = Alignment.Center
    ) {
        if (!isBlocked && !avatarUri.isNullOrBlank()) {
            AsyncImage(
                model = avatarUri,
                contentDescription = name,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Icon(
                imageVector = if (isGroup && !isBlocked) Icons.Filled.Group else Icons.Filled.Person,
                contentDescription = name,
                tint = Color(0xFF7D8590),
                modifier = Modifier.size(size * 0.62f)
            )
        }
    }
}

@Composable
fun MessageStatusTicks(status: String, modifier: Modifier = Modifier) {
    val palette = LocalZapPalette.current
    when (status) {
        MessageStatus.CLOCK.name -> {
            Icon(
                imageVector = Icons.Filled.Schedule,
                contentDescription = "Enviando",
                tint = palette.tickDelivered,
                modifier = modifier.size(14.dp)
            )
        }
        MessageStatus.SENT_ONE_TICK.name -> {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = "Enviada (destinatário offline)",
                tint = palette.tickDelivered,
                modifier = modifier.size(15.dp)
            )
        }
        MessageStatus.DELIVERED_TWO_GRAY.name -> {
            Icon(
                imageVector = Icons.Filled.DoneAll,
                contentDescription = "Entregue",
                tint = palette.tickDelivered,
                modifier = modifier.size(16.dp)
            )
        }
        MessageStatus.READ_TWO_BLUE.name -> {
            Icon(
                imageVector = Icons.Filled.DoneAll,
                contentDescription = "Visualizada",
                tint = palette.tickRead,
                modifier = modifier.size(16.dp)
            )
        }
    }
}

@Composable
fun ActiveCallTopBanner(
    callState: ActiveCallState,
    onReopenCall: () -> Unit,
    onHangUp: () -> Unit
) {
    AnimatedVisibility(visible = callState.isActiveOrRinging) {
        Surface(
            color = LiveGreen,
            contentColor = Color(0xFF002116),
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onReopenCall() }
                .testTag("active_call_top_banner")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Call,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Em ligação com ${callState.peerName.ifBlank { callState.peerNumber }} • Toque para abrir",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onHangUp,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(CoralAlert)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CallEnd,
                        contentDescription = "Desligar chamada",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun PermissionOnboardingCard(
    needsNotifications: Boolean,
    needsOverlay: Boolean,
    onRequestNotifications: () -> Unit,
    onRequestOverlay: () -> Unit
) {
    if (!needsNotifications && !needsOverlay) return
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "Ative notificações e sobreposição",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Text(
                text = "Receba mensagens, chamadas na tela bloqueada e a mini-chamada automática fora do app.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                modifier = Modifier.padding(top = 4.dp, bottom = 10.dp)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (needsNotifications) {
                    FilledTonalButton(
                        onClick = onRequestNotifications,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.testTag("grant_notifications_btn")
                    ) {
                        Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Notificações")
                    }
                }
                if (needsOverlay) {
                    FilledTonalButton(
                        onClick = onRequestOverlay,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        ),
                        modifier = Modifier.testTag("grant_overlay_btn")
                    ) {
                        Icon(Icons.Filled.Layers, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Sobreposição")
                    }
                }
            }
        }
    }
}

@Composable
fun ExactPhoneEntryFields(
    selectedCountry: CountryInfo,
    onCountryChange: (CountryInfo) -> Unit,
    areaCode: String,
    onAreaCodeChange: (String) -> Unit,
    localNumber: String,
    onLocalNumberChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var countryExpanded by remember { mutableStateOf(false) }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box {
            OutlinedButton(
                onClick = { countryExpanded = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "${selectedCountry.flag}  ${selectedCountry.name} (${selectedCountry.dialCode})",
                    modifier = Modifier.weight(1f)
                )
                Icon(Icons.Filled.ArrowDropDown, contentDescription = "Selecionar país")
            }
            DropdownMenu(
                expanded = countryExpanded,
                onDismissRequest = { countryExpanded = false }
            ) {
                SUPPORTED_COUNTRIES.forEach { country ->
                    DropdownMenuItem(
                        text = { Text("${country.flag}  ${country.name} (${country.dialCode})") },
                        onClick = {
                            onCountryChange(country)
                            countryExpanded = false
                        }
                    )
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = areaCode,
                onValueChange = { onAreaCodeChange(it.filter { ch -> ch.isDigit() }.take(4)) },
                label = { Text("DDD") },
                placeholder = { Text(selectedCountry.exampleAreaCode) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier
                    .width(96.dp)
                    .testTag("exact_phone_ddd_input")
            )
            OutlinedTextField(
                value = localNumber,
                onValueChange = { onLocalNumberChange(it.filter { ch -> ch.isDigit() }.take(11)) },
                label = { Text("Número inteiro") },
                placeholder = { Text("999123456") },
                leadingIcon = { Icon(Icons.Filled.Phone, contentDescription = null) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("exact_phone_number_input")
            )
        }
    }
}
