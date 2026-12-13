package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        UserAccountEntity::class,
        ContactAliasEntity::class,
        ChatEntity::class,
        MessageEntity::class,
        StoryEntity::class,
        StickerEntity::class,
        CallLogEntity::class,
        ScheduledMessageEntity::class,
        QuickReplyEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class ZapDatabase : RoomDatabase() {
    abstract fun zapDao(): ZapDao

    companion object {
        @Volatile
        private var INSTANCE: ZapDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE user_accounts ADD COLUMN passwordHash TEXT")

                db.execSQL("ALTER TABLE chats ADD COLUMN isPinned INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE chats ADD COLUMN isMuted INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE chats ADD COLUMN disappearingDurationHours INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE chats ADD COLUMN wallpaperIndex INTEGER NOT NULL DEFAULT 0")

                db.execSQL("ALTER TABLE messages ADD COLUMN reactionsJson TEXT NOT NULL DEFAULT '{}'")
                db.execSQL("ALTER TABLE messages ADD COLUMN starredByJson TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE messages ADD COLUMN isPinned INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE messages ADD COLUMN isForwarded INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE messages ADD COLUMN fileName TEXT")
                db.execSQL("ALTER TABLE messages ADD COLUMN fileSizeBytes INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE messages ADD COLUMN fileMimeType TEXT")
                db.execSQL("ALTER TABLE messages ADD COLUMN expiresAtMillis INTEGER")

                db.execSQL("ALTER TABLE stories ADD COLUMN musicTitle TEXT")
                db.execSQL("ALTER TABLE stories ADD COLUMN musicArtist TEXT")
                db.execSQL("ALTER TABLE stories ADD COLUMN musicPreviewUrl TEXT")
                db.execSQL("ALTER TABLE stories ADD COLUMN musicArtworkUrl TEXT")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE chats ADD COLUMN isLocked INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE chats ADD COLUMN lockPasswordHash TEXT")

                db.execSQL("ALTER TABLE messages ADD COLUMN isViewOnce INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE messages ADD COLUMN viewOnceOpened INTEGER NOT NULL DEFAULT 0")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS scheduled_messages (
                        scheduleId TEXT NOT NULL PRIMARY KEY,
                        chatId TEXT NOT NULL,
                        senderNumber TEXT NOT NULL,
                        textContent TEXT NOT NULL,
                        scheduledForMillis INTEGER NOT NULL,
                        createdAtMillis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS quick_replies (
                        replyId TEXT NOT NULL PRIMARY KEY,
                        ownerNumber TEXT NOT NULL,
                        shortcut TEXT NOT NULL,
                        messageText TEXT NOT NULL,
                        createdAtMillis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE messages ADD COLUMN stickerId TEXT")
                db.execSQL("ALTER TABLE messages ADD COLUMN stickerAudioUri TEXT")
                db.execSQL("ALTER TABLE messages ADD COLUMN stickerAudioTitle TEXT")
                db.execSQL("ALTER TABLE messages ADD COLUMN stickerAudioStartMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE messages ADD COLUMN stickerAudioEndMs INTEGER NOT NULL DEFAULT 0")

                db.execSQL("ALTER TABLE stories ADD COLUMN musicStartMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE stories ADD COLUMN musicEndMs INTEGER NOT NULL DEFAULT 30000")

                db.execSQL("ALTER TABLE stickers ADD COLUMN audioUri TEXT")
                db.execSQL("ALTER TABLE stickers ADD COLUMN audioTitle TEXT")
                db.execSQL("ALTER TABLE stickers ADD COLUMN audioStartMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE stickers ADD COLUMN audioEndMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE stickers ADD COLUMN favoritedByJson TEXT NOT NULL DEFAULT '[]'")
            }
        }

        fun getInstance(context: Context): ZapDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ZapDatabase::class.java,
                    "zaplivre_db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
