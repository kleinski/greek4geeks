package de.kleinski.greek4geeks

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.kleinski.greek4geeks.domain.model.AppSettings
import de.kleinski.greek4geeks.ui.Greek4GeeksRoot
import de.kleinski.greek4geeks.ui.theme.Greek4GeeksTheme

class MainActivity : ComponentActivity() {

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = (application as Greek4GeeksApp).container

        setContent {
            val windowSizeClass = calculateWindowSizeClass(this)
            val settings by container.settingsRepository.settings
                .collectAsStateWithLifecycle(initialValue = AppSettings())

            Greek4GeeksTheme(
                themeSource = settings.themeSource,
                darkModePreference = settings.darkMode
            ) {
                Greek4GeeksRoot(
                    container = container,
                    windowWidthSizeClass = windowSizeClass.widthSizeClass
                )
            }
        }
    }
}
