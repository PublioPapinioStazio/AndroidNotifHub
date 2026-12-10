package org.ppstazio.androidnotifhub.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.ppstazio.androidnotifhub.BuildConfig
import org.ppstazio.androidnotifhub.R
import org.ppstazio.androidnotifhub.data.PhoneVisibility
import org.ppstazio.androidnotifhub.data.ReplyMode
import org.ppstazio.androidnotifhub.listener.HubNotificationListener
import org.ppstazio.androidnotifhub.model.SourceApp

@Composable
fun StatusScreen(viewModel: MainViewModel, onOpen: (Screen) -> Unit) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val car by viewModel.carState.collectAsStateWithLifecycle()
    val projection by viewModel.projectionConnected.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()

    var listenerEnabled by remember { mutableStateOf(isListenerEnabled(context)) }
    var postGranted by remember { mutableStateOf(isPostGranted(context)) }
    LifecycleResumeEffect(Unit) {
        listenerEnabled = isListenerEnabled(context)
        postGranted = isPostGranted(context)
        onPauseOrDispose { }
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        postGranted = it
    }

    HubScaffold(title = stringResource(R.string.app_name), onBack = null) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                SectionCard(stringResource(R.string.section_permissions)) {
                    PermissionRow(
                        title = stringResource(R.string.perm_listener),
                        description = stringResource(R.string.perm_listener_desc),
                        granted = listenerEnabled,
                        actionLabel = stringResource(R.string.open_settings),
                        onAction = { openListenerSettings(context) },
                    )
                    HorizontalDivider()
                    PermissionRow(
                        title = stringResource(R.string.perm_post),
                        description = stringResource(R.string.perm_post_desc),
                        granted = postGranted,
                        actionLabel = stringResource(R.string.allow),
                        onAction = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                    )
                }
            }
            item {
                SectionCard(stringResource(R.string.section_car)) {
                    val status = when {
                        projection -> R.string.car_connected
                        car.connected -> R.string.car_simulated
                        else -> R.string.car_disconnected
                    }
                    Text(
                        stringResource(status),
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (car.connected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (BuildConfig.DEBUG) {
                        SwitchRow(
                            title = stringResource(R.string.simulate_car),
                            description = stringResource(R.string.simulate_car_desc),
                            checked = settings.simulateCar,
                            onCheckedChange = viewModel::setSimulateCar,
                        )
                    }
                    HorizontalDivider()
                    OptionGroup(
                        title = stringResource(R.string.phone_visibility),
                        description = stringResource(R.string.phone_visibility_desc),
                        options = PhoneVisibility.entries,
                        selected = settings.phoneVisibility,
                        label = ::phoneVisibilityLabel,
                        onSelect = viewModel::setPhoneVisibility,
                    )
                    HorizontalDivider()
                    OptionGroup(
                        title = stringResource(R.string.reply_mode),
                        description = stringResource(R.string.reply_mode_desc),
                        options = ReplyMode.entries,
                        selected = settings.replyMode,
                        label = ::replyModeLabel,
                        onSelect = viewModel::setReplyMode,
                    )
                    HorizontalDivider()
                    OutlinedButton(onClick = viewModel::sendTestNotification, enabled = postGranted) {
                        Text(stringResource(R.string.test_notification))
                    }
                }
            }
            item {
                SectionCard(stringResource(R.string.section_apps)) {
                    Text(stringResource(R.string.apps_direct_only), style = MaterialTheme.typography.bodySmall)
                    SourceApp.entries.forEach { app ->
                        val installed = remember(app) { app.packages.filter { isInstalled(context, it) } }
                        SwitchRow(
                            title = app.label,
                            description = if (installed.isEmpty()) {
                                stringResource(R.string.app_not_installed)
                            } else {
                                stringResource(R.string.app_installed, installed.joinToString())
                            },
                            checked = app in settings.enabledApps,
                            onCheckedChange = { viewModel.setAppEnabled(app, it) },
                        )
                    }
                }
            }
            item {
                SectionCard(stringResource(R.string.section_data)) {
                    NavRow(
                        title = stringResource(R.string.history),
                        subtitle = stringResource(R.string.history_count, messages.size),
                        onClick = { onOpen(Screen.HISTORY) },
                    )
                    HorizontalDivider()
                    NavRow(
                        title = stringResource(R.string.excluded_chats),
                        subtitle = stringResource(R.string.excluded_count, settings.excludedChats.size),
                        onClick = { onOpen(Screen.EXCLUDED) },
                    )
                    HorizontalDivider()
                    NavRow(
                        title = stringResource(R.string.diagnostics),
                        subtitle = stringResource(R.string.diagnostics_desc),
                        onClick = { onOpen(Screen.DIAGNOSTICS) },
                    )
                }
            }
        }
    }
}

@Composable
private fun PermissionRow(
    title: String,
    description: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(description, style = MaterialTheme.typography.bodySmall)
            Text(
                stringResource(if (granted) R.string.granted else R.string.not_granted),
                style = MaterialTheme.typography.labelMedium,
                color = if (granted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            )
        }
        if (!granted) {
            Button(onClick = onAction) { Text(actionLabel) }
        }
    }
}

@Composable
private fun SwitchRow(title: String, description: String?, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (description != null) Text(description, style = MaterialTheme.typography.bodySmall)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

/** Gruppo di opzioni a scelta singola, con titolo e descrizione. */
@Composable
private fun <T> OptionGroup(
    title: String,
    description: String,
    options: List<T>,
    selected: T,
    label: (T) -> Int,
    onSelect: (T) -> Unit,
) {
    Text(title, style = MaterialTheme.typography.bodyLarge)
    Text(description, style = MaterialTheme.typography.bodySmall)
    Column(Modifier.selectableGroup()) {
        options.forEach { option ->
            OptionRow(stringResource(label(option)), selected = option == selected, onSelect = { onSelect(option) })
        }
    }
}

@StringRes
private fun replyModeLabel(mode: ReplyMode): Int = when (mode) {
    ReplyMode.VISIBLE -> R.string.reply_mode_visible
    ReplyMode.INVISIBLE -> R.string.reply_mode_invisible
    ReplyMode.NONE -> R.string.reply_mode_none
}

@StringRes
private fun phoneVisibilityLabel(visibility: PhoneVisibility): Int = when (visibility) {
    PhoneVisibility.NORMAL -> R.string.phone_visibility_normal
    PhoneVisibility.SILENT -> R.string.phone_visibility_silent
    PhoneVisibility.MINIMIZED -> R.string.phone_visibility_minimized
}

@Composable
private fun OptionRow(label: String, selected: Boolean, onSelect: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onSelect, role = Role.RadioButton)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label, modifier = Modifier.padding(start = 12.dp), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun NavRow(title: String, subtitle: String, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Text(subtitle, style = MaterialTheme.typography.bodySmall)
    }
}

private fun isListenerEnabled(context: Context): Boolean =
    context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context)

private fun isPostGranted(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED

private fun isInstalled(context: Context, packageName: String): Boolean = try {
    context.packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
    true
} catch (_: PackageManager.NameNotFoundException) {
    false
}

private fun openListenerSettings(context: Context) {
    val component = ComponentName(context, HubNotificationListener::class.java).flattenToString()
    val detail = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
        .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, component)
    try {
        context.startActivity(detail)
    } catch (_: ActivityNotFoundException) {
        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }
}
