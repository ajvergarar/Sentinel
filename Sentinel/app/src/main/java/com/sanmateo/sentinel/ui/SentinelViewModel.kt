package com.sanmateo.sentinel.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sanmateo.sentinel.data.ApiClient
import com.sanmateo.sentinel.data.ApiException
import com.sanmateo.sentinel.data.EventObserver
import com.sanmateo.sentinel.data.EventRepository
import com.sanmateo.sentinel.data.PrefsManager
import com.sanmateo.sentinel.model.BlockedIp
import com.sanmateo.sentinel.model.NetworkEvent
import com.sanmateo.sentinel.model.ServerSettings
import com.sanmateo.sentinel.model.Stats
import com.sanmateo.sentinel.util.UrlUtils
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/**
 * ViewModel de Sentinel. Sobrevive a rotaciones de pantalla y guarda el estado que dibujan los @Composable.
 *
 * También es el OBSERVER del EventRepository: cuando el repositorio recibe datos nuevos del servidor,
 * este ViewModel actualiza sus StateFlow y Compose recompone solo las pantallas que los usan.
 */
class SentinelViewModel : ViewModel(), EventObserver {

    // ---- Estado que lee la UI (solo lectura desde fuera) ----
    private val _events = MutableStateFlow<List<NetworkEvent>>(emptyList())
    val events: StateFlow<List<NetworkEvent>> = _events.asStateFlow()

    private val _stats = MutableStateFlow(EventRepository.stats())
    val stats: StateFlow<Stats> = _stats.asStateFlow()

    private val _offline = MutableStateFlow(false)
    val offline: StateFlow<Boolean> = _offline.asStateFlow()

    private val _loginLoading = MutableStateFlow(false)
    val loginLoading: StateFlow<Boolean> = _loginLoading.asStateFlow()

    private val _loginError = MutableStateFlow<String?>(null)
    val loginError: StateFlow<String?> = _loginError.asStateFlow()

    private val _blocked = MutableStateFlow<List<BlockedIp>>(emptyList())
    val blocked: StateFlow<List<BlockedIp>> = _blocked.asStateFlow()

    // nullable: es null mientras los ajustes del servidor todavía no cargan
    private val _serverSettings = MutableStateFlow<ServerSettings?>(null)
    val serverSettings: StateFlow<ServerSettings?> = _serverSettings.asStateFlow()

    // Mensajes de una sola vez (Snackbar)
    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    init {
        EventRepository.addObserver(this)
    }

    override fun onCleared() {
        EventRepository.removeObserver(this)
    }

    // ---- Observer ----
    override fun onEventsChanged(events: List<NetworkEvent>) {
        _events.value = events
        _stats.value = EventRepository.stats()
    }

    fun message(text: String) {
        _messages.trySend(text)
    }

    // ---- Sesión ----
    fun login(server: String, user: String, password: String, onSuccess: () -> Unit) {
        if (user.isBlank() || password.isEmpty()) {
            _loginError.value = "Escribe tu usuario y contraseña."
            return
        }
        _loginError.value = null
        PrefsManager.serverUrl = UrlUtils.normalize(server)
        _loginLoading.value = true
        viewModelScope.launch {
            try {
                ApiClient.login(user.trim(), password)
                onSuccess()
            } catch (e: ApiException) {
                _loginError.value = e.message ?: "Ocurrió un error. Intenta de nuevo."
            } finally {
                _loginLoading.value = false
            }
        }
    }

    fun clearLoginError() {
        _loginError.value = null
    }

    fun logout() {
        PrefsManager.logout()
        EventRepository.clearLocal()
        _blocked.value = emptyList()
        _serverSettings.value = null
    }

    // ---- Consulta periódica (corrutina atada al ciclo de vida de la pantalla que la lanza) ----
    suspend fun pollLoop(onUnauthorized: () -> Unit) {
        var first = true
        while (true) {
            if (first || PrefsManager.monitoringEnabled) {
                try {
                    EventRepository.refresh()
                    _offline.value = false
                } catch (e: ApiException) {
                    if (e.code == 401) {
                        onUnauthorized()
                        return
                    }
                    _offline.value = true
                }
            }
            first = false
            delay(PrefsManager.intervalSeconds * 1000L)
        }
    }

    // ---- Acciones sobre eventos ----
    private fun runAction(okMessage: String? = null, call: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                call()
                EventRepository.refresh()
                okMessage?.let { message(it) }
            } catch (e: ApiException) {
                message(e.message ?: "Ocurrió un error. Intenta de nuevo.")
            }
        }
    }

    fun simulate() = runAction("Se agregaron 5 eventos de ejemplo") { ApiClient.simulate(5) }
    fun clearEvents() = runAction("Eventos borrados") { ApiClient.clearEvents() }
    fun resolve(id: Int) = runAction("Evento marcado como resuelto") { ApiClient.resolve(id) }

    // ---- IPs bloqueadas ----
    fun loadBlocked() {
        viewModelScope.launch {
            try {
                _blocked.value = ApiClient.blockedIps()
            } catch (e: ApiException) {
                message(e.message ?: "Ocurrió un error. Intenta de nuevo.")
            }
        }
    }

    fun unblock(item: BlockedIp) {
        viewModelScope.launch {
            try {
                ApiClient.unblock(item.id)
                message("${item.ip} desbloqueada")
                _blocked.value = ApiClient.blockedIps()
            } catch (e: ApiException) {
                message(e.message ?: "Ocurrió un error. Intenta de nuevo.")
            }
        }
    }

    // ---- Ajustes del servidor ----
    fun loadServerSettings() {
        viewModelScope.launch {
            try {
                _serverSettings.value = ApiClient.settings()
            } catch (e: ApiException) {
                message(e.message ?: "Ocurrió un error. Intenta de nuevo.")
            }
        }
    }

    /** Cambia el interruptor al instante; si el servidor lo rechaza, vuelve a leer el valor real. */
    fun updateServerSettings(autoResponse: Boolean? = null, simulator: Boolean? = null, firewall: Boolean? = null) {
        val current = _serverSettings.value ?: return
        _serverSettings.value = current.copy(
            autoResponse = autoResponse ?: current.autoResponse,
            simulator = simulator ?: current.simulator,
            firewall = firewall ?: current.firewall
        )
        viewModelScope.launch {
            try {
                ApiClient.updateSettings(autoResponse, simulator, firewall)
            } catch (e: ApiException) {
                message(e.message ?: "Ocurrió un error. Intenta de nuevo.")
                loadServerSettings()
            }
        }
    }
}
