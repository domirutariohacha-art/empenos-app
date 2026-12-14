package com.empenos.app.ui.fotos

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.empenos.app.fotos.MAXIMO_FOTOS
import com.empenos.app.ui.tema.Iconos
import com.empenos.app.ui.tema.Marca
import com.empenos.app.ui.tema.TituloSeccion
import java.io.File

private val TAMANO = 76.dp

/** Qué conviene fotografiar según el tipo de artículo. */
fun sugerenciaFotos(tipo: String): String = when (tipo) {
    "MOTO" -> "Toma los dos lados, el tablero con el kilometraje y la placa."
    "BICICLETA" -> "Toma los dos lados y el número del marco."
    else -> "Toma el frente, atrás, la pantalla prendida y los golpes o rayones."
}

/**
 * Fotos del artículo en el formulario. Las [guardadas] ya son prueba y no se quitan; las [pendientes]
 * (tomadas ahora, antes de guardar) tienen una X. Tocar una foto la abre en grande.
 */
@Composable
fun SeccionFotos(
    guardadas: List<File>,
    pendientes: List<File>,
    tipo: String,
    tomarFotos: TomarFotos,
    alQuitar: (Int) -> Unit,
    alVer: (Int) -> Unit,
    modifier: Modifier = Modifier,
    titulo: Boolean = true,
    /** Sin esto solo se ven las fotos (por ejemplo, un empeño ya entregado). */
    puedeAgregar: Boolean = true,
) {
    val total = guardadas.size + pendientes.size
    val hayCupo = total < MAXIMO_FOTOS
    Column(modifier) {
        if (titulo) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TituloSeccion("Fotos")
                Spacer(Modifier.weight(1f))
                Text("$total de $MAXIMO_FOTOS", style = MaterialTheme.typography.bodySmall, color = Marca.Suave)
            }
            Spacer(Modifier.height(12.dp))
        }
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            (guardadas + pendientes).forEachIndexed { i, archivo ->
                val pendiente = i >= guardadas.size
                Box {
                    Miniatura(
                        archivo,
                        TAMANO,
                        modifier = Modifier.clickable(onClickLabel = "Ver foto ${i + 1}", role = Role.Image) { alVer(i) },
                        descripcion = "Foto ${i + 1} del artículo",
                    )
                    if (i == 0) {
                        Text(
                            "Portada",
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .background(Color(0x99000000), RoundedCornerShape(topEnd = 5.dp, bottomStart = 5.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                    if (pendiente) {
                        Box(
                            Modifier
                                .align(Alignment.TopEnd)
                                .size(32.dp)
                                .clickable(onClickLabel = "Quitar foto ${i + 1}", role = Role.Button) { alQuitar(i - guardadas.size) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                Modifier.size(22.dp).background(Color(0xCC000000), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Iconos.Cerrar, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
            }
            if (puedeAgregar) {
                CasillaAgregar(Iconos.Camara, "Tomar foto", hayCupo, tomarFotos.tomar)
                CasillaAgregar(Iconos.Imagen, "Galería", hayCupo, tomarFotos.elegir)
            }
        }
        val nota = when {
            !puedeAgregar -> if (total == 0) "No se tomaron fotos." else null
            hayCupo -> sugerenciaFotos(tipo)
            else -> "Ya tiene las $MAXIMO_FOTOS fotos que caben."
        }
        nota?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, style = MaterialTheme.typography.bodySmall, color = Marca.Suave)
        }
    }
}

@Composable
private fun CasillaAgregar(icono: ImageVector, texto: String, activa: Boolean, alTocar: () -> Unit) {
    Column(
        Modifier
            .size(TAMANO)
            .alpha(if (activa) 1f else 0.4f)
            .border(BorderStroke(1.dp, Marca.BordeCampo), RoundedCornerShape(5.dp))
            .clickable(enabled = activa, role = Role.Button, onClick = alTocar),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icono, contentDescription = null, tint = Marca.Azul, modifier = Modifier.size(24.dp))
        Spacer(Modifier.height(4.dp))
        Text(texto, style = MaterialTheme.typography.labelSmall, color = Marca.Azul, textAlign = TextAlign.Center)
    }
}
