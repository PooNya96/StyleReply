package com.zyvo.stylereply.data.db

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "message_pairs")
data class MessagePair(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val herMessage: String,
    val myReply: String,
    val source: String,          // "telegram_json" | "ocr"
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "style_profile")
data class StyleProfile(
    @PrimaryKey val id: Int = 1,
    val pairCount: Int,
    val avgMyLength: Double,
    val avgHerLength: Double,
    val topEmojis: String,       // JSON array of strings
    val myQuestionRatio: Double,
    val herQuestionRatio: Double,
    val bestPairsJson: String,   // JSON array of {"her":..,"my":..} (anonymized)
    val updatedAt: Long = System.currentTimeMillis()
)

@Dao
interface PairDao {
    @Query("SELECT * FROM message_pairs ORDER BY id DESC")
    fun allPairs(): Flow<List<MessagePair>>

    @Query("SELECT COUNT(*) FROM message_pairs")
    suspend fun count(): Int

    @Query("SELECT * FROM message_pairs")
    suspend fun getAll(): List<MessagePair>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(pairs: List<MessagePair>)

    @Delete
    suspend fun delete(pair: MessagePair)

    @Query("DELETE FROM message_pairs")
    suspend fun clear()
}

@Dao
interface ProfileDao {
    @Query("SELECT * FROM style_profile WHERE id = 1")
    fun profile(): Flow<StyleProfile?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(profile: StyleProfile)

    @Query("DELETE FROM style_profile")
    suspend fun clear()
}

@Database(entities = [MessagePair::class, StyleProfile::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun pairDao(): PairDao
    abstract fun profileDao(): ProfileDao
}
