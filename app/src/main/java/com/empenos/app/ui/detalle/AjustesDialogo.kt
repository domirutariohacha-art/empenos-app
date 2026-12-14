package com.empenos.app.ui.detalle

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.empenos.app.seguridad.AjustesCobro
import com.empenos.app.ui.tema.Campo
import com.empenos.app.ui.tema.Marca

/** Tasa mensual de los empeños nuevos y días de espera antes de poder pasar a venta. */
@Composable
fun AjustesDialogo(ajustes: AjustesCobro, alCerrar: (guardado: Boolean) -> Unit) {
    var tasa by remember { mutableStateOf(ajustes.tasa.toString()) }
    var espera by remember { mutableStateOf(ajustes.diasEspera.toString()) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = { alCerrar(false) },
        containerColor = Marca.Blanco,
        title = { Text("Ajustes de cobro", color = Marca.GrisOscuro) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Campo(
                    tasa, { tasa = it.filter(Char::isDigit).take(3); error = null }, "Interés mensual",
                    iconoFinal = { Text("%  ", color = Marca.Suave) },
                    ayuda = "Solo afecta a los empeños nuevos",
                    teclado = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                Campo(
                    espera, { espera = it.filter(Char::isDigit).take(3); error = null }, "Días de espera",
                    ayuda = "Después del vencimiento, antes de poder pasar a venta",
                    teclado = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                error?.let { Text(it, color = Marca.ErrorTexto, style = MaterialTheme.typography.bodyMedium) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                error = ajustes.guardar(tasa.toIntOrNull() ?: 0, espera.toIntOrNull() ?: -1)
                if (error == null) alCerrar(true)
            }) { Text("Guardar", color = Marca.Azul) }
        },
        dismissButton = { TextButton(onClick = { alCerrar(false) }) { Text("Cancelar", color = Marca.Azul) } },
    )
}
