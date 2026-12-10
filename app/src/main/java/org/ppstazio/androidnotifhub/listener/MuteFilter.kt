package org.ppstazio.androidnotifhub.listener

import android.app.NotificationManager

/**
 * Riconosce le notifiche silenziose (es. chat silenziate che l'app di origine pubblica comunque).
 *
 * Regola iniziale, da tarare con la diagnostica sulle notifiche reali di Telegram e WhatsApp.
 * Non usa matchesInterruptionFilter: il Non disturbare attivo durante la guida bloccherebbe tutto.
 */
object MuteFilter {

    fun isSilent(ranking: RankingInfo?): Boolean {
        if (ranking == null) return false
        return ranking.ambient || ranking.importance < NotificationManager.IMPORTANCE_DEFAULT
    }
}
