package com.sanmateo.sentinel

import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import com.sanmateo.sentinel.data.PrefsManager
import com.sanmateo.sentinel.ui.SentinelRoot
import com.sanmateo.sentinel.ui.SentinelViewModel
import com.sanmateo.sentinel.ui.theme.SentinelTheme

/** Única Activity de la app: toda la interfaz son funciones @Composable que navegan con Navigation Compose. */
class MainActivity : ComponentActivity() {

    private val viewModel: SentinelViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        offerHomeShortcut()
        setContent {
            SentinelTheme {
                SentinelRoot(viewModel)
            }
        }
    }

    /** Una sola vez: pide al sistema agregar el ícono de Sentinel a la pantalla principal. */
    private fun offerHomeShortcut() {
        if (PrefsManager.shortcutAsked || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        PrefsManager.shortcutAsked = true
        try {
            val sm = getSystemService(ShortcutManager::class.java)
            if (sm != null && sm.isRequestPinShortcutSupported) {
                val shortcut = ShortcutInfo.Builder(this, "sentinel_home")
                    .setShortLabel(getString(R.string.shortcut_label))
                    .setIcon(Icon.createWithResource(this, R.mipmap.ic_launcher))
                    .setIntent(Intent(this, MainActivity::class.java).setAction(Intent.ACTION_MAIN))
                    .build()
                sm.requestPinShortcut(shortcut, null)
            }
        } catch (e: Exception) {
            // si el launcher no lo permite, el ícono sigue estando en el cajón de apps
        }
    }
}
