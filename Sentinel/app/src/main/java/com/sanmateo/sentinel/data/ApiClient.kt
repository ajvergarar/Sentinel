package com.sanmateo.sentinel.data

import com.sanmateo.sentinel.model.BlockedIp
import com.sanmateo.sentinel.model.EventFactory
import com.sanmateo.sentinel.model.NetworkEvent
import com.sanmateo.sentinel.model.ServerSettings
import com.sanmateo.sentinel.model.Stats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Error de la API. code = 0 significa que no se pudo conectar con el servidor. */
class ApiException(message: String, val code: Int) : Exception(message)

/**
 * PATRÓN SINGLETON: un único cliente HTTP hacia el servidor Flask de Sentinel.
 * Las llamadas se hacen en Dispatchers.IO (corrutinas) para no bloquear la pantalla.
 */
object ApiClient {

    private suspend fun request(
        method: String,
        path: String,
        body: JSONObject? = null,
        auth: Boolean = true
    ): String = withContext(Dispatchers.IO) {
        val conn = try {
            URL(PrefsManager.serverUrl.trimEnd('/') + path).openConnection() as HttpURLConnection
        } catch (e: IOException) {
            throw ApiException("Dirección del servidor inválida", 0)
        }
        try {
            conn.requestMethod = method
            conn.connectTimeout = 5000
            conn.readTimeout = 8000
            conn.setRequestProperty("Accept", "application/json")
            if (auth) PrefsManager.token?.let { conn.setRequestProperty("Authorization", "Bearer $it") }
            if (body != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
            if (code !in 200..299) {
                val message = runCatching { JSONObject(text).getString("error") }.getOrDefault("Error $code")
                throw ApiException(message, code)
            }
            text
        } catch (e: IOException) {
            throw ApiException("No se pudo conectar con el servidor", 0)
        } finally {
            conn.disconnect()
        }
    }

    suspend fun login(username: String, password: String) {
        val body = JSONObject().put("username", username).put("password", password)
        val o = JSONObject(request("POST", "/api/login", body, auth = false))
        PrefsManager.saveSession(
            token = o.getString("token"),
            username = o.getString("username"),
            fullName = o.optString("full_name", ""),
            role = o.getString("role")
        )
    }

    suspend fun events(): List<NetworkEvent> =
        EventFactory.events(JSONArray(request("GET", "/api/events?limit=100")))

    suspend fun stats(): Stats = EventFactory.stats(JSONObject(request("GET", "/api/stats")))

    suspend fun resolve(eventId: Int) {
        request("POST", "/api/events/$eventId/resolve", JSONObject())
    }

    suspend fun simulate(count: Int) {
        request("POST", "/api/simulate", JSONObject().put("count", count))
    }

    suspend fun clearEvents() {
        request("DELETE", "/api/events")
    }

    suspend fun blockedIps(): List<BlockedIp> =
        EventFactory.blockedIps(JSONArray(request("GET", "/api/blocked")))

    suspend fun unblock(id: Int) {
        request("DELETE", "/api/blocked/$id")
    }

    suspend fun settings(): ServerSettings =
        EventFactory.settings(JSONObject(request("GET", "/api/settings")))

    suspend fun updateSettings(autoResponse: Boolean? = null, simulator: Boolean? = null, firewall: Boolean? = null) {
        val body = JSONObject()
        autoResponse?.let { body.put("auto_response", it) }
        simulator?.let { body.put("simulator", it) }
        firewall?.let { body.put("firewall", it) }
        request("PUT", "/api/settings", body)
    }
}
