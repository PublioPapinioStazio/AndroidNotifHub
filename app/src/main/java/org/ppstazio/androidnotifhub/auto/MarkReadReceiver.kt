package org.ppstazio.androidnotifhub.auto

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.launch
import org.ppstazio.androidnotifhub.container

/**
 * Segna come letto: agisce solo sul nostro storico e sulla nostra notifica. Le notifiche originali restano sul
 * telefono.
 */
class MarkReadReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val packageName = intent.getStringExtra(CarNotifier.EXTRA_PACKAGE) ?: return
        val chatKey = intent.getStringExtra(CarNotifier.EXTRA_CHAT_KEY) ?: return
        val container = context.container
        val pending = goAsync()
        container.scope.launch {
            try {
                container.messages.markRead(packageName, chatKey)
                container.notifier.cancel(packageName, chatKey)
            } finally {
                pending.finish()
            }
        }
    }
}
