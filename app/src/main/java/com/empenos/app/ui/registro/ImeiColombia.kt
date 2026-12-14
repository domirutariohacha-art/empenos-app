package com.empenos.app.ui.registro

import android.annotation.SuppressLint
import android.net.Uri
import android.view.ViewGroup
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.empenos.app.R
import com.empenos.app.red.EstadoImei
import com.empenos.app.ui.tema.Marca

/**
 * Consulta pública del IMEI en imeicolombia.com.co (base de datos negativa de Colombia).
 * No hay API gratis: la página se abre dentro de la app con el IMEI ya escrito, la persona
 * resuelve el captcha y luego marca lo que vio. El captcha nunca lo resuelve la app.
 */
object ImeiColombia {
    const val URL = "https://www.imeicolombia.com.co/"

    /** JavaScript que escribe el IMEI en el campo de la página y deja el cursor en el captcha. */
    fun guionLlenar(imei: String): String {
        val digitos = imei.filter(Char::isDigit).take(15)
        return """
            (function() {
              var campo = document.getElementById('imei');
              if (!campo) return;
              campo.value = '$digitos';
              campo.dispatchEvent(new Event('input', { bubbles: true }));
              campo.dispatchEvent(new Event('change', { bubbles: true }));
              var captcha = document.getElementById('captchaRespuesta');
              if (captcha) { captcha.scrollIntoView({ block: 'center' }); captcha.focus(); }
            })();
        """.trimIndent()
    }

    /** Solo se navega dentro de la página de consulta; lo demás no se abre. */
    fun esDeLaPagina(url: String): Boolean {
        val host = runCatching { Uri.parse(url).host }.getOrNull() ?: url.substringAfter("://").substringBefore('/')
        return host == "imeicolombia.com.co" || host.endsWith(".imeicolombia.com.co")
    }
}

private val Redondeo = RoundedCornerShape(5.dp)

/** Botón redondo con el logo de SRTM; se activa cuando el IMEI tiene sus 15 dígitos. */
@Composable
fun BotonImeiColombia(activo: Boolean, alTocar: () -> Unit) {
    Row(
        modifier = Modifier
            .clickable(enabled = activo, role = Role.Button, onClick = alTocar)
            .alpha(if (activo) 1f else 0.45f)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(48.dp).background(Marca.Azul, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painterResource(R.drawable.logo_srtm),
                contentDescription = null,
                modifier = Modifier.width(40.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(
                "Consultar en IMEI Colombia",
                color = Marca.Azul,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
            )
            Text(
                if (activo) "Ver si está reportado como robado o perdido" else "Escribe los 15 dígitos del IMEI",
                color = Marca.Suave,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

/** Hoja con la página de IMEI Colombia y los dos botones para anotar lo que salió. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HojaImeiColombia(imei: String, alElegir: (EstadoImei) -> Unit, alCerrar: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = alCerrar,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Marca.Blanco,
    ) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(0.92f).padding(horizontal = 16.dp)) {
            Text("IMEI $imei", color = Marca.GrisOscuro, style = MaterialTheme.typography.titleMedium)
            Text(
                "Escribe los caracteres de la imagen y toca Consultar IMEI.",
                color = Marca.Suave,
                style = MaterialTheme.typography.bodySmall,
            )
            Spacer(Modifier.height(8.dp))
            PaginaImeiColombia(imei, Modifier.weight(1f).fillMaxWidth().border(1.dp, Marca.Linea, Redondeo))
            Spacer(Modifier.height(10.dp))
            Text("¿Qué salió?", color = Marca.GrisOscuro, style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 16.dp)) {
                OutlinedButton(
                    onClick = { alElegir(EstadoImei.Limpio) },
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = Redondeo,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Marca.ExitoTexto),
                ) { Text("No está reportado") }
                OutlinedButton(
                    onClick = { alElegir(EstadoImei.Robado) },
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = Redondeo,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Marca.ErrorTexto),
                ) { Text("Está reportado") }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun PaginaImeiColombia(imei: String, modifier: Modifier) {
    AndroidView(
        modifier = modifier,
        factory = { contexto ->
            WebView(contexto).apply {
                // Con alto "wrap_content" (lo que pone Compose por defecto) el WebView deja las
                // unidades vh de la página en 0 y la ventana con el resultado sale de alto cero.
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(vista: WebView, pedido: WebResourceRequest): Boolean =
                        !ImeiColombia.esDeLaPagina(pedido.url.toString())

                    override fun onPageFinished(vista: WebView, url: String) {
                        vista.evaluateJavascript(ImeiColombia.guionLlenar(imei), null)
                    }
                }
                loadUrl(ImeiColombia.URL)
            }
        },
        onRelease = { it.destroy() },
    )
}
