package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_accounts")
data class UserAccountEntity(
    @PrimaryKey val phoneNumber: String,
    val countryCode: String,
    val countryName: String,
    val areaCode: String,
    val localNumber: String,
    val publicName: String,
    val bio: String = "Disponível no ZapLivre",
    val avatarUri: String? = null,
    val isOfflineSimulated: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val passwordHash: String? = null
)

@Entity(tableName = "contact_aliases")
data class ContactAliasEntity(
    @PrimaryKey val id: String,
    val ownerNumber: String,
    val targetNumber: String,
    val customSavedName: String,
    val isBlocked: Boolean = false,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "chats")
data class ChatEntity(
    @PrimaryKey val chatId: String,
    val isGroup: Boolean,
    val title: String,
    val avatarUri: String? = null,
    val rulesText: String = "",
    val onlyAdminsCanSend: Boolean = false,
    val onlyAdminsCanEditInfo: Boolean = false,
    val ownerNumber: String = "",
    val adminNumbersJson: String = "[]",
    val participantNumbersJson: String = "[]",
    val participant1: String = "",
    val participant2: String = "",
    val lastMessagePreview: String = "",
    val lastMessageTimestamp: Long = 0L,
    val typingNumber: String? = null,
    val recordingNumber: String? = null,
    val isPinned: Boolean = false,
    val isMuted: Boolean = false,
    val disappearingDurationHours: Int = 0,
    val wallpaperIndex: Int = 0,
    val isLocked: Boolean = false,
    val lockPasswordHash: String? = null
)

@Entity(tableName = "messages")
data class MessageEntity(
    @PrimaryKey val messageId: String,
    val chatId: String,
    val senderNumber: String,
    val type: String, // TEXT, IMAGE, VIDEO, AUDIO, DOCUMENT, STICKER, LOCATION_FIXED, LOCATION_LIVE, POLL, LINK, SYSTEM
    val textContent: String = "",
    val mediaUri: String? = null,
    val mediaDurationMs: Long = 0L,
    val stickerHasAudio: Boolean = false,
    val stickerOverlayText: String = "",
    val linkUrl: String? = null,
    val linkTitle: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val locationLabel: String? = null,
    val liveLocationExpiresAtMillis: Long? = null,
    val pollQuestion: String? = null,
    val pollOptionsJson: String? = null,
    val pollAllowMultiple: Boolean = false,
    val replyToMessageId: String? = null,
    val replyToSenderNumber: String? = null,
    val replyToPreview: String? = null,
    val mentionsJson: String = "[]",
    val status: String = "CLOCK",
    val createdAtMillis: Long,
    val editedAtMillis: Long? = null,
    val deletedForEveryone: Boolean = false,
    val deletedForNumbersJson: String = "[]",
    val reactionsJson: String = "{}",
    val starredByJson: String = "[]",
    val isPinned: Boolean = false,
    val isForwarded: Boolean = false,
    val fileName: String? = null,
    val fileSizeBytes: Long = 0L,
    val fileMimeType: String? = null,
    val expiresAtMillis: Long? = null,
    val isViewOnce: Boolean = false,
    val viewOnceOpened: Boolean = false,
    val stickerId: String? = null,
    val stickerAudioUri: String? = null,
    val stickerAudioTitle: String? = null,
    val stickerAudioStartMs: Long = 0L,
    val stickerAudioEndMs: Long = 0L
)

@Entity(tableName = "stories")
data class StoryEntity(
    @PrimaryKey val storyId: String,
    val authorNumber: String,
    val mediaUri: String,
    val isVideo: Boolean = false,
    val caption: String = "",
    val audienceMode: String = "ALL_CONTACTS",
    val audienceNumbersJson: String = "[]",
    val viewedByJson: String = "[]",
    val createdAtMillis: Long,
    val expiresAtMillis: Long,
    val musicTitle: String? = null,
    val musicArtist: String? = null,
    val musicPreviewUrl: String? = null,
    val musicArtworkUrl: String? = null,
    val musicStartMs: Long = 0L,
    val musicEndMs: Long = 30_000L
)

@Entity(tableName = "stickers")
data class StickerEntity(
    @PrimaryKey val stickerId: String,
    val creatorNumber: String,
    val mediaUri: String,
    val overlayText: String = "",
    val isVideo: Boolean = false,
    val durationMs: Long = 0L,
    val hasAudio: Boolean = false,
    val createdAtMillis: Long,
    val audioUri: String? = null,
    val audioTitle: String? = null,
    val audioStartMs: Long = 0L,
    val audioEndMs: Long = 0L,
    val favoritedByJson: String = "[]"
)

@Entity(tableName = "call_logs")
data class CallLogEntity(
    @PrimaryKey val callId: String,
    val callerNumber: String,
    val calleeNumber: String,
    val isVideo: Boolean,
    val status: String,
    val startedAtMillis: Long,
    val endedAtMillis: Long? = null
)

@Entity(tableName = "scheduled_messages")
data class ScheduledMessageEntity(
    @PrimaryKey val scheduleId: String,
    val chatId: String,
    val senderNumber: String,
    val textContent: String,
    val scheduledForMillis: Long,
    val createdAtMillis: Long
)

@Entity(tableName = "quick_replies")
data class QuickReplyEntity(
    @PrimaryKey val replyId: String,
    val ownerNumber: String,
    val shortcut: String,
    val messageText: String,
    val createdAtMillis: Long
)
