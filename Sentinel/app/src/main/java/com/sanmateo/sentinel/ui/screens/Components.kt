package com.sanmateo.sentinel.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanmateo.sentinel.R
import com.sanmateo.sentinel.model.EventStatus
import com.sanmateo.sentinel.model.NetworkEvent
import com.sanmateo.sentinel.model.Severity
import com.sanmateo.sentinel.ui.theme.CardStroke
import com.sanmateo.sentinel.ui.theme.TextSecondary
import com.sanmateo.sentinel.ui.theme.color
import com.sanmateo.sentinel.util.TimeUtils

/** Tarjeta blanca con borde fino; la usan todas las pantallas. */
@Composable
fun SentinelCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, CardStroke)
    ) {
        content()
    }
}

/** Etiqueta de color con la severidad (Crítico, Alto, Medio, Bajo). */
@Composable
fun SeverityChip(severity: Severity) {
    Surface(shape = RoundedCornerShape(14.dp), color = severity.color()) {
        Text(
            text = severity.label,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun statusText(event: NetworkEvent): String = when {
    event.status == EventStatus.OPEN -> stringResource(R.string.status_open)
    event.autoResolved -> stringResource(R.string.status_resolved_auto)
    else -> stringResource(R.string.status_resolved)
}

/**
 * Fila de la lista de eventos. Equivale al patrón ADAPTER del enfoque con XML:
 * convierte un NetworkEvent (dato) en un elemento visual.
 */
@Composable
fun EventCard(event: NetworkEvent, onClick: () -> Unit) {
    SentinelCard(Modifier.clickable(onClick = onClick)) {
        Row(Modifier.height(IntrinsicSize.Min)) {
            Box(
                Modifier
                    .width(6.dp)
                    .fillMaxHeight()
                    .background(event.severity.color())
            )
            Column(Modifier.weight(1f).padding(12.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = event.type.title,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    SeverityChip(event.severity)
                }
                Text(
                    text = stringResource(R.string.ip_flow, event.sourceIp, event.destIp),
                    color = TextSecondary,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(top = 2.dp)
                )
                Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(TimeUtils.clock(event.detectedAt), color = TextSecondary, fontSize = 12.sp)
                    Text(
                        statusText(event),
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
