package org.neteinstein.privatednschanger

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dagger.hilt.android.AndroidEntryPoint
import org.neteinstein.privatednschanger.ui.MainScreen
import org.neteinstein.privatednschanger.ui.theme.PrivateDnsTheme

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            PrivateDnsTheme {
                MainScreen()
            }
        }
    }
}
