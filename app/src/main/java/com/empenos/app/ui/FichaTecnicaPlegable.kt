package com.empenos.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.empenos.app.domain.resumenFichaTecnica
import com.empenos.app.ui.fotos.imagenDeArchivo
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.layout.ContentScale
import java.io.File
import com.empenos.app.ui.tema.Iconos
import com.empenos.app.ui.tema.Marca

/**
 * Ficha técnica del teléfono que se abre y se cierra tocándola. Cerrada muestra una línea de resumen;
 * abierta, todas las características. Se usa en el formulario y en el detalle del empeño.
 */
@Composable
fun FichaTecnicaPlegable(
    ficha: List<Pair<String, String>>,
    modifier: Modifier = Modifier,
    nota: String? = null,
    /** Imagen de catálogo del modelo; no es foto de este teléfono. */
    imagen: File? = null,
) {
    var abierta by rememberSaveable { mutableStateOf(false) }
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClickLabel = if (abierta) "Cerrar" else "Abrir") { abierta = !abierta }
                .semantics { stateDescription = if (abierta) "Abierta" else "Cerrada" }
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (imagen != null && !abierta) {
                ImagenModelo(imagen, Modifier.size(width = 36.dp, height = 56.dp))
                Spacer(Modifier.width(10.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    "Ficha técnica · ${ficha.size} datos",
                    color = Marca.GrisOscuro,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                )
                val resumen = resumenFichaTecnica(ficha)
                if (resumen.isNotBlank()) {
                    Text(resumen, color = Marca.Suave, style = MaterialTheme.typography.bodySmall)
                }
            }
            Icon(
                Iconos.Flecha,
                contentDescription = null,
                tint = Marca.Azul,
                modifier = Modifier.size(24.dp).rotate(if (abierta) 180f else 0f),
            )
        }
        AnimatedVisibility(abierta) {
            Column {
                if (imagen != null) {
                    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        ImagenModelo(imagen, Modifier.height(160.dp).width(90.dp))
                        Text(
                            "Imagen de referencia del modelo, no es foto de este teléfono.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Marca.Suave,
                        )
                    }
                }
                ficha.forEach { (etiqueta, valor) ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Text(etiqueta, Modifier.weight(0.42f), style = MaterialTheme.typography.bodyMedium, color = Marca.Suave)
                        Text(valor, Modifier.weight(0.58f), style = MaterialTheme.typography.bodyMedium, color = Marca.GrisOscuro)
                    }
                }
                nota?.let {
                    Spacer(Modifier.height(4.dp))
                    Text(it, style = MaterialTheme.typography.bodySmall, color = Marca.Suave)
                }
            }
        }
    }
}

@Composable
private fun ImagenModelo(archivo: File, modifier: Modifier) {
    val imagen by imagenDeArchivo(archivo, 400)
    Box(modifier, contentAlignment = Alignment.Center) {
        imagen?.let { Image(it, contentDescription = "Imagen de referencia del modelo", contentScale = ContentScale.Fit) }
    }
}
