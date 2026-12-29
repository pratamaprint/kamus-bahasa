package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "history_entries")
data class HistoryEntity(
    @PrimaryKey val id: String,
    val query: String,
    val detectedLanguage: String,
    val indonesianWord: String,
    val indonesianMeaning: String,
    val mandarinHanzi: String,
    val mandarinPinyin: String,
    val mandarinMeaning: String,
    val traditionalHanzi: String,
    val zhuyin: String,
    val taiwanNote: String,
    val englishWord: String,
    val englishIpa: String,
    val englishMeaning: String,
    val partOfSpeech: String,
    val nuanceNote: String,
    val synonymsJson: String,
    val examplesJson: String,
    val bookmarked: Boolean,
    val searchCount: Long,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val role: String,
    val text: String,
    val topic: String,
    val createdAtMillis: Long
)

@Dao
interface TriKataDao {
    @Query("SELECT * FROM history_entries ORDER BY updatedAtMillis DESC")
    fun observeHistory(): Flow<List<HistoryEntity>>

    @Query("SELECT * FROM history_entries WHERE id = :id LIMIT 1")
    suspend fun getHistoryById(id: String): HistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHistory(entry: HistoryEntity)

    @Query("UPDATE history_entries SET bookmarked = :bookmarked, updatedAtMillis = :updatedAt WHERE id = :id")
    suspend fun updateBookmark(id: String, bookmarked: Boolean, updatedAt: Long)

    @Query("DELETE FROM history_entries WHERE id = :id")
    suspend fun deleteHistoryById(id: String)

    @Query("DELETE FROM history_entries WHERE bookmarked = 0")
    suspend fun clearUnbookmarkedHistory()

    @Query("SELECT * FROM chat_messages ORDER BY createdAtMillis ASC, id ASC")
    fun observeChatMessages(): Flow<List<ChatMessageEntity>>

    @Insert
    suspend fun insertChatMessage(message: ChatMessageEntity)

    @Query("DELETE FROM chat_messages")
    suspend fun clearChatMessages()
}

@Database(
    entities = [HistoryEntity::class, ChatMessageEntity::class],
    version = 2,
    exportSchema = false
)
abstract class TriKataDatabase : RoomDatabase() {
    abstract fun triKataDao(): TriKataDao

    companion object {
        @Volatile
        private var INSTANCE: TriKataDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE history_entries ADD COLUMN traditionalHanzi TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE history_entries ADD COLUMN zhuyin TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE history_entries ADD COLUMN taiwanNote TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getInstance(context: Context): TriKataDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    TriKataDatabase::class.java,
                    "trikata_local.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
