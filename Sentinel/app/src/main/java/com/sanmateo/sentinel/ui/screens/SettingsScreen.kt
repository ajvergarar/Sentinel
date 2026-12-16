package com.sanmateo.sentinel.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanmateo.sentinel.R
import com.sanmateo.sentinel.data.PrefsManager
import com.sanmateo.sentinel.ui.SentinelViewModel
import com.sanmateo.sentinel.ui.theme.Navy
import com.sanmateo.sentinel.ui.theme.TextSecondary
import com.sanmateo.sentinel.util.UrlUtils

/**
 * Ajustes. Los locales (monitoreo, frecuencia, servidor) se guardan con SharedPreferences (PrefsManager).
 * Los del servidor (respuesta automática, firewall, simulador) solo los cambia el administrador.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    vm: SentinelViewModel,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onLogout: () -> Unit,
    onOpenPortal: () -> Unit,
    onOpenWap: () -> Unit,
    onOpenWeb2: () -> Unit,
    onOpenCierre: () -> Unit
) {
    val isAdmin = PrefsManager.isAdmin
    val role = stringResource(if (isAdmin) R.string.role_admin else R.string.role_analyst)
    val serverSettings by vm.serverSettings.collectAsState()
    val serverSaved = stringResource(R.string.server_saved)
    val context = LocalContext.current
    val noBrowser = stringResource(R.string.no_browser)

    // Estado local de la pantalla, inicializado con lo guardado en SharedPreferences
    var monitoring by remember { mutableStateOf(PrefsManager.monitoringEnabled) }
    var interval by remember { mutableIntStateOf(PrefsManager.intervalSeconds) }
    var server by remember { mutableStateOf(PrefsManager.serverUrl) }

    LaunchedEffect(Unit) { vm.loadServerSettings() }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Navy,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                )
            )
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Cuenta
            SentinelCard {
                Column(Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.account_label), color = TextSecondary, fontSize = 12.sp)
                    Text(
                        "${PrefsManager.fullName.ifEmpty { PrefsManager.username }} · $role",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                    OutlinedButton(onClick = onLogout, modifier = Modifier.padding(top = 8.dp)) {
                        Text(stringResource(R.string.menu_logout))
                    }
                }
            }

            // Servidor
            SentinelCard {
                Column(Modifier.padding(16.dp)) {
                    OutlinedTextField(
                        value = server,
                        onValueChange = { server = it },
                        label = { Text(stringResource(R.string.login_server_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            PrefsManager.serverUrl = UrlUtils.normalize(server)
                            server = PrefsManager.serverUrl
                            vm.message(serverSaved)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Navy),
                        modifier = Modifier.padding(top = 8.dp)
                    ) {
                        Text(stringResource(R.string.save))
                    }
                }
            }

            // Ayuda y portal web: navegador externo (Intent) o WebView embebido
            SentinelCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.help_section), color = TextSecondary, fontSize = 12.sp)
                    Button(
                        onClick = {
                            try {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse("https://owasp.org/www-project-top-ten/"))
                                )
                            } catch (e: ActivityNotFoundException) {
                                vm.message(noBrowser)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Navy),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(stringResource(R.string.open_external_browser)) }
                    OutlinedButton(onClick = onOpenPortal, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.open_portal))
                    }
                    OutlinedButton(onClick = onOpenWap, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.open_wap))
                    }
                    OutlinedButton(onClick = onOpenWeb2, modifier = Modifier.fillMaxWidth()) {
                        Text("Catálogo Web 2.0 (estilos + puente)")
                    }
                    OutlinedButton(onClick = onOpenCierre, modifier = Modifier.fillMaxWidth()) {
                        Text("Datos JSON / XML (DAO)")
                    }
                }
            }

            // Monitoreo en la app
            SentinelCard {
                Column(Modifier.padding(16.dp)) {
                    SwitchRow(stringResource(R.string.setting_monitoring), monitoring, true) {
                        monitoring = it
                        PrefsManager.monitoringEnabled = it
                    }
                    Text(
                        stringResource(R.string.setting_interval),
                        color = TextSecondary,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                    IntervalOption(stringResource(R.string.interval_2), 2, interval) {
                        interval = it; PrefsManager.intervalSeconds = it
                    }
                    IntervalOption(stringResource(R.string.interval_5), 5, interval) {
                        interval = it; PrefsManager.intervalSeconds = it
                    }
                    IntervalOption(stringResource(R.string.interval_10), 10, interval) {
                        interval = it; PrefsManager.intervalSeconds = it
                    }
                }
            }

            // Servidor: solo administrador
            SentinelCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.server_section), color = TextSecondary, fontSize = 12.sp)
                    val s = serverSettings
                    val enabled = isAdmin && s != null
                    SwitchRow(stringResource(R.string.setting_auto_response), s?.autoResponse ?: false, enabled) {
                        vm.updateServerSettings(autoResponse = it)
                    }
                    SwitchRow(stringResource(R.string.setting_firewall), s?.firewall ?: false, enabled) {
                        vm.updateServerSettings(firewall = it)
                    }
                    SwitchRow(stringResource(R.string.setting_simulator), s?.simulator ?: false, enabled) {
                        vm.updateServerSettings(simulator = it)
                    }
                    if (!isAdmin) {
                        Text(stringResource(R.string.admin_only), color = TextSecondary, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f).padding(end = 12.dp))
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}

@Composable
private fun IntervalOption(label: String, value: Int, selected: Int, onSelect: (Int) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(selected = selected == value, onClick = { onSelect(value) }, role = Role.RadioButton),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected == value, onClick = null)
        Text(label, modifier = Modifier.padding(start = 8.dp, top = 8.dp, bottom = 8.dp))
    }
}
