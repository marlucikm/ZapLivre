package com.example.ui.components

import android.content.Intent
import android.media.MediaPlayer
import android.net.Uri
import android.widget.VideoView
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Forward
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Forward5
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.LooksOne
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Replay5
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.example.data.local.MessageEntity
import com.example.data.model.JsonListCodec
import com.example.data.model.MessageType
import com.example.media.AudioPlaybackState
import com.example.media.MediaStorageHelper
import com.example.ui.formatDurationSeconds
import com.example.ui.formatFixedTime
import com.example.ui.theme.LocalAppTimeZone
import com.example.ui.theme.LocalZapPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun MessageBubbleItem(
    message: MessageEntity,
    myPhone: String,
    isMine: Boolean,
    isGroup: Boolean,
    senderName: String,
    audioState: AudioPlaybackState,
    resolveName: (String) -> String,
    onSwipeReply: (MessageEntity) -> Unit,
    onLongPress: (MessageEntity) -> Unit,
    onJumpToMessage: (String) -> Unit,
    onToggleReaction: (String, String) -> Unit,
    onToggleAudio: (String, String) -> Unit,
    onSeekAudio: (String, Int) -> Unit,
    onRewindOrForwardAudio: (String, String, Int) -> Unit,
    onCycleAudioSpeed: () -> Unit,
    onVotePoll: (String, String) -> Unit,
    onOpenImagePreview: (String) -> Unit,
    onOpenViewOnce: (MessageEntity) -> Unit,
    onClickSticker: (MessageEntity) -> Unit = {}
) {
    val context = LocalContext.current
    val palette = LocalZapPalette.current
    val timeZoneId = LocalAppTimeZone.current
    val scope = rememberCoroutineScope()
    val dragOffset = remember { Animatable(0f) }

    if (message.type == MessageType.SYSTEM.name) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)
            ) {
                Text(
                    text = message.textContent,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
        return
    }

    val isSticker = message.type == MessageType.STICKER.name && !message.deletedForEveryone
    val reactions = remember(message.reactionsJson) { JsonListCodec.decodeReactions(message.reactionsJson) }
    val isStarredByMe = remember(message.starredByJson, myPhone) {
        myPhone in JsonListCodec.decodeStrings(message.starredByJson)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 3.dp)
            .pointerInput(message.messageId) {
                detectHorizontalDragGestures(
                    onHorizontalDrag = { _, dragAmount ->
                        val next = (dragOffset.value + dragAmount).coerceIn(0f, 150f)
                        scope.launch { dragOffset.snapTo(next) }
                    },
                    onDragEnd = {
                        if (dragOffset.value >= 75f) {
                            onSwipeReply(message)
                        }
                        scope.launch { dragOffset.animateTo(0f) }
                    },
                    onDragCancel = {
                        scope.launch { dragOffset.animateTo(0f) }
                    }
                )
            }
    ) {
        if (dragOffset.value > 20f) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Reply,
                contentDescription = "Responder",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 8.dp)
                    .size(22.dp)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(dragOffset.value.roundToInt(), 0) },
            horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
        ) {
            val bubbleShape = RoundedCornerShape(
                topStart = if (isMine) 18.dp else 4.dp,
                topEnd = if (isMine) 4.dp else 18.dp,
                bottomStart = 18.dp,
                bottomEnd = 18.dp
            )

            val containerColor = when {
                isSticker -> Color.Transparent
                isMine -> palette.outgoingBubble
                else -> palette.incomingBubble
            }

            Surface(
                shape = bubbleShape,
                color = containerColor,
                tonalElevation = if (isSticker) 0.dp else 1.dp,
                shadowElevation = if (isSticker) 0.dp else 1.dp,
                modifier = Modifier
                    .widthIn(min = 104.dp, max = 310.dp)
                    .combinedClickable(
                        onClick = { if (isSticker) onClickSticker(message) },
                        onLongClick = { onLongPress(message) }
                    )
            ) {
                Column(modifier = Modifier.padding(if (isSticker) 4.dp else 10.dp)) {
                    if (message.isForwarded && !message.deletedForEveryone && !isSticker) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 2.dp)) {
                            Icon(
                                Icons.AutoMirrored.Filled.Forward,
                                contentDescription = null,
                                tint = palette.subtleText,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Encaminhada",
                                style = MaterialTheme.typography.labelSmall,
                                fontStyle = FontStyle.Italic,
                                color = palette.subtleText
                            )
                        }
                    }

                    if (isGroup && !isMine && !isSticker) {
                        Text(
                            text = senderName,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                    }

                    if (!message.replyToMessageId.isNullOrBlank() && !message.deletedForEveryone) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f))
                                .clickable { onJumpToMessage(message.replyToMessageId) }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(30.dp)
                                    .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp))
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = message.replyToSenderNumber?.let(resolveName) ?: "Mensagem",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = message.replyToPreview.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    if (message.deletedForEveryone) {
                        Text(
                            text = "Mensagem apagada",
                            style = MaterialTheme.typography.bodyMedium,
                            fontStyle = FontStyle.Italic,
                            color = palette.subtleText
                        )
                    } else {
                        when (message.type) {
                            MessageType.TEXT.name, MessageType.LINK.name -> {
                                MentionHighlightText(
                                    text = message.textContent,
                                    mentionColor = palette.mentionColor
                                )
                                if (!message.linkUrl.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f))
                                            .clickable {
                                                runCatching {
                                                    context.startActivity(
                                                        Intent(Intent.ACTION_VIEW, Uri.parse(message.linkUrl))
                                                    )
                                                }
                                            }
                                            .padding(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Filled.Link,
                                            contentDescription = "Abrir link",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = message.linkUrl,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                textDecoration = TextDecoration.Underline
                                            ),
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            MessageType.IMAGE.name -> {
                                if (message.isViewOnce) {
                                    ViewOnceMediaPill(
                                        isVideo = false,
                                        opened = message.viewOnceOpened,
                                        subtleColor = palette.subtleText,
                                        onClick = { onOpenViewOnce(message) }
                                    )
                                } else {
                                    if (!message.mediaUri.isNullOrBlank()) {
                                        AsyncImage(
                                            model = message.mediaUri,
                                            contentDescription = "Foto enviada",
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(190.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable { onOpenImagePreview(message.mediaUri) },
                                            contentScale = ContentScale.Crop
                                        )
                                    }
                                    if (message.textContent.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        MentionHighlightText(message.textContent, palette.mentionColor)
                                    }
                                }
                            }

                            MessageType.VIDEO.name -> {
                                if (message.isViewOnce) {
                                    ViewOnceMediaPill(
                                        isVideo = true,
                                        opened = message.viewOnceOpened,
                                        subtleColor = palette.subtleText,
                                        onClick = { onOpenViewOnce(message) }
                                    )
                                } else {
                                    VideoInlineBubble(
                                        videoUri = message.mediaUri.orEmpty(),
                                        durationMs = message.mediaDurationMs,
                                        caption = message.textContent
                                    )
                                }
                            }

                            MessageType.DOCUMENT.name -> {
                                Row(
                                    modifier = Modifier
                                        .width(240.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                                        .clickable {
                                            val contentUri = message.mediaUri?.let {
                                                MediaStorageHelper.getContentUriForInternalFile(context, it)
                                            }
                                            if (contentUri != null) {
                                                val intent = Intent(Intent.ACTION_VIEW).apply {
                                                    setDataAndType(contentUri, message.fileMimeType ?: "*/*")
                                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                }
                                                runCatching { context.startActivity(Intent.createChooser(intent, "Abrir arquivo")) }
                                            }
                                        }
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.primary),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Filled.Description,
                                            contentDescription = "Arquivo",
                                            tint = Color.White
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = message.fileName ?: message.textContent.ifBlank { "Arquivo" },
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${MediaStorageHelper.formatFileSize(message.fileSizeBytes)} • Toque para abrir",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.subtleText
                                        )
                                    }
                                }
                            }

                            MessageType.AUDIO.name -> {
                                val isCurrent = audioState.activeMessageId == message.messageId
                                val playing = isCurrent && audioState.isPlaying
                                val totalMs = if (isCurrent && audioState.durationMs > 0) {
                                    audioState.durationMs.toLong()
                                } else {
                                    message.mediaDurationMs.coerceAtLeast(500L)
                                }
                                val currentPos = if (isCurrent) audioState.positionMs.toFloat() else 0f

                                Column(modifier = Modifier.width(245.dp)) {
                                    if (!message.fileName.isNullOrBlank()) {
                                        Text(
                                            text = "${message.fileName} (${MediaStorageHelper.formatFileSize(message.fileSizeBytes)})",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(bottom = 4.dp)
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        IconButton(
                                            onClick = { onToggleAudio(message.messageId, message.mediaUri.orEmpty()) },
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primary)
                                        ) {
                                            Icon(
                                                if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                                contentDescription = if (playing) "Pausar" else "Reproduzir",
                                                tint = MaterialTheme.colorScheme.onPrimary
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                onRewindOrForwardAudio(
                                                    message.messageId,
                                                    message.mediaUri.orEmpty(),
                                                    -5000
                                                )
                                            },
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Icon(Icons.Filled.Replay5, contentDescription = "Voltar 5s", modifier = Modifier.size(20.dp))
                                        }
                                        IconButton(
                                            onClick = {
                                                onRewindOrForwardAudio(
                                                    message.messageId,
                                                    message.mediaUri.orEmpty(),
                                                    5000
                                                )
                                            },
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Icon(Icons.Filled.Forward5, contentDescription = "Avançar 5s", modifier = Modifier.size(20.dp))
                                        }
                                        Slider(
                                            value = currentPos,
                                            onValueChange = { onSeekAudio(message.messageId, it.roundToInt()) },
                                            valueRange = 0f..totalMs.toFloat().coerceAtLeast(1f),
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (isCurrent) {
                                                "${formatDurationSeconds(audioState.positionMs.toLong())} / ${formatDurationSeconds(totalMs)}"
                                            } else {
                                                formatDurationSeconds(totalMs)
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.subtleText
                                        )
                                        Text(
                                            text = "${audioState.speed}x",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                                                .clickable { onCycleAudioSpeed() }
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }

                            MessageType.STICKER.name -> {
                                StickerBubbleContent(message = message)
                            }

                            MessageType.LOCATION_FIXED.name, MessageType.LOCATION_LIVE.name -> {
                                val isLive = message.type == MessageType.LOCATION_LIVE.name
                                val remainingMins = message.liveLocationExpiresAtMillis?.let {
                                    ((it - System.currentTimeMillis()) / 60_000L).coerceAtLeast(0L)
                                } ?: 0L
                                val lat = message.latitude ?: -26.9194
                                val lon = message.longitude ?: -49.0661
                                Column(
                                    modifier = Modifier
                                        .width(240.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
                                        .clickable {
                                            runCatching {
                                                context.startActivity(
                                                    Intent(Intent.ACTION_VIEW, Uri.parse("geo:$lat,$lon?q=$lat,$lon"))
                                                )
                                            }
                                        }
                                        .padding(10.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Filled.LocationOn,
                                            contentDescription = "Localização",
                                            tint = if (isLive && remainingMins > 0) palette.liveGreen else MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = when {
                                                !isLive -> "Localização atual"
                                                remainingMins > 0 -> "Localização em tempo real"
                                                else -> "Tempo real encerrada"
                                            },
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = if (isLive && remainingMins <= 0L) {
                                            "Última localização registrada: ${message.locationLabel ?: "Mapa"} (%.4f, %.4f)".format(lat, lon)
                                        } else {
                                            "${message.locationLabel ?: "Local"} (%.4f, %.4f)".format(lat, lon)
                                        },
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    if (isLive) {
                                        Text(
                                            text = if (remainingMins > 0) "Ativa por mais $remainingMins min"
                                            else "Expirou em ${formatFixedTime(message.liveLocationExpiresAtMillis ?: 0L, timeZoneId)} • Toque para ver última loc.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (remainingMins > 0) palette.liveGreen else palette.subtleText,
                                            modifier = Modifier.padding(top = 4.dp)
                                        )
                                    }
                                }
                            }

                            MessageType.POLL.name -> {
                                val options = JsonListCodec.decodePollOptions(message.pollOptionsJson)
                                val totalVotes = options.sumOf { it.voters.size }.coerceAtLeast(1)
                                Column(modifier = Modifier.width(245.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Filled.Poll, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = message.pollQuestion.orEmpty(),
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    options.forEach { opt ->
                                        val pct = opt.voters.size.toFloat() / totalVotes.toFloat()
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 3.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.65f))
                                                .clickable { onVotePoll(message.messageId, opt.id) }
                                                .padding(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(opt.text, style = MaterialTheme.typography.bodyMedium)
                                                Text("${opt.voters.size}", style = MaterialTheme.typography.labelMedium)
                                            }
                                            Spacer(modifier = Modifier.height(4.dp))
                                            LinearProgressIndicator(
                                                progress = { pct },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(5.dp)
                                                    .clip(RoundedCornerShape(3.dp))
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Timestamp + Pin + Star + Edited + Status Ticks
                    Row(
                        modifier = Modifier
                            .align(Alignment.End)
                            .padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (message.isPinned && !message.deletedForEveryone) {
                            Icon(Icons.Filled.PushPin, contentDescription = "Fixada", tint = palette.subtleText, modifier = Modifier.size(12.dp))
                        }
                        if (isStarredByMe && !message.deletedForEveryone) {
                            Icon(Icons.Filled.Star, contentDescription = "Favorita", tint = Color(0xFFFFB300), modifier = Modifier.size(12.dp))
                        }
                        if (message.editedAtMillis != null && !message.deletedForEveryone) {
                            Text(
                                text = "Editada",
                                style = MaterialTheme.typography.labelSmall,
                                fontStyle = FontStyle.Italic,
                                color = palette.subtleText
                            )
                        }
                        Text(
                            text = formatFixedTime(message.createdAtMillis, timeZoneId),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.subtleText
                        )
                        if (isMine) {
                            MessageStatusTicks(status = message.status)
                        }
                    }
                }
            }

            // Emoji Reaction Pills
            if (reactions.isNotEmpty() && !message.deletedForEveryone) {
                FlowRow(
                    modifier = Modifier.padding(top = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    reactions.forEach { (emoji, users) ->
                        val reactedByMe = myPhone in users
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (reactedByMe) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                            tonalElevation = 2.dp,
                            modifier = Modifier
                                .clickable { onToggleReaction(message.messageId, emoji) }
                        ) {
                            Text(
                                text = "$emoji ${users.size}",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MentionHighlightText(text: String, mentionColor: Color) {
    val annotated = buildAnnotatedString {
        val regex = Regex("@[\\p{L}0-9_.-]+")
        var lastIndex = 0
        regex.findAll(text).forEach { match ->
            if (match.range.first > lastIndex) {
                append(text.substring(lastIndex, match.range.first))
            }
            withStyle(SpanStyle(color = mentionColor, fontWeight = FontWeight.Bold)) {
                append(match.value)
            }
            lastIndex = match.range.last + 1
        }
        if (lastIndex < text.length) {
            append(text.substring(lastIndex))
        }
    }
    Text(text = annotated, style = MaterialTheme.typography.bodyLarge)
}

@Composable
private fun VideoInlineBubble(videoUri: String, durationMs: Long, caption: String) {
    var playing by remember { mutableStateOf(false) }
    Column(modifier = Modifier.width(230.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(175.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.Black)
                .clickable { playing = !playing },
            contentAlignment = Alignment.Center
        ) {
            if (playing && videoUri.isNotBlank()) {
                AndroidView(
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            setVideoURI(Uri.parse(videoUri))
                            setOnCompletionListener { playing = false }
                            start()
                        }
                    },
                    modifier = Modifier.matchParentSize()
                )
            } else {
                Icon(
                    Icons.Filled.PlayArrow,
                    contentDescription = "Reproduzir vídeo",
                    tint = Color.White,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(8.dp)
                )
                if (durationMs > 0) {
                    Text(
                        text = formatDurationSeconds(durationMs),
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp)
                            .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
        if (caption.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(text = caption, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun StickerBubbleContent(message: MessageEntity) {
    val context = LocalContext.current
    val isVideo = message.mediaDurationMs > 0L
    val hasExternalAudio = !message.stickerAudioUri.isNullOrBlank()
    val hasAnySound = (isVideo && message.stickerHasAudio) || hasExternalAudio
    // Always start muted as requested!
    var isMuted by remember(message.messageId) { mutableStateOf(true) }
    var videoMediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    LaunchedEffect(isMuted, videoMediaPlayer, hasExternalAudio) {
        val vol = if (isMuted || hasExternalAudio) 0f else 1f
        runCatching { videoMediaPlayer?.setVolume(vol, vol) }
    }

    LaunchedEffect(isMuted, message.messageId, message.stickerAudioUri) {
        if (isMuted || !hasExternalAudio) return@LaunchedEffect
        val uriStr = message.stickerAudioUri ?: return@LaunchedEffect
        val mp = MediaPlayer()
        try {
            if (uriStr.startsWith("http")) {
                mp.setDataSource(uriStr)
            } else {
                mp.setDataSource(context, Uri.parse(uriStr))
            }
            val prepared = kotlinx.coroutines.CompletableDeferred<Unit>()
            mp.setOnPreparedListener {
                val startMs = message.stickerAudioStartMs.toInt().coerceAtLeast(0)
                if (startMs > 0) runCatching { it.seekTo(startMs) }
                it.isLooping = true
                it.start()
                prepared.complete(Unit)
            }
            mp.setOnErrorListener { _, _, _ ->
                prepared.complete(Unit)
                true
            }
            mp.prepareAsync()
            prepared.await()
            val startMs = message.stickerAudioStartMs.toInt().coerceAtLeast(0)
            val endMs = message.stickerAudioEndMs.toInt()
            while (true) {
                delay(250L)
                if (endMs > startMs + 500 && mp.isPlaying && mp.currentPosition >= endMs) {
                    runCatching { mp.seekTo(startMs) }
                }
            }
        } catch (_: Exception) {
        } finally {
            runCatching {
                if (mp.isPlaying) mp.stop()
                mp.release()
            }
        }
    }

    DisposableEffect(message.messageId) {
        onDispose {
            videoMediaPlayer = null
        }
    }

    Box(
        modifier = Modifier
            .size(152.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Color.Transparent),
        contentAlignment = Alignment.Center
    ) {
        if (isVideo && !message.mediaUri.isNullOrBlank()) {
            AndroidView(
                factory = { ctx ->
                    VideoView(ctx).apply {
                        setVideoURI(Uri.parse(message.mediaUri))
                        setOnPreparedListener { mp ->
                            mp.isLooping = true
                            videoMediaPlayer = mp
                            val vol = if (isMuted || hasExternalAudio) 0f else 1f
                            mp.setVolume(vol, vol)
                            start()
                        }
                    }
                },
                modifier = Modifier.matchParentSize()
            )
        } else if (!message.mediaUri.isNullOrBlank()) {
            AsyncImage(
                model = message.mediaUri,
                contentDescription = "Figurinha",
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Fit
            )
        }

        if (hasAnySound) {
            IconButton(
                onClick = { isMuted = !isMuted },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.62f))
            ) {
                Icon(
                    if (isMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                    contentDescription = if (isMuted) "Ativar som da figurinha" else "Silenciar figurinha",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        if (!message.stickerAudioTitle.isNullOrBlank()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(5.dp)
                    .widthIn(max = 122.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.62f))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Icon(
                    Icons.Filled.MusicNote,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(11.dp)
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = message.stickerAudioTitle,
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (message.stickerOverlayText.isNotBlank() && isVideo) {
            Text(
                text = message.stickerOverlayText,
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(if (message.stickerAudioTitle.isNullOrBlank()) Alignment.BottomCenter else Alignment.TopStart)
                    .padding(6.dp)
                    .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun ViewOnceMediaPill(
    isVideo: Boolean,
    opened: Boolean,
    subtleColor: Color,
    onClick: () -> Unit
) {
    val label = when {
        opened && isVideo -> "Vídeo único aberto"
        opened -> "Foto única aberta"
        isVideo -> "Vídeo (visualização única)"
        else -> "Foto (visualização única)"
    }
    Row(
        modifier = Modifier
            .width(220.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = if (opened) 0.06f else 0.14f))
            .clickable(enabled = !opened) { onClick() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (opened) Icons.Filled.VisibilityOff else Icons.Filled.LooksOne,
            contentDescription = label,
            tint = if (opened) subtleColor else MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontStyle = if (opened) FontStyle.Italic else FontStyle.Normal,
                fontWeight = if (opened) FontWeight.Normal else FontWeight.SemiBold,
                color = if (opened) subtleColor else MaterialTheme.colorScheme.onSurface
            )
            if (!opened) {
                Text(
                    text = "Toque para abrir 1 vez",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
