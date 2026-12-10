package org.ppstazio.androidnotifhub.auto

import android.app.Notification
import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.core.graphics.drawable.toBitmap
import org.ppstazio.androidnotifhub.model.ChatRef
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

/**
 * Aspetto preso dalle notifiche originali: icona piccola e colore dell'app di origine, foto del contatto.
 * Tutto viene convertito in bitmap (le icone originali puntano a risorse o URI di altre app) e resta solo in memoria.
 */
class SourceAppearance(private val context: Context) {

    private val smallIcons = ConcurrentHashMap<String, IconCompat>()
    private val colors = ConcurrentHashMap<String, Int>()
    private val photos = ConcurrentHashMap<String, Bitmap>()

    private val smallIconPx = (SMALL_ICON_DP * context.resources.displayMetrics.density).roundToInt()
    private val photoPx = context.resources.getDimensionPixelSize(android.R.dimen.notification_large_icon_width)

    /** Aggiorna l'aspetto con l'ultima notifica originale della chat. Da chiamare fuori dal thread principale. */
    fun remember(chat: ChatRef, sbn: StatusBarNotification) {
        val notification = sbn.notification
        notification.smallIcon
            ?.let { icon -> render(smallIconPx) { icon.loadDrawable(context) } }
            ?.let { smallIcons[chat.packageName] = IconCompat.createWithBitmap(it) }
        if (notification.color != Notification.COLOR_DEFAULT) colors[chat.packageName] = notification.color
        contactPhoto(notification)?.let { photos[key(chat)] = it }
    }

    fun smallIcon(packageName: String): IconCompat? = smallIcons[packageName]

    fun color(packageName: String): Int? = colors[packageName]

    fun photo(chat: ChatRef): Bitmap? = photos[key(chat)]

    /** Foto del mittente: dal Person dell'ultimo messaggio (Telegram) oppure dalla large icon (WhatsApp). */
    private fun contactPhoto(notification: Notification): Bitmap? {
        val style = NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(notification)
        val personIcon = style?.messages?.lastOrNull { it.person?.icon != null }?.person?.icon
        personIcon?.let { icon -> render(photoPx) { icon.loadDrawable(context) } }?.let { return it }
        val largeIcon = notification.getLargeIcon() ?: return null
        return render(photoPx) { largeIcon.loadDrawable(context) }
    }

    /** Disegna l'icona in una bitmap quadrata; null se non si può caricare (es. URI di un'altra app non leggibile). */
    private fun render(sizePx: Int, load: () -> Drawable?): Bitmap? =
        runCatching { load()?.toBitmap(sizePx, sizePx) }.getOrNull()

    private fun key(chat: ChatRef) = "${chat.packageName}|${chat.chatKey}"

    private companion object {
        const val SMALL_ICON_DP = 24
    }
}
