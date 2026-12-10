package org.ppstazio.androidnotifhub.listener

import android.app.Notification
import android.os.Bundle
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import org.ppstazio.androidnotifhub.model.ChatRef
import org.ppstazio.androidnotifhub.model.ParsedChat
import org.ppstazio.androidnotifhub.model.ParsedMessage
import org.ppstazio.androidnotifhub.model.SourceApp

/** Estrae chat e messaggi da una notifica di Telegram o WhatsApp. Restituisce null se non è un messaggio. */
object NotificationParser {

    fun parse(sbn: StatusBarNotification): ParsedChat? {
        val notification = sbn.notification ?: return null
        if (notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return null
        if (notification.flags and Notification.FLAG_ONGOING_EVENT != 0) return null
        val extras = notification.extras ?: Bundle.EMPTY
        val style = NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(notification)
        return if (style != null) fromMessagingStyle(sbn, style, extras) else fromPlainText(sbn, extras)
    }

    private fun fromMessagingStyle(
        sbn: StatusBarNotification,
        style: NotificationCompat.MessagingStyle,
        extras: Bundle,
    ): ParsedChat? {
        val messages = style.messages.mapNotNull { message ->
            // Mittente null = messaggio inviato dall'utente stesso: non va inoltrato.
            val sender = message.person?.name?.toString()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val text = message.text?.toString()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            ParsedMessage(sender, text, message.timestamp)
        }
        val title = style.conversationTitle.nonBlank()
            ?: extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE).nonBlank()
            ?: extras.getCharSequence(Notification.EXTRA_TITLE).nonBlank()
            ?: messages.firstOrNull()?.sender
            ?: return null
        val isGroup = style.isGroupConversation || isGroupKey(sbn.packageName, sbn.notification.shortcutId)
        val ref = ChatRef(sbn.packageName, chatKey(sbn, title), title, isGroup)
        return ParsedChat(ref, messages, hasMessagingStyle = true)
    }

    private fun fromPlainText(sbn: StatusBarNotification, extras: Bundle): ParsedChat? {
        val notification = sbn.notification
        if (notification.category != Notification.CATEGORY_MESSAGE) return null
        val title = extras.getCharSequence(Notification.EXTRA_TITLE).nonBlank() ?: return null
        val text = extras.getCharSequence(Notification.EXTRA_TEXT).nonBlank() ?: return null
        val timestamp = notification.`when`.takeIf { it > 0 } ?: sbn.postTime
        val isGroup = isGroupKey(sbn.packageName, notification.shortcutId)
        val ref = ChatRef(sbn.packageName, chatKey(sbn, title), title, isGroup)
        return ParsedChat(ref, listOf(ParsedMessage(title, text, timestamp)), hasMessagingStyle = false)
    }

    /**
     * Riconosce gruppi, canali e stati dall'identificativo della chat (shortcut), a rinforzo del flag
     * isGroupConversation:
     * - Telegram `ndid_<id>`: id negativo = gruppo o canale, positivo = persona o bot;
     * - WhatsApp: `@g.us` gruppo, `@newsletter` canale, `@broadcast` stati.
     */
    private fun isGroupKey(packageName: String, shortcutId: String?): Boolean {
        if (shortcutId.isNullOrBlank()) return false
        return when (SourceApp.fromPackage(packageName)) {
            SourceApp.TELEGRAM -> shortcutId.startsWith(TELEGRAM_PREFIX) &&
                (shortcutId.removePrefix(TELEGRAM_PREFIX).toLongOrNull() ?: 0L) < 0L
            SourceApp.WHATSAPP -> WHATSAPP_GROUP_SUFFIXES.any { shortcutId.endsWith(it) }
            null -> false
        }
    }

    private const val TELEGRAM_PREFIX = "ndid_"
    private val WHATSAPP_GROUP_SUFFIXES = listOf("@g.us", "@newsletter", "@broadcast")

    /** Chiave stabile della chat: lo shortcut della conversazione se c'è, altrimenti il titolo. */
    private fun chatKey(sbn: StatusBarNotification, title: String): String =
        sbn.notification.shortcutId?.takeIf { it.isNotBlank() }?.let { "s:$it" } ?: "t:$title"

    private fun CharSequence?.nonBlank(): String? = this?.toString()?.takeIf { it.isNotBlank() }
}
