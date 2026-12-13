package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.calls.CallCoordinator
import com.example.calls.CallStartResult
import com.example.data.CreateNumberResult
import com.example.data.GroupActionResult
import com.example.data.LoginNumberResult
import com.example.data.PasswordHasher
import com.example.data.ZapRepository
import com.example.data.local.ChatEntity
import com.example.data.local.ContactAliasEntity
import com.example.data.local.SessionPreferences
import com.example.data.local.ZapDatabase
import com.example.data.model.JsonListCodec
import com.example.data.model.MessageType
import com.example.data.model.MusicTrack
import com.example.data.model.SUPPORTED_COUNTRIES
import com.example.data.model.StoryAudienceMode
import com.example.data.model.timeZoneForCountry
import com.example.media.MediaStorageHelper
import com.example.ui.formatFixedTime
import com.example.ui.theme.resolveStrings
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {
    private lateinit var context: Context
    private lateinit var db: ZapDatabase
    private lateinit var repo: ZapRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, ZapDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = ZapRepository(db.zapDao(), SessionPreferences(context))
        CallCoordinator.init(context, repo)
        CallCoordinator.hangUp()
    }

    @After
    fun tearDown() {
        CallCoordinator.hangUp()
        db.close()
    }

    @Test
    fun `app name is ZapLivre`() {
        assertEquals("ZapLivre", context.getString(R.string.app_name))
    }

    @Test
    fun `virtual number creation rejects duplicates`() = runTest {
        val brazil = SUPPORTED_COUNTRIES.first()
        val first = repo.createVirtualNumber(brazil, "47", "99998888", "Arthur", null)
        assertTrue(first is CreateNumberResult.Success)

        val duplicate = repo.createVirtualNumber(brazil, "47", "99998888", "Outro", null)
        assertTrue(duplicate is CreateNumberResult.Error)
    }

    @Test
    fun `group owner cannot be removed and leaving transfers ownership to first added member`() = runTest {
        val brazil = SUPPORTED_COUNTRIES.first()
        val arthur = (repo.createVirtualNumber(brazil, "47", "11112222", "Arthur", null) as CreateNumberResult.Success).account
        val miguel = (repo.createVirtualNumber(brazil, "81", "33334444", "Miguel", null) as CreateNumberResult.Success).account
        val lucas = (repo.createVirtualNumber(brazil, "11", "55556666", "Lucas", null) as CreateNumberResult.Success).account

        val group = repo.createGroup(
            creatorNumber = arthur.phoneNumber,
            title = "Galera",
            rulesText = "Sem spam",
            onlyAdminsCanSend = true,
            avatarUri = null,
            memberNumbers = listOf(miguel.phoneNumber, lucas.phoneNumber)
        )

        // Promote Miguel to admin and verify Miguel CANNOT remove or demote Arthur (the owner)
        repo.promoteOrDemoteAdmin(group.chatId, arthur.phoneNumber, miguel.phoneNumber, true)
        val kickOwner = repo.removeGroupMember(group.chatId, miguel.phoneNumber, arthur.phoneNumber)
        assertTrue(kickOwner is GroupActionResult.Error)

        // Demote Miguel so only Arthur is admin, then Arthur leaves -> first added member (Miguel) becomes owner
        repo.promoteOrDemoteAdmin(group.chatId, arthur.phoneNumber, miguel.phoneNumber, false)
        repo.leaveGroup(group.chatId, arthur.phoneNumber)
        val updated = db.zapDao().getChat(group.chatId)!!
        assertEquals(miguel.phoneNumber, updated.ownerNumber)
        assertTrue(miguel.phoneNumber in JsonListCodec.decodeStrings(updated.adminNumbersJson))
    }

    @Test
    fun `cannot edit or delete for everyone after 10 minutes or on others messages`() = runTest {
        val brazil = SUPPORTED_COUNTRIES.first()
        val arthur = (repo.createVirtualNumber(brazil, "47", "77771111", "Arthur", null) as CreateNumberResult.Success).account
        val miguel = (repo.createVirtualNumber(brazil, "81", "77772222", "Miguel", null) as CreateNumberResult.Success).account
        val chat = repo.getOrCreateDirectChat(arthur.phoneNumber, miguel.phoneNumber).getOrThrow()

        val msg = repo.sendMessage(
            chatId = chat.chatId,
            senderNumber = arthur.phoneNumber,
            type = MessageType.TEXT,
            textContent = "Oi Miguel"
        ).getOrThrow()

        // Edit within 10 minutes succeeds and sets editedAtMillis
        assertTrue(repo.editMessage(msg.messageId, arthur.phoneNumber, "Oi Miguel editado").isSuccess)
        val editedMsg = db.zapDao().getMessage(msg.messageId)!!
        assertNotNull(editedMsg.editedAtMillis)
        assertEquals("Oi Miguel editado", editedMsg.textContent)

        // Miguel cannot delete Arthur's message for everyone, only for himself
        val miguelDeleteAll = repo.deleteMessageForEveryone(msg.messageId, miguel.phoneNumber)
        assertTrue(miguelDeleteAll.isFailure)
        repo.deleteMessageForMe(msg.messageId, miguel.phoneNumber)
        assertTrue(miguel.phoneNumber in JsonListCodec.decodeStrings(db.zapDao().getMessage(msg.messageId)!!.deletedForNumbersJson))

        // Backdate message by 11 minutes -> Arthur can no longer edit or delete for everyone
        db.zapDao().upsertMessage(msg.copy(createdAtMillis = System.currentTimeMillis() - 11 * 60 * 1000L))
        assertTrue(repo.editMessage(msg.messageId, arthur.phoneNumber, "Editada tarde").isFailure)
        assertTrue(repo.deleteMessageForEveryone(msg.messageId, arthur.phoneNumber).isFailure)
    }

    @Test
    fun `simultaneous call collision lock blocks second caller`() {
        val arthur = "+55 47 90001111"
        val miguel = "+55 81 90002222"

        val first = CallCoordinator.startOutgoingCall(
            callerNumber = arthur,
            callerName = "Arthur",
            callerAvatarUri = null,
            calleeNumber = miguel,
            calleeName = "Miguel",
            calleeAvatarUri = null,
            isVideo = false
        )
        assertTrue(first is CallStartResult.Started)

        val second = CallCoordinator.startOutgoingCall(
            callerNumber = miguel,
            callerName = "Miguel",
            callerAvatarUri = null,
            calleeNumber = arthur,
            calleeName = "Arthur",
            calleeAvatarUri = null,
            isVideo = false
        )
        assertTrue(second is CallStartResult.Blocked)
    }

    @Test
    fun `password hashing and login with exact number and password work accurately`() = runTest {
        val brazil = SUPPORTED_COUNTRIES.first()
        val created = repo.createVirtualNumber(brazil, "47", "88887777", "Arthur", null, "MinhaSenha!123")
        assertTrue(created is CreateNumberResult.Success)
        val account = (created as CreateNumberResult.Success).account
        assertTrue(PasswordHasher.verifyPassword("MinhaSenha!123", account.passwordHash))

        val wrongPass = repo.loginWithNumberAndPassword(brazil, "47", "88887777", "Errada")
        assertTrue(wrongPass is LoginNumberResult.Error)

        val wrongNumber = repo.loginWithNumberAndPassword(brazil, "11", "88887777", "MinhaSenha!123")
        assertTrue(wrongNumber is LoginNumberResult.Error)

        val ok = repo.loginWithNumberAndPassword(brazil, "47", "88887777", "MinhaSenha!123")
        assertTrue(ok is LoginNumberResult.Success)

        // Account already has a password -> changing without old password or with wrong old password must fail
        assertTrue(repo.setNumberPassword(account.phoneNumber, "NovaSenha456", null).isFailure)
        assertTrue(repo.setNumberPassword(account.phoneNumber, "NovaSenha456", "SenhaErrada").isFailure)

        // Providing correct old password allows changing password
        repo.setNumberPassword(account.phoneNumber, "NovaSenha456", "MinhaSenha!123").getOrThrow()
        assertTrue(repo.loginWithNumberAndPassword(brazil, "47", "88887777", "NovaSenha456") is LoginNumberResult.Success)

        // Account created WITHOUT a password does NOT require an old password to set one for the first time
        val noPassAcc = (repo.createVirtualNumber(brazil, "47", "88886666", "SemSenha", null, null) as CreateNumberResult.Success).account
        assertTrue(repo.setNumberPassword(noPassAcc.phoneNumber, "PrimeiraSenha!", null).isSuccess)
        assertTrue(repo.loginWithNumberAndPassword(brazil, "47", "88886666", "PrimeiraSenha!") is LoginNumberResult.Success)
    }

    @Test
    fun `reactions stars pins forwarding and expired live location retain state`() = runTest {
        val brazil = SUPPORTED_COUNTRIES.first()
        val arthur = (repo.createVirtualNumber(brazil, "47", "61112222", "Arthur", null) as CreateNumberResult.Success).account
        val miguel = (repo.createVirtualNumber(brazil, "81", "63334444", "Miguel", null) as CreateNumberResult.Success).account
        val lucas = (repo.createVirtualNumber(brazil, "11", "65556666", "Lucas", null) as CreateNumberResult.Success).account

        val chat1 = repo.getOrCreateDirectChat(arthur.phoneNumber, miguel.phoneNumber).getOrThrow()
        val chat2 = repo.getOrCreateDirectChat(arthur.phoneNumber, lucas.phoneNumber).getOrThrow()

        val liveLoc = repo.sendMessage(
            chatId = chat1.chatId,
            senderNumber = arthur.phoneNumber,
            type = MessageType.LOCATION_LIVE,
            latitude = -26.9194,
            longitude = -49.0661,
            locationLabel = "Centro de Blumenau",
            liveLocationDurationMinutes = 60
        ).getOrThrow()

        // Simulate expired live location (expires 1 minute ago)
        val expiredLoc = liveLoc.copy(liveLocationExpiresAtMillis = System.currentTimeMillis() - 60_000L)
        db.zapDao().upsertMessage(expiredLoc)
        val reloadedLoc = db.zapDao().getMessage(liveLoc.messageId)!!
        assertEquals(-26.9194, reloadedLoc.latitude ?: 0.0, 0.0001)
        assertEquals(-49.0661, reloadedLoc.longitude ?: 0.0, 0.0001)
        assertEquals("Centro de Blumenau", reloadedLoc.locationLabel)

        // Reactions, Star, Pin, Forward
        repo.toggleReaction(liveLoc.messageId, miguel.phoneNumber, "🔥")
        assertTrue(repo.toggleStarMessage(liveLoc.messageId, miguel.phoneNumber))
        assertTrue(repo.togglePinMessage(liveLoc.messageId))
        val updated = db.zapDao().getMessage(liveLoc.messageId)!!
        assertTrue(miguel.phoneNumber in JsonListCodec.decodeReactions(updated.reactionsJson)["🔥"].orEmpty())
        assertTrue(miguel.phoneNumber in JsonListCodec.decodeStrings(updated.starredByJson))
        assertTrue(updated.isPinned)

        val forwarded = repo.forwardMessage(liveLoc.messageId, chat2.chatId, arthur.phoneNumber).getOrThrow()
        assertTrue(forwarded.isForwarded)
        assertEquals(chat2.chatId, forwarded.chatId)
    }

    @Test
    fun `max audio limit is 180 MB`() {
        assertEquals(180L * 1024L * 1024L, MediaStorageHelper.MAX_AUDIO_BYTES)
        assertEquals("180.0 MB", MediaStorageHelper.formatFileSize(180L * 1024L * 1024L))
    }

    @Test
    fun `cannot start chat, save contact, or add group member for non-existent numbers`() = runTest {
        val brazil = SUPPORTED_COUNTRIES.first()
        val arthur = (repo.createVirtualNumber(brazil, "47", "51112222", "Arthur", null) as CreateNumberResult.Success).account
        val ghostNumber = "+55 47 99990000"

        assertTrue(repo.getOrCreateDirectChat(arthur.phoneNumber, ghostNumber).isFailure)
        assertTrue(repo.saveOrUpdateContactAlias(arthur.phoneNumber, ghostNumber, "Fantasma").isFailure)

        val group = repo.createGroup(arthur.phoneNumber, "Teste", "Regras", false, null, listOf(ghostNumber))
        assertFalse(ghostNumber in JsonListCodec.decodeStrings(group.participantNumbersJson))
        assertTrue(repo.addGroupMember(group.chatId, arthur.phoneNumber, ghostNumber) is GroupActionResult.Error)
    }

    @Test
    fun `view once media can only be opened once and chat lock enforces password`() = runTest {
        val brazil = SUPPORTED_COUNTRIES.first()
        val arthur = (repo.createVirtualNumber(brazil, "47", "41112222", "Arthur", null) as CreateNumberResult.Success).account
        val miguel = (repo.createVirtualNumber(brazil, "81", "43334444", "Miguel", null) as CreateNumberResult.Success).account
        val chat = repo.getOrCreateDirectChat(arthur.phoneNumber, miguel.phoneNumber).getOrThrow()

        val viewOnce = repo.sendMessage(
            chatId = chat.chatId,
            senderNumber = arthur.phoneNumber,
            type = MessageType.IMAGE,
            mediaUri = "file:///tmp/secret.jpg",
            isViewOnce = true
        ).getOrThrow()

        assertTrue(repo.consumeViewOnceMedia(viewOnce.messageId).isSuccess)
        assertTrue(repo.consumeViewOnceMedia(viewOnce.messageId).isFailure)

        repo.lockChatWithPassword(chat.chatId, "4321").getOrThrow()
        assertFalse(repo.verifyChatPassword(chat.chatId, "0000"))
        assertTrue(repo.verifyChatPassword(chat.chatId, "4321"))
        assertTrue(repo.unlockChatWithPassword(chat.chatId, "0000").isFailure)
        assertTrue(repo.unlockChatWithPassword(chat.chatId, "4321").isSuccess)
    }

    @Test
    fun `broadcast, scheduled messages, and quick replies work cleanly`() = runTest {
        val brazil = SUPPORTED_COUNTRIES.first()
        val arthur = (repo.createVirtualNumber(brazil, "47", "31112222", "Arthur", null) as CreateNumberResult.Success).account
        val miguel = (repo.createVirtualNumber(brazil, "81", "33334444", "Miguel", null) as CreateNumberResult.Success).account
        val lucas = (repo.createVirtualNumber(brazil, "11", "35556666", "Lucas", null) as CreateNumberResult.Success).account

        val sentCount = repo.sendBroadcastMessage(
            senderNumber = arthur.phoneNumber,
            recipientNumbers = listOf(miguel.phoneNumber, lucas.phoneNumber, "+55 99 00000000"),
            textContent = "Aviso importante"
        ).getOrThrow()
        assertEquals(2, sentCount)

        val chat = repo.getOrCreateDirectChat(arthur.phoneNumber, miguel.phoneNumber).getOrThrow()
        repo.scheduleMessage(
            chatId = chat.chatId,
            senderNumber = arthur.phoneNumber,
            textContent = "Mensagem agendada",
            scheduledForMillis = System.currentTimeMillis() - 1000L
        ).getOrThrow()
        assertEquals(1, repo.processDueScheduledMessages())
        assertEquals("Mensagem agendada", db.zapDao().getLastMessage(chat.chatId)?.textContent)

        val qr = repo.saveQuickReply(arthur.phoneNumber, "pix", "Chave PIX: arthur@zaplivre").getOrThrow()
        assertEquals("/pix", qr.shortcut)
    }

    @Test
    fun `cleanupOrphanNonExistentNumbers removes fake numbers from aliases, DMs, and groups across all users`() = runTest {
        val brazil = SUPPORTED_COUNTRIES.first()
        val arthur = (repo.createVirtualNumber(brazil, "47", "21112222", "Arthur", null) as CreateNumberResult.Success).account
        val miguel = (repo.createVirtualNumber(brazil, "81", "23334444", "Miguel", null) as CreateNumberResult.Success).account
        val fakeNumber = "+55 47 00000000"

        // Inject legacy/orphan alias, DM chat, and group member referencing fakeNumber
        db.zapDao().upsertContactAlias(
            ContactAliasEntity(
                id = "${arthur.phoneNumber}__$fakeNumber",
                ownerNumber = arthur.phoneNumber,
                targetNumber = fakeNumber,
                customSavedName = "Fake",
                updatedAtMillis = System.currentTimeMillis()
            )
        )
        val dmId = repo.directChatId(arthur.phoneNumber, fakeNumber)
        db.zapDao().upsertChat(
            ChatEntity(
                chatId = dmId,
                isGroup = false,
                title = "",
                participantNumbersJson = JsonListCodec.encodeOrderedStrings(listOf(arthur.phoneNumber, fakeNumber)),
                participant1 = arthur.phoneNumber,
                participant2 = fakeNumber
            )
        )
        val group = repo.createGroup(
            creatorNumber = arthur.phoneNumber,
            title = "Grupo Teste",
            rulesText = "",
            onlyAdminsCanSend = false,
            avatarUri = null,
            memberNumbers = listOf(miguel.phoneNumber)
        )
        db.zapDao().upsertChat(
            group.copy(
                participantNumbersJson = JsonListCodec.encodeOrderedStrings(listOf(arthur.phoneNumber, miguel.phoneNumber, fakeNumber)),
                adminNumbersJson = JsonListCodec.encodeOrderedStrings(listOf(arthur.phoneNumber, fakeNumber))
            )
        )

        val removed = repo.cleanupOrphanNonExistentNumbers()
        assertTrue(removed >= 3)
        assertNull(db.zapDao().getContactAlias(arthur.phoneNumber, fakeNumber))
        assertNull(db.zapDao().getChat(dmId))

        val cleanedGroup = db.zapDao().getChat(group.chatId)!!
        assertFalse(fakeNumber in JsonListCodec.decodeStrings(cleanedGroup.participantNumbersJson))
        assertFalse(fakeNumber in JsonListCodec.decodeStrings(cleanedGroup.adminNumbersJson))
        assertTrue(miguel.phoneNumber in JsonListCodec.decodeStrings(cleanedGroup.participantNumbersJson))
    }

    @Test
    fun `country timezones format clocks accurately and language resolution respects system default`() {
        assertEquals("America/Sao_Paulo", timeZoneForCountry("+55", "47"))
        assertEquals("America/Manaus", timeZoneForCountry("+55", "92"))
        assertEquals("America/New_York", timeZoneForCountry("+1", "305"))
        assertEquals("Europe/Lisbon", timeZoneForCountry("+351", "21"))

        // 2025-01-15T15:00:00Z -> 12:00 in Sao Paulo (UTC-3), 15:00 in Lisbon (UTC+0)
        val fixedUtcMillis = 1736953200000L
        assertEquals("12:00", formatFixedTime(fixedUtcMillis, "America/Sao_Paulo"))
        assertEquals("15:00", formatFixedTime(fixedUtcMillis, "Europe/Lisbon"))

        assertEquals("en", resolveStrings("en").languageCode)
        assertEquals("es", resolveStrings("es").languageCode)
        assertEquals("pt", resolveStrings("pt").languageCode)

        val prevLocale = Locale.getDefault()
        try {
            Locale.setDefault(Locale.ENGLISH)
            assertEquals("en", resolveStrings("system").languageCode)
            Locale.setDefault(Locale("pt", "BR"))
            assertEquals("pt", resolveStrings("system").languageCode)
        } finally {
            Locale.setDefault(prevLocale)
        }
    }

    @Test
    fun `blockAndClearChat deletes chat history, blocks messaging in both directions, and tracks blocker`() = runTest {
        val brazil = SUPPORTED_COUNTRIES.first()
        val arthur = (repo.createVirtualNumber(brazil, "47", "19991111", "Arthur", null) as CreateNumberResult.Success).account
        val miguel = (repo.createVirtualNumber(brazil, "81", "19992222", "Miguel", null) as CreateNumberResult.Success).account

        val chat = repo.getOrCreateDirectChat(arthur.phoneNumber, miguel.phoneNumber).getOrThrow()
        repo.sendMessage(chat.chatId, arthur.phoneNumber, MessageType.TEXT, "Oi").getOrThrow()

        repo.blockAndClearChat(arthur.phoneNumber, miguel.phoneNumber)

        // Direct chat & messages are deleted from history
        assertNull(db.zapDao().getChat(chat.chatId))
        assertTrue(repo.observeMessages(chat.chatId).first().isEmpty())

        // Both directions report blocked
        assertTrue(repo.isBlockedBetween(arthur.phoneNumber, miguel.phoneNumber))
        assertTrue(repo.isBlockedBetween(miguel.phoneNumber, arthur.phoneNumber))

        // Only Arthur appears as having blocked Miguel; Miguel did NOT block Arthur
        val blockedMiguel = repo.observeContactsWhoBlockedMe(miguel.phoneNumber).first()
        assertTrue(blockedMiguel.any { it.ownerNumber == arthur.phoneNumber && it.isBlocked })
        val blockedArthur = repo.observeContactsWhoBlockedMe(arthur.phoneNumber).first()
        assertTrue(blockedArthur.isEmpty())

        // Recreating chat still prevents either user from sending messages until Arthur unblocks
        val reopened = repo.getOrCreateDirectChat(miguel.phoneNumber, arthur.phoneNumber).getOrThrow()
        assertTrue(repo.sendMessage(reopened.chatId, miguel.phoneNumber, MessageType.TEXT, "Desbloqueia?").isFailure)
        assertTrue(repo.sendMessage(reopened.chatId, arthur.phoneNumber, MessageType.TEXT, "Teste").isFailure)

        repo.setContactBlocked(arthur.phoneNumber, miguel.phoneNumber, false)
        assertFalse(repo.isBlockedBetween(arthur.phoneNumber, miguel.phoneNumber))
        assertTrue(repo.sendMessage(reopened.chatId, miguel.phoneNumber, MessageType.TEXT, "Voltou!").isSuccess)
    }

    @Test
    fun `photo stickers with audio, sticker favorites tab, and story music trim range persist properly`() = runTest {
        val brazil = SUPPORTED_COUNTRIES.first()
        val arthur = (repo.createVirtualNumber(brazil, "47", "18881111", "Arthur", null) as CreateNumberResult.Success).account
        val miguel = (repo.createVirtualNumber(brazil, "81", "18882222", "Miguel", null) as CreateNumberResult.Success).account

        val sticker = repo.createSticker(
            creatorNumber = arthur.phoneNumber,
            mediaUri = "file:///tmp/photo_sticker.png",
            overlayText = "Top!",
            isVideo = false,
            durationMs = 0L,
            hasAudio = true,
            audioUri = "https://audio.example/song.m4a",
            audioTitle = "Hit Mundial - Artista",
            audioStartMs = 4_000L,
            audioEndMs = 19_000L
        ).getOrThrow()

        assertTrue(sticker.hasAudio)
        assertEquals(4_000L, sticker.audioStartMs)
        assertEquals(19_000L, sticker.audioEndMs)
        assertTrue(arthur.phoneNumber in JsonListCodec.decodeStrings(sticker.favoritedByJson))

        // Miguel clicks the sticker in chat and adds it to his favorites, then removes it
        val addedForMiguel = repo.toggleFavoriteSticker(sticker.stickerId, sticker.mediaUri, miguel.phoneNumber).getOrThrow()
        assertTrue(addedForMiguel)
        val afterAdd = db.zapDao().getSticker(sticker.stickerId)!!
        assertTrue(miguel.phoneNumber in JsonListCodec.decodeStrings(afterAdd.favoritedByJson))

        val removedForMiguel = repo.toggleFavoriteSticker(sticker.stickerId, sticker.mediaUri, miguel.phoneNumber).getOrThrow()
        assertFalse(removedForMiguel)

        repo.createStory(
            authorNumber = arthur.phoneNumber,
            mediaUri = "file:///tmp/story.jpg",
            isVideo = false,
            caption = "Story com trecho",
            audienceMode = StoryAudienceMode.ALL_CONTACTS,
            audienceNumbers = emptyList(),
            musicTrack = MusicTrack(
                trackId = "t1",
                title = "Som",
                artist = "Banda",
                album = "Album",
                artworkUrl = null,
                previewUrl = "https://audio.example/preview.m4a",
                durationMs = 30_000L
            ),
            musicStartMs = 5_000L,
            musicEndMs = 20_000L
        )
        val stories = repo.observeActiveStories().first()
        assertEquals(1, stories.size)
        assertEquals(5_000L, stories.first().musicStartMs)
        assertEquals(20_000L, stories.first().musicEndMs)
    }
}

