package com.sanmateo.sentinel.data

import com.sanmateo.sentinel.model.NetworkEvent
import com.sanmateo.sentinel.model.Stats

/**
 * PATRÓN SINGLETON (object de Kotlin) + sujeto del PATRÓN OBSERVER.
 * Guarda la última copia de los eventos y las métricas que entregó el servidor.
 * Las pantallas se suscriben y se redibujan solas cuando refresh() trae datos nuevos.
 * Todo se usa desde el hilo principal.
 */
object EventRepository {

    private var events: List<NetworkEvent> = emptyList()
    private var stats = Stats(0, 0, null, null, 0)
    private val observers = mutableListOf<EventObserver>()

    fun addObserver(observer: EventObserver) {
        if (!observers.contains(observer)) observers.add(observer)
        observer.onEventsChanged(events) // estado actual apenas se suscribe
    }

    fun removeObserver(observer: EventObserver) {
        observers.remove(observer)
    }

    /** Pide al servidor los eventos y las métricas (MTTD / MTTR reales) y avisa a los observers. */
    suspend fun refresh() {
        val newEvents = ApiClient.events()
        val newStats = ApiClient.stats()
        events = newEvents
        stats = newStats
        notifyObservers()
    }

    fun getById(id: Int): NetworkEvent? = events.firstOrNull { it.id == id }

    fun stats(): Stats = stats

    /** Al cerrar sesión se borra la copia local. */
    fun clearLocal() {
        events = emptyList()
        stats = Stats(0, 0, null, null, 0)
        notifyObservers()
    }

    private fun notifyObservers() {
        // copia de observers por si alguno se desuscribe mientras se notifica
        observers.toList().forEach { it.onEventsChanged(events) }
    }
}
