package org.ppstazio.androidnotifhub.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Messaggio ricevuto con Android Auto collegato. L'indice unico evita i doppioni: Telegram e WhatsApp
 * ripubblicano l'intera chat a ogni nuovo messaggio.
 */
@Entity(
    tableName = "messages",
    indices = [
        Index(value = ["packageName", "chatKey", "sender", "timestamp", "text"], unique = true),
        Index(value = ["receivedAt"]),
    ],
)
data class MessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val chatKey: String,
    val chatTitle: String,
    val isGroup: Boolean,
    val sender: String,
    val text: String,
    val timestamp: Long,
    val receivedAt: Long,
    val isRead: Boolean = false,
)
