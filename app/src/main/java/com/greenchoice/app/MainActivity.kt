package com.greenchoice.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.greenchoice.app.ui.MainApp
import com.greenchoice.app.ui.theme.GreenChoiceTheme
import com.greenchoice.app.util.OverlayPermissionHelper

class MainActivity : ComponentActivity() {

    // Tracks overlay permission so HomeScreen / SettingsScreen recompose on return from system settings
    var overlayPermissionGranted by mutableStateOf(false)
        private set

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        overlayPermissionGranted = OverlayPermissionHelper.hasOverlayPermission(this)

        setContent {
            GreenChoiceTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MainApp()
                }
            }
        }
    }

    // Refresh overlay status every time the user returns from system settings
    override fun onResume() {
        super.onResume()
        overlayPermissionGranted = OverlayPermissionHelper.hasOverlayPermission(this)
    }
}
