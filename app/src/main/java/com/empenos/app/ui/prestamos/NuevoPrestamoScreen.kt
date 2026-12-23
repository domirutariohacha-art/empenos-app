package com.empenos.app.ui.prestamos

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
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import android.graphics.BitmapFactory
import com.empenos.app.ui.fotos.Miniatura
import com.empenos.app.ui.fotos.almacenFotos
import com.empenos.app.ui.fotos.rememberTomarFotos
import com.empenos.app.compartir.limpiarCelular
import com.empenos.app.ui.fechaCorta
import com.empenos.app.ui.tema.BotonPrincipal
import com.empenos.app.ui.tema.Campo
import com.empenos.app.ui.tema.Marca
import com.empenos.app.ui.tema.MilesConPuntos
import com.empenos.app.ui.tema.SelectorOpciones
import com.empenos.app.ui.tema.Tarjeta
import com.empenos.app.ui.tema.TituloSeccion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID

private val Redondeo = RoundedCornerShape(5.dp)

/** Formulario para anotar un préstamo. Solo piden nombre, monto y fecha; lo demás es opcional. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NuevoPrestamoScreen(
    viewModel: PrestamosViewModel,
    tasaInicial: Int,
    alGuardar: (Long, String) -> Unit,
    alAvisar: (String) -> Unit,
) {
    val contexto = LocalContext.current
    val almacen = remember { almacenFotos(contexto) }
    val alcance = rememberCoroutineScope()
    var lado by rememberSaveable { mutableStateOf(ME_DEBEN) }
    var nombre by rememberSaveable { mutableStateOf("") }
    var monto by rememberSaveable { mutableStateOf("") }
    var dia by rememberSaveable { mutableStateOf(LocalDate.now().toEpochDay()) }
    var tasa by rememberSaveable { mutableStateOf(tasaInicial.toString()) }
    var plazo by rememberSaveable { mutableStateOf("30") }
    var celular by rememberSaveable { mutableStateOf("") }
    var nota by rememberSaveable { mutableStateOf("") }
    var foto by rememberSaveable { mutableStateOf<String?>(null) }
    var firma by rememberSaveable { mutableStateOf<String?>(null) }
    var firmando by remember { mutableStateOf(false) }
    var eligiendoFecha by remember { mutableStateOf(false) }
    var faltan by remember { mutableStateOf<List<CampoPrestamo>>(emptyList()) }
    var guardando by remember { mutableStateOf(false) }

    val inicio = LocalDate.ofEpochDay(dia)
    val plazoDias = plazo.toIntOrNull()?.coerceIn(1, 365) ?: 30
    val tomarFoto = rememberTomarFotos(faltan = 1, alAgregar = { foto = it.firstOrNull() ?: foto }, alError = alAvisar)

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            "Nuevo préstamo",
            style = MaterialTheme.typography.headlineSmall,
            color = Marca.GrisOscuro,
            modifier = Modifier.semantics { heading() },
        )
        SelectorOpciones(
            listOf(ME_DEBEN, YO_DEBO), lado, { lado = it },
            texto = { if (it == ME_DEBEN) "Yo le presté" else "Me prestaron" },
        )
        if (faltan.isNotEmpty()) {
            Text(
                "Falta llenar o corregir: ${faltan.joinToString(", ") { it.etiqueta }}",
                color = Marca.ErrorTexto,
                style = MaterialTheme.typography.bodyMedium,
            )
        }

        Tarjeta {
            TituloSeccion(if (lado == ME_DEBEN) "A quién le presté" else "Quién me prestó")
            Spacer(Modifier.height(8.dp))
            Campo(
                nombre, { nombre = it.take(80) }, "Nombre y apellido",
                error = if (CampoPrestamo.NOMBRE in faltan && nombre.isBlank()) "Escribe el nombre" else null,
                teclado = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            )
            Campo(
                celular, { celular = limpiarCelular(it) }, "Celular (opcional)",
                ayuda = "Para escribirle o llamarlo desde el préstamo",
                teclado = KeyboardOptions(keyboardType = KeyboardType.Phone),
            )
        }

        Tarjeta {
            TituloSeccion("La plata")
            Spacer(Modifier.height(8.dp))
            Campo(
                monto, { monto = it.filter(Char::isDigit).take(12) }, "Monto",
                prefijo = "$", transformacion = MilesConPuntos,
                teclado = KeyboardOptions(keyboardType = KeyboardType.Number),
                error = if (CampoPrestamo.MONTO in faltan && (monto.toLongOrNull() ?: 0) <= 0) "Escribe cuánto fue" else null,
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
                    ayuda = "Puede ser 0",
                    error = errorTasa(tasa),
                )
                Campo(
                    plazo, { plazo = it.filter(Char::isDigit).take(3) }, "Plazo (días)",
                    modifier = Modifier.weight(1f),
                    teclado = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            }
            Text("Vence el ${fechaCorta(inicio.plusDays(plazoDias.toLong()))}", color = Marca.Suave, style = MaterialTheme.typography.bodyMedium)
        }

        Tarjeta {
            TituloSeccion("Opcional")
            Spacer(Modifier.height(8.dp))
            Campo(nota, { nota = it.take(200) }, "Nota (por ejemplo: por Nequi)")
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                foto?.let { Miniatura(almacen.archivo(it), 56.dp) }
                OutlinedButton(onClick = tomarFoto.tomar, shape = Redondeo, modifier = Modifier.weight(1f).height(48.dp)) {
                    Text(if (foto == null) "Tomar foto" else "Otra foto", color = Marca.Azul)
                }
                OutlinedButton(onClick = tomarFoto.elegir, shape = Redondeo, modifier = Modifier.weight(1f).height(48.dp)) {
                    Text("Galería", color = Marca.Azul)
                }
            }
            Spacer(Modifier.height(8.dp))
            firma?.let { nombreFirma ->
                val imagen = remember(nombreFirma) { BitmapFactory.decodeFile(almacen.archivo(nombreFirma).path)?.asImageBitmap() }
                imagen?.let {
                    Image(
                        it, contentDescription = "Firma",
                        modifier = Modifier.fillMaxWidth().height(90.dp).border(1.dp, Marca.Linea, Redondeo),
                    )
                }
            }
            OutlinedButton(onClick = { firmando = true }, shape = Redondeo, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                Text(if (firma == null) "Firmar con el dedo" else "Firmar de nuevo", color = Marca.Azul)
            }
        }

        BotonPrincipal(
            "Guardar préstamo",
            cargando = guardando,
            textoCargando = "Guardando…",
            alPulsar = guardar@{
                // Dos toques seguidos no guardan dos veces: el botón tarda un instante en verse apagado.
                if (guardando || errorTasa(tasa) != null) return@guardar
                val datos = DatosPrestamo(
                    lado = lado, nombre = nombre, celular = celular, monto = monto.toLongOrNull() ?: 0,
                    tasa = tasa.toIntOrNull()?.coerceIn(0, 100) ?: 0, plazoDias = plazoDias, inicio = inicio,
                    nota = nota, foto = foto, firma = firma,
                )
                faltan = camposPrestamo(datos)
                if (faltan.isEmpty()) {
                    guardando = true
                    alcance.launch {
                        val id = viewModel.crear(datos)
                        guardando = false
                        alGuardar(id, datos.lado)
                        nombre = ""; monto = ""; celular = ""; nota = ""; foto = null; firma = null
                        dia = LocalDate.now().toEpochDay(); tasa = tasaInicial.toString(); plazo = "30"
                    }
                }
            },
        )
        Spacer(Modifier.height(8.dp))
    }

    if (firmando) {
        PanelFirma(
            alListo = { trazos, ancho, alto ->
                firmando = false
                alcance.launch {
                    val nombreArchivo = "firma-${UUID.randomUUID()}.png"
                    val guardada = withContext(Dispatchers.IO) {
                        guardarFirma(trazos, ancho, alto, almacen.archivo(nombreArchivo))
                    }
                    if (guardada != null) {
                        // La firma anterior todavía no se guardó en ningún préstamo: se borra para no dejar basura.
                        firma?.let { vieja -> withContext(Dispatchers.IO) { almacen.archivo(vieja).delete() } }
                        firma = nombreArchivo
                    }
                }
            },
            alCancelar = { firmando = false },
        )
    }

    if (eligiendoFecha) {
        ElegirFecha(inicio, alElegir = { dia = it.toEpochDay() }, alCerrar = { eligiendoFecha = false })
    }
}

/** Calendario para elegir el día del préstamo. No deja fechas después de hoy. */
@Composable
internal fun ElegirFecha(actual: LocalDate, alElegir: (LocalDate) -> Unit, alCerrar: () -> Unit) {
    val estado = rememberDatePickerState(
        initialSelectedDateMillis = actual.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
    )
    DatePickerDialog(
        onDismissRequest = alCerrar,
        confirmButton = {
            TextButton(onClick = {
                estado.selectedDateMillis?.let {
                    val elegida = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                    alElegir(minOf(elegida, LocalDate.now()))
                }
                alCerrar()
            }) { Text("Listo", color = Marca.Azul) }
        },
        dismissButton = { TextButton(onClick = alCerrar) { Text("Cancelar", color = Marca.Azul) } },
    ) { DatePicker(estado) }
}

/** Archivo de la firma o de la foto dentro de la carpeta de fotos. */
internal fun archivoDe(contexto: android.content.Context, nombre: String?): File? =
    nombre?.let { almacenFotos(contexto).archivo(it) }
