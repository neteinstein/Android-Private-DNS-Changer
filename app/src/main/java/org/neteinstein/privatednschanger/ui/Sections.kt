package org.neteinstein.privatednschanger.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.neteinstein.privatednschanger.R
import org.neteinstein.privatednschanger.data.DnsFallbackSettings
import org.neteinstein.privatednschanger.rules.NetworkRules
import org.neteinstein.privatednschanger.rules.RuleAction

internal const val TAG_FALLBACK_SWITCH = "fallback-switch"
internal const val TAG_PERIODIC_SWITCH = "fallback-periodic-switch"
internal const val TAG_PERIODIC_PICKER = "fallback-periodic-picker"

@Composable
internal fun NetworkRulesSection(
    rules: NetworkRules,
    onEnabledChange: (Boolean) -> Unit,
    onRuleChange: (RuleTarget, RuleAction) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(stringResource(R.string.section_rules))
        ListItem(
            headlineContent = { Text(stringResource(R.string.rules_title)) },
            supportingContent = { Text(stringResource(R.string.rules_hint)) },
            trailingContent = { Switch(checked = rules.enabled, onCheckedChange = onEnabledChange) },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        )
        if (rules.enabled) {
            RuleRow(stringResource(R.string.rule_wifi), rules.wifi) { onRuleChange(RuleTarget.WIFI, it) }
            RuleRow(stringResource(R.string.rule_cellular), rules.cellular) { onRuleChange(RuleTarget.CELLULAR, it) }
            RuleRow(stringResource(R.string.rule_vpn), rules.vpn) { onRuleChange(RuleTarget.VPN, it) }
        }
    }
}

@Composable
private fun RuleRow(
    label: String,
    selected: RuleAction,
    onChange: (RuleAction) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        val options = RuleAction.entries
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            options.forEachIndexed { index, action ->
                SegmentedButton(
                    selected = selected == action,
                    onClick = { onChange(action) },
                    shape = SegmentedButtonDefaults.itemShape(index, options.size),
                ) {
                    Text(
                        stringResource(
                            when (action) {
                                RuleAction.NONE -> R.string.rule_action_provider
                                RuleAction.OFF -> R.string.mode_off
                                RuleAction.AUTOMATIC -> R.string.mode_automatic
                            },
                        ),
                    )
                }
            }
        }
    }
}

@Composable
internal fun FallbackSection(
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
        SectionTitle(stringResource(R.string.section_fallback))
        ListItem(
            headlineContent = { Text(stringResource(R.string.fallback_switch)) },
            supportingContent = { Text(stringResource(R.string.fallback_hint)) },
            trailingContent = {
                Switch(checked = enabled, onCheckedChange = onEnabledChange, modifier = Modifier.testTag(TAG_FALLBACK_SWITCH))
            },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        )
        if (enabled) {
            Text(stringResource(R.string.fallback_wait), style = MaterialTheme.typography.bodyMedium)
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
                headlineContent = { Text(stringResource(R.string.fallback_periodic)) },
                supportingContent = { Text(stringResource(R.string.fallback_periodic_hint)) },
                trailingContent = {
                    Switch(checked = periodic, onCheckedChange = onPeriodicChange, modifier = Modifier.testTag(TAG_PERIODIC_SWITCH))
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            )
            if (periodic) {
                val minutes = (DnsFallbackSettings.PERIODIC_OPTIONS + periodicMinutes).distinct().sorted()
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().testTag(TAG_PERIODIC_PICKER)) {
                    minutes.forEachIndexed { index, m ->
                        SegmentedButton(
                            selected = periodicMinutes == m,
                            onClick = { onPeriodicMinutesChange(m) },
                            shape = SegmentedButtonDefaults.itemShape(index, minutes.size),
                        ) { Text(durationLabel(m)) }
                    }
                }
            }
        }
    }
}

@Composable
internal fun periodLabel(seconds: Int): String =
    if (seconds % 60 == 0) {
        durationLabel(seconds / 60)
    } else {
        androidx.compose.ui.res
            .pluralStringResource(R.plurals.duration_seconds, seconds, seconds)
    }

@Composable
internal fun AutomationSection(
    enabled: Boolean,
    token: String?,
    onEnabledChange: (Boolean) -> Unit,
    onRegenerate: () -> Unit,
) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(stringResource(R.string.section_automation))
        ListItem(
            headlineContent = { Text(stringResource(R.string.automation_title)) },
            supportingContent = { Text(stringResource(R.string.automation_hint)) },
            trailingContent = { Switch(checked = enabled, onCheckedChange = onEnabledChange) },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        )
        if (enabled && token != null) {
            Text(stringResource(R.string.automation_token), style = MaterialTheme.typography.bodyMedium)
            SelectionContainer { Text(token, fontFamily = FontFamily.Monospace) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    scope.launch { clipboard.setClipEntry(ClipEntry(android.content.ClipData.newPlainText("token", token))) }
                }) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null)
                    Spacer(Modifier.size(8.dp))
                    Text(stringResource(R.string.copy))
                }
                OutlinedButton(onClick = onRegenerate) {
                    Icon(Icons.Filled.Refresh, contentDescription = null)
                    Spacer(Modifier.size(8.dp))
                    Text(stringResource(R.string.automation_new_token))
                }
            }
            SelectionContainer {
                Text(
                    stringResource(R.string.automation_help),
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                )
            }
        }
    }
}
