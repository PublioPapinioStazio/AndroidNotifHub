package org.ppstazio.androidnotifhub.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import org.ppstazio.androidnotifhub.model.SourceApp

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

data class HubSettings(
    val enabledApps: Set<SourceApp> = SourceApp.entries.toSet(),
    val simulateCar: Boolean = false,
)

class SettingsRepository(context: Context, scope: CoroutineScope) {

    private val store = context.applicationContext.dataStore

    val state: StateFlow<HubSettings> = store.data
        .map { it.toSettings() }
        .stateIn(scope, SharingStarted.Eagerly, HubSettings())

    /** Valore aggiornato letto dal disco, da usare dove serve certezza (es. filtro delle notifiche). */
    suspend fun current(): HubSettings = store.data.first().toSettings()

    suspend fun setAppEnabled(app: SourceApp, enabled: Boolean) {
        store.edit { it[appKey(app)] = enabled }
    }

    suspend fun setSimulateCar(enabled: Boolean) {
        store.edit { it[SIMULATE_CAR] = enabled }
    }

    private fun Preferences.toSettings() = HubSettings(
        enabledApps = SourceApp.entries.filter { this[appKey(it)] ?: true }.toSet(),
        simulateCar = this[SIMULATE_CAR] ?: false,
    )

    private companion object {
        val SIMULATE_CAR = booleanPreferencesKey("simulate_car")

        fun appKey(app: SourceApp) = booleanPreferencesKey("app_enabled_${app.name}")
    }
}
