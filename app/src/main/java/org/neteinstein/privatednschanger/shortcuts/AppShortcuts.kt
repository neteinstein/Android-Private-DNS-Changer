package org.neteinstein.privatednschanger.shortcuts

import android.content.Context
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import org.neteinstein.privatednschanger.R
import org.neteinstein.privatednschanger.automation.DnsCommand
import org.neteinstein.privatednschanger.data.DnsPreset
import org.neteinstein.privatednschanger.pause.PauseController

/** What the launcher shows when you long-press the app icon. */
data class ShortcutSpec(
    val id: String,
    val action: String,
    val host: String? = null,
    val label: String? = null,
)

/**
 * "Turn off", "Pause", then up to two providers: your favourites, or the widget's provider when
 * you have none.
 */
fun shortcutSpecs(
    favorites: List<DnsPreset>,
    toggle: DnsPreset,
    max: Int = 4,
): List<ShortcutSpec> {
    val providers = favorites.ifEmpty { listOf(toggle) }.take((max - 2).coerceAtLeast(0))
    return listOf(
        ShortcutSpec("off", DnsCommand.ACTION_TURN_OFF),
        ShortcutSpec("pause", DnsCommand.ACTION_PAUSE),
    ) + providers.map { ShortcutSpec("use:${it.host}", DnsCommand.ACTION_TURN_ON, it.host, it.name) }
}

object AppShortcuts {
    fun update(
        context: Context,
        specs: List<ShortcutSpec>,
        token: String,
    ) {
        val max = ShortcutManagerCompat.getMaxShortcutCountPerActivity(context).coerceAtLeast(1)
        val shortcuts = specs.take(max).map { build(context, it, token) }
        runCatching { ShortcutManagerCompat.setDynamicShortcuts(context, shortcuts) }
    }

    private fun build(
        context: Context,
        spec: ShortcutSpec,
        token: String,
    ): ShortcutInfoCompat {
        val intent =
            Intent(context, ShortcutActivity::class.java)
                .setAction(spec.action)
                .putExtra(DnsCommand.EXTRA_TOKEN, token)
                .apply { spec.host?.let { putExtra(DnsCommand.EXTRA_HOST, it) } }
        val (short, long, icon) =
            when (spec.action) {
                DnsCommand.ACTION_TURN_OFF -> {
                    Triple(
                        context.getString(R.string.shortcut_off_short),
                        context.getString(R.string.shortcut_off_long),
                        R.drawable.ic_shortcut_dns_off,
                    )
                }

                DnsCommand.ACTION_PAUSE -> {
                    Triple(
                        context.getString(R.string.shortcut_pause_short),
                        context.resources.getQuantityString(
                            R.plurals.shortcut_pause_long,
                            PauseController.DEFAULT_MINUTES,
                            PauseController.DEFAULT_MINUTES,
                        ),
                        R.drawable.ic_shortcut_pause,
                    )
                }

                else -> {
                    val name = spec.label ?: spec.host.orEmpty()
                    Triple(name, context.getString(R.string.shortcut_use_long, name), R.drawable.ic_shortcut_dns)
                }
            }
        return ShortcutInfoCompat
            .Builder(context, spec.id)
            .setShortLabel(short)
            .setLongLabel(long)
            .setIcon(IconCompat.createWithResource(context, icon))
            .setIntent(intent)
            .build()
    }
}
