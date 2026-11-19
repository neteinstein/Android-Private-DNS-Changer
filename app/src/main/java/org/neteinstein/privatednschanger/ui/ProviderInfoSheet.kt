package org.neteinstein.privatednschanger.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import org.neteinstein.privatednschanger.R
import org.neteinstein.privatednschanger.data.DnsPreset
import org.neteinstein.privatednschanger.data.PresetInfo

internal const val TAG_PROVIDER_SHEET = "provider-info-sheet"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ProviderInfoSheet(
    preset: DnsPreset,
    info: PresetInfo,
    onOpenUrl: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        modifier = Modifier.testTag(TAG_PROVIDER_SHEET),
    ) {
        ProviderInfoContent(preset, info, onOpenUrl)
    }
}

@Composable
internal fun ProviderInfoContent(
    preset: DnsPreset,
    info: PresetInfo,
    onOpenUrl: (String) -> Unit,
) {
    val provider = info.provider
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column {
            Text(preset.name, style = MaterialTheme.typography.headlineSmall)
            Text(
                preset.host,
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        InfoBlock(stringResource(R.string.provider_info_filtering), stringResource(info.filtering))
        InfoBlock(
            stringResource(R.string.provider_info_operator),
            stringResource(R.string.provider_info_operator_value, provider.operator, stringResource(provider.basedIn)),
        )
        InfoBlock(stringResource(R.string.provider_info_about), stringResource(provider.about))
        InfoBlock(stringResource(R.string.provider_info_privacy), stringResource(provider.privacy))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { onOpenUrl(provider.website) }) {
                Text(stringResource(R.string.provider_info_website))
            }
            OutlinedButton(onClick = { onOpenUrl(provider.privacyPolicy) }) {
                Text(stringResource(R.string.provider_info_privacy_policy))
            }
        }
        Text(
            stringResource(R.string.provider_info_source),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun InfoBlock(
    title: String,
    body: String,
) {
    Column {
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        Text(body, style = MaterialTheme.typography.bodyMedium)
    }
}
