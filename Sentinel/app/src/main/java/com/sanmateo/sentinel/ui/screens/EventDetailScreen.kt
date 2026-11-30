package com.sanmateo.sentinel.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanmateo.sentinel.R
import com.sanmateo.sentinel.model.EventStatus
import com.sanmateo.sentinel.model.NetworkEvent
import com.sanmateo.sentinel.ui.SentinelViewModel
import com.sanmateo.sentinel.ui.theme.Navy
import com.sanmateo.sentinel.ui.theme.TextSecondary
import com.sanmateo.sentinel.util.TimeUtils

/** Detalle de un evento. El id llega como argumento de navegación; el evento se busca en el estado del ViewModel. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventDetailScreen(
    eventId: Int,
    vm: SentinelViewModel,
    snackbar: SnackbarHostState,
    onBack: () -> Unit
) {
    val events by vm.events.collectAsState()
    val event = events.firstOrNull { it.id == eventId }

    // Si el evento ya no existe (por ejemplo el administrador limpió la lista), vuelve atrás
    LaunchedEffect(event == null) {
        if (event == null) onBack()
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.detail_title)) },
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
        if (event != null) {
            DetailContent(event, onResolve = { vm.resolve(event.id) }, modifier = Modifier.padding(padding))
        }
    }
}

@Composable
private fun DetailContent(event: NetworkEvent, onResolve: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SentinelCard {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(event.type.title, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    SeverityChip(event.severity)
                }
                Text(
                    text = when {
                        event.status == EventStatus.OPEN -> stringResource(R.string.status_open)
                        event.autoResolved -> stringResource(R.string.status_resolved_auto)
                        else -> stringResource(R.string.status_resolved_by, event.resolvedBy ?: "—")
                    },
                    fontWeight = FontWeight.SemiBold
                )
                Text(event.description, color = TextSecondary)
            }
        }

        SentinelCard {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DetailRow(stringResource(R.string.label_source), event.sourceIp)
                DetailRow(stringResource(R.string.label_dest), event.destIp)
                DetailRow(stringResource(R.string.label_port), event.port?.toString() ?: stringResource(R.string.not_available))
                DetailRow(stringResource(R.string.label_occurred), TimeUtils.clock(event.occurredAt))
                DetailRow(stringResource(R.string.label_detected), TimeUtils.clock(event.detectedAt))
                DetailRow(
                    stringResource(R.string.label_resolved),
                    event.resolvedAt?.let { TimeUtils.clock(it) } ?: stringResource(R.string.pending)
                )
                DetailRow(stringResource(R.string.label_mttd_event), TimeUtils.seconds(event.detectionSeconds))
                DetailRow(stringResource(R.string.label_mttr_event), TimeUtils.seconds(event.responseSeconds))
            }
        }

        Button(
            onClick = onResolve,
            enabled = event.status == EventStatus.OPEN,
            colors = ButtonDefaults.buttonColors(containerColor = Navy),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.btn_resolve))
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = TextSecondary, fontSize = 13.sp)
        Text(value, fontWeight = FontWeight.Medium, fontSize = 15.sp)
    }
}
