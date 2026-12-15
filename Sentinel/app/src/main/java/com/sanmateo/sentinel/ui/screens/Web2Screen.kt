package com.sanmateo.sentinel.ui.screens

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.sanmateo.sentinel.ui.theme.Navy
import com.sanmateo.sentinel.ui.theme.Teal

const val WEB2_URL = "file:///android_asset/catalogo_web2.html"

/**
 * Taller N.º 3: módulo web estilizado (CSS3 responsive + Web 2.0) dentro de un WebView,
 * con puente JavaScript -> Kotlin y confirmación nativa en Compose.
 */
@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun Web2Screen(onBack: () -> Unit) {
    val context = LocalContext.current
    var webView by remember { mutableStateOf<WebView?>(null) }
    var canGoBack by remember { mutableStateOf(false) }
    var ultima by remember { mutableStateOf("Aún no se ha sincronizado ninguna selección.") }

    BackHandler(enabled = canGoBack) { webView?.goBack() }

    DisposableEffect(Unit) {
        onDispose {
            webView?.removeJavascriptInterface("AndroidBridge")
            webView?.destroy()
            webView = null
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Catálogo Web 2.0") },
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
            // Retroalimentación nativa (Compose): se actualiza cuando JavaScript invoca el puente
            Text(
                ultima,
                color = Teal,
                fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true // habilita localStorage

                        // Puente JS -> Kotlin: solo se usa con contenido local de assets/
                        addJavascriptInterface(
                            WebAppBridge { seleccion ->
                                // El callback llega en otro hilo: se vuelve al hilo principal
                                Handler(Looper.getMainLooper()).post {
                                    ultima = "Selección recibida de la web: $seleccion"
                                    Toast.makeText(context, "Sincronizado: $seleccion", Toast.LENGTH_LONG).show()
                                }
                            },
                            "AndroidBridge"
                        )

                        webViewClient = object : WebViewClient() {
                            override fun onPageFinished(view: WebView, url: String?) {
                                Log.i(TALLER_WEB2, "onPageFinished -> $url")
                            }

                            override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) {
                                canGoBack = view.canGoBack()
                            }

                            // Seguridad: el puente solo vive en contenido local; se bloquea cualquier otra URL
                            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                                val local = request.url.scheme == "file"
                                if (!local) Log.w(TALLER_WEB2, "URL bloqueada: ${request.url}")
                                return !local
                            }
                        }
                        loadUrl(WEB2_URL)
                        webView = this
                    }
                }
            )
        }
    }
}
