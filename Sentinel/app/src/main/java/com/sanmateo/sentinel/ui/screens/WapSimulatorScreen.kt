package com.sanmateo.sentinel.ui.screens

import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanmateo.sentinel.R
import com.sanmateo.sentinel.data.TALLER_TAG
import com.sanmateo.sentinel.data.WmlParser
import com.sanmateo.sentinel.ui.theme.Navy
import com.sanmateo.sentinel.ui.theme.Teal
import com.sanmateo.sentinel.ui.theme.TextSecondary

/**
 * Modo Bajo Ancho de Banda (Simulador WAP).
 * Lee el Deck WML de assets con XmlPullParser y muestra una Card a la vez dentro de una "pantalla" compacta.
 * Cambiar de tarjeta solo usa el nextCardId leído del Deck: no hay peticiones de red.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WapSimulatorScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    // El Deck se lee una sola vez; después todo ocurre en memoria
    val deck = remember { WmlParser.loadDeck(context) }
    var currentId by rememberSaveable { mutableStateOf("") }
    var syntaxResult by rememberSaveable { mutableStateOf("") }

    val cards = deck?.cards.orEmpty()
    val current = cards.firstOrNull { it.id == currentId } ?: cards.firstOrNull()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.wap_title)) },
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
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (current == null) {
                Text(stringResource(R.string.wap_error_deck), color = MaterialTheme.colorScheme.error)
            } else {
                // "Pantalla" de teléfono compacta que muestra una Card
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(3.dp, Navy),
                    color = Color(0xFFE8F5E9),
                    modifier = Modifier.widthIn(max = 300.dp).fillMaxWidth()
                ) {
                    Column {
                        Box(Modifier.fillMaxWidth().background(Navy).padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Text(current.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                        Column(Modifier.padding(12.dp).heightIn(min = 140.dp)) {
                            Text(current.body, fontSize = 15.sp)
                        }
                        val next = current.nextCardId
                        if (next != null) {
                            Button(
                                onClick = {
                                    Log.d(TALLER_TAG, "Transición local: ${current.id} -> $next (sin red)")
                                    currentId = next
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Teal),
                                modifier = Modifier.fillMaxWidth().padding(12.dp)
                            ) { Text(current.action.ifEmpty { "Siguiente" }) }
                        }
                    }
                }

                Text(
                    stringResource(R.string.wap_card_counter, cards.indexOf(current) + 1, cards.size),
                    color = TextSecondary,
                    fontSize = 12.sp
                )

                // Mediciones de la auditoría de payload
                SentinelCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(R.string.wap_audit), color = TextSecondary, fontSize = 12.sp)
                        Text(stringResource(R.string.wap_deck_cards, cards.size))
                        Text("flujo_wap.wml: ${deck?.wmlBytes ?: 0} bytes")
                        Text("flujo_xhtml.xhtml: ${deck?.xhtmlBytes ?: 0} bytes")
                    }
                }
            }

            // Prueba de rigor sintáctico: parsea un WML con una etiqueta sin cerrar
            OutlinedButton(
                onClick = { syntaxResult = WmlParser.probarErrorDeSintaxis() },
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.wap_test_error)) }
            if (syntaxResult.isNotEmpty()) {
                Text(syntaxResult, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
            }
        }
    }
}
