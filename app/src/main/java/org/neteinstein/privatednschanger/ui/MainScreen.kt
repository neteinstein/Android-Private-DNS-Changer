package org.neteinstein.privatednschanger.ui

import android.Manifest
import android.app.StatusBarManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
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
import org.neteinstein.privatednschanger.data.BlockTopic
import org.neteinstein.privatednschanger.data.DnsHealthStatus
import org.neteinstein.privatednschanger.data.DnsPreset
import org.neteinstein.privatednschanger.data.DnsPresetsRepository
import org.neteinstein.privatednschanger.data.PresetCategory
import org.neteinstein.privatednschanger.data.PrivateDnsManager
import org.neteinstein.privatednschanger.data.PrivateDnsMode
import org.neteinstein.privatednschanger.data.ProviderInfo
import org.neteinstein.privatednschanger.pause.PauseController
import org.neteinstein.privatednschanger.rules.RuleAction
import org.neteinstein.privatednschanger.shizuku.ShizukuStatus
import org.neteinstein.privatednschanger.tile.PrivateDnsTileService
import org.neteinstein.privatednschanger.widget.PrivateDnsWidgetReceiver
import java.util.Date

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
    val askForNotifications = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    MainContent(
        state = state,
        actions =
            MainActions(
                onSetFallbackEnabled = { enabled ->
                    viewModel.setFallbackEnabled(enabled)
                    if (enabled) askForNotifications()
                },
                onSetFallbackPeriod = viewModel::setFallbackPeriod,
                onSetFallbackPeriodic = viewModel::setFallbackPeriodic,
                onSetFallbackPeriodicMinutes = viewModel::setFallbackPeriodicMinutes,
                onToggle = viewModel::toggle,
                onUseHostname = { viewModel.useHostname(it) },
                onUseNextDns = viewModel::useNextDns,
                onRemoveCustom = viewModel::removeCustom,
                onRenameCustom = viewModel::renameCustom,
                onSetFavorite = viewModel::setFavorite,
                onSetCycleFavorites = viewModel::setCycleFavorites,
                onPause = { minutes ->
                    viewModel.pause(minutes)
                    askForNotifications()
                },
                onResume = viewModel::resume,
                onDisable = viewModel::disable,
                onSetAutomatic = viewModel::setAutomatic,
                onGrantWithShizuku = viewModel::grantWithShizuku,
                onSetRulesEnabled = viewModel::setRulesEnabled,
                onSetRule = viewModel::setRule,
                onSetAutomationEnabled = viewModel::setAutomationEnabled,
                onRegenerateToken = viewModel::regenerateAutomationToken,
                onAddWidget = { requestPinWidget(context) },
                onAddTile = { requestAddTile(context) },
                onOpenPrivacyPolicy = { openUrl(context, PRIVACY_POLICY_URL) },
                onOpenSource = { openUrl(context, SOURCE_URL) },
                onOpenUrl = { openUrl(context, it) },
            ),
        snackbarHostState = snackbar,
        modifier = modifier,
    )
}

/** Everything the screen can ask for; the stateful [MainScreen] wires it to the view model. */
data class MainActions(
    val onToggle: () -> Unit = {},
    val onUseHostname: (String) -> Unit = {},
    val onUseNextDns: (String) -> Unit = {},
    val onRemoveCustom: (String) -> Unit = {},
    val onRenameCustom: (host: String, name: String) -> Unit = { _, _ -> },
    val onSetFavorite: (host: String, favorite: Boolean) -> Unit = { _, _ -> },
    val onSetCycleFavorites: (Boolean) -> Unit = {},
    val onPause: (minutes: Int) -> Unit = {},
    val onResume: () -> Unit = {},
    val onDisable: () -> Unit = {},
    val onSetAutomatic: () -> Unit = {},
    val onGrantWithShizuku: () -> Unit = {},
    val onSetFallbackEnabled: (Boolean) -> Unit = {},
    val onSetFallbackPeriod: (Int) -> Unit = {},
    val onSetFallbackPeriodic: (Boolean) -> Unit = {},
    val onSetFallbackPeriodicMinutes: (Int) -> Unit = {},
    val onSetRulesEnabled: (Boolean) -> Unit = {},
    val onSetRule: (RuleTarget, RuleAction) -> Unit = { _, _ -> },
    val onSetAutomationEnabled: (Boolean) -> Unit = {},
    val onRegenerateToken: () -> Unit = {},
    val onAddWidget: () -> Unit = {},
    val onAddTile: () -> Unit = {},
    val onOpenPrivacyPolicy: () -> Unit = {},
    val onOpenSource: () -> Unit = {},
    val onOpenUrl: (String) -> Unit = {},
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
        topBar = { TopAppBar(title = { Text(stringResource(R.string.tile_label)) }) },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        val enabled = state.hasPermission
        var renaming by rememberSaveable { mutableStateOf<String?>(null) }
        var infoHost by rememberSaveable { mutableStateOf<String?>(null) }
        var topics by rememberSaveable(stateSaver = TopicsSaver) { mutableStateOf(emptySet<BlockTopic>()) }

        val infoPreset = state.presets.firstOrNull { it.host == infoHost }
        val info = infoPreset?.let { ProviderInfo.forHost(it.host) }
        if (infoPreset != null && info != null) {
            ProviderInfoSheet(infoPreset, info, onOpenUrl = actions.onOpenUrl, onDismiss = { infoHost = null })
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
                item { PermissionCard(state.grantCommand, state.shizuku, actions.onGrantWithShizuku) }
            }

            item { ToggleCard(state, enabled = enabled, onToggle = actions.onToggle) }

            if (enabled && (state.isOn || state.pause != null)) {
                item { PauseRow(state, onPause = actions.onPause, onResume = actions.onResume) }
            }

            item { AddShortcutsRow(canAddTile, actions.onAddWidget, actions.onAddTile) }

            item {
                SectionTitle(stringResource(R.string.section_provider))
                Text(
                    stringResource(R.string.section_provider_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item(key = "topics") {
                TopicFilters(
                    topics = topics,
                    customHidden = topics.isNotEmpty() && state.presets.any { !it.builtIn },
                    onChange = { topics = it },
                )
            }
            PresetCategory.entries.forEach { category ->
                val presets = state.presets.filter { it.category == category && ProviderInfo.blocksAll(it.host, topics) }
                if (presets.isEmpty()) return@forEach
                item(key = "category:$category") { CategoryTitle(category) }
                items(presets, key = { it.host }) { preset ->
                    PresetRow(
                        preset = preset,
                        selected = state.toggleHost == preset.host,
                        favorite = preset.host in state.favorites,
                        enabled = enabled,
                        onClick = { actions.onUseHostname(preset.host) },
                        onFavorite = { actions.onSetFavorite(preset.host, it) },
                        onInfo = { infoHost = preset.host }.takeIf { ProviderInfo.forHost(preset.host) != null },
                        onRename = { renaming = preset.host },
                        onDelete = { actions.onRemoveCustom(preset.host) },
                    )
                }
            }

            item {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.cycle_title)) },
                    supportingContent = {
                        Text(
                            if (state.favorites.size < 2) {
                                stringResource(R.string.cycle_hint_need_favorites)
                            } else {
                                stringResource(R.string.cycle_hint)
                            },
                        )
                    },
                    trailingContent = {
                        Switch(
                            checked = state.cycleFavorites,
                            onCheckedChange = actions.onSetCycleFavorites,
                        )
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                )
            }

            item { CustomProviderSection(enabled, actions.onUseHostname, actions.onUseNextDns) }

            item {
                SectionTitle(stringResource(R.string.section_system_mode))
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
                        ) { Text(modeLabel(mode)) }
                    }
                }
            }

            item { NetworkRulesSection(state.rules, actions.onSetRulesEnabled, actions.onSetRule) }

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
                AutomationSection(
                    enabled = state.automationEnabled,
                    token = state.automationToken,
                    onEnabledChange = actions.onSetAutomationEnabled,
                    onRegenerate = actions.onRegenerateToken,
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    TextButton(onClick = actions.onOpenPrivacyPolicy) { Text(stringResource(R.string.privacy_policy)) }
                    TextButton(onClick = actions.onOpenSource) { Text(stringResource(R.string.source_code)) }
                }
            }
        }

        renaming?.let { host ->
            RenameDialog(
                current = state.nameOf(host).takeIf { it != host }.orEmpty(),
                host = host,
                onDismiss = { renaming = null },
                onConfirm = {
                    actions.onRenameCustom(host, it)
                    renaming = null
                },
            )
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

@Composable
internal fun modeLabel(mode: PrivateDnsMode): String =
    when (mode) {
        PrivateDnsMode.OFF -> stringResource(R.string.mode_off)
        PrivateDnsMode.AUTOMATIC -> stringResource(R.string.mode_automatic)
        PrivateDnsMode.HOSTNAME -> stringResource(R.string.mode_hostname)
    }

@Composable
internal fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(bottom = 8.dp),
    )
}

@Composable
private fun CategoryTitle(category: PresetCategory) {
    Text(
        stringResource(
            when (category) {
                PresetCategory.STANDARD -> R.string.category_standard
                PresetCategory.BLOCKING -> R.string.category_blocking
                PresetCategory.FAMILY -> R.string.category_family
                PresetCategory.CUSTOM -> R.string.category_custom
            },
        ),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp),
    )
}

private val TopicsSaver =
    listSaver<Set<BlockTopic>, String>(
        save = { topics -> topics.map { it.name } },
        restore = { names -> names.map(BlockTopic::valueOf).toSet() },
    )

/** Chips that narrow the provider list to the ones that block every selected topic. */
@Composable
private fun TopicFilters(
    topics: Set<BlockTopic>,
    customHidden: Boolean,
    onChange: (Set<BlockTopic>) -> Unit,
) {
    Column {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BlockTopic.entries.forEach { topic ->
                val selected = topic in topics
                FilterChip(
                    selected = selected,
                    onClick = { onChange(if (selected) topics - topic else topics + topic) },
                    label = { Text(topicLabel(topic)) },
                    leadingIcon =
                        if (selected) {
                            { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
                        } else {
                            null
                        },
                )
            }
        }
        if (customHidden) {
            Text(
                stringResource(R.string.topic_custom_hidden),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun topicLabel(topic: BlockTopic): String =
    stringResource(
        when (topic) {
            BlockTopic.ADS -> R.string.topic_ads
            BlockTopic.MALWARE -> R.string.topic_malware
            BlockTopic.ADULT -> R.string.topic_adult
        },
    )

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
                        state.isOn -> stringResource(R.string.status_on)
                        state.pause != null -> stringResource(R.string.status_paused)
                        dns.mode == PrivateDnsMode.AUTOMATIC -> stringResource(R.string.mode_automatic)
                        else -> stringResource(R.string.status_off)
                    },
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(
                    if (state.isOn) {
                        state.nameOf(dns?.specifier).orEmpty()
                    } else {
                        stringResource(R.string.turns_on, state.nameOf(state.toggleHost).orEmpty())
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
                HealthLine(state)
            }
            Switch(checked = state.isOn, onCheckedChange = { onToggle() }, enabled = enabled)
        }
    }
}

/** What Android says about the connection through the provider in use. */
@Composable
private fun HealthLine(state: MainUiState) {
    val text =
        when {
            state.verifyingHost != null -> stringResource(R.string.health_testing)
            state.health == DnsHealthStatus.WORKING -> stringResource(R.string.health_working)
            state.health == DnsHealthStatus.NOT_WORKING -> stringResource(R.string.health_not_working)
            state.health == DnsHealthStatus.OFFLINE -> stringResource(R.string.health_offline)
            else -> return
        }
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color =
            if (state.health == DnsHealthStatus.NOT_WORKING && state.verifyingHost == null) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        modifier = Modifier.padding(top = 4.dp),
    )
}

@Composable
private fun PauseRow(
    state: MainUiState,
    onPause: (Int) -> Unit,
    onResume: () -> Unit,
) {
    val pause = state.pause
    val context = LocalContext.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Icons.Filled.Pause, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        if (pause != null) {
            Text(
                stringResource(R.string.paused_until, DateFormat.getTimeFormat(context).format(Date(pause.untilMillis))),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            Button(onClick = onResume) { Text(stringResource(R.string.resume_now)) }
        } else {
            Text(stringResource(R.string.pause_for), style = MaterialTheme.typography.bodyMedium)
            PauseController.OPTIONS.forEach { minutes ->
                OutlinedButton(onClick = { onPause(minutes) }, contentPadding = PaddingValues(horizontal = 12.dp)) {
                    Text(durationLabel(minutes))
                }
            }
        }
    }
}

@Composable
internal fun durationLabel(minutes: Int): String =
    if (minutes % 60 == 0) {
        pluralStringResource(R.plurals.duration_hours, minutes / 60, minutes / 60)
    } else {
        pluralStringResource(R.plurals.duration_minutes, minutes, minutes)
    }

@Composable
private fun CustomProviderSection(
    enabled: Boolean,
    onUseHostname: (String) -> Unit,
    onUseNextDns: (String) -> Unit,
) {
    var hostInput by rememberSaveable { mutableStateOf("") }
    var nextDnsInput by rememberSaveable { mutableStateOf("") }
    val valid = PrivateDnsManager.isValidHostname(hostInput)
    val validId = DnsPresetsRepository.isValidNextDnsId(nextDnsInput)
    val submitHost = {
        onUseHostname(hostInput)
        hostInput = ""
    }
    val submitId = {
        onUseNextDns(nextDnsInput)
        nextDnsInput = ""
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(stringResource(R.string.section_custom))
        OutlinedTextField(
            value = hostInput,
            onValueChange = { hostInput = it.trim() },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.hostname_label)) },
            singleLine = true,
            isError = hostInput.isNotEmpty() && !valid,
            supportingText = {
                if (hostInput.isNotEmpty() && !valid) Text(stringResource(R.string.hostname_invalid))
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { if (valid && enabled) submitHost() }),
        )
        Button(
            onClick = submitHost,
            enabled = enabled && valid,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.add_and_use)) }
        Text(
            stringResource(R.string.custom_test_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        OutlinedTextField(
            value = nextDnsInput,
            onValueChange = { nextDnsInput = it.trim() },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            label = { Text(stringResource(R.string.nextdns_label)) },
            singleLine = true,
            isError = nextDnsInput.isNotEmpty() && !validId,
            supportingText = {
                Text(
                    if (nextDnsInput.isNotEmpty() && !validId) {
                        stringResource(R.string.nextdns_invalid)
                    } else {
                        stringResource(R.string.nextdns_hint)
                    },
                )
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { if (validId && enabled) submitId() }),
        )
        OutlinedButton(
            onClick = submitId,
            enabled = enabled && validId,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.nextdns_add)) }
    }
}

@Composable
private fun RenameDialog(
    current: String,
    host: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rename_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(host, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.rename_label)) },
                    singleLine = true,
                )
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(name) }) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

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
            Text(stringResource(R.string.add_widget))
        }
        if (canAddTile) {
            OutlinedButton(
                onClick = onAddTile,
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Filled.Tune, contentDescription = null)
                Spacer(Modifier.size(8.dp))
                Text(stringResource(R.string.add_tile))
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
private fun PermissionCard(
    command: String,
    shizuku: ShizukuStatus,
    onGrantWithShizuku: () -> Unit,
) {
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
                Text(stringResource(R.string.permission_title), style = MaterialTheme.typography.titleMedium)
            }
            Text(stringResource(R.string.permission_body))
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
                Text(stringResource(R.string.copy_command))
            }
            Text(stringResource(R.string.permission_shizuku), style = MaterialTheme.typography.bodyMedium)
            Button(onClick = onGrantWithShizuku) { Text(stringResource(R.string.grant_with_shizuku)) }
            if (shizuku != ShizukuStatus.READY) {
                Text(
                    stringResource(
                        if (shizuku == ShizukuStatus.TOO_OLD) R.string.shizuku_too_old else R.string.shizuku_not_running,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Text(stringResource(R.string.permission_notes), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun PresetRow(
    preset: DnsPreset,
    selected: Boolean,
    favorite: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    onFavorite: (Boolean) -> Unit,
    onInfo: (() -> Unit)?,
    onRename: () -> Unit,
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
            trailingContent = {
                Row {
                    if (onInfo != null) {
                        IconButton(onClick = onInfo) {
                            Icon(
                                Icons.Outlined.Info,
                                contentDescription = stringResource(R.string.provider_info, preset.name),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    IconButton(onClick = { onFavorite(!favorite) }) {
                        Icon(
                            if (favorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                            contentDescription =
                                stringResource(
                                    if (favorite) R.string.unstar_provider else R.string.star_provider,
                                    preset.name,
                                ),
                            tint = if (favorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (!preset.builtIn) {
                        IconButton(onClick = onRename) {
                            Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.rename_provider, preset.name))
                        }
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.remove_provider, preset.host))
                        }
                    }
                }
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
