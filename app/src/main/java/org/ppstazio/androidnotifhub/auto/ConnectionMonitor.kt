package org.ppstazio.androidnotifhub.auto

import android.content.Context
import androidx.car.app.connection.CarConnection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.ppstazio.androidnotifhub.BuildConfig
import org.ppstazio.androidnotifhub.data.SettingsRepository

/** Stato del collegamento ad Android Auto. [since] è l'istante del collegamento (0 se non collegato). */
data class CarState(val connected: Boolean, val since: Long)

/**
 * Segue il collegamento ad Android Auto (proiezione dal telefono). Nella versione di sviluppo il collegamento si
 * può simulare dalle impostazioni. Alla disconnessione chiama [onDisconnected].
 * Va creato sul thread principale.
 */
class ConnectionMonitor(
    context: Context,
    settings: SettingsRepository,
    scope: CoroutineScope,
    onDisconnected: () -> Unit,
) {
    private val projection = MutableStateFlow(false)

    /** True solo con un collegamento reale ad Android Auto. */
    val projectionConnected: StateFlow<Boolean> = projection.asStateFlow()

    val state: StateFlow<CarState> = combine(projection, settings.state) { real, current ->
        real || (BuildConfig.DEBUG && current.simulateCar)
    }
        .distinctUntilChanged()
        .map { connected -> CarState(connected, if (connected) System.currentTimeMillis() else 0L) }
        .stateIn(scope, SharingStarted.Eagerly, CarState(connected = false, since = 0L))

    init {
        CarConnection(context.applicationContext).type.observeForever { type ->
            projection.value = type == CarConnection.CONNECTION_TYPE_PROJECTION
        }
        scope.launch {
            state.collect { if (!it.connected) onDisconnected() }
        }
    }
}
