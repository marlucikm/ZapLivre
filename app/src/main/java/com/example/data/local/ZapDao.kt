package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ZapDao {
    // Accounts
    @Query("SELECT * FROM user_accounts ORDER BY createdAtMillis ASC")
    fun observeAllAccounts(): Flow<List<UserAccountEntity>>

    @Query("SELECT * FROM user_accounts WHERE phoneNumber = :phone LIMIT 1")
    fun observeAccount(phone: String): Flow<UserAccountEntity?>

    @Query("SELECT * FROM user_accounts WHERE phoneNumber = :phone LIMIT 1")
    suspend fun getAccount(phone: String): UserAccountEntity?

    @Query("SELECT phoneNumber FROM user_accounts")
    suspend fun getAllAccountPhones(): List<String>

    @Query("SELECT COUNT(*) FROM user_accounts WHERE phoneNumber = :phone")
    suspend fun countByPhone(phone: String): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAccount(account: UserAccountEntity)

    @Update
    suspend fun updateAccount(account: UserAccountEntity)

    // Contact aliases & blocking
    @Query("SELECT * FROM contact_aliases WHERE ownerNumber = :ownerNumber ORDER BY customSavedName ASC")
    fun observeContactsFor(ownerNumber: String): Flow<List<ContactAliasEntity>>

    @Query("SELECT * FROM contact_aliases WHERE ownerNumber = :ownerNumber AND targetNumber = :targetNumber LIMIT 1")
    suspend fun getContactAlias(ownerNumber: String, targetNumber: String): ContactAliasEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertContactAlias(alias: ContactAliasEntity)

    @Query("SELECT * FROM contact_aliases")
    suspend fun getAllAliasesSnapshot(): List<ContactAliasEntity>

    @Query("SELECT * FROM contact_aliases WHERE targetNumber = :myPhone AND isBlocked = 1")
    fun observeContactsWhoBlockedMe(myPhone: String): Flow<List<ContactAliasEntity>>

    @Query("DELETE FROM contact_aliases WHERE ownerNumber = :ownerNumber AND targetNumber = :targetNumber")
    suspend fun deleteContactAlias(ownerNumber: String, targetNumber: String)

    // Chats (Pinned first, then most recent)
    @Query("SELECT * FROM chats ORDER BY isPinned DESC, lastMessageTimestamp DESC")
    fun observeAllChats(): Flow<List<ChatEntity>>

    @Query("SELECT * FROM chats")
    suspend fun getAllChatsSnapshot(): List<ChatEntity>

    @Query("SELECT * FROM chats WHERE chatId = :chatId LIMIT 1")
    fun observeChat(chatId: String): Flow<ChatEntity?>

    @Query("SELECT * FROM chats WHERE chatId = :chatId LIMIT 1")
    suspend fun getChat(chatId: String): ChatEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChat(chat: ChatEntity)

    @Query("DELETE FROM chats WHERE chatId = :chatId")
    suspend fun deleteChat(chatId: String)

    @Query("UPDATE chats SET typingNumber = :typingNumber WHERE chatId = :chatId")
    suspend fun updateTyping(chatId: String, typingNumber: String?)

    @Query("UPDATE chats SET recordingNumber = :recordingNumber WHERE chatId = :chatId")
    suspend fun updateRecording(chatId: String, recordingNumber: String?)

    // Messages
    @Query("SELECT * FROM messages WHERE chatId = :chatId ORDER BY createdAtMillis ASC")
    fun observeMessages(chatId: String): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE starredByJson LIKE '%' || :phone || '%' ORDER BY createdAtMillis DESC")
    fun observeStarredMessages(phone: String): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE messageId = :messageId LIMIT 1")
    suspend fun getMessage(messageId: String): MessageEntity?

    @Query("SELECT * FROM messages WHERE chatId = :chatId ORDER BY createdAtMillis DESC LIMIT 1")
    suspend fun getLastMessage(chatId: String): MessageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessage(message: MessageEntity)

    @Query("DELETE FROM messages WHERE chatId = :chatId")
    suspend fun clearChatMessages(chatId: String)

    @Query("DELETE FROM messages WHERE expiresAtMillis IS NOT NULL AND expiresAtMillis <= :nowMillis")
    suspend fun purgeExpiredMessages(nowMillis: Long)

    @Query("SELECT * FROM messages WHERE chatId = :chatId AND senderNumber != :readerNumber AND status != 'READ_TWO_BLUE'")
    suspend fun getUnreadMessagesForReader(chatId: String, readerNumber: String): List<MessageEntity>

    @Query("SELECT * FROM messages WHERE status = 'SENT_ONE_TICK'")
    suspend fun getPendingOfflineMessages(): List<MessageEntity>

    // Stories
    @Query("SELECT * FROM stories WHERE expiresAtMillis > :nowMillis ORDER BY createdAtMillis DESC")
    fun observeActiveStories(nowMillis: Long): Flow<List<StoryEntity>>

    @Query("SELECT * FROM stories WHERE storyId = :storyId LIMIT 1")
    suspend fun getStory(storyId: String): StoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStory(story: StoryEntity)

    @Query("DELETE FROM stories WHERE storyId = :storyId")
    suspend fun deleteStory(storyId: String)

    // Stickers
    @Query("SELECT * FROM stickers ORDER BY createdAtMillis DESC")
    fun observeAllStickers(): Flow<List<StickerEntity>>

    @Query("SELECT * FROM stickers WHERE stickerId = :stickerId LIMIT 1")
    suspend fun getSticker(stickerId: String): StickerEntity?

    @Query("SELECT * FROM stickers WHERE mediaUri = :mediaUri LIMIT 1")
    suspend fun getStickerByMediaUri(mediaUri: String): StickerEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSticker(sticker: StickerEntity)

    @Query("DELETE FROM stickers WHERE stickerId = :stickerId")
    suspend fun deleteSticker(stickerId: String)

    // Calls
    @Query("SELECT * FROM call_logs WHERE callerNumber = :phone OR calleeNumber = :phone ORDER BY startedAtMillis DESC")
    fun observeCallLogsFor(phone: String): Flow<List<CallLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCallLog(callLog: CallLogEntity)

    // Scheduled Messages
    @Query("SELECT * FROM scheduled_messages WHERE chatId = :chatId AND senderNumber = :senderNumber ORDER BY scheduledForMillis ASC")
    fun observeScheduledForChat(chatId: String, senderNumber: String): Flow<List<ScheduledMessageEntity>>

    @Query("SELECT * FROM scheduled_messages WHERE scheduledForMillis <= :nowMillis ORDER BY scheduledForMillis ASC")
    suspend fun getDueScheduledMessages(nowMillis: Long): List<ScheduledMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertScheduledMessage(item: ScheduledMessageEntity)

    @Query("DELETE FROM scheduled_messages WHERE scheduleId = :scheduleId")
    suspend fun deleteScheduledMessage(scheduleId: String)

    // Quick Replies
    @Query("SELECT * FROM quick_replies WHERE ownerNumber = :ownerNumber ORDER BY shortcut ASC")
    fun observeQuickReplies(ownerNumber: String): Flow<List<QuickReplyEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertQuickReply(item: QuickReplyEntity)

    @Query("DELETE FROM quick_replies WHERE replyId = :replyId")
    suspend fun deleteQuickReply(replyId: String)
}
