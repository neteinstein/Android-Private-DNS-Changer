package org.neteinstein.privatednschanger.widget

import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.neteinstein.privatednschanger.MainActivity
import org.neteinstein.privatednschanger.R
import org.neteinstein.privatednschanger.automation.errorMessage
import org.neteinstein.privatednschanger.data.DnsPreset
import org.neteinstein.privatednschanger.data.DnsPresetsRepository
import org.neteinstein.privatednschanger.data.PrivateDnsManager
import org.neteinstein.privatednschanger.data.PrivateDnsToggle

/**
 * Home screen widget: one tap turns the pre-configured Private DNS on or off (or steps through
 * your favourites). At 2×2 and taller it also lists your favourite providers to pick directly.
 */
class PrivateDnsWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(SMALL, WIDE, LARGE))

    override suspend fun provideGlance(
        context: Context,
        id: GlanceId,
    ) {
        val deps = context.widgetDeps()
        val manager = deps.dnsManager()
        val presets = deps.presets()
        provideContent {
            // Live while the widget session is active; refreshed via updateAll() otherwise.
            val state by manager.observeState().collectAsState(manager.currentState())
            val favorites by presets.favoritesFlow.collectAsState(emptyList())
            val all by presets.presets.collectAsState(DnsPresetsRepository.BUILT_IN)
            WidgetContent(
                hasPermission = manager.hasPermission(),
                on = deps.toggle().isOn(state),
                host = state.specifier,
                hostName = all.firstOrNull { it.host == state.specifier }?.name,
                favorites = favorites,
            )
        }
    }

    override suspend fun providePreview(
        context: Context,
        widgetCategory: Int,
    ) {
        provideContent {
            WidgetContent(
                hasPermission = true,
                on = true,
                host = "dns.google",
                hostName = "Google",
                favorites = DnsPresetsRepository.BUILT_IN.take(3),
            )
        }
    }

    companion object {
        private val SMALL = DpSize(57.dp, 57.dp)
        private val WIDE = DpSize(130.dp, 57.dp)
        private val LARGE = DpSize(130.dp, 130.dp)
    }
}

@Composable
internal fun WidgetContent(
    hasPermission: Boolean,
    on: Boolean,
    host: String?,
    hostName: String? = null,
    favorites: List<DnsPreset> = emptyList(),
) {
    GlanceTheme {
        val size = LocalSize.current
        if (size.height >= 110.dp && size.width >= 110.dp) {
            LargeWidget(hasPermission, on, host, hostName, favorites)
        } else {
            ToggleRow(hasPermission, on, host, hostName, wide = size.width >= 110.dp, modifier = GlanceModifier.fillMaxSize())
        }
    }
}

@Composable
private fun ToggleRow(
    hasPermission: Boolean,
    on: Boolean,
    host: String?,
    hostName: String?,
    wide: Boolean,
    modifier: GlanceModifier = GlanceModifier,
) {
    val context = LocalContext.current
    val colors = GlanceTheme.colors
    val bg = if (on && hasPermission) colors.primary else colors.secondaryContainer
    val fg = if (on && hasPermission) colors.onPrimary else colors.onSecondaryContainer
    val status =
        when {
            !hasPermission -> context.getString(R.string.setup_needed)
            on -> hostName ?: host ?: context.getString(R.string.status_on)
            else -> context.getString(R.string.status_off)
        }
    val action =
        if (hasPermission) {
            actionRunCallback<ToggleDnsAction>()
        } else {
            actionStartActivity<MainActivity>()
        }

    Row(
        modifier =
            modifier
                .cornerRadius(24.dp)
                .background(bg)
                .clickable(action)
                .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = if (wide) Alignment.Start else Alignment.CenterHorizontally,
    ) {
        Image(
            provider = ImageProvider(if (on) R.drawable.ic_dns else R.drawable.ic_dns_off),
            contentDescription = context.getString(R.string.widget_content_description, status),
            colorFilter = ColorFilter.tint(fg),
            modifier = GlanceModifier.size(28.dp),
        )
        if (wide) {
            Spacer(GlanceModifier.width(10.dp))
            Column {
                Text(
                    context.getString(R.string.tile_label),
                    maxLines = 1,
                    style = TextStyle(color = fg, fontSize = 14.sp, fontWeight = FontWeight.Medium),
                )
                Text(
                    status,
                    maxLines = 1,
                    style = TextStyle(color = fg, fontSize = 12.sp),
                )
            }
        }
    }
}

@Composable
private fun LargeWidget(
    hasPermission: Boolean,
    on: Boolean,
    host: String?,
    hostName: String?,
    favorites: List<DnsPreset>,
) {
    val context = LocalContext.current
    val colors = GlanceTheme.colors
    Column(
        modifier =
            GlanceModifier
                .fillMaxSize()
                .cornerRadius(24.dp)
                .background(colors.widgetBackground)
                .padding(8.dp),
    ) {
        ToggleRow(hasPermission, on, host, hostName, wide = true, modifier = GlanceModifier.fillMaxWidth().height(56.dp))
        Spacer(GlanceModifier.height(6.dp))
        if (!hasPermission) return@Column
        if (favorites.isEmpty()) {
            Text(
                context.getString(R.string.widget_no_favorites),
                style = TextStyle(color = colors.onSurfaceVariant, fontSize = 12.sp),
                modifier = GlanceModifier.padding(horizontal = 8.dp),
            )
            return@Column
        }
        LazyColumn {
            items(favorites, itemId = { it.host.hashCode().toLong() }) { preset ->
                val selected = on && preset.host == host
                Row(
                    modifier =
                        GlanceModifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp)
                            .cornerRadius(16.dp)
                            .background(if (selected) colors.primaryContainer else colors.surfaceVariant)
                            .clickable(actionRunCallback<UseHostAction>(actionParametersOf(UseHostAction.HOST to preset.host)))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        preset.name,
                        maxLines = 1,
                        style =
                            TextStyle(
                                color = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                            ),
                    )
                }
            }
        }
    }
}

class ToggleDnsAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        context
            .widgetDeps()
            .toggle()
            .toggle()
            .toastOnFailure(context)
    }
}

/** A tap on a favourite in the 2×2 widget: switch straight to it. */
class UseHostAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val host = parameters[HOST] ?: return
        context
            .widgetDeps()
            .toggle()
            .apply(host)
            .toastOnFailure(context)
    }

    companion object {
        val HOST = ActionParameters.Key<String>("host")
    }
}

private suspend fun Result<Unit>.toastOnFailure(context: Context) {
    val error = exceptionOrNull() ?: return
    withContext(Dispatchers.Main) {
        Toast.makeText(context, errorMessage(context, error), Toast.LENGTH_LONG).show()
    }
}

class PrivateDnsWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PrivateDnsWidget()
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun dnsManager(): PrivateDnsManager

    fun toggle(): PrivateDnsToggle

    fun presets(): DnsPresetsRepository
}

private fun Context.widgetDeps(): WidgetEntryPoint = EntryPointAccessors.fromApplication(applicationContext, WidgetEntryPoint::class.java)

/** Publishes generated widget picker previews (Android 15+). Safe to call repeatedly. */
suspend fun publishWidgetPreviews(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return
    runCatching {
        androidx.glance.appwidget
            .GlanceAppWidgetManager(context)
            .setWidgetPreviews(PrivateDnsWidgetReceiver::class)
    }
}
