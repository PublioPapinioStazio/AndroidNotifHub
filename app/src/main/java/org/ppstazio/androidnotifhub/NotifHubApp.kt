package org.ppstazio.androidnotifhub

import android.app.Application
import android.content.Context
import androidx.room.Room
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.ppstazio.androidnotifhub.auto.CarNotifier
import org.ppstazio.androidnotifhub.auto.ConnectionMonitor
import org.ppstazio.androidnotifhub.data.HubDatabase
import org.ppstazio.androidnotifhub.data.MessageRepository
import org.ppstazio.androidnotifhub.data.SettingsRepository
import org.ppstazio.androidnotifhub.listener.DiagnosticsLog
import org.ppstazio.androidnotifhub.listener.NotificationProcessor

class NotifHubApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

/** Oggetti condivisi dell'app, creati una volta sola all'avvio del processo (sul thread principale). */
class AppContainer(app: Application) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val settings = SettingsRepository(app, scope)
    private val database = Room.databaseBuilder(app, HubDatabase::class.java, HubDatabase.NAME).build()
    val messages = MessageRepository(database.messageDao())
    val diagnostics = DiagnosticsLog()
    val notifier = CarNotifier(app, settings)
    val connection = ConnectionMonitor(app, settings, scope, onDisconnected = notifier::cancelAll)
    val processor = NotificationProcessor(scope, settings, messages, connection, notifier, diagnostics)

    init {
        notifier.createChannels()
        scope.launch { messages.purgeOld() }
    }
}

val Context.container: AppContainer
    get() = (applicationContext as NotifHubApp).container
