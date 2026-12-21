package com.empenos.app.ui.lista

import androidx.compose.ui.platform.LocalContext
import com.empenos.app.ui.fotos.Miniatura
import com.empenos.app.ui.fotos.almacenFotos
import com.empenos.app.ui.tema.LogoDeArticulo
import com.empenos.app.ui.tema.LogosImagen
import com.empenos.app.ui.tema.hayLogoDeMarca
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.empenos.app.domain.Alerta
import com.empenos.app.ui.contarAlertas
import com.empenos.app.ui.formatoPesos
import com.empenos.app.ui.nombreTipo
import com.empenos.app.ui.tema.Campo
import com.empenos.app.ui.tema.Iconos
import com.empenos.app.ui.tema.Marca
import com.empenos.app.ui.tema.SelectorOpciones
import com.empenos.app.ui.tema.Tarjeta
import com.empenos.app.ui.textoVencimiento
import java.time.LocalDate

@Composable
fun ListaScreen(
    viewModel: ListaViewModel,
    alIrARegistro: () -> Unit,
    modifier: Modifier = Modifier,
    alEditar: (Long) -> Unit = {},
    version: Int = 0,
    /** Filtro que pide la notificación de vencimientos; se usa una vez. */
    filtroPedido: Alerta? = null,
    alUsarFiltro: () -> Unit = {},
) {
    var busqueda by rememberSaveable { mutableStateOf("") }
    var cargado by remember { mutableStateOf(false) }
    val filas by viewModel.empenos.collectAsState()
    val foco = LocalFocusManager.current
    val teclado = LocalSoftwareKeyboardController.current
    val hoy = LocalDate.now()
    var filtroTipo by rememberSaveable { mutableStateOf<String?>(null) }
    var filtroAlerta by rememberSaveable { mutableStateOf<Alerta?>(null) }
    LaunchedEffect(filtroPedido) {
        if (filtroPedido != null) {
            busqueda = ""; filtroTipo = null; filtroAlerta = filtroPedido
            alUsarFiltro()
        }
    }
    // Con búsqueda o filtros puestos, atrás primero los quita y muestra todo.
    BackHandler(enabled = busqueda.isNotEmpty() || filtroTipo != null || filtroAlerta != null) {
        // Primero se suelta el campo y se esconde el teclado; si no, el teclado vuelve a salir y otro atrás se pierde.
        foco.clearFocus(force = true)
        teclado?.hide()
        busqueda = ""; filtroTipo = null; filtroAlerta = null
    }
    // Las cifras del resumen cuentan según el tipo elegido; la lista además aplica el estado.
    val delTipo = filtrarEmpenos(filas, filtroTipo, alerta = null)
    val visibles = filtrarEmpenos(filas, filtroTipo, filtroAlerta)

    // "version" cambia al deshacer un eliminado, para que la lista se vuelva a leer.
    LaunchedEffect(busqueda, version) {
        viewModel.cargar(busqueda)
        cargado = true
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Text(
                "Empeños activos",
                style = MaterialTheme.typography.titleLarge,
                color = Marca.GrisOscuro,
                modifier = Modifier.semantics { heading() },
            )
        }
        item {
            Campo(
                valor = busqueda,
                alCambiar = { busqueda = it },
                etiqueta = "Nombre, cédula, IMEI, placa o tiquete",
                teclado = KeyboardOptions(imeAction = ImeAction.Search),
                acciones = KeyboardActions(onSearch = { foco.clearFocus() }),
                iconoInicio = { Icon(Iconos.Buscar, contentDescription = null) },
                iconoFinal = if (busqueda.isNotEmpty()) {
                    {
                        IconButton(onClick = { busqueda = "" }) {
                            Icon(Iconos.Cerrar, contentDescription = "Borrar búsqueda")
                        }
                    }
                } else {
                    null
                },
            )
        }

        if (filas.isNotEmpty()) {
            item {
                SelectorOpciones(
                    opciones = listOf(TODOS, "CELULAR", "MOTO", "BICICLETA"),
                    elegida = filtroTipo ?: TODOS,
                    alElegir = { filtroTipo = it.takeIf { opcion -> opcion != TODOS } },
                    texto = { if (it == TODOS) "Todos" else NOMBRE_CORTO.getValue(it) },
                )
            }
            item {
                Resumen(
                    alertas = delTipo.map { it.alerta },
                    elegida = filtroAlerta,
                    alTocar = { alerta -> filtroAlerta = if (filtroAlerta == alerta) null else alerta },
                )
            }
        }

        when {
            !cargado -> Unit
            filas.isEmpty() && busqueda.isBlank() -> item {
                Vacio(
                    titulo = "Aún no hay empeños activos",
                    detalle = "Cuando registres uno aparecerá aquí, con los vencidos de primeros.",
                    accion = "Registrar empeño",
                    alAccion = alIrARegistro,
                )
            }
            filas.isEmpty() -> item {
                Vacio(
                    titulo = "Sin resultados",
                    detalle = "Nada coincide con “$busqueda”. Revisa el número o busca por otro dato.",
                    accion = "Borrar búsqueda",
                    alAccion = { busqueda = "" },
                )
            }
            visibles.isEmpty() -> item {
                Vacio(
                    titulo = "Nada con este filtro",
                    detalle = "No hay empeños que cumplan lo que elegiste.",
                    accion = "Ver todos",
                    alAccion = { filtroTipo = null; filtroAlerta = null },
                )
            }
            else -> items(visibles, key = { it.id }) { fila -> TarjetaEmpeno(fila, hoy, conTipo = filtroTipo == null) { alEditar(fila.id) } }
        }
    }
}

private const val TODOS = "TODOS"
private val NOMBRE_CORTO = mapOf("CELULAR" to "Celular", "MOTO" to "Moto", "BICICLETA" to "Bici")

/**
 * Tres cifras arriba de la lista: vencidos, por vencer y vigentes.
 * Tocar una muestra solo esos empeños; tocarla otra vez vuelve a mostrar todos.
 */
@Composable
private fun Resumen(alertas: List<Alerta>, elegida: Alerta?, alTocar: (Alerta) -> Unit) {
    val conteo = contarAlertas(alertas)
    Tarjeta {
        Row(modifier = Modifier.fillMaxWidth().selectableGroup()) {
            Cifra("Vencidos", conteo.vencidos, Marca.ErrorTexto, elegida == Alerta.VENCIDO, Modifier.weight(1f)) {
                alTocar(Alerta.VENCIDO)
            }
            Cifra("Por vencer", conteo.porVencer, Marca.AvisoTexto, elegida == Alerta.PROXIMO_VENCIMIENTO, Modifier.weight(1f)) {
                alTocar(Alerta.PROXIMO_VENCIMIENTO)
            }
            Cifra("Vigentes", conteo.vigentes, Marca.ExitoTexto, elegida == Alerta.NINGUNA, Modifier.weight(1f)) {
                alTocar(Alerta.NINGUNA)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            if (elegida == null) "Toca una cifra para ver solo esos, o un empeño para cobrarlo o corregirlo." else "Toca la cifra otra vez para ver todos.",
            style = MaterialTheme.typography.bodySmall,
            color = Marca.Suave,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun Cifra(texto: String, valor: Int, color: Color, elegida: Boolean, modifier: Modifier, alTocar: () -> Unit) {
    val forma = RoundedCornerShape(5.dp)
    Column(
        modifier = modifier
            .padding(horizontal = 4.dp)
            .background(if (elegida) Marca.GrisClaro else Color.Transparent, forma)
            .border(2.dp, if (elegida) Marca.Azul else Color.Transparent, forma)
            .selectable(selected = elegida, role = Role.Tab, onClick = alTocar)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(valor.toString(), style = MaterialTheme.typography.titleLarge, color = if (valor == 0) Marca.Suave else color)
        Text(texto, style = MaterialTheme.typography.bodySmall, color = Marca.Suave)
    }
}

@Composable
private fun TarjetaEmpeno(fila: FilaEmpeno, hoy: LocalDate, conTipo: Boolean, alTocar: () -> Unit) {
    val colorEstado = when (fila.alerta) {
        Alerta.VENCIDO -> Marca.ErrorTexto
        Alerta.PROXIMO_VENCIMIENTO -> Marca.AvisoTexto
        Alerta.NINGUNA -> Marca.ExitoTexto
    }
    // El tipo (Celular, Moto, Bici) solo se escribe en "Todos": si ya se eligió la categoría, sobra.
    val articulo = listOf(if (conTipo) nombreTipo(fila.tipo.ifBlank { fila.descripcion.substringBefore(' ') }) else "")
        .plus(fila.descripcion.substringAfter(' ', ""))
        .filter { it.isNotBlank() }
        .joinToString(" · ")

    Tarjeta(alTocar = alTocar, etiquetaToque = "Ver empeño y cobrar") {
        Row(verticalAlignment = Alignment.Top) {
            // Con foto de portada se reconoce el artículo de un vistazo; sin ella, el logo de la marca.
            if (fila.portada != null) {
                val contexto = LocalContext.current
                val almacen = remember { almacenFotos(contexto) }
                Miniatura(almacen.archivo(fila.portada), 48.dp, modifier = Modifier.padding(end = 12.dp))
            } else {
                LogoDeArticulo(fila.marca, fila.modelo, modifier = Modifier.padding(top = 2.dp, end = 10.dp), tamano = 22.dp, tipo = fila.tipo)
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.Top) {
                    // Con foto, el logo de la marca va pequeño junto al nombre. Sin logo no se pone nada:
                    // el tipo ya está escrito.
                    if (fila.portada != null && (LogosImagen.deModelo(fila.modelo) != null || hayLogoDeMarca(fila.marca))) {
                        LogoDeArticulo(fila.marca, fila.modelo, modifier = Modifier.padding(top = 5.dp, end = 6.dp), tamano = 14.dp)
                    }
                    // Hasta dos líneas: los nombres de celulares suelen ser largos y deben leerse completos.
                    Text(
                        articulo,
                        style = MaterialTheme.typography.titleMedium,
                        color = Marca.GrisOscuro,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    fila.nombreCliente.trim() + fila.cedula.takeIf { it.isNotBlank() }?.let { " · CC $it" }.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Marca.Suave,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    formatoPesos(fila.debeHoy),
                    style = MaterialTheme.typography.titleMedium,
                    color = Marca.GrisOscuro,
                )
                Text(
                    if (fila.enVenta) "prestado" else "debe hoy",
                    style = MaterialTheme.typography.bodySmall,
                    color = Marca.Suave,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = Marca.Linea)
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (fila.alerta == Alerta.NINGUNA) Iconos.Reloj else Iconos.Alerta,
                contentDescription = null,
                tint = colorEstado,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                if (fila.enVenta) "En venta" else textoVencimiento(fila.vencimiento, hoy),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colorEstado,
                modifier = Modifier.weight(1f),
            )
            Text(
                buildString {
                    append("Tiquete ${fila.id}")
                    fila.imei?.takeLast(4)?.let { append(" · IMEI …$it") }
                    fila.placa?.let { append(" · Placa $it") }
                },
                style = MaterialTheme.typography.bodySmall,
                color = Marca.Suave,
            )
        }
    }
}

@Composable
private fun Vacio(titulo: String, detalle: String, accion: String, alAccion: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 40.dp, start = 16.dp, end = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Iconos.Lista, contentDescription = null, tint = Marca.Suave, modifier = Modifier.size(40.dp))
        Spacer(Modifier.height(12.dp))
        Text(titulo, style = MaterialTheme.typography.titleMedium, color = Marca.GrisOscuro, textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text(detalle, style = MaterialTheme.typography.bodyMedium, color = Marca.Suave, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = alAccion) { Text(accion) }
    }
}
