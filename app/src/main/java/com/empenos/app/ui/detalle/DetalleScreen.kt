package com.empenos.app.ui.detalle

import com.empenos.app.avisos.SonidoIngreso
import com.empenos.app.compartir.BotonEnviarCuenta
import com.empenos.app.compartir.DialogoEnviarCuenta
import com.empenos.app.domain.ConsultaRunt
import com.empenos.app.ui.registro.ResultadoRunt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.horizontalScroll
import com.empenos.app.fotos.MAXIMO_FOTOS
import com.empenos.app.domain.leerFichaTecnica
import com.empenos.app.ui.BotonPreguntarTelefono
import com.empenos.app.ui.FichaTecnicaPlegable
import com.empenos.app.ui.fotos.Miniatura
import com.empenos.app.ui.fotos.SeccionFotos
import com.empenos.app.ui.fotos.VisorFotos
import com.empenos.app.ui.fotos.almacenFotos
import com.empenos.app.ui.fotos.rememberTomarFotos
import java.io.File
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.empenos.app.data.db.MovimientoEntidad
import com.empenos.app.domain.Alerta
import com.empenos.app.ui.fechaCorta
import com.empenos.app.ui.formatoPesos
import com.empenos.app.ui.nombreTipo
import com.empenos.app.ui.tema.BotonPrincipal
import com.empenos.app.ui.tema.Campo
import com.empenos.app.ui.tema.LogoDeArticulo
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

/** Qué cobro se está confirmando. */
private sealed interface Confirmacion {
    data object Entregar : Confirmacion
    data object Renovar : Confirmacion
    data object Abonar : Confirmacion
    data object PasarAVenta : Confirmacion
    data object Vender : Confirmacion
}

/**
 * Un empeño: cuánto debe hoy y qué se puede hacer (pagar y entregar, renovar, abonar, pasar a venta).
 * [alTerminar] se llama cuando el empeño sale de la lista (entregado o vendido) con el mensaje para mostrar.
 */
@Composable
fun DetalleScreen(
    viewModel: DetalleViewModel,
    empenoId: Long,
    alVolver: () -> Unit,
    alCorregir: (Long) -> Unit,
    alTerminar: (String) -> Unit,
    alAvisar: (String) -> Unit,
    version: Int = 0,
) {
    val alcance = rememberCoroutineScope()
    var detalle by remember { mutableStateOf<DetalleEmpeno?>(null) }
    var recargar by remember { mutableIntStateOf(0) }
    var confirmando by remember { mutableStateOf<Confirmacion?>(null) }
    var trabajando by remember { mutableStateOf(false) }
    var verFoto by remember { mutableStateOf<Int?>(null) }
    var enviandoCuenta by remember { mutableStateOf(false) }
    val contexto = LocalContext.current
    val almacen = remember { almacenFotos(contexto) }

    LaunchedEffect(empenoId, version, recargar) {
        val cargado = viewModel.cargar(empenoId)
        if (cargado == null) alVolver() else detalle = cargado
    }
    val d = detalle ?: return
    val archivosFotos = d.fotos.map { almacen.archivo(it.archivo) }

    fun ejecutar(accion: suspend () -> ResultadoCobro, cierra: Boolean = false) {
        // Dos toques seguidos no cobran dos veces.
        if (trabajando) return
        trabajando = true
        alcance.launch {
            val resultado = accion()
            trabajando = false
            confirmando = null
            when (resultado) {
                is ResultadoCobro.Hecho -> {
                    if (resultado.entroPlata) SonidoIngreso.sonar(contexto)
                    if (cierra) alTerminar(resultado.mensaje) else {
                        alAvisar(resultado.mensaje)
                        recargar++
                    }
                }
                is ResultadoCobro.Error -> {
                    alAvisar(resultado.motivo)
                    recargar++
                }
            }
        }
    }

    val activo = d.empeno.estado == DetalleViewModel.ACTIVO
    val enVenta = d.empeno.estado == DetalleViewModel.EN_VENTA
    val tomarFotos = rememberTomarFotos(
        faltan = MAXIMO_FOTOS - d.fotos.size,
        alAgregar = { nombres -> ejecutar({ viewModel.agregarFotos(d.empeno.id, nombres) }) },
        alError = alAvisar,
    )
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TextButton(onClick = alVolver) { Text("‹ Empeños", color = Marca.Azul) }
        Text(
            "Tiquete ${d.empeno.id}",
            style = MaterialTheme.typography.headlineSmall,
            color = Marca.GrisOscuro,
            modifier = Modifier.semantics { heading() },
        )

        Tarjeta {
            TituloSeccion(if (activo) "Debe hoy" else "Estado")
            Spacer(Modifier.height(8.dp))
            when {
                activo -> {
                    Text(
                        formatoPesos(d.deuda.total),
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold, fontSize = 32.sp),
                        color = Marca.GrisOscuro,
                    )
                    Text(
                        "Capital ${formatoPesos(d.deuda.capital)} + intereses ${formatoPesos(d.deuda.interes)}",
                        style = MaterialTheme.typography.bodyLarge,
                        color = Marca.GrisOscuro,
                    )
                    val meses = if (d.deuda.meses == 1) "1 mes" else "${d.deuda.meses} meses"
                    Text(
                        "Lleva ${d.lleva} → cobra $meses al ${d.deuda.tasa} %",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Marca.Suave,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        textoVencimiento(d.vencimiento, LocalDate.now()),
                        style = MaterialTheme.typography.bodyMedium,
                        color = when (d.alerta) {
                            Alerta.VENCIDO -> Marca.ErrorTexto
                            Alerta.PROXIMO_VENCIMIENTO -> Marca.AvisoTexto
                            Alerta.NINGUNA -> Marca.Suave
                        },
                    )
                }
                enVenta -> Text("En venta · lo prestado fue ${formatoPesos(d.empeno.capital)}", color = Marca.AvisoTexto)
                else -> Text(nombreEstado(d.empeno.estado), color = Marca.ExitoTexto, style = MaterialTheme.typography.bodyLarge)
            }
        }

        if (activo) {
            BotonPrincipal("Pagar y entregar", { confirmando = Confirmacion.Entregar })
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BotonAzul("Renovar", Modifier.weight(1f)) { confirmando = Confirmacion.Renovar }
                BotonAzul("Abonar", Modifier.weight(1f)) { confirmando = Confirmacion.Abonar }
            }
            BotonEnviarCuenta { enviandoCuenta = true }
            if (d.puedePasarAVenta) {
                TextButton(onClick = { confirmando = Confirmacion.PasarAVenta }) { Text("Pasar a venta", color = Marca.Azul) }
            }
        }
        if (enVenta) BotonPrincipal("Registrar venta", { confirmando = Confirmacion.Vender })

        Tarjeta {
            TituloSeccion("Artículo")
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                LogoDeArticulo(d.articulo.marca, d.articulo.modelo, tamano = 20.dp, tipo = d.articulo.tipo)
                Spacer(Modifier.width(8.dp))
                Text(
                    "${nombreTipo(d.articulo.tipo)} · ${d.articulo.marca} ${d.articulo.modelo}".trim(),
                    style = MaterialTheme.typography.bodyLarge,
                    color = Marca.GrisOscuro,
                )
            }
            d.articulo.imei?.let { Dato("IMEI", it) }
            d.articulo.placa?.let { Dato("Placa", it) }
            d.articulo.numeroMotor?.let { Dato("Motor", it) }
            d.articulo.numeroChasis?.let { Dato("Chasis", it) }
            d.articulo.consultaRunt
                ?.let { runCatching { ConsultaRunt.valueOf(it) }.getOrNull() }
                ?.let { ResultadoRunt(it, Modifier.padding(vertical = 4.dp)) }
            Dato("Avalúo", formatoPesos(d.articulo.valorAvaluo))
            Dato("Prestado", "${formatoPesos(d.empeno.monto)} el ${fechaCorta(d.empeno.fechaInicio.aFecha())}")
        }

        Tarjeta {
            SeccionFotos(
                guardadas = archivosFotos,
                pendientes = emptyList(),
                tipo = d.articulo.tipo,
                tomarFotos = tomarFotos,
                alQuitar = {},
                alVer = { verFoto = it },
                puedeAgregar = activo || enVenta,
            )
        }

        val ficha = leerFichaTecnica(d.articulo.fichaTecnica)
        val esCelular = d.articulo.tipo == "CELULAR"
        if (ficha.isNotEmpty() || (esCelular && d.articulo.modelo.isNotBlank())) {
            Tarjeta {
                if (ficha.isNotEmpty()) {
                    FichaTecnicaPlegable(
                        ficha,
                        nota = "Según imei.info, para este modelo.",
                        imagen = d.articulo.imagenReferencia?.let(almacen::archivo),
                    )
                }
                if (esCelular) BotonPreguntarTelefono(d.articulo.marca, d.articulo.modelo)
            }
        }

        Tarjeta {
            TituloSeccion("Cliente")
            Spacer(Modifier.height(8.dp))
            Text(d.cliente.nombre, style = MaterialTheme.typography.bodyLarge, color = Marca.GrisOscuro)
            if (d.cliente.cedula.isNotBlank()) Dato("Cédula", d.cliente.cedula)
            if (d.cliente.telefono.isNotBlank()) Dato("Celular", d.cliente.telefono)
        }

        Tarjeta {
            TituloSeccion("Pagos y movimientos")
            Spacer(Modifier.height(4.dp))
            d.movimientos.asReversed().forEachIndexed { i, m ->
                if (i > 0) HorizontalDivider(color = Marca.Linea)
                FilaMovimiento(m)
            }
        }

        if (activo) {
            TextButton(onClick = { alCorregir(d.empeno.id) }) { Text("Corregir datos del empeño", color = Marca.Azul) }
        }
        Spacer(Modifier.height(8.dp))
    }

    if (enviandoCuenta) {
        DialogoEnviarCuenta(d, archivosFotos, alCerrar = { enviandoCuenta = false }, alAvisar = alAvisar)
    }

    verFoto?.let { inicial ->
        VisorFotos(
            archivos = archivosFotos,
            inicial = inicial,
            fechas = d.fotos.map { it.fecha },
            alCerrar = { verFoto = null },
            alPortada = { i ->
                val foto = d.fotos[i]
                verFoto = null
                alcance.launch {
                    viewModel.ponerPortada(d.empeno.id, foto.id)
                    alAvisar("Esa foto es ahora la portada")
                    recargar++
                }
            },
        )
    }

    when (confirmando) {
        Confirmacion.Entregar -> Confirmar(
            titulo = "Pagar y entregar",
            texto = "Cobrar ${formatoPesos(d.deuda.total)}: intereses ${formatoPesos(d.deuda.interes)} + capital " +
                "${formatoPesos(d.deuda.capital)}.\n\nEl artículo se entrega y sale de la lista." +
                if (d.articulo.tipoBloqueo != "NINGUNO") " La clave del teléfono se borra." else "",
            boton = "Cobrar ${formatoPesos(d.deuda.total)}",
            trabajando = trabajando,
            alCancelar = { confirmando = null },
            alConfirmar = { ejecutar({ viewModel.pagarYEntregar(d.empeno.id, d.deuda.total) }, cierra = true) },
            fotos = archivosFotos,
        )
        Confirmacion.Renovar -> Confirmar(
            titulo = "Renovar",
            texto = "Cobrar ${formatoPesos(d.deuda.interes)} de intereses. Sigue debiendo ${formatoPesos(d.deuda.capital)} " +
                "y vence de nuevo el ${fechaCorta(LocalDate.now().plusDays(d.empeno.plazoDias.toLong()))}.",
            boton = "Cobrar ${formatoPesos(d.deuda.interes)}",
            trabajando = trabajando,
            alCancelar = { confirmando = null },
            alConfirmar = { ejecutar({ viewModel.renovar(d.empeno.id, d.deuda.interes) }) },
        )
        Confirmacion.Abonar -> DialogoAbono(
            detalle = d,
            trabajando = trabajando,
            alCancelar = { confirmando = null },
            alConfirmar = { abono -> ejecutar({ viewModel.abonar(d.empeno.id, abono, d.deuda.interes) }) },
        )
        Confirmacion.PasarAVenta -> Confirmar(
            titulo = "Pasar a venta",
            texto = "Venció el ${fechaCorta(d.vencimiento)} y ya pasaron los días de espera. " +
                "El artículo queda en venta; el cliente ya no puede recogerlo pagando.",
            boton = "Pasar a venta",
            trabajando = trabajando,
            alCancelar = { confirmando = null },
            alConfirmar = { ejecutar({ viewModel.pasarAVenta(d.empeno.id) }) },
        )
        Confirmacion.Vender -> DialogoVenta(
            trabajando = trabajando,
            alCancelar = { confirmando = null },
            alConfirmar = { precio -> ejecutar({ viewModel.registrarVenta(d.empeno.id, precio) }, cierra = true) },
        )
        null -> Unit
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

@Composable
private fun Dato(etiqueta: String, valor: String) {
    Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Text("$etiqueta: ", style = MaterialTheme.typography.bodyMedium, color = Marca.Suave)
        Text(valor, style = MaterialTheme.typography.bodyMedium, color = Marca.GrisOscuro)
    }
}

@Composable
private fun FilaMovimiento(m: MovimientoEntidad) {
    val sale = m.tipo == DetalleViewModel.PRESTAMO
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(nombreMovimiento(m.tipo), style = MaterialTheme.typography.bodyLarge, color = Marca.GrisOscuro)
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
private fun Confirmar(
    titulo: String,
    texto: String,
    boton: String,
    trabajando: Boolean,
    alCancelar: () -> Unit,
    alConfirmar: () -> Unit,
    fotos: List<File> = emptyList(),
) {
    AlertDialog(
        onDismissRequest = { if (!trabajando) alCancelar() },
        containerColor = Marca.Blanco,
        title = { Text(titulo, color = Marca.GrisOscuro) },
        text = {
            Column {
                Text(texto, color = Marca.GrisOscuro, style = MaterialTheme.typography.bodyLarge)
                if (fotos.isNotEmpty()) {
                    // Para comparar cómo llegó el artículo con cómo se entrega.
                    Spacer(Modifier.height(12.dp))
                    Text("Compáralo con las fotos de cuando llegó:", color = Marca.Suave, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        fotos.forEach { Miniatura(it, 64.dp) }
                    }
                }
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
private fun DialogoAbono(detalle: DetalleEmpeno, trabajando: Boolean, alCancelar: () -> Unit, alConfirmar: (Long) -> Unit) {
    var texto by remember { mutableStateOf("") }
    val abono = texto.toLongOrNull() ?: 0
    val total = detalle.deuda.interes + abono
    AlertDialog(
        onDismissRequest = { if (!trabajando) alCancelar() },
        containerColor = Marca.Blanco,
        title = { Text("Abonar", color = Marca.GrisOscuro) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Primero se cobran los intereses (${formatoPesos(detalle.deuda.interes)}) y lo demás baja el capital " +
                        "(${formatoPesos(detalle.deuda.capital)}).",
                    color = Marca.GrisOscuro,
                )
                Campo(
                    texto, { texto = it.filter(Char::isDigit).take(12) }, "Abono al capital",
                    prefijo = "$", transformacion = MilesConPuntos,
                    teclado = KeyboardOptions(keyboardType = KeyboardType.Number),
                    error = when {
                        abono >= detalle.deuda.capital -> "Eso es todo lo que debe: usa Pagar y entregar"
                        else -> null
                    },
                )
                if (abono in 1 until detalle.deuda.capital) {
                    Text(
                        "Cobrar ${formatoPesos(total)}. Queda debiendo ${formatoPesos(detalle.deuda.capital - abono)} de capital.",
                        color = Marca.GrisOscuro,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { alConfirmar(abono) },
                enabled = !trabajando && abono in 1 until detalle.deuda.capital,
            ) { Text(if (trabajando) "Guardando…" else "Cobrar ${formatoPesos(total)}", color = Marca.Azul) }
        },
        dismissButton = { TextButton(onClick = alCancelar, enabled = !trabajando) { Text("Cancelar", color = Marca.Azul) } },
    )
}

@Composable
private fun DialogoVenta(trabajando: Boolean, alCancelar: () -> Unit, alConfirmar: (Long?) -> Unit) {
    var texto by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { if (!trabajando) alCancelar() },
        containerColor = Marca.Blanco,
        title = { Text("Registrar venta", color = Marca.GrisOscuro) },
        text = {
            Campo(
                texto, { texto = it.filter(Char::isDigit).take(12) }, "Precio de venta (opcional)",
                prefijo = "$", transformacion = MilesConPuntos,
                teclado = KeyboardOptions(keyboardType = KeyboardType.Number),
                ayuda = "Para ver si se ganó o se perdió",
            )
        },
        confirmButton = {
            TextButton(onClick = { alConfirmar(texto.toLongOrNull()?.takeIf { it > 0 }) }, enabled = !trabajando) {
                Text(if (trabajando) "Guardando…" else "Vendido", color = Marca.Azul)
            }
        },
        dismissButton = { TextButton(onClick = alCancelar, enabled = !trabajando) { Text("Cancelar", color = Marca.Azul) } },
    )
}

fun nombreMovimiento(tipo: String): String = when (tipo) {
    DetalleViewModel.PRESTAMO -> "Préstamo"
    DetalleViewModel.INTERES -> "Intereses"
    DetalleViewModel.ABONO -> "Abono al capital"
    DetalleViewModel.PAGO_CAPITAL -> "Pago del capital"
    DetalleViewModel.VENTA -> "Venta"
    else -> tipo
}

fun nombreEstado(estado: String): String = when (estado) {
    DetalleViewModel.ENTREGADO -> "Pagado y entregado"
    DetalleViewModel.VENDIDO -> "Vendido"
    DetalleViewModel.EN_VENTA -> "En venta"
    else -> "Activo"
}

private fun Long.aFecha(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDate()
