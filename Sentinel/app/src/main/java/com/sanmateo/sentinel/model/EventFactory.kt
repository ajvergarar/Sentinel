package com.sanmateo.sentinel.model

import org.json.JSONArray
import org.json.JSONObject

/**
 * PATRÓN FACTORY.
 * Centraliza la creación de objetos del modelo a partir de las respuestas JSON del servidor.
 * Quien lo usa no sabe cómo viene el JSON: la fábrica decide cómo construir cada objeto.
 */
object EventFactory {

    fun event(o: JSONObject): NetworkEvent = NetworkEvent(
        id = o.getInt("id"),
        type = runCatching { EventType.valueOf(o.getString("type")) }.getOrDefault(EventType.UNKNOWN),
        severity = runCatching { Severity.valueOf(o.getString("severity")) }.getOrDefault(Severity.MEDIUM),
        sourceIp = o.getString("source_ip"),
        destIp = o.getString("dest_ip"),
        port = if (o.isNull("port")) null else o.getInt("port"),
        description = o.getString("description"),
        occurredAt = o.getLong("occurred_at"),
        detectedAt = o.getLong("detected_at"),
        status = if (o.getString("status") == "RESOLVED") EventStatus.RESOLVED else EventStatus.OPEN,
        resolvedAt = if (o.isNull("resolved_at")) null else o.getLong("resolved_at"),
        autoResolved = o.optBoolean("auto_resolved", false),
        resolvedBy = if (o.isNull("resolved_by")) null else o.getString("resolved_by")
    )

    fun events(array: JSONArray): List<NetworkEvent> =
        List(array.length()) { event(array.getJSONObject(it)) }

    fun stats(o: JSONObject) = Stats(
        total = o.getInt("total"),
        open = o.getInt("open"),
        mttdSeconds = if (o.isNull("mttd_seconds")) null else o.getDouble("mttd_seconds"),
        mttrSeconds = if (o.isNull("mttr_seconds")) null else o.getDouble("mttr_seconds"),
        blocked = o.getInt("blocked")
    )

    fun blockedIps(array: JSONArray): List<BlockedIp> = List(array.length()) {
        val o = array.getJSONObject(it)
        BlockedIp(o.getInt("id"), o.getString("ip"), o.getString("reason"), o.getLong("blocked_at"), o.optBoolean("enforced", false))
    }

    fun settings(o: JSONObject) = ServerSettings(o.getBoolean("auto_response"), o.getBoolean("simulator"), o.optBoolean("firewall", false))
}
