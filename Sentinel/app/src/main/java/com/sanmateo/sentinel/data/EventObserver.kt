package com.sanmateo.sentinel.data

import com.sanmateo.sentinel.model.NetworkEvent

/**
 * PATRÓN OBSERVER.
 * Quien implemente esta interfaz se suscribe al repositorio y recibe la lista
 * actualizada cada vez que llega un evento nuevo o se resuelve uno.
 */
interface EventObserver {
    fun onEventsChanged(events: List<NetworkEvent>)
}
