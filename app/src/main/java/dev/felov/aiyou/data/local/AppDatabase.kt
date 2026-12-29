package dev.felov.aiyou.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [ChatEntity::class, MessageEntity::class, AttachmentEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun chatDao(): ChatDao

    companion object {
        private const val DATABASE_NAME = "aiyou.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE chats ADD COLUMN activeLeafId TEXT")
                db.execSQL("ALTER TABLE messages ADD COLUMN parentId TEXT")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `attachments` (" +
                        "`id` TEXT NOT NULL, " +
                        "`messageId` TEXT NOT NULL, " +
                        "`fileName` TEXT NOT NULL, " +
                        "`mimeType` TEXT NOT NULL, " +
                        "`sizeBytes` INTEGER NOT NULL, " +
                        "`localPath` TEXT NOT NULL, " +
                        "`kind` TEXT NOT NULL, " +
                        "`position` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`), " +
                        "FOREIGN KEY(`messageId`) REFERENCES `messages`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE )",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_attachments_messageId` " +
                        "ON `attachments` (`messageId`)",
                )
                // Старые линейные диалоги превращаем в цепочку parentId.
                db.execSQL(
                    "UPDATE messages SET parentId = (" +
                        "SELECT m2.id FROM messages m2 " +
                        "WHERE m2.chatId = messages.chatId AND (" +
                        "m2.createdAt < messages.createdAt OR " +
                        "(m2.createdAt = messages.createdAt AND m2.rowid < messages.rowid)" +
                        ") ORDER BY m2.createdAt DESC, m2.rowid DESC LIMIT 1)",
                )
                // Активным листом становится последнее сообщение каждого чата.
                db.execSQL(
                    "UPDATE chats SET activeLeafId = (" +
                        "SELECT m.id FROM messages m WHERE m.chatId = chats.id " +
                        "ORDER BY m.createdAt DESC, m.rowid DESC LIMIT 1)",
                )
            }
        }

        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                DATABASE_NAME,
            )
                .addMigrations(MIGRATION_1_2)
                .build()
    }
}

