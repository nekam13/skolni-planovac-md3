package cz.skolnicek.app

import android.Manifest
import android.content.Context
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.luminance
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.skolnicek.app.data.prefs.LanguagePreference
import cz.skolnicek.app.notify.Notifications
import cz.skolnicek.app.ui.AppRoot
import cz.skolnicek.app.util.AppLocale
import cz.skolnicek.app.ui.MainViewModel
import cz.skolnicek.app.ui.theme.SkolnicekTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()
    private lateinit var permissionLauncher: ActivityResultLauncher<String>

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LanguagePreference.wrap(newBase))
        AppLocale.apply(newBase)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        permissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            viewModel.onNotificationPermission(granted)
        }
        viewModel.requestNotificationPermission = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                viewModel.onNotificationPermission(Notifications.hasPermission(this))
            }
        }
        setContent {
            val ui by viewModel.uiState.collectAsStateWithLifecycle()
            SkolnicekTheme(
                mode = ui.settings.themeMode,
                accent = ui.settings.accent,
                dynamicColor = ui.settings.dynamicColor,
            ) {
                val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
                SideEffect {
                    this@MainActivity.enableEdgeToEdge(
                        statusBarStyle = if (dark) {
                            SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                        } else {
                            SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                        },
                        navigationBarStyle = if (dark) {
                            SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                        } else {
                            SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                        },
                    )
                }
                AppRoot(viewModel)
            }
        }
    }
}
