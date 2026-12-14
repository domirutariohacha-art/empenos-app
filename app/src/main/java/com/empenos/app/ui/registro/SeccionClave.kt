package com.empenos.app.ui.registro

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.empenos.app.domain.ClaveGuardada
import com.empenos.app.domain.ClaveTelefono
import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.text.font.FontFamily
import com.empenos.app.ui.tema.Campo
import com.empenos.app.ui.tema.Iconos
import com.empenos.app.ui.tema.Marca
import com.empenos.app.ui.tema.SelectorOpciones

const val SIN_CLAVE = "NINGUNO"
private val TIPOS_CLAVE = listOf(SIN_CLAVE, "PATRON", "PIN", "CONTRASENA")

fun nombreTipoClave(tipo: String): String = when (tipo) {
    "PATRON" -> "Patrón"
    "PIN" -> "PIN"
    "CONTRASENA" -> "Contraseña"
    else -> "Ninguno"
}

/** "un patrón", "un PIN", "una contraseña". */
fun conArticulo(tipo: String): String = when (tipo) {
    "PATRON" -> "un patrón"
    "PIN" -> "un PIN"
    "CONTRASENA" -> "una contraseña"
    else -> "una clave"
}

/** La clave que se armó en el formulario, o null si se eligió "Ninguno". */
fun claveDelFormulario(tipo: String, puntos: List<Int>, pin: String, contrasena: String): ClaveTelefono? = when (tipo) {
    "PATRON" -> ClaveTelefono.Patron(puntos)
    "PIN" -> ClaveTelefono.Pin(pin)
    "CONTRASENA" -> ClaveTelefono.Contrasena(contrasena)
    else -> null
}

/**
 * "Bloqueo del teléfono": patrón, PIN o contraseña con que el cliente desbloquea su celular.
 * Al corregir un empeño que ya tiene clave, no se muestra: solo se puede cambiar.
 */
@Composable
fun SeccionClave(
    tipo: String,
    alTipo: (String) -> Unit,
    puntos: List<Int>,
    alPuntos: (List<Int>) -> Unit,
    pin: String,
    alPin: (String) -> Unit,
    contrasena: String,
    alContrasena: (String) -> Unit,
    probada: Boolean,
    alProbada: (Boolean) -> Unit,
    error: String?,
    guardada: String?,
    alCambiarGuardada: () -> Unit,
    alVerGuardada: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp)) {
        Text("Bloqueo del teléfono", color = Marca.GrisOscuro, style = MaterialTheme.typography.titleSmall)
        if (guardada != null) {
            Text(
                "Tiene ${conArticulo(guardada)} guardado. Para verlo se pide tu huella o tu contraseña.",
                color = Marca.Suave,
                style = MaterialTheme.typography.bodyMedium,
            )
            Row {
                TextButton(onClick = alVerGuardada) { Text("Ver clave del teléfono", color = Marca.Azul) }
                TextButton(onClick = alCambiarGuardada) { Text("Cambiarla", color = Marca.Azul) }
            }
            return@Column
        }
        Text(
            "Se guarda cifrada y solo se ve con tu huella o tu contraseña. No sale en el tiquete.",
            color = Marca.Suave,
            style = MaterialTheme.typography.bodySmall,
        )
        Spacer(Modifier.height(8.dp))
        SelectorOpciones(TIPOS_CLAVE, tipo, alTipo, texto = ::nombreTipoClave)
        Spacer(Modifier.height(8.dp))
        when (tipo) {
            "PATRON" -> {
                Text(
                    when {
                        puntos.isEmpty() -> "Dibuja el patrón con el dedo"
                        puntos.size < 4 -> "${puntos.size} puntos · une al menos 4"
                        else -> "${puntos.size} puntos · para cambiarlo, bórralo"
                    },
                    color = Marca.Suave,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    CuadriculaPatron(puntos, Modifier.padding(vertical = 8.dp), alCambiar = alPuntos, numerar = true)
                }
                if (puntos.isNotEmpty()) {
                    TextButton(onClick = { alPuntos(emptyList()) }) { Text("Borrar y dibujar otra vez", color = Marca.Azul) }
                }
            }
            "PIN" -> CampoOculto(pin, { alPin(it.filter(Char::isDigit).take(16)) }, "PIN del teléfono", KeyboardType.NumberPassword)
            "CONTRASENA" -> CampoOculto(contrasena, { alContrasena(it.take(64)) }, "Contraseña del teléfono", KeyboardType.Password)
        }
        if (error != null) {
            Text(error, color = Marca.ErrorTexto, style = MaterialTheme.typography.bodyMedium)
        }
        if (tipo != SIN_CLAVE) {
            Row(
                Modifier.fillMaxWidth().toggleable(probada, role = Role.Checkbox, onValueChange = alProbada),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(probada, onCheckedChange = null, colors = CheckboxDefaults.colors(checkedColor = Marca.Azul))
                Text("La probé y desbloquea el teléfono", color = Marca.GrisOscuro, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun CampoOculto(valor: String, alCambiar: (String) -> Unit, etiqueta: String, teclado: KeyboardType) {
    var ver by remember { mutableStateOf(false) }
    Campo(
        valor, alCambiar, etiqueta,
        teclado = KeyboardOptions(keyboardType = teclado, imeAction = ImeAction.Next),
        transformacion = if (ver) VisualTransformation.None else PasswordVisualTransformation(),
        iconoFinal = {
            IconButton(onClick = { ver = !ver }) {
                Icon(if (ver) Iconos.OjoTachado else Iconos.Ojo, contentDescription = if (ver) "Ocultar" else "Mostrar")
            }
        },
    )
}

/** Muestra la clave ya descifrada: el patrón con sus puntos numerados, o el PIN o la contraseña en texto. */
@Composable
fun VentanaClave(clave: ClaveGuardada, alCerrar: () -> Unit) {
    AlertDialog(
        onDismissRequest = alCerrar,
        containerColor = Marca.Blanco,
        title = { Text(nombreTipoClave(clave.clave.tipo) + " del teléfono", color = Marca.GrisOscuro) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                when (val c = clave.clave) {
                    is ClaveTelefono.Patron -> {
                        Text("Une los puntos en orden: 1, 2, 3...", color = Marca.Suave, style = MaterialTheme.typography.bodyMedium)
                        CuadriculaPatron(c.puntos, Modifier.padding(vertical = 8.dp), numerar = true)
                    }
                    else -> SelectionContainer {
                        Text(
                            c.texto,
                            color = Marca.GrisOscuro,
                            style = MaterialTheme.typography.headlineSmall.copy(fontFamily = FontFamily.Monospace),
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    if (clave.probada) "Se probó al recibir el teléfono" else "No se probó al recibir el teléfono",
                    color = if (clave.probada) Marca.ExitoTexto else Marca.AvisoTexto,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        },
        confirmButton = { TextButton(onClick = alCerrar) { Text("Cerrar", color = Marca.Azul) } },
    )
}
