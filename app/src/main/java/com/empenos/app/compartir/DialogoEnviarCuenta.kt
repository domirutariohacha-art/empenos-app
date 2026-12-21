package com.empenos.app.compartir

import android.content.ActivityNotFoundException
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.empenos.app.R
import com.empenos.app.domain.cuentaDelEmpeno
import com.empenos.app.domain.pagosDeMovimientos
import com.empenos.app.ui.detalle.DetalleEmpeno
import com.empenos.app.ui.tema.Marca
import com.empenos.app.ui.tema.SelectorOpciones
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

private const val IMAGEN = "Imagen"
private const val PDF = "PDF"

/** Botón del detalle con el logo de WhatsApp. */
@Composable
fun BotonEnviarCuenta(alPulsar: () -> Unit) {
    OutlinedButton(
        onClick = alPulsar,
        modifier = Modifier.fillMaxWidth().height(48.dp),
        shape = RoundedCornerShape(5.dp),
        border = BorderStroke(1.dp, Marca.Azul),
    ) {
        Image(painterResource(R.drawable.ic_whatsapp), contentDescription = null, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(10.dp))
        Text("Enviar estado de cuenta", color = Marca.Azul, style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp))
    }
}

/**
 * Pregunta cómo mandar el estado de cuenta de un empeño (imagen o PDF, con o sin fotos), lo arma y abre WhatsApp.
 * [fotos] son los archivos de las fotos del artículo, la portada primero.
 */
@Composable
fun DialogoEnviarCuenta(d: DetalleEmpeno, fotos: List<File>, alCerrar: () -> Unit, alAvisar: (String) -> Unit) {
    DialogoEnviar(
        aviso = "Le llega al cliente cuánto debe hoy, mes por mes. No lleva su cédula ni la clave del teléfono.",
        fotos = fotos,
        textoFotos = if (fotos.size == 1) "Incluir la foto del artículo" else "Incluir las ${fotos.size} fotos del artículo",
        telefono = d.cliente.telefono,
        armar = { contexto, comoPdf -> armarDocumento(contexto, d, comoPdf) },
        alCerrar = alCerrar,
        alAvisar = alAvisar,
    )
}

/** El diálogo de envío, igual para empeños y préstamos. [armar] corre fuera del hilo de la pantalla. */
@Composable
fun DialogoEnviar(
    aviso: String,
    fotos: List<File>,
    textoFotos: String,
    telefono: String,
    armar: (Context, Boolean) -> File,
    alCerrar: () -> Unit,
    alAvisar: (String) -> Unit,
) {
    val contexto = LocalContext.current
    val alcance = rememberCoroutineScope()
    var formato by remember { mutableStateOf(IMAGEN) }
    var conFotos by remember { mutableStateOf(false) }
    var armando by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!armando) alCerrar() },
        containerColor = Marca.Blanco,
        shape = RoundedCornerShape(5.dp),
        title = { Text("Enviar estado de cuenta", color = Marca.GrisOscuro) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    aviso,
                    color = Marca.Suave, style = MaterialTheme.typography.bodyMedium,
                )
                SelectorOpciones(listOf(IMAGEN, PDF), formato, { formato = it })
                if (fotos.isNotEmpty()) {
                    Row(
                        Modifier.fillMaxWidth().toggleable(conFotos, role = Role.Checkbox, onValueChange = { conFotos = it }),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(conFotos, onCheckedChange = null, colors = CheckboxDefaults.colors(checkedColor = Marca.Azul))
                        Text(
                            textoFotos,
                            color = Marca.GrisOscuro, style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !armando,
                onClick = {
                    armando = true
                    alcance.launch {
                        val resultado = runCatching {
                            withContext(Dispatchers.IO) { armar(contexto, formato == PDF) }
                        }
                        armando = false
                        resultado.onFailure { alAvisar("No se pudo armar el estado de cuenta") }.onSuccess { archivo ->
                            val autoridad = "${contexto.packageName}.fotos"
                            val intent = intentCuenta(
                                contexto,
                                FileProvider.getUriForFile(contexto, autoridad, archivo),
                                if (formato == PDF) "application/pdf" else "image/png",
                                if (conFotos) fotos.filter(File::exists).map { FileProvider.getUriForFile(contexto, autoridad, it) } else emptyList(),
                                telefono,
                            )
                            try {
                                contexto.startActivity(intent)
                                alCerrar()
                            } catch (_: ActivityNotFoundException) {
                                alAvisar("No hay una aplicación para enviarlo")
                            }
                        }
                    }
                },
            ) { Text(if (armando) "Armando…" else "Enviar", color = Marca.Azul) }
        },
        dismissButton = {
            TextButton(enabled = !armando, onClick = alCerrar) { Text("Cancelar", color = Marca.Suave) }
        },
    )
}

private fun Long.aFecha(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDate()

/** Arma la imagen o el PDF en la carpeta temporal de compartir. Va fuera del hilo de la pantalla. */
private fun armarDocumento(contexto: Context, d: DetalleEmpeno, comoPdf: Boolean): File {
    val e = d.empeno
    val a = d.articulo
    val estado = cuentaDelEmpeno(
        monto = e.monto, capital = e.capital, tasa = e.tasa,
        inicio = e.fechaInicio.aFecha(), inicioPeriodo = e.inicioPeriodo.aFecha(),
        pagos = pagosDeMovimientos(d.movimientos), hoy = LocalDate.now(),
    )
    val datos = DatosDocumento(
        estado = estado,
        articulo = lineaArticulo(a.tipo, a.marca, a.modelo, a.imei, a.placa),
        cliente = d.cliente.nombre,
        vence = d.vencimiento,
        logoMarca = logoParaDocumento(contexto, a.marca, a.modelo),
    )
    return guardarDocumento(contexto, datos, comoPdf, "estado-de-cuenta-${e.id}")
}

/** Escribe la imagen o el PDF en la carpeta temporal de compartir, borrando los de antes. */
fun guardarDocumento(contexto: Context, datos: DatosDocumento, comoPdf: Boolean, nombre: String): File {
    val carpeta = File(contexto.cacheDir, "compartir").apply { mkdirs() }
    // Se borran los de antes: cada envío arma el suyo y no hace falta guardarlos.
    carpeta.listFiles()?.forEach { it.delete() }
    val dibujo = DibujoCuenta(contexto)
    return if (comoPdf) dibujo.pdf(datos, File(carpeta, "$nombre.pdf"))
    else dibujo.png(datos, File(carpeta, "$nombre.png"))
}
