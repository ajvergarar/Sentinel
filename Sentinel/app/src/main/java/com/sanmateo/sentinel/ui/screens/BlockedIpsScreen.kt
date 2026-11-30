package com.sanmateo.sentinel.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanmateo.sentinel.R
import com.sanmateo.sentinel.data.PrefsManager
import com.sanmateo.sentinel.model.BlockedIp
import com.sanmateo.sentinel.ui.SentinelViewModel
import com.sanmateo.sentinel.ui.theme.Navy
import com.sanmateo.sentinel.ui.theme.SevCritical
import com.sanmateo.sentinel.ui.theme.Teal
import com.sanmateo.sentinel.ui.theme.TextSecondary
import com.sanmateo.sentinel.util.TimeUtils

/** IPs que Sentinel bloqueó con la respuesta automática. El administrador puede desbloquearlas. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BlockedIpsScreen(vm: SentinelViewModel, snackbar: SnackbarHostState, onBack: () -> Unit) {
    val blocked by vm.blocked.collectAsState()
    var toUnblock by remember { mutableStateOf<BlockedIp?>(null) }
    val isAdmin = PrefsManager.isAdmin

    LaunchedEffect(Unit) { vm.loadBlocked() }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.blocked_title)) },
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
        if (blocked.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding).padding(32.dp), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.blocked_empty), color = TextSecondary, textAlign = TextAlign.Center)
            }
        } else {
            LazyColumn(
                Modifier.padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(blocked, key = { it.id }) { item ->
                    SentinelCard {
                        Row(
                            Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(item.ip, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                Text(
                                    stringResource(if (item.enforced) R.string.blocked_enforced else R.string.blocked_logged),
                                    color = if (item.enforced) SevCritical else Teal,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    "${item.reason} · ${TimeUtils.dateTime(item.blockedAt)}",
                                    color = TextSecondary,
                                    fontSize = 12.sp
                                )
                            }
                            if (isAdmin) {
                                TextButton(onClick = { toUnblock = item }) { Text("Desbloquear") }
                            }
                        }
                    }
                }
            }
        }
    }

    toUnblock?.let { item ->
        AlertDialog(
            onDismissRequest = { toUnblock = null },
            title = { Text(stringResource(R.string.unblock_title)) },
            text = { Text(stringResource(R.string.unblock_message, item.ip)) },
            confirmButton = {
                TextButton(onClick = { toUnblock = null; vm.unblock(item) }) { Text(stringResource(R.string.yes)) }
            },
            dismissButton = {
                TextButton(onClick = { toUnblock = null }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}
