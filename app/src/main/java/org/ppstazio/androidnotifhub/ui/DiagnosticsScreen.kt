package org.ppstazio.androidnotifhub.ui

import android.app.Notification
import android.app.NotificationManager
import android.service.notification.NotificationListenerService
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.ppstazio.androidnotifhub.R
import org.ppstazio.androidnotifhub.data.ExcludedChat
import org.ppstazio.androidnotifhub.listener.DiagEntry

@Composable
fun DiagnosticsScreen(viewModel: MainViewModel, onBack: () -> Unit) {
    val entries by viewModel.diagnostics.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    HubScaffold(
        title = stringResource(R.string.diagnostics),
        onBack = onBack,
        actions = {
            TextButton(onClick = viewModel::clearDiagnostics, enabled = entries.isNotEmpty()) {
                Text(stringResource(R.string.clear))
            }
        },
    ) { padding ->
        if (entries.isEmpty()) {
            EmptyMessage(stringResource(R.string.diagnostics_empty), padding)
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(entries, key = { it.id }) { entry ->
                    val chat = entry.chat
                    DiagCard(
                        entry = entry,
                        onExclude = if (chat != null && !settings.isExcluded(chat.packageName, chat.chatKey)) {
                            { viewModel.exclude(ExcludedChat(chat.packageName, chat.chatKey, chat.chatTitle)) }
                        } else {
                            null
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun DiagCard(entry: DiagEntry, onExclude: (() -> Unit)?) {
    val yes = stringResource(R.string.yes)
    val no = stringResource(R.string.no)
    fun flag(value: Boolean) = if (value) yes else no
    val lineStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                stringResource(
                    R.string.app_chat,
                    "${formatTime(entry.time, withSeconds = true)} ${entry.app.label}",
                    stringResource(entry.outcome.label),
                ),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            val chat = entry.chat
            Text(
                when {
                    chat == null -> stringResource(R.string.diag_chat_none)
                    chat.isGroup -> stringResource(R.string.diag_chat_group, chat.chatTitle)
                    else -> stringResource(R.string.diag_chat, chat.chatTitle)
                },
                style = lineStyle,
            )
            if (chat != null) Text(stringResource(R.string.diag_key, chat.chatKey), style = lineStyle)
            Text(stringResource(R.string.diag_messages, entry.messagesFound, entry.messagesNew), style = lineStyle)
            val ranking = entry.ranking
            if (ranking == null) {
                Text(stringResource(R.string.diag_no_ranking), style = lineStyle)
            } else {
                Text(
                    stringResource(
                        R.string.diag_channel,
                        "${ranking.channelName ?: "-"} [${ranking.channelId ?: "-"}]",
                        importanceName(ranking.importance),
                        flag(ranking.ambient),
                    ),
                    style = lineStyle,
                )
                Text(
                    stringResource(
                        R.string.diag_channel_alert,
                        flag(ranking.channelSound),
                        flag(ranking.channelVibration),
                        flag(ranking.isConversation),
                    ),
                    style = lineStyle,
                )
            }
            Text(
                stringResource(
                    R.string.diag_meta,
                    entry.notif.category ?: "-",
                    entry.notif.group ?: "-",
                    groupAlertName(entry.notif.groupAlertBehavior),
                ),
                style = lineStyle,
            )
            Text(stringResource(R.string.diag_flags, flagNames(entry.notif.flags)), style = lineStyle)
            Text(stringResource(R.string.diag_style, flag(entry.hasMessagingStyle)), style = lineStyle)
            entry.removalReason?.let {
                Text(stringResource(R.string.diag_reason, removalReasonName(it)), style = lineStyle)
            }
            if (onExclude != null) {
                TextButton(onClick = onExclude) { Text(stringResource(R.string.exclude_chat)) }
            }
        }
    }
}

private fun importanceName(importance: Int): String = when (importance) {
    NotificationManager.IMPORTANCE_NONE -> "NONE"
    NotificationManager.IMPORTANCE_MIN -> "MIN"
    NotificationManager.IMPORTANCE_LOW -> "LOW"
    NotificationManager.IMPORTANCE_DEFAULT -> "DEFAULT"
    NotificationManager.IMPORTANCE_HIGH -> "HIGH"
    NotificationManager.IMPORTANCE_MAX -> "MAX"
    else -> "?"
} + " ($importance)"

private fun groupAlertName(behavior: Int): String = when (behavior) {
    Notification.GROUP_ALERT_ALL -> "ALL"
    Notification.GROUP_ALERT_SUMMARY -> "SUMMARY"
    Notification.GROUP_ALERT_CHILDREN -> "CHILDREN"
    else -> behavior.toString()
}

private val FLAG_NAMES = listOf(
    Notification.FLAG_ONGOING_EVENT to "ONGOING",
    Notification.FLAG_INSISTENT to "INSISTENT",
    Notification.FLAG_ONLY_ALERT_ONCE to "ONLY_ALERT_ONCE",
    Notification.FLAG_AUTO_CANCEL to "AUTO_CANCEL",
    Notification.FLAG_NO_CLEAR to "NO_CLEAR",
    Notification.FLAG_FOREGROUND_SERVICE to "FOREGROUND_SERVICE",
    Notification.FLAG_LOCAL_ONLY to "LOCAL_ONLY",
    Notification.FLAG_GROUP_SUMMARY to "GROUP_SUMMARY",
    Notification.FLAG_BUBBLE to "BUBBLE",
)

private fun flagNames(flags: Int): String {
    val names = FLAG_NAMES.filter { (bit, _) -> flags and bit != 0 }.map { it.second }
    val hex = "0x" + Integer.toHexString(flags)
    return if (names.isEmpty()) hex else "$hex ${names.joinToString(" ")}"
}

private fun removalReasonName(reason: Int): String = when (reason) {
    NotificationListenerService.REASON_CLICK -> "CLICK"
    NotificationListenerService.REASON_CANCEL -> "CANCEL"
    NotificationListenerService.REASON_CANCEL_ALL -> "CANCEL_ALL"
    NotificationListenerService.REASON_APP_CANCEL -> "APP_CANCEL"
    NotificationListenerService.REASON_APP_CANCEL_ALL -> "APP_CANCEL_ALL"
    NotificationListenerService.REASON_LISTENER_CANCEL -> "LISTENER_CANCEL"
    NotificationListenerService.REASON_GROUP_SUMMARY_CANCELED -> "GROUP_SUMMARY_CANCELED"
    NotificationListenerService.REASON_SNOOZED -> "SNOOZED"
    NotificationListenerService.REASON_TIMEOUT -> "TIMEOUT"
    NotificationListenerService.REASON_CHANNEL_BANNED -> "CHANNEL_BANNED"
    NotificationListenerService.REASON_PACKAGE_BANNED -> "PACKAGE_BANNED"
    else -> "?"
} + " ($reason)"
