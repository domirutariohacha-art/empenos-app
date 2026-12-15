package com.empenos.app.ui.tema

import androidx.compose.material3.Icon
import com.empenos.app.logos.LogosPropios
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.empenos.app.ui.conPuntos

private val Redondeo = RoundedCornerShape(5.dp)

/** Cubo del logo. En la versión blanca las caras van con opacidad 1, 0.8 y 0.6. */
@Composable
fun Cubo(alto: Dp, blanco: Boolean = false, modifier: Modifier = Modifier) {
    val ancho = alto * (259.8f / 300f)
    Canvas(modifier = modifier.size(width = ancho, height = alto)) {
        val e = size.height / 300f
        fun cara(vararg p: Float): Path = Path().apply {
            moveTo(p[0] * e, p[1] * e)
            var i = 2
            while (i < p.size) { lineTo(p[i] * e, p[i + 1] * e); i += 2 }
            close()
        }
        val arriba = if (blanco) Color.White else Marca.Naranja
        val izquierda = if (blanco) Color.White.copy(alpha = 0.8f) else Marca.Azul
        val derecha = if (blanco) Color.White.copy(alpha = 0.6f) else Marca.AzulProfundo
        drawPath(cara(0f, 75f, 129.9f, 0f, 259.8f, 75f, 129.9f, 150f), arriba)
        drawPath(cara(0f, 75f, 129.9f, 150f, 129.9f, 300f, 0f, 225f), izquierda)
        drawPath(cara(129.9f, 150f, 259.8f, 75f, 259.8f, 225f, 129.9f, 300f), derecha)
    }
}

/** Logo horizontal blanco para la barra azul: letra 0.54·H y separación 0.20·H. */
@Composable
fun LogoBlanco(modifier: Modifier = Modifier, alto: Dp = 30.dp) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Cubo(alto = alto, blanco = true)
        Spacer(Modifier.width(alto * 0.2f))
        Text(
            "EmpeñosApp",
            color = Color.White,
            style = TextStyle(
                fontFamily = Poppins,
                fontWeight = FontWeight.Bold,
                fontSize = (alto.value * 0.54f).sp,
                letterSpacing = (-0.02).em,
                lineHeight = (alto.value * 0.54f).sp,
            ),
        )
    }
}

@Composable
fun TituloSeccion(texto: String, modifier: Modifier = Modifier) {
    Text(
        texto.uppercase(),
        modifier = modifier,
        style = MaterialTheme.typography.titleSmall,
        color = Marca.AzulProfundo,
    )
}

@Composable
fun Tarjeta(
    modifier: Modifier = Modifier,
    alTocar: (() -> Unit)? = null,
    etiquetaToque: String? = null,
    contenido: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = Redondeo,
        color = Marca.Blanco,
        shadowElevation = 2.dp,
    ) {
        // El toque va dentro de la Surface para que el efecto quede con las esquinas redondeadas y no corte la sombra.
        val tocable = if (alTocar != null) Modifier.clickable(onClickLabel = etiquetaToque, onClick = alTocar) else Modifier
        Column(modifier = tocable.padding(16.dp), content = contenido)
    }
}

/** Campo de texto del manual: blanco, borde gris, foco azul de 2 dp. */
@Composable
fun Campo(
    valor: String,
    alCambiar: (String) -> Unit,
    etiqueta: String,
    modifier: Modifier = Modifier,
    ayuda: String? = null,
    error: String? = null,
    teclado: KeyboardOptions = KeyboardOptions.Default,
    acciones: KeyboardActions = KeyboardActions.Default,
    transformacion: VisualTransformation = VisualTransformation.None,
    prefijo: String? = null,
    soloLectura: Boolean = false,
    iconoInicio: (@Composable () -> Unit)? = null,
    iconoFinal: (@Composable () -> Unit)? = null,
) {
    OutlinedTextField(
        value = valor,
        onValueChange = alCambiar,
        label = { Text(etiqueta) },
        modifier = modifier.fillMaxWidth(),
        singleLine = true,
        readOnly = soloLectura,
        isError = error != null,
        supportingText = (error ?: ayuda)?.let { texto -> { Text(texto) } },
        keyboardOptions = teclado,
        keyboardActions = acciones,
        visualTransformation = transformacion,
        prefix = prefijo?.let { p -> { Text(p, color = Marca.Suave) } },
        leadingIcon = iconoInicio,
        trailingIcon = iconoFinal,
        shape = Redondeo,
        textStyle = MaterialTheme.typography.bodyLarge,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Marca.Azul,
            unfocusedBorderColor = Marca.BordeCampo,
            focusedLabelColor = Marca.Azul,
            unfocusedLabelColor = Marca.Suave,
            cursorColor = Marca.Azul,
            focusedContainerColor = Marca.Blanco,
            unfocusedContainerColor = Marca.Blanco,
            errorContainerColor = Marca.Blanco,
            errorBorderColor = Marca.ErrorTexto,
            errorLabelColor = Marca.ErrorTexto,
            errorSupportingTextColor = Marca.ErrorTexto,
            unfocusedSupportingTextColor = Marca.Suave,
            focusedSupportingTextColor = Marca.Suave,
            focusedLeadingIconColor = Marca.Azul,
            unfocusedLeadingIconColor = Marca.Suave,
            focusedTrailingIconColor = Marca.Azul,
            unfocusedTrailingIconColor = Marca.Azul,
            errorTrailingIconColor = Marca.Azul,
            errorLeadingIconColor = Marca.Suave,
        ),
    )
}

/** Botón naranja de la acción principal. Uno por pantalla, texto gris oscuro. */
@Composable
fun BotonPrincipal(
    texto: String,
    alPulsar: () -> Unit,
    modifier: Modifier = Modifier,
    cargando: Boolean = false,
    textoCargando: String = texto,
    icono: Painter? = null,
) {
    Button(
        onClick = alPulsar,
        enabled = !cargando,
        modifier = modifier.fillMaxWidth().height(48.dp),
        shape = Redondeo,
        colors = ButtonDefaults.buttonColors(
            containerColor = Marca.Naranja,
            contentColor = Marca.GrisOscuro,
            disabledContainerColor = Marca.Naranja.copy(alpha = 0.6f),
            disabledContentColor = Marca.GrisOscuro,
        ),
    ) {
        if (cargando) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                color = Marca.GrisOscuro,
                strokeWidth = 2.dp,
            )
            Spacer(Modifier.width(10.dp))
            Text(textoCargando, style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp))
        } else {
            if (icono != null) {
                // Logos de otras marcas (Google) van sobre blanco, sin cambiarles los colores.
                Box(
                    Modifier.size(28.dp).background(Marca.Blanco, RoundedCornerShape(2.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(icono, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(10.dp))
            }
            Text(texto, style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp))
        }
    }
}

/** Opciones excluyentes en una fila (tipo de artículo, plazo). La elegida va en azul. */
@Composable
fun SelectorOpciones(
    opciones: List<String>,
    elegida: String?,
    alElegir: (String) -> Unit,
    modifier: Modifier = Modifier,
    texto: (String) -> String = { it },
) {
    Row(
        modifier = modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        opciones.forEach { opcion ->
            val activa = opcion == elegida
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .background(if (activa) Marca.Azul else Marca.Blanco, Redondeo)
                    .border(BorderStroke(1.dp, if (activa) Marca.Azul else Marca.BordeCampo), Redondeo)
                    .selectable(selected = activa, role = Role.RadioButton, onClick = { alElegir(opcion) }),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    texto(opcion),
                    color = if (activa) Marca.Blanco else Marca.GrisOscuro,
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    // Si no cabe (cuatro opciones en un teléfono angosto), la letra se achica en vez de cortarse.
                    autoSize = TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = MaterialTheme.typography.labelLarge.fontSize),
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
    }
}

/** Muestra "1200000" como "1.200.000" mientras se escribe, sin cambiar el valor guardado. */
object MilesConPuntos : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val digitos = text.text
        val conFormato = conPuntos(digitos)
        val n = digitos.length
        val mapeo = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                var puntos = 0
                for (i in 1..minOf(offset, n - 1)) if ((n - i) % 3 == 0) puntos++
                return offset + puntos
            }

            override fun transformedToOriginal(offset: Int): Int =
                offset - conFormato.take(offset).count { it == '.' }
        }
        return TransformedText(AnnotatedString(conFormato), mapeo)
    }
}

/**
 * Logo de la marca con sus colores oficiales, o nada si no hay logo para esa marca.
 * Es una excepción del manual, como Excel, PDF y Google: los logos de otras marcas no se recolorean
 * (solo los blancos pasan a gris oscuro para que se vean). Los logos anchos, como Tecno, ocupan
 * hasta tres veces el tamaño a lo ancho para no quedar diminutos.
 */
@Composable
fun LogoDeMarca(
    marca: String,
    modifier: Modifier = Modifier,
    tamano: Dp = 18.dp,
    maxProporcion: Float = 3f,
    descripcion: String? = null,
) {
    // El logo que puso el usuario gana: lo eligió a propósito.
    LogosPropios.imagen(marca)?.let { propio ->
        val proporcion = (propio.width.toFloat() / propio.height).coerceIn(0.5f, maxProporcion)
        Image(propio, contentDescription = descripcion, modifier = modifier.height(tamano).width(tamano * proporcion))
        return
    }
    LogosImagen.deMarca(marca)?.let { LogoEnImagen(it, modifier, tamano, maxProporcion, descripcion); return }
    val logo = IconosMarca.de(marca) ?: return
    val vector = remember(logo) {
        val constructor = ImageVector.Builder(
            name = logo.titulo,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp * (logo.alto / logo.ancho),
            viewportWidth = logo.ancho,
            viewportHeight = logo.alto,
        ).addGroup(translationX = logo.moverX, translationY = logo.moverY)
        val colores = coloresVisibles(logo.partes.map { it.color })
        logo.partes.forEachIndexed { i, parte ->
            constructor.addPath(
                pathData = addPathNodes(parte.trazo),
                pathFillType = if (parte.parImpar) PathFillType.EvenOdd else PathFillType.NonZero,
                fill = SolidColor(Color(colores[i])),
            )
        }
        constructor.clearGroup().build()
    }
    val proporcion = (logo.ancho / logo.alto).coerceIn(0.5f, maxProporcion)
    Image(vector, contentDescription = descripcion, modifier = modifier.height(tamano).width(tamano * proporcion))
}

/** Si hay algún logo para la marca: el propio, uno en imagen o uno de trazo. */
@Composable
fun hayLogoDeMarca(marca: String): Boolean =
    LogosPropios.imagen(marca) != null || LogosImagen.deMarca(marca) != null || IconosMarca.de(marca) != null

/**
 * Logo del artículo: el del modelo si lo tiene (NKD, TTR, CR4…); si no, el de la marca;
 * y si la marca no tiene logo, el dibujo del tipo (celular, moto o bicicleta) para que no quede vacío.
 */
@Composable
fun LogoDeArticulo(marca: String, modelo: String, modifier: Modifier = Modifier, tamano: Dp = 18.dp, tipo: String = "") {
    val delModelo = LogosImagen.deModelo(modelo)
    val delTipo = Iconos.deTipo(tipo)
    when {
        delModelo != null -> LogoEnImagen(delModelo, modifier, tamano)
        hayLogoDeMarca(marca) || delTipo == null -> LogoDeMarca(marca, modifier, tamano)
        else -> Icon(delTipo, contentDescription = null, tint = Marca.Suave, modifier = modifier.size(tamano))
    }
}

/** Logo que viene en imagen PNG, con el mismo alto que los de trazo y hasta tres veces de ancho. */
@Composable
private fun LogoEnImagen(
    recurso: Int,
    modifier: Modifier,
    tamano: Dp,
    maxProporcion: Float = 3f,
    descripcion: String? = null,
) {
    val imagen = painterResource(recurso)
    val proporcion = (imagen.intrinsicSize.width / imagen.intrinsicSize.height).coerceIn(0.5f, maxProporcion)
    Image(imagen, contentDescription = descripcion, modifier = modifier.height(tamano).width(tamano * proporcion))
}
