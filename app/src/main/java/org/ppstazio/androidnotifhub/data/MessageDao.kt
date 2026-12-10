package org.ppstazio.androidnotifhub.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MessageDao {

    /** Restituisce -1 per i messaggi già presenti. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(messages: List<MessageEntity>): List<Long>

    @Query("SELECT * FROM messages ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<MessageEntity>>

    @Query(
        "SELECT * FROM messages WHERE packageName = :packageName AND chatKey = :chatKey AND isRead = 0 " +
            "ORDER BY timestamp ASC"
    )
    suspend fun unreadForChat(packageName: String, chatKey: String): List<MessageEntity>

    @Query("UPDATE messages SET isRead = 1 WHERE packageName = :packageName AND chatKey = :chatKey AND isRead = 0")
    suspend fun markChatRead(packageName: String, chatKey: String): Int

    @Query("DELETE FROM messages WHERE receivedAt < :cutoff")
    suspend fun deleteOlderThan(cutoff: Long): Int

    @Query("DELETE FROM messages")
    suspend fun deleteAll()
}
