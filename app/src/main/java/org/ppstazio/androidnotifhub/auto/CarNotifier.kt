package org.ppstazio.androidnotifhub.auto

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.IconCompat
import org.ppstazio.androidnotifhub.R
import org.ppstazio.androidnotifhub.data.MessageEntity
import org.ppstazio.androidnotifhub.data.PhoneVisibility
import org.ppstazio.androidnotifhub.data.ReplyMode
import org.ppstazio.androidnotifhub.data.SettingsRepository
import org.ppstazio.androidnotifhub.model.ChatRef
import org.ppstazio.androidnotifhub.model.SourceApp
import org.ppstazio.androidnotifhub.ui.MainActivity
import kotlin.math.roundToInt

/**
 * Pubblica le notifiche nel formato richiesto da Android Auto: MessagingStyle, azione Segna come letto e
 * azione Rispondi. Una notifica per chat. Le notifiche originali non vengono mai toccate.
 */
class CarNotifier(
    private val context: Context,
    private val settings: SettingsRepository,
) {
    private val manager = NotificationManagerCompat.from(context)
    private val appearance = SourceAppearance(context)

    /** Prende icona, colore e foto del contatto dalla notifica originale, per usarli nella nostra copia. */
    fun rememberAppearance(chat: ChatRef, sbn: StatusBarNotification) = appearance.remember(chat, sbn)

    /**
     * Un canale per ogni livello di visibilità sul telefono: l'importanza di un canale non si può cambiare da
     * codice dopo la creazione.
     */
    fun createChannels() {
        val channels = listOf(
            Triple(CHANNEL_NORMAL, NotificationManagerCompat.IMPORTANCE_HIGH, R.string.channel_name),
            Triple(CHANNEL_SILENT, NotificationManagerCompat.IMPORTANCE_LOW, R.string.channel_silent_name),
            Triple(CHANNEL_MIN, NotificationManagerCompat.IMPORTANCE_MIN, R.string.channel_min_name),
        ).map { (id, importance, name) ->
            NotificationChannelCompat.Builder(id, importance)
                .setName(context.getString(name))
                .setDescription(context.getString(R.string.channel_description))
                .build()
        }
        manager.createNotificationChannelsCompat(channels)
    }

    /** Mostra i messaggi non letti di una chat. Se non ce ne sono, toglie la notifica. */
    fun show(chat: ChatRef, messages: List<MessageEntity>) {
        if (messages.isEmpty()) {
            cancel(chat.packageName, chat.chatKey)
            return
        }
        val style = NotificationCompat.MessagingStyle(self()).setGroupConversation(chat.isGroup)
        if (chat.isGroup) style.conversationTitle = chat.chatTitle
        // Nelle chat dirette tutti i messaggi arrivano dallo stesso contatto: il suo avatar vale per tutti.
        val avatar = if (chat.isGroup) null else appearance.avatar(chat)
        val avatarIcon = avatar?.let { IconCompat.createWithBitmap(it) }
        messages.forEach { message ->
            val sender = Person.Builder()
                .setKey("${chat.chatKey}/${message.sender}")
                .setName(message.sender)
                .setIcon(avatarIcon)
                .build()
            style.addMessage(message.text, message.timestamp, sender)
        }
        val shortcut = if (chat.isGroup) null else publishConversation(chat, avatar)
        post(chat, style, messages.last().timestamp, openApp(chat.packageName), avatar, shortcut)
    }

    /**
     * Registra la chat come conversazione Android (scorciatoia di lunga durata con nome e foto del contatto).
     * Così la notifica mostra la foto nel cerchio a sinistra, come gli originali di Telegram e WhatsApp.
     * Restituisce null se la registrazione non riesce: la notifica parte lo stesso, senza conversazione.
     */
    private fun publishConversation(chat: ChatRef, photo: Bitmap?): ShortcutInfoCompat? {
        val person = Person.Builder()
            .setKey("${chat.chatKey}/${chat.chatTitle}")
            .setName(chat.chatTitle)
            .setIcon(photo?.let { IconCompat.createWithBitmap(it) })
            .build()
        val builder = ShortcutInfoCompat.Builder(context, tag(chat.packageName, chat.chatKey))
            .setShortLabel(chat.chatTitle)
            .setLongLived(true)
            .setPerson(person)
            .setIntent(Intent(context, MainActivity::class.java).setAction(Intent.ACTION_VIEW))
        photo?.let { builder.setIcon(IconCompat.createWithAdaptiveBitmap(adaptivePhoto(it))) }
        val shortcut = builder.build()
        return runCatching { ShortcutManagerCompat.pushDynamicShortcut(context, shortcut) }
            .map { shortcut }
            .getOrNull()
    }

    /**
     * Mette la foto nella zona visibile di un'icona adattiva (72 su 108 unità), così la maschera del sistema non
     * la ritaglia.
     */
    private fun adaptivePhoto(photo: Bitmap): Bitmap {
        val size = (photo.width * ADAPTIVE_FULL / ADAPTIVE_VISIBLE).roundToInt()
        val inset = (size - photo.width) / 2f
        val result = createBitmap(size, size)
        Canvas(result).drawBitmap(
            photo,
            null,
            RectF(inset, inset, size - inset, size - inset),
            Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG),
        )
        return result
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

    private fun post(
        chat: ChatRef,
        style: NotificationCompat.MessagingStyle,
        time: Long,
        contentIntent: PendingIntent?,
        photo: Bitmap? = null,
        shortcut: ShortcutInfoCompat? = null,
    ) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return

        val tag = tag(chat.packageName, chat.chatKey)
        val channel = when (settings.state.value.phoneVisibility) {
            PhoneVisibility.NORMAL -> CHANNEL_NORMAL
            PhoneVisibility.SILENT -> CHANNEL_SILENT
            PhoneVisibility.MINIMIZED -> CHANNEL_MIN
        }
        val builder = NotificationCompat.Builder(context, channel)
            .setStyle(style)
            .setLargeIcon(photo)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setWhen(time)
            .setShowWhen(true)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .addInvisibleAction(markReadAction(chat, tag))
        SourceApp.fromPackage(chat.packageName)?.let { builder.setSubText(it.label) }
        shortcut?.let { builder.setShortcutInfo(it) }

        // Icona e colore dell'app di origine; se non disponibili (o per la notifica di prova), quelli di AndroidNotifHub.
        val smallIcon = appearance.smallIcon(chat.packageName)
        if (smallIcon != null) builder.setSmallIcon(smallIcon) else builder.setSmallIcon(R.drawable.ic_stat_notifhub)
        appearance.color(chat.packageName)?.let { builder.setColor(it) }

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
        private const val CHANNEL_NORMAL = "car_messages"
        private const val CHANNEL_SILENT = "car_messages_silent"
        private const val CHANNEL_MIN = "car_messages_min"
        const val EXTRA_PACKAGE = "org.ppstazio.androidnotifhub.extra.PACKAGE"
        const val EXTRA_CHAT_KEY = "org.ppstazio.androidnotifhub.extra.CHAT_KEY"
        const val KEY_REPLY = "reply"
        private const val NOTIFICATION_ID = 1
        private const val SELF_KEY = "self"
        private const val TEST_PACKAGE = "test"
        private const val TEST_CHAT_KEY = "test"

        // Icona adattiva: 108 unità in tutto, la maschera ne lascia visibili 72 al centro.
        private const val ADAPTIVE_FULL = 108f
        private const val ADAPTIVE_VISIBLE = 72f

        private fun tag(packageName: String, chatKey: String) = "$packageName|$chatKey"
    }
}
