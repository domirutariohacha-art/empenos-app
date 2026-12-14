package com.empenos.app.ui.fotos

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.empenos.app.ui.tema.Iconos
import com.empenos.app.ui.tema.Marca
import java.io.File

/** Foto pequeña recortada en cuadro. Mientras carga, o si el archivo no está, un cuadro gris. */
@Composable
fun Miniatura(archivo: File, tamano: Dp, modifier: Modifier = Modifier, descripcion: String? = null) {
    val lado = with(androidx.compose.ui.platform.LocalDensity.current) { tamano.roundToPx() * 2 }
    val imagen by imagenDeArchivo(archivo, lado)
    val forma = RoundedCornerShape(if (tamano < 60.dp) 2.dp else 5.dp)
    Box(
        modifier.size(tamano).clip(forma).background(Marca.GrisClaro),
        contentAlignment = Alignment.Center,
    ) {
        val actual = imagen
        if (actual != null) {
            Image(actual, contentDescription = descripcion, contentScale = ContentScale.Crop, modifier = Modifier.size(tamano))
        } else {
            Icon(Iconos.Imagen, contentDescription = descripcion, tint = Marca.Suave, modifier = Modifier.size(tamano / 3))
        }
    }
}
