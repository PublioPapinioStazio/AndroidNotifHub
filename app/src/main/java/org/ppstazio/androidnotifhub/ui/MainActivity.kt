package org.ppstazio.androidnotifhub.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import org.ppstazio.androidnotifhub.ui.theme.NotifHubTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            NotifHubTheme {
                HubRoot()
            }
        }
    }
}

enum class Screen { STATUS, HISTORY, EXCLUDED, DIAGNOSTICS }

@Composable
private fun HubRoot(viewModel: MainViewModel = viewModel()) {
    var screen by rememberSaveable { mutableStateOf(Screen.STATUS) }
    val goBack = { screen = Screen.STATUS }
    BackHandler(enabled = screen != Screen.STATUS, onBack = goBack)
    when (screen) {
        Screen.STATUS -> StatusScreen(viewModel, onOpen = { screen = it })
        Screen.HISTORY -> HistoryScreen(viewModel, onBack = goBack)
        Screen.EXCLUDED -> ExcludedScreen(viewModel, onBack = goBack)
        Screen.DIAGNOSTICS -> DiagnosticsScreen(viewModel, onBack = goBack)
    }
}
