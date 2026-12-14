package com.empenos.app.ui.registro

import android.annotation.SuppressLint
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.empenos.app.domain.ModeloTac
import com.empenos.app.domain.resumenFichaTecnica
import com.empenos.app.ui.tema.Iconos
import com.empenos.app.ui.tema.Marca

private val Redondeo = RoundedCornerShape(5.dp)

/** Botón para ver la ficha del teléfono en imei.info; se activa con los 15 dígitos. */
@Composable
fun BotonImeiInfo(activo: Boolean, alTocar: () -> Unit) {
    Row(
        modifier = Modifier
            .clickable(enabled = activo, role = Role.Button, onClick = alTocar)
            .alpha(if (activo) 1f else 0.45f)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            Icon(Iconos.Buscar, contentDescription = null, tint = Marca.Azul, modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(
                "Ver en imei.info",
                color = Marca.Azul,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
            )
            Text(
                if (activo) "Saber qué teléfono es y llenar marca y modelo" else "Escribe los 15 dígitos del IMEI",
                color = Marca.Suave,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

/** Hoja con la ficha de imei.info. Cuando la app reconoce la marca y el modelo, ofrece usarlos. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HojaImeiInfo(imei: String, alUsar: (ModeloTac, List<Pair<String, String>>, ByteArray?) -> Unit, alCerrar: () -> Unit) {
    var imagenDatos by remember { mutableStateOf<ByteArray?>(null) }
    var encontrado by remember { mutableStateOf<ModeloTac?>(null) }
    var caracteristicas by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    ModalBottomSheet(
        onDismissRequest = alCerrar,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Marca.Blanco,
    ) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(0.92f).padding(horizontal = 16.dp)) {
            Text("IMEI $imei", color = Marca.GrisOscuro, style = MaterialTheme.typography.titleMedium)
            Text(
                "Si la página pide verificar que eres humano, hazlo y espera la ficha.",
                color = Marca.Suave,
                style = MaterialTheme.typography.bodySmall,
            )
            Spacer(Modifier.height(8.dp))
            PaginaImeiInfo(
                imei,
                alLeer = { equipo, lista, datos -> encontrado = equipo; caracteristicas = lista; if (datos != null) imagenDatos = datos },
                modifier = Modifier.weight(1f).fillMaxWidth().border(1.dp, Marca.Linea, Redondeo),
            )
            Spacer(Modifier.height(10.dp))
            val equipo = encontrado
            Column(Modifier.padding(bottom = 16.dp).semantics { liveRegion = LiveRegionMode.Polite }) {
                if (equipo == null) {
                    Text("Esperando la ficha del teléfono…", color = Marca.Suave, style = MaterialTheme.typography.bodyMedium)
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val vista = remember(imagenDatos) {
                            imagenDatos?.let { android.graphics.BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }
                        }
                        if (vista != null) {
                            Image(vista, contentDescription = "Imagen del modelo", modifier = Modifier.size(width = 32.dp, height = 52.dp))
                            Spacer(Modifier.width(10.dp))
                        }
                        Text(
                            "${equipo.marca} ${equipo.modelo}",
                            color = Marca.GrisOscuro,
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    // Un resumen de lo que se va a guardar; la ficha completa queda en el detalle del empeño.
                    val resumen = resumenFichaTecnica(caracteristicas)
                    if (resumen.isNotBlank()) {
                        Text(resumen, color = Marca.Suave, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { alUsar(equipo, caracteristicas, imagenDatos) },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = Redondeo,
                        colors = ButtonDefaults.buttonColors(containerColor = Marca.Azul, contentColor = Marca.Blanco),
                    ) { Text(if (caracteristicas.isEmpty()) "Usar esta marca y modelo" else "Usar estos datos") }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun PaginaImeiInfo(imei: String, alLeer: (ModeloTac, List<Pair<String, String>>, ByteArray?) -> Unit, modifier: Modifier) {
    var vista by remember { mutableStateOf<WebView?>(null) }
    // Cada segundo y medio se mira si ya está la ficha: la verificación recarga la página sola.
    DisposableEffect(vista) {
        val web = vista ?: return@DisposableEffect onDispose {}
        var activo = true
        val leer = object : Runnable {
            override fun run() {
                if (!activo) return
                web.evaluateJavascript(ImeiInfo.GUION_LEER) { json ->
                    val ficha = ImeiInfo.datosDeJson(json ?: "")
                    ImeiInfo.leerFicha(ficha)?.let { alLeer(it, ImeiInfo.leerEspecificaciones(ficha), ficha.imagenDatos) }
                }
                web.postDelayed(this, 1500)
            }
        }
        web.postDelayed(leer, 1500)
        onDispose { activo = false; web.removeCallbacks(leer) }
    }
    AndroidView(
        modifier = modifier,
        factory = { contexto ->
            WebView(contexto).apply {
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(v: WebView, pedido: WebResourceRequest): Boolean =
                        !ImeiInfo.esDeLaPagina(pedido.url.toString())
                }
                loadUrl(ImeiInfo.direccion(imei))
                vista = this
            }
        },
        onRelease = { it.destroy() },
    )
}
