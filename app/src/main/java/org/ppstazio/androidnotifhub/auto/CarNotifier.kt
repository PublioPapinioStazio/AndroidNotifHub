package org.ppstazio.androidnotifhub.auto

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import org.ppstazio.androidnotifhub.R
import org.ppstazio.androidnotifhub.data.MessageEntity
import org.ppstazio.androidnotifhub.data.ReplyMode
import org.ppstazio.androidnotifhub.data.SettingsRepository
import org.ppstazio.androidnotifhub.model.ChatRef
import org.ppstazio.androidnotifhub.model.SourceApp
import org.ppstazio.androidnotifhub.ui.MainActivity

/**
 * Pubblica le notifiche nel formato richiesto da Android Auto: MessagingStyle, azione Segna come letto e
 * azione Rispondi. Una notifica per chat. Le notifiche originali non vengono mai toccate.
 */
class CarNotifier(
    private val context: Context,
    private val settings: SettingsRepository,
) {
    private val manager = NotificationManagerCompat.from(context)

    fun createChannel() {
        val channel = NotificationChannelCompat.Builder(CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_HIGH)
            .setName(context.getString(R.string.channel_name))
            .setDescription(context.getString(R.string.channel_description))
            .build()
        manager.createNotificationChannel(channel)
    }

    /** Mostra i messaggi non letti di una chat. Se non ce ne sono, toglie la notifica. */
    fun show(chat: ChatRef, messages: List<MessageEntity>) {
        if (messages.isEmpty()) {
            cancel(chat.packageName, chat.chatKey)
            return
        }
        val style = NotificationCompat.MessagingStyle(self()).setGroupConversation(chat.isGroup)
        if (chat.isGroup) style.conversationTitle = chat.chatTitle
        messages.forEach { message ->
            val sender = Person.Builder().setKey("${chat.chatKey}/${message.sender}").setName(message.sender).build()
            style.addMessage(message.text, message.timestamp, sender)
        }
        post(chat, style, messages.last().timestamp, openApp(chat.packageName))
    }

    fun showTest() {
        val chat = ChatRef(TEST_PACKAGE, TEST_CHAT_KEY, context.getString(R.string.test_chat_title), isGroup = false)
        val sender = Person.Builder().setKey(TEST_CHAT_KEY).setName(context.getString(R.string.app_name)).build()
        val now = System.currentTimeMillis()
        val style = NotificationCompat.MessagingStyle(self())
            .addMessage(context.getString(R.string.test_message), now, sender)
        post(chat, style, now, openSelf())
    }

    fun cancel(packageName: String, chatKey: String) {
        manager.cancel(tag(packageName, chatKey), NOTIFICATION_ID)
    }

    /** Toglie tutte le notifiche di questa app (solo le nostre copie). */
    fun cancelAll() {
        manager.cancelAll()
    }

    private fun post(chat: ChatRef, style: NotificationCompat.MessagingStyle, time: Long, contentIntent: PendingIntent?) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return

        val tag = tag(chat.packageName, chat.chatKey)
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_notifhub)
            .setStyle(style)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setWhen(time)
            .setShowWhen(true)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .addInvisibleAction(markReadAction(chat, tag))
        SourceApp.fromPackage(chat.packageName)?.let { builder.setSubText(it.label) }

        val reply = replyAction(chat, tag)
        when (settings.state.value.replyMode) {
            ReplyMode.VISIBLE -> builder.addAction(reply)
            ReplyMode.INVISIBLE -> builder.addInvisibleAction(reply)
            ReplyMode.NONE -> Unit
        }
        manager.notify(tag, NOTIFICATION_ID, builder.build())
    }

    private fun self(): Person =
        Person.Builder().setKey(SELF_KEY).setName(context.getString(R.string.me)).build()

    private fun chatIntent(receiver: Class<*>, chat: ChatRef, tag: String): Intent =
        Intent(context, receiver)
            .setData(Uri.Builder().scheme("notifhub").authority("chat").appendPath(tag).build())
            .putExtra(EXTRA_PACKAGE, chat.packageName)
            .putExtra(EXTRA_CHAT_KEY, chat.chatKey)

    /** Rispondi: obbligatoria per Android Auto, ma il receiver non invia nulla. */
    private fun replyAction(chat: ChatRef, tag: String): NotificationCompat.Action {
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            tag.hashCode(),
            chatIntent(ReplyReceiver::class.java, chat, tag),
            // Mutabile: il sistema deve poterci aggiungere il testo dettato (RemoteInput).
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
        )
        val input = RemoteInput.Builder(KEY_REPLY).setLabel(context.getString(R.string.action_reply)).build()
        return NotificationCompat.Action.Builder(
            R.drawable.ic_stat_notifhub,
            context.getString(R.string.action_reply),
            pendingIntent,
        )
            .addRemoteInput(input)
            .setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_REPLY)
            .setShowsUserInterface(false)
            .build()
    }

    private fun markReadAction(chat: ChatRef, tag: String): NotificationCompat.Action {
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            tag.hashCode(),
            chatIntent(MarkReadReceiver::class.java, chat, tag),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Action.Builder(
            R.drawable.ic_stat_notifhub,
            context.getString(R.string.action_mark_read),
            pendingIntent,
        )
            .setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_MARK_AS_READ)
            .setShowsUserInterface(false)
            .build()
    }

    /** Toccando la notifica sul telefono si apre l'app di origine. */
    private fun openApp(packageName: String): PendingIntent? {
        val launch = context.packageManager.getLaunchIntentForPackage(packageName) ?: return null
        return PendingIntent.getActivity(
            context,
            packageName.hashCode(),
            launch,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun openSelf(): PendingIntent = PendingIntent.getActivity(
        context,
        0,
        Intent(context, MainActivity::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    companion object {
        const val CHANNEL_ID = "car_messages"
        const val EXTRA_PACKAGE = "org.ppstazio.androidnotifhub.extra.PACKAGE"
        const val EXTRA_CHAT_KEY = "org.ppstazio.androidnotifhub.extra.CHAT_KEY"
        const val KEY_REPLY = "reply"
        private const val NOTIFICATION_ID = 1
        private const val SELF_KEY = "self"
        private const val TEST_PACKAGE = "test"
        private const val TEST_CHAT_KEY = "test"

        private fun tag(packageName: String, chatKey: String) = "$packageName|$chatKey"
    }
}
