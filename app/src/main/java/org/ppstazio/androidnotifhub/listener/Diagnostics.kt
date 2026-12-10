package org.ppstazio.androidnotifhub.listener

import android.service.notification.NotificationListenerService.Ranking
import android.service.notification.StatusBarNotification
import androidx.annotation.StringRes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.ppstazio.androidnotifhub.R
import org.ppstazio.androidnotifhub.model.ChatRef
import org.ppstazio.androidnotifhub.model.SourceApp
import java.util.concurrent.atomic.AtomicLong

enum class Outcome(@param:StringRes val label: Int) {
    FORWARDED(R.string.outcome_forwarded),
    NOT_CONNECTED(R.string.outcome_not_connected),
    GROUP(R.string.outcome_group),
    EXCLUDED(R.string.outcome_excluded),
    APP_DISABLED(R.string.outcome_app_disabled),
    NOT_MESSAGE(R.string.outcome_not_message),
    REMOVED(R.string.outcome_removed),
}

/** Dati che il sistema associa alla notifica (canale, importanza): mostrati in diagnostica. */
data class RankingInfo(
    val importance: Int,
    val ambient: Boolean,
    val channelId: String?,
    val channelName: String?,
    val channelSound: Boolean,
    val channelVibration: Boolean,
    val isConversation: Boolean,
) {
    companion object {
        fun from(ranking: Ranking): RankingInfo {
            val channel = ranking.channel
            return RankingInfo(
                importance = ranking.importance,
                ambient = ranking.isAmbient,
                channelId = channel?.id,
                channelName = channel?.name?.toString(),
                channelSound = channel?.sound != null,
                channelVibration = channel?.shouldVibrate() == true,
                isConversation = ranking.isConversation,
            )
        }
    }
}

/** Dati della notifica stessa, come pubblicata dall'app di origine. */
data class NotifInfo(
    val channelId: String?,
    val category: String?,
    val group: String?,
    val groupAlertBehavior: Int,
    val flags: Int,
) {
    companion object {
        fun from(sbn: StatusBarNotification): NotifInfo {
            val notification = sbn.notification
            return NotifInfo(
                channelId = notification.channelId,
                category = notification.category,
                group = notification.group,
                groupAlertBehavior = notification.groupAlertBehavior,
                flags = notification.flags,
            )
        }
    }
}

data class DiagEntry(
    val id: Long = 0,
    val time: Long,
    val app: SourceApp,
    val outcome: Outcome,
    val chat: ChatRef?,
    val hasMessagingStyle: Boolean,
    val messagesFound: Int,
    val messagesNew: Int,
    val notif: NotifInfo,
    val ranking: RankingInfo?,
    val removalReason: Int? = null,
)

/** Ultime notifiche lette, solo in memoria: servono a capire perché un messaggio è stato inoltrato o scartato. */
class DiagnosticsLog {

    private val counter = AtomicLong()
    private val _entries = MutableStateFlow<List<DiagEntry>>(emptyList())
    val entries: StateFlow<List<DiagEntry>> = _entries.asStateFlow()

    fun add(entry: DiagEntry) {
        val numbered = entry.copy(id = counter.incrementAndGet())
        _entries.update { (listOf(numbered) + it).take(MAX_ENTRIES) }
    }

    fun clear() {
        _entries.value = emptyList()
    }

    private companion object {
        const val MAX_ENTRIES = 100
    }
}
