package org.ppstazio.androidnotifhub.auto

import android.app.Notification
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.IconCompat
import androidx.core.graphics.drawable.toBitmap
import org.ppstazio.androidnotifhub.model.ChatRef
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.min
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

    /**
     * Avatar della chat per la nostra copia: foto del contatto (o iniziale del nome, se manca) ritagliata a cerchio,
     * con attorno un anello del colore dell'app di origine. In Android Auto il badge sull'avatar è sempre l'icona di
     * AndroidNotifHub: l'anello dice se il messaggio arriva da Telegram o da WhatsApp.
     */
    fun avatar(chat: ChatRef): Bitmap {
        val size = photoPx
        val center = size / 2f
        val ringColor = colors[chat.packageName]
        val ringWidth = if (ringColor != null) size * RING_RATIO else 0f
        val gap = if (ringColor != null) size * GAP_RATIO else 0f
        val innerRadius = center - ringWidth - gap

        val result = createBitmap(size, size)
        val canvas = Canvas(result)
        val photo = photos[key(chat)]
        if (photo != null) {
            canvas.drawCircle(center, center, innerRadius, photoPaint(photo, center, innerRadius))
        } else {
            val background = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = PLACEHOLDER_COLOR }
            canvas.drawCircle(center, center, innerRadius, background)
            val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = innerRadius
                textAlign = Paint.Align.CENTER
                typeface = Typeface.DEFAULT_BOLD
            }
            canvas.drawText(initial(chat.chatTitle), center, center - (text.descent() + text.ascent()) / 2, text)
        }
        if (ringColor != null) {
            val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = ringWidth
                color = ringColor
            }
            canvas.drawCircle(center, center, center - ringWidth / 2, ring)
        }
        return result
    }

    /** Pennello che riempie un cerchio con la foto, ingrandita quanto basta a coprirlo e centrata. */
    private fun photoPaint(photo: Bitmap, center: Float, radius: Float): Paint {
        val diameter = radius * 2
        val scale = diameter / min(photo.width, photo.height)
        val matrix = Matrix().apply {
            setScale(scale, scale)
            postTranslate(center - photo.width * scale / 2, center - photo.height * scale / 2)
        }
        val shader = BitmapShader(photo, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { setLocalMatrix(matrix) }
        return Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { this.shader = shader }
    }

    /** Prima lettera del nome (anche emoji), maiuscola. */
    private fun initial(name: String): String {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return "?"
        return String(Character.toChars(trimmed.codePointAt(0))).uppercase()
    }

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
        const val RING_RATIO = 0.07f
        const val GAP_RATIO = 0.03f
        const val PLACEHOLDER_COLOR = 0xFF607D8B.toInt()
    }
}
