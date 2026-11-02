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
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.neteinstein.privatednschanger.MainActivity
import org.neteinstein.privatednschanger.R
import org.neteinstein.privatednschanger.data.DnsPresetsRepository
import org.neteinstein.privatednschanger.data.PrivateDnsManager
import org.neteinstein.privatednschanger.data.PrivateDnsToggle

/** Home screen widget: one tap turns the pre-configured Private DNS on or off. */
class PrivateDnsWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(SMALL, WIDE))

    override suspend fun provideGlance(
        context: Context,
        id: GlanceId,
    ) {
        val deps = context.widgetDeps()
        val manager = deps.dnsManager()
        provideContent {
            // Live while the widget session is active; refreshed via updateAll() otherwise.
            val state by manager.observeState().collectAsState(manager.currentState())
            WidgetContent(
                hasPermission = manager.hasPermission(),
                on = deps.toggle().isOn(state),
                host = state.specifier,
            )
        }
    }

    override suspend fun providePreview(
        context: Context,
        widgetCategory: Int,
    ) {
        provideContent { WidgetContent(hasPermission = true, on = true, host = "dns.google") }
    }

    companion object {
        private val SMALL = DpSize(57.dp, 57.dp)
        private val WIDE = DpSize(130.dp, 57.dp)
    }
}

@Composable
internal fun WidgetContent(
    hasPermission: Boolean,
    on: Boolean,
    host: String?,
) {
    GlanceTheme {
        val colors = GlanceTheme.colors
        val bg = if (on && hasPermission) colors.primary else colors.secondaryContainer
        val fg = if (on && hasPermission) colors.onPrimary else colors.onSecondaryContainer
        val status =
            when {
                !hasPermission -> "Setup needed"
                on -> host ?: "On"
                else -> "Off"
            }
        val action =
            if (hasPermission) {
                actionRunCallback<ToggleDnsAction>()
            } else {
                actionStartActivity<MainActivity>()
            }
        val wide = LocalSize.current.width >= 110.dp

        Row(
            modifier =
                GlanceModifier
                    .fillMaxSize()
                    .cornerRadius(24.dp)
                    .background(bg)
                    .clickable(action)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalAlignment = if (wide) Alignment.Start else Alignment.CenterHorizontally,
        ) {
            Image(
                provider = ImageProvider(if (on) R.drawable.ic_dns else R.drawable.ic_dns_off),
                contentDescription = "Private DNS $status",
                colorFilter = ColorFilter.tint(fg),
                modifier = GlanceModifier.size(28.dp),
            )
            if (wide) {
                Spacer(GlanceModifier.width(10.dp))
                Column {
                    Text(
                        "Private DNS",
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
}

class ToggleDnsAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val result = context.widgetDeps().toggle().toggle()
        result.exceptionOrNull()?.let { error ->
            withContext(Dispatchers.Main) {
                Toast.makeText(context, error.message, Toast.LENGTH_LONG).show()
            }
        }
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
