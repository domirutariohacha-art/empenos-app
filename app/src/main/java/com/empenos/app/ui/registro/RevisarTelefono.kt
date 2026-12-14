package com.empenos.app.ui.registro

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.empenos.app.ui.FilaPreguntarTelefono
import com.empenos.app.ui.puedePreguntar
import com.empenos.app.ui.tema.Iconos
import com.empenos.app.ui.tema.Marca

/** Herramientas para revisar el teléfono. Cada una abre su propia hoja. */
enum class Herramienta { COLOMBIA, IMEI_INFO, PREGUNTAR }

/** Una sola fila en el formulario en vez de las tres herramientas: abre la hoja para elegir. */
@Composable
fun BotonRevisarTelefono(activo: Boolean, alTocar: () -> Unit) {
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
        Column(Modifier.weight(1f)) {
            Text(
                "Revisar este teléfono",
                color = Marca.Azul,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
            )
            Text(
                if (activo) "IMEI Colombia, imei.info y preguntas a la IA" else "Escribe los 15 dígitos del IMEI",
                color = Marca.Suave,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Icon(Iconos.Flecha, contentDescription = null, tint = Marca.Azul, modifier = Modifier.size(22.dp).rotate(-90f))
    }
}

/** Las tres herramientas, una debajo de otra. Sirve en la hoja del formulario y en la pestaña Más. */
@Composable
fun ListaHerramientas(imeiCompleto: Boolean, marca: String, modelo: String, alElegir: (Herramienta) -> Unit) {
    Column {
        BotonImeiColombia(activo = imeiCompleto) { alElegir(Herramienta.COLOMBIA) }
        BotonImeiInfo(activo = imeiCompleto) { alElegir(Herramienta.IMEI_INFO) }
        if (com.empenos.app.ui.LocalPreguntas.current != null) {
            FilaPreguntarTelefono(activo = puedePreguntar(marca, modelo), alTocar = { alElegir(Herramienta.PREGUNTAR) })
        }
    }
}

/** Hoja corta para elegir la herramienta. Al elegir, se cierra y se abre la de la herramienta. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HojaRevisarTelefono(imei: String, marca: String, modelo: String, alElegir: (Herramienta) -> Unit, alCerrar: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = alCerrar,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Marca.Blanco,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
            Text("Revisar este teléfono", color = Marca.GrisOscuro, style = MaterialTheme.typography.titleMedium)
            Text(
                listOf("IMEI $imei", "$marca $modelo".trim()).filter { it.isNotBlank() }.joinToString(" · "),
                color = Marca.Suave,
                style = MaterialTheme.typography.bodySmall,
            )
            Spacer(Modifier.size(8.dp))
            ListaHerramientas(imeiCompleto = imei.length == 15, marca = marca, modelo = modelo, alElegir = alElegir)
        }
    }
}
