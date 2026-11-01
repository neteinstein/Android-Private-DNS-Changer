package com.neteinstein.privatednschanger

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.neteinstein.privatednschanger.ui.MainScreen
import com.neteinstein.privatednschanger.ui.theme.PrivateDnsTheme
import dagger.hilt.android.AndroidEntryPoint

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
