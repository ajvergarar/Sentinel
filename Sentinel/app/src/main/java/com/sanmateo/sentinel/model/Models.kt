package com.sanmateo.sentinel.model

import androidx.annotation.ColorRes
import com.sanmateo.sentinel.R

/** Nivel de severidad con el que Sentinel clasifica cada evento (los nombres coinciden con el servidor). */
enum class Severity(val label: String, @ColorRes val colorRes: Int, val weight: Int) {
    CRITICAL("Crítico", R.color.sev_critical, 4),
    HIGH("Alto", R.color.sev_high, 3),
    MEDIUM("Medio", R.color.sev_medium, 2),
    LOW("Bajo", R.color.sev_low, 1)
}

/** Tipos de evento de red que reconoce el clasificador del servidor. */
enum class EventType(val title: String) {
    PORT_SCAN("Escaneo de puertos"),
    BRUTE_FORCE("Fuerza bruta SSH"),
    MALWARE_C2("Comunicación con servidor C2"),
    DDOS("Posible DDoS"),
    DATA_EXFIL("Exfiltración de datos"),
    NORMAL("Tráfico normal"),
    UNKNOWN("Evento no reconocido")
}

enum class EventStatus { OPEN, RESOLVED }

/**
 * Evento de red clasificado por el servidor.
 * - port es nullable: hay eventos (ej. escaneo de puertos) que no apuntan a un puerto único.
 * - resolvedAt y resolvedBy son nullable hasta que el evento se cierra.
 * - Es inmutable (data class).
 */
data class NetworkEvent(
    val id: Int,
    val type: EventType,
    val severity: Severity,
    val sourceIp: String,
    val destIp: String,
    val port: Int?,
    val description: String,
    val occurredAt: Long,
    val detectedAt: Long,
    val status: EventStatus = EventStatus.OPEN,
    val resolvedAt: Long? = null,
    val autoResolved: Boolean = false,
    val resolvedBy: String? = null
) {
    /** Tiempo de detección de este evento, en segundos. */
    val detectionSeconds: Double
        get() = (detectedAt - occurredAt) / 1000.0

    /** Tiempo de respuesta en segundos; null si sigue abierto. */
    val responseSeconds: Double?
        get() = resolvedAt?.let { (it - detectedAt) / 1000.0 }
}

/** Métricas del SOC calculadas por el servidor. MTTD y MTTR son nullable si aún no hay datos. */
data class Stats(
    val total: Int,
    val open: Int,
    val mttdSeconds: Double?,
    val mttrSeconds: Double?,
    val blocked: Int
)

/** IP que Sentinel bloqueó con la respuesta automática. enforced = además se bloqueó en el Firewall de Windows. */
data class BlockedIp(val id: Int, val ip: String, val reason: String, val blockedAt: Long, val enforced: Boolean)

/** Ajustes que viven en el servidor (solo el administrador puede cambiarlos). */
data class ServerSettings(val autoResponse: Boolean, val simulator: Boolean, val firewall: Boolean)
