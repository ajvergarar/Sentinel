package com.sanmateo.sentinel.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.util.Log
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.sanmateo.sentinel.R
import com.sanmateo.sentinel.ui.theme.Navy
import com.sanmateo.sentinel.ui.theme.TextSecondary

/** Etiqueta de Logcat que pide la guía de laboratorio (filtrar con tag:LAB_WEBVIEW). */
private const val TAG = "LAB_WEBVIEW"

/** Recurso local (carpeta assets) y URL externa HTTPS que alternan en el portal. */
const val PORTAL_LOCAL_URL = "file:///android_asset/portal_movil.html"
const val PORTAL_EXTERNAL_URL = "https://owasp.org/www-project-top-ten/"
const val PORTAL_XHTML_URL = "file:///android_asset/flujo_xhtml.xhtml"

private fun urlFor(mode: Int) = when (mode) {
    1 -> PORTAL_EXTERNAL_URL
    2 -> PORTAL_XHTML_URL
    else -> PORTAL_LOCAL_URL
}

/**
 * Portal Integrado: un WebView incrustado en Compose con AndroidView.
 * AndroidView es el puente entre Compose y las vistas clásicas de Android (android.webkit.WebView).
 */
@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PortalScreen(onBack: () -> Unit) {
    // Estado: qué página se muestra (sobrevive a rotar), la referencia al WebView y si puede retroceder
    var mode by rememberSaveable { mutableIntStateOf(0) } // 0 = local, 1 = externa, 2 = XHTML-MP
    var webView by remember { mutableStateOf<WebView?>(null) }
    var canGoBack by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    val loadingText = stringResource(R.string.portal_status_loading)
    val okText = stringResource(R.string.portal_status_ok)
    val errorText = stringResource(R.string.portal_status_error)

    // Botón/gesto Atrás: primero retrocede en el historial web; si no hay historial, cierra la pantalla
    BackHandler(enabled = canGoBack) { webView?.goBack() }

    // Libera el WebView al salir de la pantalla
    DisposableEffect(Unit) {
        onDispose {
            webView?.destroy()
            webView = null
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.portal_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Navy,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                )
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            // Selector para alternar entre el recurso local y la URL externa
            Row(Modifier.fillMaxWidth().padding(8.dp)) {
                PortalTab(stringResource(R.string.portal_local), mode == 0, Modifier.weight(1f).padding(end = 2.dp)) {
                    mode = 0
                    webView?.loadUrl(urlFor(0))
                }
                PortalTab(stringResource(R.string.portal_external), mode == 1, Modifier.weight(1f).padding(horizontal = 2.dp)) {
                    mode = 1
                    webView?.loadUrl(urlFor(1))
                }
                PortalTab(stringResource(R.string.portal_xhtml), mode == 2, Modifier.weight(1f).padding(start = 2.dp)) {
                    mode = 2
                    webView?.loadUrl(urlFor(2))
                }
            }
            if (status.isNotEmpty()) {
                Text(
                    status,
                    color = if (status == errorText) MaterialTheme.colorScheme.error else TextSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                )
            }

            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { context ->
                    WebView(context).apply {
                        // Configuración del motor
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        Log.i(TAG, "User-Agent del WebView: ${settings.userAgentString}")

                        // Cliente propio: los enlaces se quedan dentro del WebView y se registra todo en Logcat
                        webViewClient = object : WebViewClient() {
                            private var startedAt = 0L

                            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                                startedAt = System.currentTimeMillis()
                                status = loadingText
                                Log.d(TAG, "onPageStarted -> $url")
                            }

                            override fun onPageFinished(view: WebView, url: String?) {
                                val ms = System.currentTimeMillis() - startedAt
                                if (status != errorText) status = okText
                                Log.i(TAG, "onPageFinished -> $url (${ms} ms)")
                            }

                            override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) {
                                canGoBack = view.canGoBack()
                            }

                            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                                Log.d(TAG, "shouldOverrideUrlLoading -> ${request.url}")
                                return false // false = el propio WebView carga el enlace
                            }

                            override fun onReceivedError(
                                view: WebView,
                                request: WebResourceRequest,
                                error: WebResourceError
                            ) {
                                if (request.isForMainFrame) status = errorText
                                Log.e(
                                    TAG,
                                    "onReceivedError -> ${request.url} codigo=${error.errorCode} " +
                                        "descripcion=${error.description} paginaPrincipal=${request.isForMainFrame}"
                                )
                            }
                        }
                        loadUrl(urlFor(mode))
                        webView = this
                    }
                }
            )
        }
    }
}

/** Botón del selector: relleno si es la página activa, con borde si no. */
@Composable
private fun PortalTab(text: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    if (selected) {
        Button(onClick = onClick, colors = ButtonDefaults.buttonColors(containerColor = Navy), modifier = modifier) {
            Text(text, maxLines = 1, fontSize = 12.sp)
        }
    } else {
        OutlinedButton(onClick = onClick, modifier = modifier) { Text(text, maxLines = 1, fontSize = 12.sp) }
    }
}
