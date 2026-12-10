package org.ppstazio.androidnotifhub.listener

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import org.ppstazio.androidnotifhub.container
import org.ppstazio.androidnotifhub.model.SourceApp

/**
 * Riceve dal sistema le notifiche pubblicate e rimosse. Considera solo le app di origine gestite e passa tutto al
 * NotificationProcessor. Non cancella mai le notifiche originali.
 */
class HubNotificationListener : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?, rankingMap: RankingMap?) {
        if (sbn == null) return
        val app = SourceApp.fromPackage(sbn.packageName) ?: return
        container.processor.onPosted(sbn, app, rankingMap.rankingFor(sbn))
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?, rankingMap: RankingMap?, reason: Int) {
        if (sbn == null) return
        val app = SourceApp.fromPackage(sbn.packageName) ?: return
        container.processor.onRemoved(sbn, app, rankingMap.rankingFor(sbn), reason)
    }

    private fun RankingMap?.rankingFor(sbn: StatusBarNotification): RankingInfo? {
        if (this == null) return null
        val ranking = Ranking()
        return if (getRanking(sbn.key, ranking)) RankingInfo.from(ranking) else null
    }
}
