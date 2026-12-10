package org.ppstazio.androidnotifhub.model

/** Identifica una chat di un'app di origine. */
data class ChatRef(
    val packageName: String,
    val chatKey: String,
    val chatTitle: String,
    val isGroup: Boolean,
)

data class ParsedMessage(
    val sender: String,
    val text: String,
    val timestamp: Long,
)

/** Contenuto di una notifica di messaggio letta da un'app di origine. */
data class ParsedChat(
    val ref: ChatRef,
    val messages: List<ParsedMessage>,
    val hasMessagingStyle: Boolean,
)
