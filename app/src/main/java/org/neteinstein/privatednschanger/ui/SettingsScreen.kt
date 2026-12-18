package org.neteinstein.privatednschanger.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.SettingsSuggest
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.neteinstein.privatednschanger.R
import org.neteinstein.privatednschanger.data.PrivateDnsMode

const val AUTHOR_URL = "https://pedrovicente.pt"
const val SIGNUM_URL = "https://play.google.com/store/apps/details?id=org.neteinstein.wifidoctor"

/** Another app by the same author, listed in the About section with its own accent colours. */
internal data class OtherApp(
    val name: Int,
    val hint: Int,
    val url: String,
    val icon: ImageVector,
    val colors: List<Color>,
    /** Optional tag shown on the card, e.g. that the app works together with this one. */
    val tag: Int? = null,
)

internal val TOGETHER_APPS =
    listOf(
        OtherApp(
            R.string.app_signum,
            R.string.app_signum_hint,
            SIGNUM_URL,
            Icons.Filled.Wifi,
            listOf(Color(0xFF1E88E5), Color(0xFF3949AB)),
            tag = R.string.works_together,
        ),
    )

internal val OTHER_APPS =
    listOf(
        OtherApp(
            R.string.app_sms_toolbox,
            R.string.app_sms_toolbox_hint,
            "https://play.google.com/store/apps/details?id=com.neteinstein.smsredirect",
            Icons.Filled.Sms,
            listOf(Color(0xFF43A047), Color(0xFF00897B)),
        ),
        OtherApp(
            R.string.app_perfsentient,
            R.string.app_perfsentient_hint,
            "https://play.google.com/store/apps/details?id=org.neteinstein.perfsentient",
            Icons.Filled.MonitorHeart,
            listOf(Color(0xFFE53935), Color(0xFF8E24AA)),
        ),
    )

private val CardShape = RoundedCornerShape(24.dp)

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
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = { Text(stringResource(R.string.settings)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                scrollBehavior = scrollBehavior,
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
                    bottom = padding.calculateBottomPadding() + 24.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                SettingsCard(Icons.Filled.SettingsSuggest, stringResource(R.string.section_system_mode)) {
                    SystemModePicker(state, enabled = state.hasPermission, actions = actions)
                }
            }

            item {
                SettingsCard(Icons.Filled.NetworkCheck, stringResource(R.string.section_rules)) {
                    NetworkRulesSection(state.rules, actions.onSetRulesEnabled, actions.onSetRule)
                }
            }

            item {
                SettingsCard(Icons.Filled.HealthAndSafety, stringResource(R.string.section_fallback)) {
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
            }

            item {
                SettingsCard(Icons.Filled.SmartToy, stringResource(R.string.section_automation)) {
                    AutomationSection(
                        enabled = state.automationEnabled,
                        token = state.automationToken,
                        onEnabledChange = actions.onSetAutomationEnabled,
                        onRegenerate = actions.onRegenerateToken,
                    )
                }
            }

            item { AboutHeader(onOpenAuthor = { actions.onOpenUrl(AUTHOR_URL) }) }

            item { AppsHeader(stringResource(R.string.apps_together)) }
            TOGETHER_APPS.forEach { app ->
                item(key = app.url) { OtherAppCard(app, onClick = { actions.onOpenUrl(app.url) }) }
            }

            item { AppsHeader(stringResource(R.string.more_apps)) }
            OTHER_APPS.forEach { app ->
                item(key = app.url) { OtherAppCard(app, onClick = { actions.onOpenUrl(app.url) }) }
            }

            item { FooterLinks(actions.onOpenPrivacyPolicy, actions.onOpenSource) }
        }
    }
}

/** A rounded card with a tinted icon badge and a title, holding one group of settings. */
@Composable
private fun SettingsCard(
    icon: ImageVector,
    title: String,
    content: @Composable () -> Unit,
) {
    Card(
        shape = CardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.size(12.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            content()
        }
    }
}

@Composable
private fun SystemModePicker(
    state: MainUiState,
    enabled: Boolean,
    actions: MainActions,
) {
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

/** The gradient hero: app icon, name, version and who made it. */
@Composable
private fun AboutHeader(onOpenAuthor: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val version =
        remember {
            runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull()
        }
    Card(shape = CardShape, modifier = Modifier.fillMaxWidth()) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(listOf(colors.primaryContainer, colors.tertiaryContainer)))
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                stringResource(R.string.section_about).uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = colors.onPrimaryContainer.copy(alpha = 0.7f),
            )
            Spacer(Modifier.size(8.dp))
            Box(
                Modifier
                    .size(80.dp)
                    .shadow(12.dp, CircleShape)
                    .clip(CircleShape)
                    .background(colorResource(R.color.ic_launcher_background)),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painterResource(R.drawable.ic_launcher_foreground),
                    contentDescription = null,
                    modifier = Modifier.size(120.dp),
                )
            }
            Spacer(Modifier.size(8.dp))
            Text(
                stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = colors.onPrimaryContainer,
            )
            if (version != null) {
                Text(
                    stringResource(R.string.version, version),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onPrimaryContainer.copy(alpha = 0.7f),
                )
            }
            Spacer(Modifier.size(12.dp))
            Surface(
                onClick = onOpenAuthor,
                shape = RoundedCornerShape(50),
                color = colors.surface.copy(alpha = 0.85f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(colors.primary, colors.tertiary))),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("PV", color = colors.onPrimary, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.size(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.made_by), style = MaterialTheme.typography.titleSmall)
                        Text(
                            stringResource(R.string.made_by_link),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.primary,
                        )
                    }
                    Icon(
                        Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = stringResource(R.string.open_link, stringResource(R.string.made_by_link)),
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.padding(end = 8.dp).size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun AppsHeader(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp, top = 4.dp),
    )
}

@Composable
private fun OtherAppCard(
    app: OtherApp,
    onClick: () -> Unit,
) {
    val name = stringResource(app.name)
    Card(
        onClick = onClick,
        shape = CardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(52.dp)
                    .shadow(6.dp, RoundedCornerShape(16.dp))
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.linearGradient(app.colors)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(app.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
            }
            Spacer(Modifier.size(16.dp))
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                if (app.tag != null) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        modifier = Modifier.padding(vertical = 2.dp),
                    ) {
                        Text(
                            stringResource(app.tag),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
                Text(
                    stringResource(app.hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.size(8.dp))
            Icon(
                Icons.AutoMirrored.Filled.OpenInNew,
                contentDescription = stringResource(R.string.open_link, name),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun FooterLinks(
    onOpenPrivacyPolicy: () -> Unit,
    onOpenSource: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
    ) {
        OutlinedButton(onClick = onOpenPrivacyPolicy) {
            Icon(Icons.Filled.Policy, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Text(stringResource(R.string.privacy_policy))
        }
        OutlinedButton(onClick = onOpenSource) {
            Icon(Icons.Filled.Code, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Text(stringResource(R.string.source_code))
        }
    }
}
