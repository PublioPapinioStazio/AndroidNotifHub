package org.ppstazio.androidnotifhub.auto

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Destinazione dell'azione Rispondi. Android Auto la richiede, ma per scelta dall'auto non si risponde:
 * il testo dettato viene ignorato e non arriva a Telegram o WhatsApp.
 */
class ReplyReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = Unit
}
