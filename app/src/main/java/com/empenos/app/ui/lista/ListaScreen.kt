package com.empenos.app.ui.lista

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.empenos.app.domain.Alerta

@Composable
fun ListaScreen(viewModel: ListaViewModel, modifier: Modifier = Modifier) {
    var busqueda by remember { mutableStateOf("") }
    val filas by viewModel.empenos.collectAsState()

    LaunchedEffect(busqueda) { viewModel.cargar(busqueda) }

    Column(modifier = modifier.fillMaxWidth().padding(16.dp)) {
        Text("Empeños activos", style = MaterialTheme.typography.headlineSmall)
        OutlinedTextField(
            value = busqueda,
            onValueChange = { busqueda = it },
            label = { Text("Buscar por IMEI, cédula, nombre o tiquete") },
            modifier = Modifier.fillMaxWidth(),
        )
        LazyColumn(modifier = Modifier.fillMaxWidth()) {
            items(filas, key = { it.id }) { fila ->
                Card(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("Tiquete ${fila.id} · ${fila.descripcion}")
                        Text("${fila.nombreCliente} · ${fila.cedula}")
                        Text("Vence: ${fila.vencimiento}")
                        Text(
                            etiqueta(fila.alerta),
                            color = if (fila.alerta == Alerta.VENCIDO) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        )
                    }
                }
            }
        }
    }
}

private fun etiqueta(alerta: Alerta): String = when (alerta) {
    Alerta.VENCIDO -> "VENCIDO"
    Alerta.PROXIMO_VENCIMIENTO -> "Vence en 7 días o menos"
    Alerta.NINGUNA -> "Vigente"
}
