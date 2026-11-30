package com.sanmateo.sentinel.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.sanmateo.sentinel.R
import com.sanmateo.sentinel.data.PrefsManager
import com.sanmateo.sentinel.model.Stats
import com.sanmateo.sentinel.ui.SentinelViewModel
import com.sanmateo.sentinel.ui.theme.Navy
import com.sanmateo.sentinel.ui.theme.SevCritical
import com.sanmateo.sentinel.ui.theme.Teal
import com.sanmateo.sentinel.ui.theme.TextSecondary
import com.sanmateo.sentinel.util.TimeUtils

/** Pantalla principal: métricas reales (MTTD / MTTR) y lista de eventos clasificados por el servidor. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventsScreen(
    vm: SentinelViewModel,
    snackbar: SnackbarHostState,
    onOpenEvent: (Int) -> Unit,
    onBlocked: () -> Unit,
    onSettings: () -> Unit,
    onLogout: () -> Unit,
    onSessionExpired: () -> Unit
) {
    val events by vm.events.collectAsState()
    val stats by vm.stats.collectAsState()
    val offline by vm.offline.collectAsState()

    var menuOpen by rememberSaveable { mutableStateOf(false) }
    var confirmClear by rememberSaveable { mutableStateOf(false) }
    val listState = rememberLazyListState()

    // Consulta al servidor cada N segundos mientras la pantalla está visible (STARTED).
    // Al salir de la pantalla la corrutina se cancela sola.
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            vm.pollLoop(onUnauthorized = onSessionExpired)
        }
    }

    // Si llega un evento nuevo y estás arriba de la lista, sube para mostrarlo
    LaunchedEffect(events.firstOrNull()?.id) {
        if (listState.firstVisibleItemIndex <= 1 && events.isNotEmpty()) listState.animateScrollToItem(0)
    }

    val isAdmin = PrefsManager.isAdmin
    val role = stringResource(if (isAdmin) R.string.role_admin else R.string.role_analyst)
    val who = PrefsManager.fullName.ifEmpty { PrefsManager.username }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(stringResource(R.string.app_name), fontWeight = FontWeight.Bold)
                        Text("$who · $role", fontSize = 12.sp)
                    }
                },
                navigationIcon = {
                    Image(
                        painter = painterResource(R.drawable.ic_logo_toolbar),
                        contentDescription = null,
                        modifier = Modifier.padding(start = 12.dp, end = 4.dp).size(34.dp)
                    )
                },
                actions = {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = null)
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        if (isAdmin) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.menu_simulate)) },
                                onClick = { menuOpen = false; vm.simulate() }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.menu_blocked)) },
                            onClick = { menuOpen = false; onBlocked() }
                        )
                        if (isAdmin) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.menu_clear)) },
                                onClick = { menuOpen = false; confirmClear = true }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.menu_settings)) },
                            onClick = { menuOpen = false; onSettings() }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.menu_logout)) },
                            onClick = { menuOpen = false; onLogout() }
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Navy,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White,
                    actionIconContentColor = Color.White
                )
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            StatsRow(stats)

            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(stringResource(R.string.events_title), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(
                    text = stringResource(
                        when {
                            offline -> R.string.offline
                            PrefsManager.monitoringEnabled -> R.string.monitoring_on
                            else -> R.string.monitoring_off
                        }
                    ),
                    color = if (offline) SevCritical else TextSecondary,
                    fontSize = 12.sp
                )
            }

            if (events.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text(
                        stringResource(R.string.empty_events),
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(events, key = { it.id }) { event ->
                        EventCard(event) { onOpenEvent(event.id) }
                    }
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(R.string.clear_title)) },
            text = { Text(stringResource(R.string.clear_message)) },
            confirmButton = {
                TextButton(onClick = { confirmClear = false; vm.clearEvents() }) {
                    Text(stringResource(R.string.yes))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}

@Composable
private fun StatsRow(stats: Stats) {
    Row(
        Modifier.fillMaxWidth().padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        StatBox(stats.open.toString(), stringResource(R.string.stat_open), SevCritical)
        StatBox(TimeUtils.seconds(stats.mttdSeconds), stringResource(R.string.stat_mttd), Navy)
        StatBox(TimeUtils.seconds(stats.mttrSeconds), stringResource(R.string.stat_mttr), Teal)
    }
}

@Composable
private fun RowScope.StatBox(value: String, label: String, color: Color) {
    SentinelCard(Modifier.weight(1f)) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, color = color, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(label, color = TextSecondary, fontSize = 12.sp)
        }
    }
}
