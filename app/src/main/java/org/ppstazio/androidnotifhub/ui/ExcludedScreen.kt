package org.ppstazio.androidnotifhub.ui

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.ppstazio.androidnotifhub.R
import org.ppstazio.androidnotifhub.model.SourceApp

@Composable
fun ExcludedScreen(viewModel: MainViewModel, onBack: () -> Unit) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val excluded = settings.excludedChats

    HubScaffold(title = stringResource(R.string.excluded_chats), onBack = onBack) { padding ->
        if (excluded.isEmpty()) {
            EmptyMessage(stringResource(R.string.excluded_empty), padding)
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(excluded, key = { "${it.packageName}|${it.chatKey}" }) { chat ->
                    val appLabel = SourceApp.fromPackage(chat.packageName)?.label ?: chat.packageName
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                stringResource(R.string.app_chat, appLabel, chat.chatTitle),
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { viewModel.include(chat) }) {
                                Text(stringResource(R.string.include_chat))
                            }
                        }
                    }
                }
            }
        }
    }
}
