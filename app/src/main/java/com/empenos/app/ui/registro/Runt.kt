package com.empenos.app.ui.registro

import android.annotation.SuppressLint
import android.net.Uri
import android.view.ViewGroup
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.empenos.app.domain.ConsultaRunt
import com.empenos.app.domain.normalizarPlaca
import com.empenos.app.ui.tema.Iconos
import com.empenos.app.ui.tema.Marca

/**
 * Consulta ciudadana del RUNT por placa y documento del propietario. No dice "robada sí o no",
 * pero muestra si la moto existe, sus datos (motor, chasis, color) y si tiene limitaciones.
 * Igual que IMEI Colombia: la página se abre en la app con los datos escritos y el captcha lo
 * resuelve la persona.
 */
object Runt {
    const val URL = "https://portalpublico.runt.gov.co/#/consulta-vehiculo/consulta/consulta-ciudadana"

    /** Escribe placa y documento (la página es Angular y carga tarde: se espera a que salgan los campos). */
    fun guionLlenar(placa: String, documento: String): String {
        val p = normalizarPlaca(placa).take(7)
        val d = documento.filter(Char::isDigit).take(12)
        return """
            (function() {
              var intentos = 0;
              function poner(nombre, valor) {
                var c = document.querySelector('input[formcontrolname="' + nombre + '"]');
                if (!c || !valor) return !!c;
                c.focus(); c.value = valor;
                c.dispatchEvent(new Event('input', { bubbles: true }));
                c.dispatchEvent(new Event('blur', { bubbles: true }));
                return true;
              }
              function llenar() {
                if (!poner('placa', '$p')) {
                  // La primera vez la página a veces queda en blanco: se recarga una sola vez.
                  if (++intentos == 16 && document.body.innerHTML.length == 0 && !sessionStorage.getItem('empenosRecarga')) {
                    sessionStorage.setItem('empenosRecarga', '1'); location.reload(); return;
                  }
                  if (intentos < 40) setTimeout(llenar, 500);
                  return;
                }
                poner('documento', '$d');
                var captcha = document.querySelector('input[formcontrolname="captcha"]');
                if (captcha) { captcha.scrollIntoView({ block: 'center' }); captcha.focus(); }
              }
              llenar();
            })();
        """.trimIndent()
    }

    fun esDeLaPagina(url: String): Boolean {
        val host = runCatching { Uri.parse(url).host }.getOrNull() ?: url.substringAfter("://").substringBefore('/').substringBefore('#')
        return host == "runt.gov.co" || host.endsWith(".runt.gov.co")
    }
}

private val Redondeo = RoundedCornerShape(5.dp)

/** Fila para abrir el RUNT; se activa con una placa válida. */
@Composable
fun BotonRunt(activo: Boolean, alTocar: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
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
                "Consultar en el RUNT",
                color = Marca.Azul,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
            )
            Text(
                if (activo) "Ver si la moto existe, sus datos y si tiene limitaciones" else "Escribe la placa",
                color = Marca.Suave,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

/** Texto de lo que se vio en el RUNT, para el formulario y el detalle. */
@Composable
fun ResultadoRunt(consulta: ConsultaRunt, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(
            if (consulta == ConsultaRunt.CON_ALERTAS) "RUNT: tiene alertas. Revisa bien antes de recibirla."
            else "RUNT: sin problemas.",
            color = if (consulta == ConsultaRunt.CON_ALERTAS) Marca.ErrorTexto else Marca.ExitoTexto,
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            "El RUNT no confirma robo. Si algo no cuadra, verifica en la SIJIN o llama al 165.",
            color = Marca.Suave,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HojaRunt(placa: String, documento: String, alElegir: (ConsultaRunt) -> Unit, alCerrar: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = alCerrar,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Marca.Blanco,
        // Si la hoja escucha el dedo, se queda con el arrastre y la página del RUNT no baja.
        // Se cierra con atrás o tocando fuera.
        sheetGesturesEnabled = false,
    ) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(0.92f).padding(horizontal = 16.dp)) {
            Text("Placa ${normalizarPlaca(placa)}", color = Marca.GrisOscuro, style = MaterialTheme.typography.titleMedium)
            Text(
                "Revisa el documento del dueño, escribe el captcha y toca Consultar Información. " +
                    "Compara marca, color, motor y chasis, y mira si tiene limitaciones o embargos.",
                color = Marca.Suave,
                style = MaterialTheme.typography.bodySmall,
            )
            Spacer(Modifier.height(8.dp))
            PaginaRunt(placa, documento, Modifier.weight(1f).fillMaxWidth().border(1.dp, Marca.Linea, Redondeo))
            Spacer(Modifier.height(10.dp))
            Text("¿Qué salió?", color = Marca.GrisOscuro, style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 16.dp)) {
                OutlinedButton(
                    onClick = { alElegir(ConsultaRunt.SIN_PROBLEMAS) },
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = Redondeo,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Marca.ExitoTexto),
                ) { Text("Todo cuadra") }
                OutlinedButton(
                    onClick = { alElegir(ConsultaRunt.CON_ALERTAS) },
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = Redondeo,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Marca.ErrorTexto),
                ) { Text("Algo no cuadra") }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun PaginaRunt(placa: String, documento: String, modifier: Modifier) {
    AndroidView(
        modifier = modifier,
        factory = { contexto ->
            WebView(contexto).apply {
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                // La página trae letras grandes: un poco más pequeñas para que quepa el formulario.
                settings.textZoom = 85
                // El arrastre dentro de la página es de la página, no de la hoja.
                setOnTouchListener { v, _ -> v.parent?.requestDisallowInterceptTouchEvent(true); false }
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(vista: WebView, pedido: WebResourceRequest): Boolean =
                        !Runt.esDeLaPagina(pedido.url.toString())

                    override fun onPageFinished(vista: WebView, url: String) {
                        vista.evaluateJavascript(Runt.guionLlenar(placa, documento), null)
                    }
                }
                loadUrl(Runt.URL)
            }
        },
        onRelease = { it.destroy() },
    )
}
