package com.sanmateo.sentinel.ui.screens

import android.util.Log
import android.webkit.JavascriptInterface

/** Etiqueta de Logcat que pide el Taller N.º 3 (filtrar con tag:TALLER_WEB2). */
const val TALLER_WEB2 = "TALLER_WEB2"

/**
 * Puente JavaScript -> Kotlin. Se registra en el WebView con el nombre "AndroidBridge".
 * Solo los métodos con @JavascriptInterface son visibles desde JS, y se usa únicamente con
 * contenido local confiable (assets). Todo lo que llega de la web se trata como dato NO confiable:
 * se limita su longitud y nunca se ejecuta.
 */
class WebAppBridge(
    private val onSeleccion: (String) -> Unit
) {
    private fun limpiar(texto: String?): String = (texto ?: "").take(200)

    /** Eventos sueltos de la página: búsqueda, favorito marcado/desmarcado, cambio de tema, etc. */
    @JavascriptInterface
    fun registrarEvento(tipo: String?, valor: String?) {
        Log.i(TALLER_WEB2, "JS->Kotlin evento=${limpiar(tipo)} valor=${limpiar(valor)}")
    }

    /** Estado de la página al cargar (métricas y contenido de localStorage). */
    @JavascriptInterface
    fun registrarEstado(resumen: String?) {
        Log.i(TALLER_WEB2, "Estado de la página: ${limpiar(resumen)}")
    }

    /** Botón "Sincronizar selección con la App": llega la lista de favoritos. */
    @JavascriptInterface
    fun notificarSeleccion(seleccion: String?) {
        val dato = limpiar(seleccion)
        Log.i(TALLER_WEB2, "JS->Kotlin notificarSeleccion = $dato")
        onSeleccion(dato) // se ejecuta en un hilo de JavaBridge, no en el principal
    }
}
