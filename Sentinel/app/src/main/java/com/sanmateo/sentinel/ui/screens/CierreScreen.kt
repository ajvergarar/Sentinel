package com.sanmateo.sentinel.ui.screens

import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanmateo.sentinel.cierre.AssetsRegistroDao
import com.sanmateo.sentinel.cierre.Medicion
import com.sanmateo.sentinel.cierre.RegistroDao
import com.sanmateo.sentinel.cierre.RegistroDominio
import com.sanmateo.sentinel.cierre.TAG_CIERRE
import com.sanmateo.sentinel.ui.theme.Navy
import com.sanmateo.sentinel.ui.theme.Teal
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class FuenteDatos(val etiqueta: String) {
    JSON("Fuente JSON"),
    XML("Fuente XML")
}

private class Carga(val registros: List<RegistroDominio>, val mediciones: Map<FuenteDatos, Medicion>)

/**
 * Taller N.º 4 (cierre Unidad 3): la pantalla solo recibe List<RegistroDominio>
 * y no sabe si los datos vinieron de JSON o de XML. El DAO decide cómo leerlos.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CierreScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val dao: RegistroDao = remember { AssetsRegistroDao(context) }

    var fuente by remember { mutableStateOf(FuenteDatos.JSON) }
    var registros by remember { mutableStateOf<List<RegistroDominio>>(emptyList()) }
    var mediciones by remember { mutableStateOf<Map<FuenteDatos, Medicion>>(emptyMap()) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(fuente) {
        val previas = mediciones
        val resultado = runCatching {
            withContext(Dispatchers.IO) {
                val medidas = previas.toMutableMap()
                if (medidas.isEmpty()) {
                    // Primera carga: se miden los dos archivos para poder compararlos
                    dao.obtenerDesdeJson()
                    dao.ultimaMedicion?.let { medidas[FuenteDatos.JSON] = it }
                    dao.obtenerDesdeXml()
                    dao.ultimaMedicion?.let { medidas[FuenteDatos.XML] = it }
                }
                val lista = if (fuente == FuenteDatos.JSON) dao.obtenerDesdeJson() else dao.obtenerDesdeXml()
                dao.ultimaMedicion?.let { medidas[fuente] = it }
                Carga(lista, medidas)
            }
        }
        resultado
            .onSuccess {
                registros = it.registros
                mediciones = it.mediciones
                error = null
            }
            .onFailure {
                if (it is CancellationException) throw it
                Log.e(TAG_CIERRE, "Error leyendo la fuente ${fuente.name}: ${it.message}", it)
                registros = emptyList()
                error = "No se pudo leer la fuente ${fuente.name}: ${it.message}"
            }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Datos JSON / XML (DAO)") },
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
            Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Selector de fuente
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (f in FuenteDatos.values()) {
                    if (f == fuente) {
                        Button(
                            onClick = { fuente = f },
                            colors = ButtonDefaults.buttonColors(containerColor = Navy),
                            modifier = Modifier.weight(1f)
                        ) { Text(f.etiqueta) }
                    } else {
                        OutlinedButton(onClick = { fuente = f }, modifier = Modifier.weight(1f)) {
                            Text(f.etiqueta)
                        }
                    }
                }
            }

            // Métricas reales de ambas fuentes (las mismas que salen en Logcat con tag CIERRE_U3)
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Comparación de fuentes", fontWeight = FontWeight.Bold, color = Navy, fontSize = 14.sp)
                    for (f in FuenteDatos.values()) {
                        val m = mediciones[f]
                        Text(
                            if (m == null) "${f.name}: midiendo..."
                            else "${m.archivo}: ${m.bytes} bytes · ${"%.2f".format(m.ms)} ms",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            color = if (f == fuente) Teal else Color.DarkGray
                        )
                    }
                    mediciones[fuente]?.let {
                        Text(
                            "Mostrando ${it.mostrados} de ${it.leidos} registros (filtro: ABIERTO · orden: nombre A-Z)",
                            fontSize = 12.sp,
                            color = Color.DarkGray
                        )
                    }
                }
            }

            error?.let { Text(it, color = Color(0xFFD32F2F), fontSize = 13.sp) }

            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(registros, key = { it.id }) { r -> RegistroCard(r) }
            }
        }
    }
}

@Composable
private fun RegistroCard(r: RegistroDominio) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(r.nombre, fontWeight = FontWeight.Bold, color = Navy, modifier = Modifier.weight(1f))
                Text(r.severidad, fontWeight = FontWeight.Bold, color = colorSeveridad(r.severidad), fontSize = 13.sp)
            }
            Text("Estado: ${r.estado} · Fecha: ${r.fecha}", fontSize = 12.sp, color = Color.DarkGray)
            Text("Riesgo: ${r.riesgo}/100 · ID ${r.id}", fontSize = 12.sp, color = Color.DarkGray)
        }
    }
}

private fun colorSeveridad(s: String): Color = when (s) {
    "Crítico" -> Color(0xFFD32F2F)
    "Alto" -> Color(0xFFEF6C00)
    "Medio" -> Color(0xFFF9A825)
    else -> Color(0xFF2E7D32)
}
