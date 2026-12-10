package org.ppstazio.androidnotifhub.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import org.ppstazio.androidnotifhub.model.SourceApp

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/** Come pubblicare l'azione Rispondi, che Android Auto richiede ma che in questa app non invia nulla. */
enum class ReplyMode { VISIBLE, INVISIBLE, NONE }

/**
 * Quanto è visibile sul telefono la nostra copia per l'auto. Android Auto mostra solo le notifiche presenti sul
 * telefono, quindi non si può nascondere del tutto: si può solo renderla discreta.
 */
enum class PhoneVisibility { NORMAL, SILENT, MINIMIZED }

data class ExcludedChat(
    val packageName: String,
    val chatKey: String,
    val chatTitle: String,
)

data class HubSettings(
    val enabledApps: Set<SourceApp> = SourceApp.entries.toSet(),
    val simulateCar: Boolean = false,
    val replyMode: ReplyMode = ReplyMode.VISIBLE,
    val phoneVisibility: PhoneVisibility = PhoneVisibility.NORMAL,
    val excludedChats: List<ExcludedChat> = emptyList(),
) {
    fun isExcluded(packageName: String, chatKey: String): Boolean =
        excludedChats.any { it.packageName == packageName && it.chatKey == chatKey }
}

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

    suspend fun setReplyMode(mode: ReplyMode) {
        store.edit { it[REPLY_MODE] = mode.name }
    }

    suspend fun setPhoneVisibility(visibility: PhoneVisibility) {
        store.edit { it[PHONE_VISIBILITY] = visibility.name }
    }

    suspend fun exclude(chat: ExcludedChat) {
        store.edit { prefs ->
            val others = prefs[EXCLUDED].orEmpty().filterNot { decode(it)?.isSameChat(chat) == true }
            prefs[EXCLUDED] = others.toSet() + encode(chat)
        }
    }

    suspend fun include(chat: ExcludedChat) {
        store.edit { prefs ->
            prefs[EXCLUDED] = prefs[EXCLUDED].orEmpty().filterNot { decode(it)?.isSameChat(chat) == true }.toSet()
        }
    }

    private fun Preferences.toSettings() = HubSettings(
        enabledApps = SourceApp.entries.filter { this[appKey(it)] ?: true }.toSet(),
        simulateCar = this[SIMULATE_CAR] ?: false,
        replyMode = this[REPLY_MODE]?.let { name -> ReplyMode.entries.firstOrNull { it.name == name } }
            ?: ReplyMode.VISIBLE,
        phoneVisibility = this[PHONE_VISIBILITY]?.let { name -> PhoneVisibility.entries.firstOrNull { it.name == name } }
            ?: PhoneVisibility.NORMAL,
        excludedChats = this[EXCLUDED].orEmpty().mapNotNull(::decode).sortedBy { it.chatTitle.lowercase() },
    )

    private companion object {
        val SIMULATE_CAR = booleanPreferencesKey("simulate_car")
        val REPLY_MODE = stringPreferencesKey("reply_mode")
        val PHONE_VISIBILITY = stringPreferencesKey("phone_visibility")
        val EXCLUDED = stringSetPreferencesKey("excluded_chats")
        const val SEPARATOR = '\u001F'

        fun appKey(app: SourceApp) = booleanPreferencesKey("app_enabled_${app.name}")

        fun ExcludedChat.isSameChat(other: ExcludedChat) =
            packageName == other.packageName && chatKey == other.chatKey

        fun encode(chat: ExcludedChat): String =
            listOf(chat.packageName, chat.chatKey, chat.chatTitle)
                .joinToString(SEPARATOR.toString()) { it.replace(SEPARATOR, ' ') }

        fun decode(value: String): ExcludedChat? =
            value.split(SEPARATOR).takeIf { it.size == 3 }?.let { ExcludedChat(it[0], it[1], it[2]) }
    }
}
