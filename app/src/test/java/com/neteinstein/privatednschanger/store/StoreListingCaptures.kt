package com.neteinstein.privatednschanger.store

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.compose
import androidx.glance.appwidget.provideContent
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.neteinstein.privatednschanger.R
import com.neteinstein.privatednschanger.data.PrivateDnsMode
import com.neteinstein.privatednschanger.data.PrivateDnsState
import com.neteinstein.privatednschanger.ui.MainActions
import com.neteinstein.privatednschanger.ui.MainContent
import com.neteinstein.privatednschanger.ui.MainUiState
import com.neteinstein.privatednschanger.ui.theme.PrivateDnsTheme
import com.neteinstein.privatednschanger.widget.WidgetContent
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Renders the raw material for the Play listing into store-listing/source/ (git-ignored): the real app
 * screens, the real Glance widget and the launcher icon. store-listing/scripts/compose_graphics.py frames
 * them into the files the Play Console takes. Only runs with STORE_LISTING=1, so CI skips it:
 *
 *     STORE_LISTING=1 ./gradlew :app:testDebugUnitTest --tests "*StoreListingCaptures*" --rerun
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w412dp-h824dp-xxhdpi")
class StoreListingCaptures {
    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    // Tests run with the module as working directory.
    private val source = File("../store-listing/source")

    private val command = "adb shell pm grant com.neteinstein.privatednschanger android.permission.WRITE_SECURE_SETTINGS"

    @Before
    fun onlyOnRequest() {
        assumeTrue("Set STORE_LISTING=1 to render the Play listing graphics", System.getenv("STORE_LISTING") == "1")
        source.mkdirs()
    }

    private fun screen(
        name: String,
        state: MainUiState,
        dark: Boolean = false,
    ) {
        composeRule.setContent {
            PrivateDnsTheme(darkTheme = dark, dynamicColor = false) {
                MainContent(state = state, actions = MainActions(), canAddTile = true)
            }
        }
        save(name, composeRule.onRoot().captureToImage().asAndroidBitmap())
    }

    @Test
    fun on() =
        screen(
            "01_on",
            MainUiState(
                hasPermission = true,
                grantCommand = command,
                dns = PrivateDnsState(PrivateDnsMode.HOSTNAME, "dns.quad9.net"),
                toggleHost = "dns.quad9.net",
            ),
        )

    @Test
    fun offDark() =
        screen(
            "03_off_dark",
            MainUiState(
                hasPermission = true,
                grantCommand = command,
                dns = PrivateDnsState(PrivateDnsMode.OFF, "dns.quad9.net"),
                toggleHost = "one.one.one.one",
            ),
            dark = true,
        )

    @Test
    fun setup() =
        screen(
            "04_setup",
            MainUiState(
                hasPermission = false,
                grantCommand = command,
                dns = PrivateDnsState(PrivateDnsMode.AUTOMATIC, null),
            ),
        )

    /** The widget in both states and both sizes, drawn the way a launcher lays it out. */
    @Test
    fun widgets() {
        val wide = DpSize(176.dp, 72.dp)
        val small = DpSize(72.dp, 72.dp)
        save("widget_on_wide", renderWidget(wide) { WidgetContent(hasPermission = true, on = true, host = "dns.quad9.net") })
        save("widget_off_wide", renderWidget(wide) { WidgetContent(hasPermission = true, on = false, host = null) })
        save("widget_on_small", renderWidget(small) { WidgetContent(hasPermission = true, on = true, host = "dns.quad9.net") })
        save("widget_off_small", renderWidget(small) { WidgetContent(hasPermission = true, on = false, host = null) })
    }

    /** The launcher icon's two layers, full bleed; Play applies its own mask. */
    @Test
    fun icon() {
        val size = 512
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(ContextCompat.getColor(context, R.color.ic_launcher_background))
        ContextCompat.getDrawable(context, R.drawable.ic_launcher_foreground)!!.apply {
            setBounds(0, 0, size, size)
            draw(canvas)
        }
        save("icon", bitmap)
    }

    private fun save(
        name: String,
        bitmap: Bitmap,
    ) = File(source, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }

    private fun renderWidget(
        size: DpSize,
        content: @Composable () -> Unit,
    ): Bitmap {
        val views = runBlocking { ContentWidget(content).compose(context, size = size) }
        val density = context.resources.displayMetrics.density
        val width = (size.width.value * density).toInt()
        val height = (size.height.value * density).toInt()
        val view = views.apply(context, FrameLayout(context))
        view.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY),
        )
        view.layout(0, 0, width, height)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        return bitmap
    }

    private class ContentWidget(
        private val content: @Composable () -> Unit,
    ) : GlanceAppWidget() {
        override suspend fun provideGlance(
            context: Context,
            id: GlanceId,
        ) = provideContent { content() }
    }
}
