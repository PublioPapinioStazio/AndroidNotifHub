package org.ppstazio.androidnotifhub.data

import kotlinx.coroutines.flow.Flow
import org.ppstazio.androidnotifhub.model.ChatRef
import org.ppstazio.androidnotifhub.model.ParsedMessage

class MessageRepository(private val dao: MessageDao) {

    val all: Flow<List<MessageEntity>> = dao.observeAll()

    /** Salva i messaggi e restituisce quanti erano nuovi. */
    suspend fun store(chat: ChatRef, messages: List<ParsedMessage>, receivedAt: Long): Int {
        purgeOld(receivedAt)
        if (messages.isEmpty()) return 0
        val entities = messages.map { message ->
            MessageEntity(
                packageName = chat.packageName,
                chatKey = chat.chatKey,
                chatTitle = chat.chatTitle,
                isGroup = chat.isGroup,
                sender = message.sender,
                text = message.text,
                timestamp = message.timestamp,
                receivedAt = receivedAt,
            )
        }
        return dao.insertAll(entities).count { it != -1L }
    }

    suspend fun unread(packageName: String, chatKey: String): List<MessageEntity> =
        dao.unreadForChat(packageName, chatKey)

    suspend fun markRead(packageName: String, chatKey: String) {
        dao.markChatRead(packageName, chatKey)
    }

    suspend fun purgeOld(now: Long = System.currentTimeMillis()) {
        dao.deleteOlderThan(now - RETENTION_MS)
    }

    suspend fun clear() = dao.deleteAll()

    companion object {
        const val RETENTION_MS = 24L * 60 * 60 * 1000
    }
}
