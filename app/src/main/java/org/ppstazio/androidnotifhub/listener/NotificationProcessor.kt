package org.ppstazio.androidnotifhub.listener

import android.service.notification.StatusBarNotification
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.ppstazio.androidnotifhub.auto.CarNotifier
import org.ppstazio.androidnotifhub.auto.ConnectionMonitor
import org.ppstazio.androidnotifhub.data.MessageRepository
import org.ppstazio.androidnotifhub.data.SettingsRepository
import org.ppstazio.androidnotifhub.model.SourceApp

/**
 * Decide cosa fare delle notifiche lette. Lavora in sola lettura sulle notifiche originali: non le cancella e
 * non ne usa le azioni. Le notifiche vengono elaborate una alla volta, nell'ordine di arrivo.
 */
class NotificationProcessor(
    private val scope: CoroutineScope,
    private val settings: SettingsRepository,
    private val messages: MessageRepository,
    private val connection: ConnectionMonitor,
    private val notifier: CarNotifier,
    private val diagnostics: DiagnosticsLog,
) {
    private val worker = Dispatchers.Default.limitedParallelism(1)

    fun onPosted(sbn: StatusBarNotification, app: SourceApp, ranking: RankingInfo?) {
        val receivedAt = System.currentTimeMillis()
        scope.launch(worker) { handlePosted(sbn, app, ranking, receivedAt) }
    }

    fun onRemoved(sbn: StatusBarNotification, app: SourceApp, ranking: RankingInfo?, reason: Int) {
        val removedAt = System.currentTimeMillis()
        scope.launch(worker) { handleRemoved(sbn, app, ranking, reason, removedAt) }
    }

    private suspend fun handlePosted(sbn: StatusBarNotification, app: SourceApp, ranking: RankingInfo?, receivedAt: Long) {
        val chat = NotificationParser.parse(sbn)

        fun log(outcome: Outcome, found: Int = chat?.messages?.size ?: 0, new: Int = 0) = diagnostics.add(
            DiagEntry(
                time = receivedAt,
                app = app,
                outcome = outcome,
                chat = chat?.ref,
                hasMessagingStyle = chat?.hasMessagingStyle ?: false,
                messagesFound = found,
                messagesNew = new,
                notif = NotifInfo.from(sbn),
                ranking = ranking,
            )
        )

        if (chat == null) return log(Outcome.NOT_MESSAGE)
        val current = settings.current()
        if (app !in current.enabledApps) return log(Outcome.APP_DISABLED)
        // In auto solo chat dirette: gruppi e canali generano raffiche di messaggi che distraggono dalla guida.
        if (chat.ref.isGroup) return log(Outcome.GROUP)
        if (current.isExcluded(chat.ref.packageName, chat.ref.chatKey)) return log(Outcome.EXCLUDED)

        val car = connection.state.value
        if (!car.connected) return log(Outcome.NOT_CONNECTED)

        // Solo i messaggi arrivati con Android Auto collegato. La tolleranza copre la differenza tra l'orologio
        // del telefono e l'orario del messaggio assegnato dal server.
        val fresh = chat.messages.filter { it.timestamp >= car.since - CLOCK_TOLERANCE_MS }
        val added = messages.store(chat.ref, fresh, receivedAt)
        log(Outcome.FORWARDED, new = added)
        if (added > 0) {
            notifier.rememberAppearance(chat.ref, sbn)
            notifier.show(chat.ref, messages.unread(chat.ref.packageName, chat.ref.chatKey))
        }
    }

    private suspend fun handleRemoved(
        sbn: StatusBarNotification,
        app: SourceApp,
        ranking: RankingInfo?,
        reason: Int,
        removedAt: Long,
    ) {
        val chat = NotificationParser.parse(sbn)
        diagnostics.add(
            DiagEntry(
                time = removedAt,
                app = app,
                outcome = Outcome.REMOVED,
                chat = chat?.ref,
                hasMessagingStyle = chat?.hasMessagingStyle ?: false,
                messagesFound = chat?.messages?.size ?: 0,
                messagesNew = 0,
                notif = NotifInfo.from(sbn),
                ranking = ranking,
                removalReason = reason,
            )
        )
        if (chat == null || !connection.state.value.connected) return
        // L'originale è sparita (letta o chiusa sul telefono): togliamo anche la nostra copia.
        messages.markRead(chat.ref.packageName, chat.ref.chatKey)
        notifier.cancel(chat.ref.packageName, chat.ref.chatKey)
    }

    private companion object {
        const val CLOCK_TOLERANCE_MS = 60_000L
    }
}
