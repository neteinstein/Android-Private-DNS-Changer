package org.neteinstein.privatednschanger.ui

import android.Manifest
import android.app.StatusBarManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import org.neteinstein.privatednschanger.R
import org.neteinstein.privatednschanger.data.DnsFallbackSettings
import org.neteinstein.privatednschanger.data.DnsPreset
import org.neteinstein.privatednschanger.data.PrivateDnsManager
import org.neteinstein.privatednschanger.data.PrivateDnsMode
import org.neteinstein.privatednschanger.tile.PrivateDnsTileService
import org.neteinstein.privatednschanger.widget.PrivateDnsWidgetReceiver

@Composable
fun MainScreen(
    modifier: Modifier = Modifier,
    viewModel: MainViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current

    LifecycleResumeEffect(Unit) {
        viewModel.refreshPermission()
        onPauseOrDispose { }
    }
    LaunchedEffect(Unit) {
        viewModel.messages.collect { snackbar.showSnackbar(it) }
    }

    val notificationPermission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    MainContent(
        state = state,
        actions =
            MainActions(
                onSetFallbackEnabled = { enabled ->
                    viewModel.setFallbackEnabled(enabled)
                    if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                },
                onSetFallbackPeriod = viewModel::setFallbackPeriod,
                onSetFallbackPeriodic = viewModel::setFallbackPeriodic,
                onSetFallbackPeriodicMinutes = viewModel::setFallbackPeriodicMinutes,
                onToggle = viewModel::toggle,
                onUseHostname = viewModel::useHostname,
                onRemoveCustom = viewModel::removeCustom,
                onDisable = viewModel::disable,
                onSetAutomatic = viewModel::setAutomatic,
                onAddWidget = { requestPinWidget(context) },
                onAddTile = { requestAddTile(context) },
                onOpenPrivacyPolicy = { openUrl(context, PRIVACY_POLICY_URL) },
                onOpenSource = { openUrl(context, SOURCE_URL) },
            ),
        snackbarHostState = snackbar,
        modifier = modifier,
    )
}

/** Everything the screen can ask for; the stateful [MainScreen] wires it to the view model. */
data class MainActions(
    val onToggle: () -> Unit = {},
    val onUseHostname: (String) -> Unit = {},
    val onRemoveCustom: (String) -> Unit = {},
    val onDisable: () -> Unit = {},
    val onSetAutomatic: () -> Unit = {},
    val onSetFallbackEnabled: (Boolean) -> Unit = {},
    val onSetFallbackPeriod: (Int) -> Unit = {},
    val onSetFallbackPeriodic: (Boolean) -> Unit = {},
    val onSetFallbackPeriodicMinutes: (Int) -> Unit = {},
    val onAddWidget: () -> Unit = {},
    val onAddTile: () -> Unit = {},
    val onOpenPrivacyPolicy: () -> Unit = {},
    val onOpenSource: () -> Unit = {},
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainContent(
    state: MainUiState,
    actions: MainActions,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    canAddTile: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU,
) {
    Scaffold(
        modifier = modifier,
        topBar = { TopAppBar(title = { Text("Private DNS") }) },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        var hostInput by rememberSaveable { mutableStateOf("") }
        val enabled = state.hasPermission
        val valid = PrivateDnsManager.isValidHostname(hostInput)
        val submitHost = {
            actions.onUseHostname(hostInput)
            hostInput = ""
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding =
                PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = padding.calculateTopPadding() + 8.dp,
                    bottom = padding.calculateBottomPadding() + 16.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!state.hasPermission) {
                item { PermissionCard(state.grantCommand) }
            }

            item { ToggleCard(state, enabled = enabled, onToggle = actions.onToggle) }

            item { AddShortcutsRow(canAddTile, actions.onAddWidget, actions.onAddTile) }

            item {
                SectionTitle("Provider for the widget and tile")
                Text(
                    "Tap a provider to make it the one the widget and quick settings tile turn on.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(state.presets, key = { it.host }) { preset ->
                PresetRow(
                    preset = preset,
                    selected = state.toggleHost == preset.host,
                    enabled = enabled,
                    onClick = { actions.onUseHostname(preset.host) },
                    onDelete = { actions.onRemoveCustom(preset.host) },
                )
            }

            item {
                SectionTitle("Custom provider")
                OutlinedTextField(
                    value = hostInput,
                    onValueChange = { hostInput = it.trim() },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Hostname, e.g. abc123.dns.nextdns.io") },
                    singleLine = true,
                    isError = hostInput.isNotEmpty() && !valid,
                    supportingText = {
                        if (hostInput.isNotEmpty() && !valid) Text("Not a valid hostname")
                    },
                    keyboardOptions =
                        KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Done,
                        ),
                    keyboardActions =
                        KeyboardActions(onDone = {
                            if (valid && enabled) submitHost()
                        }),
                )
                Button(
                    onClick = submitHost,
                    enabled = enabled && valid,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Add and use") }
            }

            item {
                SectionTitle("Advanced: system mode")
                val selected = state.dns?.mode
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    val modes = PrivateDnsMode.entries
                    modes.forEachIndexed { index, mode ->
                        SegmentedButton(
                            selected = selected == mode,
                            enabled = enabled,
                            onClick = {
                                when (mode) {
                                    PrivateDnsMode.OFF -> actions.onDisable()
                                    PrivateDnsMode.AUTOMATIC -> actions.onSetAutomatic()
                                    PrivateDnsMode.HOSTNAME -> actions.onUseHostname(state.toggleHost)
                                }
                            },
                            shape = SegmentedButtonDefaults.itemShape(index, modes.size),
                        ) { Text(mode.label) }
                    }
                }
            }

            item {
                FallbackSection(
                    enabled = state.fallbackEnabled,
                    periodSeconds = state.fallbackPeriodSeconds,
                    periodic = state.fallbackPeriodic,
                    periodicMinutes = state.fallbackPeriodicMinutes,
                    onEnabledChange = actions.onSetFallbackEnabled,
                    onPeriodChange = actions.onSetFallbackPeriod,
                    onPeriodicChange = actions.onSetFallbackPeriodic,
                    onPeriodicMinutesChange = actions.onSetFallbackPeriodicMinutes,
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    TextButton(onClick = actions.onOpenPrivacyPolicy) { Text("Privacy policy") }
                    TextButton(onClick = actions.onOpenSource) { Text("Source code") }
                }
            }
        }
    }
}

/** Published by .github/workflows/privacy-policy.yml from store-listing/privacy-policy/. */
const val PRIVACY_POLICY_URL = "https://neteinstein.github.io/Private-DNS-Changer/privacy-policy/"
const val SOURCE_URL = "https://github.com/neteinstein/Private-DNS-Changer"

/** Opens [url] in the browser; the app itself has no network access. */
private fun openUrl(
    context: Context,
    url: String,
) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

private val PrivateDnsMode.label: String
    get() =
        when (this) {
            PrivateDnsMode.OFF -> "Off"
            PrivateDnsMode.AUTOMATIC -> "Automatic"
            PrivateDnsMode.HOSTNAME -> "Hostname"
        }

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(bottom = 8.dp),
    )
}

@Composable
private fun ToggleCard(
    state: MainUiState,
    enabled: Boolean,
    onToggle: () -> Unit,
) {
    val dns = state.dns
    Card(
        onClick = onToggle,
        enabled = enabled,
        colors =
            CardDefaults.cardColors(
                containerColor =
                    if (state.isOn) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
            ),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                if (state.isOn) Icons.Filled.Shield else Icons.Outlined.Shield,
                contentDescription = null,
                modifier = Modifier.size(40.dp),
            )
            Spacer(Modifier.size(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    when {
                        dns == null -> "…"
                        state.isOn -> "On"
                        dns.mode == PrivateDnsMode.AUTOMATIC -> "Automatic"
                        else -> "Off"
                    },
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(
                    if (state.isOn) dns?.specifier.orEmpty() else "Turns on: ${state.toggleHost}",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Switch(checked = state.isOn, onCheckedChange = { onToggle() }, enabled = enabled)
        }
    }
}

@Composable
private fun FallbackSection(
    enabled: Boolean,
    periodSeconds: Int,
    periodic: Boolean,
    periodicMinutes: Int,
    onEnabledChange: (Boolean) -> Unit,
    onPeriodChange: (Int) -> Unit,
    onPeriodicChange: (Boolean) -> Unit,
    onPeriodicMinutesChange: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle("DNS failure detection")
        ListItem(
            headlineContent = { Text("Revert to Automatic when DNS fails") },
            supportingContent = {
                Text(
                    "If you stay connected but your Private DNS provider stops answering, switch " +
                        "to Automatic and show a notification. Turn Private DNS back on yourself.",
                )
            },
            trailingContent = { Switch(checked = enabled, onCheckedChange = onEnabledChange) },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        )
        if (enabled) {
            Text(
                "Wait before reverting",
                style = MaterialTheme.typography.bodyMedium,
            )
            val options = (DnsFallbackSettings.PERIOD_OPTIONS + periodSeconds).distinct().sorted()
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                options.forEachIndexed { index, seconds ->
                    SegmentedButton(
                        selected = periodSeconds == seconds,
                        onClick = { onPeriodChange(seconds) },
                        shape = SegmentedButtonDefaults.itemShape(index, options.size),
                    ) { Text(periodLabel(seconds)) }
                }
            }
            ListItem(
                headlineContent = { Text("Also check periodically") },
                supportingContent = {
                    Text(
                        "Asks Android to re-test the connection on a schedule, so a provider that stops " +
                            "working while the phone is idle is caught too. Uses a little battery.",
                    )
                },
                trailingContent = { Switch(checked = periodic, onCheckedChange = onPeriodicChange) },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            )
            if (periodic) {
                val minutes = (DnsFallbackSettings.PERIODIC_OPTIONS + periodicMinutes).distinct().sorted()
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    minutes.forEachIndexed { index, m ->
                        SegmentedButton(
                            selected = periodicMinutes == m,
                            onClick = { onPeriodicMinutesChange(m) },
                            shape = SegmentedButtonDefaults.itemShape(index, minutes.size),
                        ) { Text(if (m % 60 == 0) "${m / 60} h" else "$m min") }
                    }
                }
            }
        }
    }
}

internal fun periodLabel(seconds: Int): String = if (seconds % 60 == 0) "${seconds / 60} min" else "$seconds s"

@Composable
private fun AddShortcutsRow(
    canAddTile: Boolean,
    onAddWidget: () -> Unit,
    onAddTile: () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = onAddWidget,
            modifier = Modifier.weight(1f),
        ) {
            Icon(Icons.Filled.Widgets, contentDescription = null)
            Spacer(Modifier.size(8.dp))
            Text("Add widget")
        }
        if (canAddTile) {
            OutlinedButton(
                onClick = onAddTile,
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Filled.Tune, contentDescription = null)
                Spacer(Modifier.size(8.dp))
                Text("Add quick tile")
            }
        }
    }
}

private fun requestPinWidget(context: Context) {
    val manager = AppWidgetManager.getInstance(context)
    if (manager.isRequestPinAppWidgetSupported) {
        manager.requestPinAppWidget(
            ComponentName(context, PrivateDnsWidgetReceiver::class.java),
            null,
            null,
        )
    }
}

@Composable
private fun PermissionCard(command: String) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    Card(
        colors =
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
            ),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Warning, contentDescription = null)
                Spacer(Modifier.size(8.dp))
                Text("Permission required", style = MaterialTheme.typography.titleMedium)
            }
            Text(
                "Changing Private DNS needs WRITE_SECURE_SETTINGS, which can only be granted " +
                    "over ADB. Enable USB debugging, connect the phone and run once:",
            )
            SelectionContainer {
                Text(
                    command,
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            OutlinedButton(onClick = {
                scope.launch {
                    clipboard.setClipEntry(
                        ClipEntry(android.content.ClipData.newPlainText("adb command", command)),
                    )
                }
            }) {
                Icon(Icons.Filled.ContentCopy, contentDescription = null)
                Spacer(Modifier.size(8.dp))
                Text("Copy command")
            }
            Text(
                "• The grant survives reboots and app updates; it is only lost if you uninstall " +
                    "the app or clear its data.\n" +
                    "• Xiaomi / MIUI / HyperOS: also enable \"USB debugging (Security settings)\" " +
                    "in Developer options, or the grant fails with a SecurityException.\n" +
                    "• No PC? On Android 11+ use Wireless debugging and run the command from a " +
                    "terminal app on the phone, or grant it with Shizuku.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun PresetRow(
    preset: DnsPreset,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(onClick = onClick, enabled = enabled) {
        ListItem(
            headlineContent = { Text(preset.name) },
            supportingContent =
                if (preset.name != preset.host) {
                    { Text(preset.host, fontFamily = FontFamily.Monospace) }
                } else {
                    null
                },
            leadingContent = {
                RadioButton(selected = selected, onClick = null, enabled = enabled)
            },
            trailingContent =
                if (!preset.builtIn) {
                    {
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Filled.Delete, contentDescription = "Remove ${preset.host}")
                        }
                    }
                } else {
                    null
                },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        )
    }
}

private fun requestAddTile(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    context.getSystemService(StatusBarManager::class.java)?.requestAddTileService(
        ComponentName(context, PrivateDnsTileService::class.java),
        context.getString(R.string.tile_label),
        Icon.createWithResource(context, R.drawable.ic_dns),
        context.mainExecutor,
    ) { }
}
