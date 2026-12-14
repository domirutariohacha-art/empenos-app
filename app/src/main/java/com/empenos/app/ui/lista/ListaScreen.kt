package com.empenos.app.ui.lista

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
import com.empenos.app.ui.tema.Tarjeta
import com.empenos.app.ui.textoVencimiento
import java.time.LocalDate

@Composable
fun ListaScreen(
    viewModel: ListaViewModel,
    alIrARegistro: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var busqueda by rememberSaveable { mutableStateOf("") }
    var cargado by remember { mutableStateOf(false) }
    val filas by viewModel.empenos.collectAsState()
    val foco = LocalFocusManager.current
    val hoy = LocalDate.now()

    LaunchedEffect(busqueda) {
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
                etiqueta = "Nombre, cédula, IMEI o tiquete",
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

        if (busqueda.isBlank() && filas.isNotEmpty()) {
            item { Resumen(filas.map { it.alerta }) }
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
            else -> items(filas, key = { it.id }) { fila -> TarjetaEmpeno(fila, hoy) }
        }
    }
}

/** Tres cifras arriba de la lista: cuántos vencidos, por vencer y vigentes. */
@Composable
private fun Resumen(alertas: List<Alerta>) {
    val conteo = contarAlertas(alertas)
    Tarjeta {
        Row(modifier = Modifier.fillMaxWidth()) {
            Cifra("Vencidos", conteo.vencidos, Marca.ErrorTexto, Modifier.weight(1f))
            Cifra("Por vencer", conteo.porVencer, Marca.AvisoTexto, Modifier.weight(1f))
            Cifra("Vigentes", conteo.vigentes, Marca.ExitoTexto, Modifier.weight(1f))
        }
    }
}

@Composable
private fun Cifra(texto: String, valor: Int, color: Color, modifier: Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(valor.toString(), style = MaterialTheme.typography.titleLarge, color = if (valor == 0) Marca.Suave else color)
        Text(texto, style = MaterialTheme.typography.bodySmall, color = Marca.Suave)
    }
}

@Composable
private fun TarjetaEmpeno(fila: FilaEmpeno, hoy: LocalDate) {
    val colorEstado = when (fila.alerta) {
        Alerta.VENCIDO -> Marca.ErrorTexto
        Alerta.PROXIMO_VENCIMIENTO -> Marca.AvisoTexto
        Alerta.NINGUNA -> Marca.ExitoTexto
    }
    val articulo = listOf(nombreTipo(fila.tipo.ifBlank { fila.descripcion.substringBefore(' ') }))
        .plus(fila.descripcion.substringAfter(' ', ""))
        .filter { it.isNotBlank() }
        .joinToString(" · ")

    Tarjeta {
        Row(verticalAlignment = Alignment.Top) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    articulo,
                    style = MaterialTheme.typography.titleMedium,
                    color = Marca.GrisOscuro,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${fila.nombreCliente.trim()} · CC ${fila.cedula}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Marca.Suave,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                formatoPesos(fila.monto),
                style = MaterialTheme.typography.titleMedium,
                color = Marca.GrisOscuro,
            )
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
                textoVencimiento(fila.vencimiento, hoy),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colorEstado,
                modifier = Modifier.weight(1f),
            )
            Text(
                buildString {
                    append("Tiquete ${fila.id}")
                    fila.imei?.takeLast(4)?.let { append(" · IMEI …$it") }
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
