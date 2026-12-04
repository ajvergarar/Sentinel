package com.sanmateo.sentinel.data

import android.content.Context
import android.util.Log
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException
import java.io.ByteArrayInputStream
import java.io.InputStream

/** Etiqueta de Logcat del taller (filtrar con tag:TALLER_WAP). */
const val TALLER_TAG = "TALLER_WAP"

/** Una tarjeta (Card) del Deck WML: id, título, texto del cuerpo, texto del botón y tarjeta destino. */
data class WmlCard(
    val id: String,
    val title: String,
    val body: String,
    val action: String,
    val nextCardId: String?
)

/** Resultado de cargar el Deck: las tarjetas y el peso en bytes de los dos archivos. */
data class WmlDeck(val cards: List<WmlCard>, val wmlBytes: Int, val xhtmlBytes: Int)

/**
 * Micro-intérprete de WML. Recorre el documento con XmlPullParser (eventos START_TAG, TEXT y END_TAG)
 * y arma la lista de tarjetas. Si el XML está mal formado lanza XmlPullParserException.
 */
object WmlParser {

    fun parse(input: InputStream): List<WmlCard> {
        val parser = Xml.newPullParser()
        parser.setInput(input, "UTF-8")

        val cards = mutableListOf<WmlCard>()
        var inCard = false
        var inParagraph = false
        var id = ""
        var title = ""
        var action = ""
        var next: String? = null
        val body = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "card" -> {
                        inCard = true
                        id = parser.getAttributeValue(null, "id") ?: ""
                        title = parser.getAttributeValue(null, "title") ?: ""
                        action = ""
                        next = null
                        body.clear()
                    }
                    "p" -> if (inCard) inParagraph = true
                    "do" -> if (inCard) action = parser.getAttributeValue(null, "label") ?: "Siguiente"
                    "go" -> if (inCard) next = parser.getAttributeValue(null, "href")?.removePrefix("#")
                }
                XmlPullParser.TEXT -> if (inCard && inParagraph) {
                    val text = parser.text.trim()
                    if (text.isNotEmpty()) {
                        if (body.isNotEmpty()) body.append("\n")
                        body.append(text)
                    }
                }
                XmlPullParser.END_TAG -> when (parser.name) {
                    "p" -> inParagraph = false
                    "card" -> {
                        cards.add(WmlCard(id, title, body.toString(), action, next))
                        inCard = false
                    }
                }
            }
            event = parser.next()
        }
        return cards
    }

    /** Lee flujo_wap.wml y flujo_xhtml.xhtml desde assets, mide su peso en bytes y registra todo en Logcat. */
    fun loadDeck(context: Context): WmlDeck? {
        return try {
            val wml = context.assets.open("flujo_wap.wml").use { it.readBytes() }
            val xhtml = context.assets.open("flujo_xhtml.xhtml").use { it.readBytes() }
            val cards = parse(ByteArrayInputStream(wml))
            Log.i(TALLER_TAG, "Deck cargado: ${cards.size} tarjetas")
            Log.i(TALLER_TAG, "flujo_wap.wml = ${wml.size} bytes")
            Log.i(TALLER_TAG, "flujo_xhtml.xhtml = ${xhtml.size} bytes")
            WmlDeck(cards, wml.size, xhtml.size)
        } catch (e: XmlPullParserException) {
            Log.e(TALLER_TAG, "Error de sintaxis XML en el Deck: ${e.message}", e)
            null
        } catch (e: Exception) {
            Log.e(TALLER_TAG, "No se pudo leer el Deck: ${e.message}", e)
            null
        }
    }

    /** Copia temporal con una etiqueta sin cerrar (<br> en lugar de <br />) para la prueba de rigor sintáctico. */
    const val WML_MAL_FORMADO = """<?xml version="1.0" encoding="UTF-8"?>
<wml>
  <card id="card1" title="Prueba">
    <p>Linea uno<br>Linea dos</p>
  </card>
</wml>"""

    /** Intenta parsear el WML mal formado. Devuelve el mensaje de error del analizador y lo registra en Logcat. */
    fun probarErrorDeSintaxis(): String {
        return try {
            parse(ByteArrayInputStream(WML_MAL_FORMADO.toByteArray(Charsets.UTF_8)))
            "No hubo error (inesperado)"
        } catch (e: XmlPullParserException) {
            Log.e(TALLER_TAG, "Error de sintaxis XML capturado: ${e.message}", e)
            e.message ?: "XmlPullParserException"
        }
    }
}
