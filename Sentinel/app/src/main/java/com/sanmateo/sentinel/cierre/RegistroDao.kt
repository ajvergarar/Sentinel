package com.sanmateo.sentinel.cierre

import android.content.Context
import android.util.Log
import android.util.Xml
import org.json.JSONArray
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream

const val TAG_CIERRE = "CIERRE_U3"

/**
 * PATRÓN DAO (Data Access Object).
 * La interfaz de usuario solo conoce este contrato: no sabe si los registros vienen de JSON, de XML,
 * de una base de datos Room o de un servicio web. Cambiar la fuente solo cambia la implementación.
 */
interface RegistroDao {
    fun obtenerDesdeJson(): List<RegistroDominio>
    fun obtenerDesdeXml(): List<RegistroDominio>

    /** Métrica de la última lectura realizada (bytes del archivo y milisegundos). */
    val ultimaMedicion: Medicion?
}

/** Implementación que lee los archivos de app/src/main/assets/. */
class AssetsRegistroDao(context: Context) : RegistroDao {

    private val assets = context.applicationContext.assets

    @Volatile
    override var ultimaMedicion: Medicion? = null
        private set

    override fun obtenerDesdeJson(): List<RegistroDominio> {
        val inicio = System.nanoTime()
        val bytes = leerAsset(ARCHIVO_JSON)
        val arreglo = JSONArray(String(bytes, Charsets.UTF_8))
        val todos = List(arreglo.length()) { i ->
            val o = arreglo.getJSONObject(i)
            RegistroDominio(
                id = o.getInt("id"),
                nombre = o.getString("nombre"),
                severidad = o.getString("severidad"),
                estado = o.getString("estado"),
                fecha = o.getString("fecha"),
                riesgo = o.getInt("riesgo")
            )
        }
        return manipular(todos).also { registrar(ARCHIVO_JSON, bytes.size, inicio, todos.size, it.size) }
    }

    override fun obtenerDesdeXml(): List<RegistroDominio> {
        val inicio = System.nanoTime()
        val bytes = leerAsset(ARCHIVO_XML)
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")

        val todos = mutableListOf<RegistroDominio>()
        var campos: MutableMap<String, String>? = null
        var evento = parser.eventType
        while (evento != XmlPullParser.END_DOCUMENT) {
            if (evento == XmlPullParser.START_TAG) {
                if (parser.name == "registro") {
                    campos = mutableMapOf()
                } else if (campos != null) {
                    campos[parser.name] = parser.nextText()
                }
            } else if (evento == XmlPullParser.END_TAG && parser.name == "registro") {
                campos?.let { todos.add(construir(it)) }
                campos = null
            }
            evento = parser.next()
        }
        return manipular(todos).also { registrar(ARCHIVO_XML, bytes.size, inicio, todos.size, it.size) }
    }

    private fun construir(c: Map<String, String>) = RegistroDominio(
        id = c.getValue("id").toInt(),
        nombre = c.getValue("nombre"),
        severidad = c.getValue("severidad"),
        estado = c.getValue("estado"),
        fecha = c.getValue("fecha"),
        riesgo = c.getValue("riesgo").toInt()
    )

    /** Manipulación de datos: filtro por criterio de negocio (solo abiertos) y orden alfabético por nombre. */
    private fun manipular(registros: List<RegistroDominio>): List<RegistroDominio> =
        registros
            .filter { it.estado == "ABIERTO" }
            .sortedBy { it.nombre }

    private fun leerAsset(nombre: String): ByteArray =
        assets.open(nombre).use { it.readBytes() }

    private fun registrar(archivo: String, bytes: Int, inicioNs: Long, leidos: Int, mostrados: Int) {
        val ms = (System.nanoTime() - inicioNs) / 1_000_000.0
        ultimaMedicion = Medicion(archivo, bytes, ms, leidos, mostrados)
        Log.i(
            TAG_CIERRE,
            "archivo=$archivo bytes=$bytes tiempo=${"%.2f".format(ms)} ms registros=$leidos filtrados(ABIERTO)=$mostrados"
        )
    }

    private companion object {
        const val ARCHIVO_JSON = "datos_app.json"
        const val ARCHIVO_XML = "datos_app.xml"
    }
}
