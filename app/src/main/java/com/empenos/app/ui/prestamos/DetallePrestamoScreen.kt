package com.empenos.app.ui.prestamos

import com.empenos.app.avisos.SonidoIngreso
import com.empenos.app.ui.CampoCelular
import com.empenos.app.compartir.intentLlamar
import com.empenos.app.compartir.intentEscribir
import com.empenos.app.R
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.OutlinedButton
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.BorderStroke
import android.content.Intent
import android.content.Context
import android.content.ActivityNotFoundException
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.empenos.app.compartir.BotonEnviarCuenta
import com.empenos.app.data.db.MovimientoPrestamoEntidad
import com.empenos.app.domain.Alerta
import com.empenos.app.domain.MOV_ABONO
import com.empenos.app.domain.MOV_INTERES
import com.empenos.app.domain.MOV_PAGO_CAPITAL
import com.empenos.app.domain.MOV_PRESTAMO
import com.empenos.app.domain.MOV_PRESTAMO_MAS
import com.empenos.app.ui.detalle.ResultadoCobro
import com.empenos.app.ui.fechaCorta
import com.empenos.app.ui.formatoPesos
import com.empenos.app.ui.fotos.Miniatura
import com.empenos.app.ui.tema.BotonPrincipal
import com.empenos.app.ui.tema.Campo
import com.empenos.app.ui.tema.Marca
import com.empenos.app.ui.tema.MilesConPuntos
import com.empenos.app.ui.tema.Tarjeta
import com.empenos.app.ui.tema.TituloSeccion
import com.empenos.app.ui.textoVencimiento
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

private val Redondeo = RoundedCornerShape(5.dp)

private enum class Accion { PAGAR, RENOVAR, ABONAR, PRESTAR_MAS, CORREGIR, ANULAR }

@Composable
fun DetallePrestamoScreen(
    viewModel: PrestamosViewModel,
    prestamoId: Long,
    alVolver: () -> Unit,
    alTerminar: (String) -> Unit,
    alAvisar: (String) -> Unit,
    alAnular: (id: Long) -> Unit = {},
) {
    val contexto = LocalContext.current
    val alcance = rememberCoroutineScope()
    var detalle by remember { mutableStateOf<DetallePrestamo?>(null) }
    var recargar by remember { mutableIntStateOf(0) }
    var accion by remember { mutableStateOf<Accion?>(null) }
    var trabajando by remember { mutableStateOf(false) }
    var enviando by remember { mutableStateOf(false) }
    // Día del pago: hoy, o uno de antes para anotar una deuda vieja con sus abonos.
    var fechaPago by remember { mutableStateOf(LocalDate.now()) }
    var eligiendoFechaPago by remember { mutableStateOf(false) }

    LaunchedEffect(prestamoId, recargar) {
        val cargado = viewModel.cargar(prestamoId)
        if (cargado == null) alVolver() else detalle = cargado
    }
    val d = detalle ?: return
    val p = d.prestamo
    val t = textosLado(p.lado)
    val activo = p.estado == "ACTIVO"
    val foto = archivoDe(contexto, p.foto)
    val firma = archivoDe(contexto, p.firma)

    fun ejecutar(cierra: Boolean = false, hacer: suspend () -> ResultadoCobro) {
        // Dos toques seguidos no cobran dos veces.
        if (trabajando) return
        trabajando = true
        alcance.launch {
            val r = hacer()
            trabajando = false
            accion = null
            when (r) {
                is ResultadoCobro.Hecho -> {
                    if (r.entroPlata) SonidoIngreso.sonar(contexto)
                    if (cierra) alTerminar(r.mensaje) else { alAvisar(r.mensaje); recargar++ }
                }
                is ResultadoCobro.Error -> { alAvisar(r.motivo); recargar++ }
            }
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TextButton(onClick = alVolver) { Text("‹ Préstamos", color = Marca.Azul) }
        Text(
            p.nombre,
            style = MaterialTheme.typography.headlineSmall,
            color = Marca.GrisOscuro,
            modifier = Modifier.semantics { heading() },
        )
        Text(t.titulo, color = Marca.Suave, style = MaterialTheme.typography.bodyMedium)

        Tarjeta {
            TituloSeccion(if (activo) "${t.debe} hoy" else "Estado")
            Spacer(Modifier.height(8.dp))
            if (activo) {
                Text(
                    formatoPesos(d.debe.total),
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold, fontSize = 32.sp),
                    color = Marca.GrisOscuro,
                )
                Text(
                    "Capital ${formatoPesos(d.debe.capital)} + intereses ${formatoPesos(d.debe.interes)}",
                    style = MaterialTheme.typography.bodyLarge, color = Marca.GrisOscuro,
                )
                Text("Interés ${p.tasa} % mensual", style = MaterialTheme.typography.bodyMedium, color = Marca.Suave)
                Spacer(Modifier.height(4.dp))
                Text(
                    textoVencimiento(d.vence, LocalDate.now()),
                    style = MaterialTheme.typography.bodyMedium,
                    color = when (d.alerta) {
                        Alerta.VENCIDO -> Marca.ErrorTexto
                        Alerta.PROXIMO_VENCIMIENTO -> Marca.AvisoTexto
                        Alerta.NINGUNA -> Marca.Suave
                    },
                )
            } else {
                Text("Pagado", color = Marca.ExitoTexto, style = MaterialTheme.typography.bodyLarge)
            }
        }

        if (activo) {
            BotonPrincipal("Pagar y cerrar", { accion = Accion.PAGAR })
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BotonAzul("Renovar", Modifier.weight(1f)) { accion = Accion.RENOVAR }
                BotonAzul("Abonar", Modifier.weight(1f)) { accion = Accion.ABONAR }
            }
            BotonAzul(t.masPrestado, Modifier.fillMaxWidth()) { accion = Accion.PRESTAR_MAS }
            if (p.lado == ME_DEBEN) BotonEnviarCuenta { enviando = true }
        }

        Tarjeta {
            TituloSeccion("Pagos y movimientos")
            Spacer(Modifier.height(4.dp))
            d.movimientos.asReversed().forEachIndexed { i, m ->
                if (i > 0) HorizontalDivider(color = Marca.Linea)
                FilaMovimiento(m, p.lado)
            }
        }

        Tarjeta {
            TituloSeccion("Datos")
            Spacer(Modifier.height(8.dp))
            Dato("Prestado", "${formatoPesos(p.monto)} el ${fechaCorta(p.fechaInicio.aFecha())}")
            if (p.celular.isNotBlank()) {
                Dato("Celular", p.celular)
                Spacer(Modifier.height(8.dp))
                BotonesContacto(
                    alEscribir = {
                        val mensaje = mensajePrestamo(p.lado, p.nombre, if (activo) d.debe.total else 0, d.vence, LocalDate.now())
                        val intent = intentEscribir(contexto, p.celular, mensaje)
                        if (intent == null) alAvisar("El celular debe tener 10 números. Cámbialo en Corregir datos")
                        else if (!abrir(contexto, intent)) alAvisar("Este teléfono no tiene con qué escribirle")
                    },
                    alLlamar = { if (!abrir(contexto, intentLlamar(p.celular))) alAvisar("Este teléfono no puede llamar") },
                )
            } else if (activo) {
                TextButton(onClick = { accion = Accion.CORREGIR }) { Text("Agregar celular para escribirle", color = Marca.Azul) }
            }
            p.nota?.let { Dato("Nota", it) }
            foto?.takeIf { it.exists() }?.let {
                Spacer(Modifier.height(8.dp))
                Miniatura(it, 96.dp, descripcion = "Foto de ${p.nombre}")
            }
            firma?.takeIf { it.exists() }?.let { archivo ->
                val imagen = remember(archivo) { BitmapFactory.decodeFile(archivo.path)?.asImageBitmap() }
                imagen?.let {
                    Spacer(Modifier.height(8.dp))
                    Text("Firma", color = Marca.Suave, style = MaterialTheme.typography.bodyMedium)
                    Image(
                        it, contentDescription = "Firma de ${p.nombre}", contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().height(90.dp).border(1.dp, Marca.Linea, Redondeo),
                    )
                }
            }
        }
        if (activo) {
            TextButton(onClick = { accion = Accion.CORREGIR }) { Text("Corregir datos", color = Marca.Azul) }
            TextButton(onClick = { accion = Accion.ANULAR }) { Text("Anular préstamo", color = Marca.ErrorTexto) }
        }
        Spacer(Modifier.height(8.dp))
    }

    if (enviando) {
        DialogoEnviarPrestamo(d, viewModel.estado(d), foto, firma, alCerrar = { enviando = false }, alAvisar = alAvisar)
    }

    // Cada vez que se abre un pago, empieza en hoy.
    LaunchedEffect(accion) { fechaPago = LocalDate.now() }
    val enFecha = viewModel.debeEl(d, fechaPago)
    val esHoy = fechaPago == LocalDate.now()
    val campoFecha: @Composable () -> Unit = {
        Campo(
            fechaCorta(fechaPago), {}, "Fecha del pago", soloLectura = true,
            iconoFinal = { TextButton(onClick = { eligiendoFechaPago = true }) { Text("Cambiar", color = Marca.Azul) } },
            ayuda = if (esHoy) "Si fue otro día, cámbiala" else null,
        )
    }
    if (eligiendoFechaPago) {
        val primero = viewModel.primerDiaParaPagar(d)
        ElegirFecha(fechaPago, alElegir = { fechaPago = maxOf(it, primero) }, alCerrar = { eligiendoFechaPago = false })
    }
    val diaPago = if (esHoy) null else fechaPago

    when (accion) {
        Accion.PAGAR -> Confirmar(
            "Pagar y cerrar",
            "Se paga ${formatoPesos(enFecha.total)}: intereses ${formatoPesos(enFecha.interes)} + capital " +
                "${formatoPesos(enFecha.capital)}. El préstamo queda pagado y sale de la lista.",
            "Pagar ${formatoPesos(enFecha.total)}", trabajando, { accion = null }, campoFecha,
        ) { ejecutar(cierra = true) { viewModel.pagarTodo(p.id, enFecha.total, diaPago) } }
        Accion.RENOVAR -> Confirmar(
            "Renovar",
            "Se pagan ${formatoPesos(enFecha.interes)} de intereses. Sigue el capital de ${formatoPesos(enFecha.capital)} " +
                "y vence de nuevo el ${fechaCorta(fechaPago.plusDays(p.plazoDias.toLong()))}.",
            "Pagar ${formatoPesos(enFecha.interes)}", trabajando, { accion = null }, campoFecha,
        ) { ejecutar { viewModel.renovar(p.id, enFecha.interes, diaPago) } }
        Accion.ABONAR -> DialogoMonto(
            titulo = "Abonar",
            explicacion = "Primero se pagan los intereses (${formatoPesos(enFecha.interes)}) y lo demás baja el capital " +
                "(${formatoPesos(enFecha.capital)}).",
            etiqueta = "Abono al capital",
            error = { if (it >= enFecha.capital) "Eso es todo lo que debe: usa Pagar y cerrar" else null },
            boton = { "Pagar ${formatoPesos(enFecha.interes + it)}" },
            trabajando = trabajando,
            alCancelar = { accion = null },
            extra = campoFecha,
        ) { abono -> ejecutar { viewModel.abonar(p.id, abono, enFecha.interes, diaPago) } }
        Accion.PRESTAR_MAS -> DialogoMonto(
            titulo = t.masPrestado,
            explicacion = "La plata nueva se suma al capital y cobra interés desde ese día.",
            etiqueta = "Cuánto más",
            error = { null },
            boton = { "Sumar ${formatoPesos(it)}" },
            trabajando = trabajando,
            alCancelar = { accion = null },
            extra = campoFecha,
        ) { valor -> ejecutar { viewModel.prestarMas(p.id, valor, diaPago) } }
        Accion.CORREGIR -> DialogoCorregir(d, trabajando, { accion = null }) { nombre, celular, nota, plata ->
            ejecutar { viewModel.corregir(p.id, nombre, celular, nota, p.foto, p.firma, plata) }
        }
        Accion.ANULAR -> Confirmar(
            "Anular préstamo",
            "Sale de la lista y de los totales. Los pagos quedan anotados. Justo después puedes tocar Deshacer.",
            "Anular", trabajando, { accion = null },
        ) {
            if (!trabajando) {
                trabajando = true
                alcance.launch {
                    val r = viewModel.anular(p.id)
                    trabajando = false
                    accion = null
                    when (r) {
                        is ResultadoCobro.Hecho -> alAnular(p.id)
                        is ResultadoCobro.Error -> { alAvisar(r.motivo); recargar++ }
                    }
                }
            }
        }
        null -> Unit
    }
}

private fun Long.aFecha(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDate()

private fun nombreMovimiento(tipo: String, lado: String): String {
    val t = textosLado(lado)
    val yo = lado == YO_DEBO
    return when (tipo) {
        MOV_PRESTAMO -> if (yo) "Me prestó" else "Le presté"
        MOV_PRESTAMO_MAS -> t.masPrestado
        MOV_INTERES -> if (yo) "Pagué intereses" else "Pagó intereses"
        MOV_ABONO -> "${t.pago} al capital"
        MOV_PAGO_CAPITAL -> if (yo) "Pagué el capital" else "Pagó el capital"
        else -> tipo
    }
}

@Composable
private fun FilaMovimiento(m: MovimientoPrestamoEntidad, lado: String) {
    // Para quien presta, la plata sale al prestar y entra al cobrar; para quien debe, al revés.
    val prestamo = m.tipo == MOV_PRESTAMO || m.tipo == MOV_PRESTAMO_MAS
    val sale = if (lado == ME_DEBEN) prestamo else !prestamo
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(nombreMovimiento(m.tipo, lado), style = MaterialTheme.typography.bodyLarge, color = Marca.GrisOscuro)
            Text(fechaCorta(m.fecha.aFecha()), style = MaterialTheme.typography.bodySmall, color = Marca.Suave)
        }
        Text(
            (if (sale) "− " else "+ ") + formatoPesos(m.valor),
            style = MaterialTheme.typography.bodyLarge,
            color = if (sale) Marca.ErrorTexto else Marca.ExitoTexto,
        )
    }
}

@Composable
private fun BotonAzul(texto: String, modifier: Modifier = Modifier, alPulsar: () -> Unit) {
    Button(
        onClick = alPulsar,
        modifier = modifier.height(48.dp),
        shape = Redondeo,
        colors = ButtonDefaults.buttonColors(containerColor = Marca.Azul, contentColor = Marca.Blanco),
    ) { Text(texto, style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp)) }
}

private fun abrir(contexto: Context, intent: Intent): Boolean =
    try {
        contexto.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    }

@Composable
private fun BotonesContacto(alEscribir: () -> Unit, alLlamar: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(alEscribir, Modifier.weight(1f).height(48.dp), shape = Redondeo, border = BorderStroke(1.dp, Marca.Azul)) {
            Image(painterResource(R.drawable.ic_whatsapp), contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("Escribirle", color = Marca.Azul, maxLines = 1)
        }
        OutlinedButton(alLlamar, Modifier.weight(1f).height(48.dp), shape = Redondeo, border = BorderStroke(1.dp, Marca.Azul)) {
            Text("Llamar", color = Marca.Azul, maxLines = 1)
        }
    }
}

@Composable
private fun Dato(etiqueta: String, valor: String) {
    Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Text("$etiqueta: ", style = MaterialTheme.typography.bodyMedium, color = Marca.Suave)
        Text(valor, style = MaterialTheme.typography.bodyMedium, color = Marca.GrisOscuro)
    }
}

@Composable
private fun Confirmar(
    titulo: String,
    texto: String,
    boton: String,
    trabajando: Boolean,
    alCancelar: () -> Unit,
    extra: (@Composable () -> Unit)? = null,
    alConfirmar: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = { if (!trabajando) alCancelar() },
        containerColor = Marca.Blanco,
        shape = Redondeo,
        title = { Text(titulo, color = Marca.GrisOscuro) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(texto, color = Marca.GrisOscuro, style = MaterialTheme.typography.bodyLarge)
                extra?.invoke()
            }
        },
        confirmButton = {
            TextButton(onClick = alConfirmar, enabled = !trabajando) {
                Text(if (trabajando) "Guardando…" else boton, color = Marca.Azul)
            }
        },
        dismissButton = { TextButton(onClick = alCancelar, enabled = !trabajando) { Text("Cancelar", color = Marca.Azul) } },
    )
}

@Composable
private fun DialogoMonto(
    titulo: String,
    explicacion: String,
    etiqueta: String,
    error: (Long) -> String?,
    boton: (Long) -> String,
    trabajando: Boolean,
    alCancelar: () -> Unit,
    extra: (@Composable () -> Unit)? = null,
    alConfirmar: (Long) -> Unit,
) {
    var texto by remember { mutableStateOf("") }
    val valor = texto.toLongOrNull() ?: 0
    val problema = if (valor > 0) error(valor) else null
    AlertDialog(
        onDismissRequest = { if (!trabajando) alCancelar() },
        containerColor = Marca.Blanco,
        shape = Redondeo,
        title = { Text(titulo, color = Marca.GrisOscuro) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(explicacion, color = Marca.GrisOscuro)
                Campo(
                    texto, { texto = it.filter(Char::isDigit).take(12) }, etiqueta,
                    prefijo = "$", transformacion = MilesConPuntos,
                    teclado = KeyboardOptions(keyboardType = KeyboardType.Number),
                    error = problema,
                )
                extra?.invoke()
            }
        },
        confirmButton = {
            TextButton(onClick = { alConfirmar(valor) }, enabled = !trabajando && valor > 0 && problema == null) {
                Text(if (trabajando) "Guardando…" else boton(valor), color = Marca.Azul)
            }
        },
        dismissButton = { TextButton(onClick = alCancelar, enabled = !trabajando) { Text("Cancelar", color = Marca.Azul) } },
    )
}

@Composable
private fun DialogoCorregir(
    d: DetallePrestamo,
    trabajando: Boolean,
    alCancelar: () -> Unit,
    alGuardar: (String, String, String?, PlataCorregida?) -> Unit,
) {
    val p = d.prestamo
    val sePuede = puedeCorregirPlata(d)
    var nombre by remember { mutableStateOf(p.nombre) }
    var celular by remember { mutableStateOf(p.celular) }
    var nota by remember { mutableStateOf(p.nota.orEmpty()) }
    var monto by remember { mutableStateOf(p.monto.toString()) }
    var inicio by remember { mutableStateOf(p.fechaInicio.aFecha()) }
    var tasa by remember { mutableStateOf(p.tasa.toString()) }
    var plazo by remember { mutableStateOf(p.plazoDias.toString()) }
    var eligiendoFecha by remember { mutableStateOf(false) }
    val valor = monto.toLongOrNull() ?: 0
    val plazoDias = plazo.toIntOrNull() ?: 0
    val errorDeTasa = errorTasa(tasa)
    val plataBien = !sePuede || (valor > 0 && errorDeTasa == null && tasa.isNotEmpty() && plazoDias in 1..365)
    AlertDialog(
        onDismissRequest = { if (!trabajando) alCancelar() },
        containerColor = Marca.Blanco,
        shape = Redondeo,
        title = { Text("Corregir datos", color = Marca.GrisOscuro) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Campo(
                    nombre, { nombre = it.take(80) }, "Nombre y apellido",
                    error = if (nombre.isBlank()) "Escribe el nombre" else null,
                    teclado = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                )
                CampoCelular(
                    celular, { celular = it },
                    nombre = nombre, alCambiarNombre = { nombre = it },
                )
                Campo(nota, { nota = it.take(200) }, "Nota (opcional)")
                if (sePuede) {
                    Campo(
                        monto, { monto = it.filter(Char::isDigit).take(12) }, "Monto",
                        prefijo = "$", transformacion = MilesConPuntos,
                        teclado = KeyboardOptions(keyboardType = KeyboardType.Number),
                        error = if (valor <= 0) "Escribe el monto" else null,
                    )
                    Campo(
                        fechaCorta(inicio), {}, "Fecha del préstamo", soloLectura = true,
                        iconoFinal = { TextButton(onClick = { eligiendoFecha = true }) { Text("Cambiar", color = Marca.Azul) } },
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Campo(
                            tasa, { tasa = it.filter(Char::isDigit).take(3) }, "Interés mensual",
                            modifier = Modifier.weight(1f), prefijo = "%",
                            teclado = KeyboardOptions(keyboardType = KeyboardType.Number),
                            error = errorDeTasa,
                        )
                        Campo(
                            plazo, { plazo = it.filter(Char::isDigit).take(3) }, "Plazo (días)",
                            modifier = Modifier.weight(1f),
                            teclado = KeyboardOptions(keyboardType = KeyboardType.Number),
                        )
                    }
                } else {
                    Text(
                        "Ya tiene pagos: la plata no se cambia, anúlalo y anótalo de nuevo.",
                        color = Marca.Suave, style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val plata = if (sePuede) PlataCorregida(valor, inicio, tasa.toIntOrNull() ?: 0, plazoDias) else null
                    alGuardar(nombre, celular, nota, plata)
                },
                enabled = !trabajando && nombre.isNotBlank() && plataBien,
            ) {
                Text(if (trabajando) "Guardando…" else "Guardar", color = Marca.Azul)
            }
        },
        dismissButton = { TextButton(onClick = alCancelar, enabled = !trabajando) { Text("Cancelar", color = Marca.Azul) } },
    )
    if (eligiendoFecha) ElegirFecha(inicio, alElegir = { inicio = it }, alCerrar = { eligiendoFecha = false })
}
