package com.empenos.app.ui.tema

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.empenos.app.R

// Colores del manual de marca.
object Marca {
    val Azul = Color(0xFF005198)
    val AzulProfundo = Color(0xFF003A73)
    val Naranja = Color(0xFFF28C1B)
    val Blanco = Color(0xFFFFFFFF)
    val GrisClaro = Color(0xFFF2F4F7)
    val GrisOscuro = Color(0xFF1F2933)
    val Suave = Color(0xFF5B6670)
    val Linea = Color(0xFFE3E7EC)
    val BordeCampo = Color(0xFFC9CFD6)
    val ExitoTexto = Color(0xFF1E7A44)
    val ErrorTexto = Color(0xFFB03030)
    val AvisoTexto = Color(0xFF8A4B00)
    val AvisoFondo = Color(0xFFFDEBD3)
}

val Poppins = FontFamily(
    Font(R.font.poppins_semibold, FontWeight.Medium),
    Font(R.font.poppins_semibold, FontWeight.SemiBold),
    Font(R.font.poppins_bold, FontWeight.Bold),
)

val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_semibold, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
)

private val colores = lightColorScheme(
    primary = Marca.Azul,
    onPrimary = Marca.Blanco,
    primaryContainer = Marca.Azul,
    onPrimaryContainer = Marca.Blanco,
    secondary = Marca.Naranja,
    onSecondary = Marca.GrisOscuro,
    background = Marca.GrisClaro,
    onBackground = Marca.GrisOscuro,
    surface = Marca.Blanco,
    onSurface = Marca.GrisOscuro,
    surfaceVariant = Marca.GrisClaro,
    onSurfaceVariant = Marca.Suave,
    surfaceContainerHigh = Marca.Blanco,
    surfaceContainerHighest = Marca.Blanco,
    outline = Marca.BordeCampo,
    outlineVariant = Marca.Linea,
    error = Marca.ErrorTexto,
    onError = Marca.Blanco,
)

// Escala para móvil: texto 14, título de pantalla 20, sección 15 en mayúsculas.
private val tipos = Typography(
    titleLarge = TextStyle(fontFamily = Poppins, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontFamily = Poppins, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    titleSmall = TextStyle(fontFamily = Poppins, fontWeight = FontWeight.Medium, fontSize = 15.sp, lineHeight = 20.sp, letterSpacing = 0.9.sp),
    bodyLarge = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Normal, fontSize = 12.5.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontFamily = Poppins, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 18.sp),
    labelSmall = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
)

// Radio de 5 dp en todo; 2 dp en piezas pequeñas.
private val formas = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(5.dp),
    medium = RoundedCornerShape(5.dp),
    large = RoundedCornerShape(5.dp),
    extraLarge = RoundedCornerShape(5.dp),
)

@Composable
fun TemaEmpenos(contenido: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colores, typography = tipos, shapes = formas, content = contenido)
}
