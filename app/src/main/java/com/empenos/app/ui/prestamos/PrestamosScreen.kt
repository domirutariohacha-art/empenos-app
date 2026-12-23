package com.empenos.app.ui.prestamos

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.empenos.app.domain.Alerta
import com.empenos.app.ui.fotos.Miniatura
import com.empenos.app.ui.fotos.almacenFotos
import com.empenos.app.ui.formatoPesos
import com.empenos.app.ui.tema.Marca
import com.empenos.app.ui.tema.SelectorOpciones
import com.empenos.app.ui.tema.Tarjeta
import com.empenos.app.ui.tema.TituloSeccion
import com.empenos.app.ui.textoVencimiento
import java.time.LocalDate
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import com.empenos.app.ui.tema.Campo
import com.empenos.app.ui.tema.Iconos

/** Lista de préstamos activos de un lado (Me deben / Yo debo), con el total de ese lado arriba. */
@Composable
fun PrestamosScreen(
    viewModel: PrestamosViewModel,
    alAbrir: (Long) -> Unit,
    alNuevo: () -> Unit,
    version: Int = 0,
) {
    var lado by rememberSaveable { mutableStateOf(ME_DEBEN) }
    var filas by remember { mutableStateOf<List<FilaPrestamo>?>(null) }
    var totalOtro by remember { mutableStateOf(0L) }
    val contexto = LocalContext.current
    val almacen = remember { almacenFotos(contexto) }
    LaunchedEffect(lado, version) {
        filas = viewModel.lista(lado)
        totalOtro = viewModel.total(if (lado == ME_DEBEN) YO_DEBO else ME_DEBEN)
    }
    var busqueda by rememberSaveable { mutableStateOf("") }
    val foco = LocalFocusManager.current
    val t = textosLado(lado)
    val hoy = LocalDate.now()

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                "Préstamos",
                style = MaterialTheme.typography.headlineSmall,
                color = Marca.GrisOscuro,
                modifier = Modifier.semantics { heading() },
            )
        }
        item {
            SelectorOpciones(listOf(ME_DEBEN, YO_DEBO), lado, { lado = it }, texto = { textosLado(it).titulo })
        }
        val todas = filas
        val lista = todas?.let { filtrarPrestamos(it, busqueda) }
        item {
            Tarjeta {
                TituloSeccion(if (lado == ME_DEBEN) "Me deben en total" else "Debo en total")
                Spacer(Modifier.height(6.dp))
                Text(
                    formatoPesos(todas?.sumOf { it.debe.total } ?: 0),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = Marca.GrisOscuro,
                )
                val otro = if (lado == ME_DEBEN) "Yo debo" else "Me deben"
                Text("$otro: ${formatoPesos(totalOtro)}", style = MaterialTheme.typography.bodyMedium, color = Marca.Suave)
            }
        }
        if (!todas.isNullOrEmpty()) {
            item {
                Campo(
                    valor = busqueda,
                    alCambiar = { busqueda = it.take(60) },
                    etiqueta = "Buscar por nombre o celular",
                    teclado = KeyboardOptions(imeAction = ImeAction.Search),
                    acciones = KeyboardActions(onSearch = { foco.clearFocus() }),
                    iconoInicio = { Icon(Iconos.Buscar, contentDescription = null) },
                    iconoFinal = if (busqueda.isNotEmpty()) {
                        { IconButton(onClick = { busqueda = "" }) { Icon(Iconos.Cerrar, contentDescription = "Borrar búsqueda") } }
                    } else {
                        null
                    },
                )
            }
        }
        if (!todas.isNullOrEmpty() && lista.isNullOrEmpty()) {
            item {
                Text(
                    "Nadie se llama así ni tiene ese celular.",
                    color = Marca.GrisOscuro, style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(vertical = 16.dp),
                )
            }
        }
        if (todas != null && todas.isEmpty()) {
            item {
                Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        if (lado == ME_DEBEN) "Nadie te debe por ahora." else "No le debes a nadie por ahora.",
                        color = Marca.GrisOscuro,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    TextButton(onClick = alNuevo) { Text("Anotar un préstamo", color = Marca.Azul) }
                }
            }
        }
        items(lista.orEmpty(), key = { it.prestamo.id }) { f ->
            Tarjeta(alTocar = { alAbrir(f.prestamo.id) }, etiquetaToque = "Abrir el préstamo de ${f.prestamo.nombre}") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    f.prestamo.foto?.let { Miniatura(almacen.archivo(it), 48.dp, modifier = Modifier.padding(end = 12.dp)) }
                    Column(Modifier.weight(1f)) {
                        Text(
                            f.prestamo.nombre,
                            style = MaterialTheme.typography.titleMedium,
                            color = Marca.GrisOscuro,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "${t.debe} hoy ${formatoPesos(f.debe.total)}",
                            style = MaterialTheme.typography.bodyLarge,
                            color = Marca.GrisOscuro,
                        )
                        Text(
                            textoVencimiento(f.vence, hoy),
                            style = MaterialTheme.typography.bodyMedium,
                            color = when (f.alerta) {
                                Alerta.VENCIDO -> Marca.ErrorTexto
                                Alerta.PROXIMO_VENCIMIENTO -> Marca.AvisoTexto
                                Alerta.NINGUNA -> Marca.Suave
                            },
                        )
                    }
                }
            }
        }
    }
}
