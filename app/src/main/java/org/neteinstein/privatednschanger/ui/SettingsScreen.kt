package org.neteinstein.privatednschanger.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.neteinstein.privatednschanger.R
import org.neteinstein.privatednschanger.data.PrivateDnsMode

const val AUTHOR_URL = "https://pedrovicente.pt"

/** Another app by the same author, listed in the About section. */
internal data class OtherApp(
    val name: Int,
    val hint: Int,
    val url: String,
)

internal val OTHER_APPS =
    listOf(
        OtherApp(
            R.string.app_sms_toolbox,
            R.string.app_sms_toolbox_hint,
            "https://play.google.com/store/apps/details?id=com.neteinstein.smsredirect",
        ),
        OtherApp(
            R.string.app_wifi_doctor,
            R.string.app_wifi_doctor_hint,
            "https://play.google.com/store/apps/details?id=org.neteinstein.wifidoctor",
        ),
        OtherApp(
            R.string.app_perfsentient,
            R.string.app_perfsentient_hint,
            "https://play.google.com/store/apps/details?id=org.neteinstein.perfsentient",
        ),
    )

/** The less used options: system mode, network rules, failure detection, automation and About. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsContent(
    state: MainUiState,
    actions: MainActions,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    BackHandler(onBack = onBack)
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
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
            item { SystemModeSection(state, enabled = state.hasPermission, actions = actions) }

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

            item { AboutSection(actions) }
        }
    }
}

@Composable
private fun SystemModeSection(
    state: MainUiState,
    enabled: Boolean,
    actions: MainActions,
) {
    Column {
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
}

@Composable
private fun AboutSection(actions: MainActions) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        HorizontalDivider(Modifier.padding(bottom = 8.dp))
        SectionTitle(stringResource(R.string.section_about))
        LinkItem(
            title = stringResource(R.string.made_by),
            subtitle = stringResource(R.string.made_by_link),
            onClick = { actions.onOpenUrl(AUTHOR_URL) },
        )
        Text(
            stringResource(R.string.more_apps),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
        OTHER_APPS.forEach { app ->
            LinkItem(
                title = stringResource(app.name),
                subtitle = stringResource(app.hint),
                onClick = { actions.onOpenUrl(app.url) },
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.Center,
        ) {
            TextButton(onClick = actions.onOpenPrivacyPolicy) { Text(stringResource(R.string.privacy_policy)) }
            TextButton(onClick = actions.onOpenSource) { Text(stringResource(R.string.source_code)) }
        }
    }
}

@Composable
private fun LinkItem(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        trailingContent = {
            Icon(
                Icons.AutoMirrored.Filled.OpenInNew,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable(onClick = onClick),
    )
}
