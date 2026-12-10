package org.ppstazio.androidnotifhub.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.ppstazio.androidnotifhub.R
import org.ppstazio.androidnotifhub.data.ExcludedChat
import org.ppstazio.androidnotifhub.data.MessageEntity
import org.ppstazio.androidnotifhub.model.SourceApp

@Composable
fun HistoryScreen(viewModel: MainViewModel, onBack: () -> Unit) {
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    // I messaggi arrivano dal più recente: le chat restano ordinate per ultimo messaggio.
    val chats = remember(messages) { messages.groupBy { it.packageName to it.chatKey }.values.toList() }

    HubScaffold(
        title = stringResource(R.string.history),
        onBack = onBack,
        actions = {
            TextButton(onClick = viewModel::clearHistory, enabled = messages.isNotEmpty()) {
                Text(stringResource(R.string.clear))
            }
        },
    ) { padding ->
        if (chats.isEmpty()) {
            EmptyMessage(stringResource(R.string.history_empty), padding)
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(chats, key = { "${it.first().packageName}|${it.first().chatKey}" }) { chatMessages ->
                    val first = chatMessages.first()
                    ChatCard(
                        messages = chatMessages,
                        onExclude = { viewModel.exclude(ExcludedChat(first.packageName, first.chatKey, first.chatTitle)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatCard(messages: List<MessageEntity>, onExclude: () -> Unit) {
    val first = messages.first()
    val appLabel = SourceApp.fromPackage(first.packageName)?.label ?: first.packageName
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.app_chat, appLabel, first.chatTitle),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onExclude) { Text(stringResource(R.string.exclude_chat)) }
            }
            messages.sortedBy { it.timestamp }.forEach { message ->
                Text(
                    stringResource(R.string.history_line, formatTime(message.timestamp), message.sender, message.text),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (message.isRead) FontWeight.Normal else FontWeight.Bold,
                )
            }
        }
    }
}
