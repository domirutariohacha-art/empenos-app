package com.empenos.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.empenos.app.compartir.celularDeContacto
import com.empenos.app.compartir.intentElegirContacto
import com.empenos.app.compartir.leerContacto
import com.empenos.app.compartir.limpiarCelular
import com.empenos.app.compartir.nombreTrasElegir
import com.empenos.app.ui.tema.Campo
import com.empenos.app.ui.tema.Iconos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Campo del celular, con un botón para escogerlo de los contactos del teléfono.
 * [nombre] es el que hay escrito; [alCambiarNombre] recibe el que queda al escoger un contacto.
 */
@Composable
fun CampoCelular(
    valor: String,
    alCambiar: (String) -> Unit,
    nombre: String,
    alCambiarNombre: (String) -> Unit,
    ayuda: String? = null,
    accionTeclado: ImeAction = ImeAction.Default,
) {
    val contexto = LocalContext.current
    val alcance = rememberCoroutineScope()
    var problema by remember { mutableStateOf<String?>(null) }
    // El nombre que puso el último contacto escogido, para poder cambiarlo si se escoge otro.
    var nombrePuesto by rememberSaveable { mutableStateOf<String?>(null) }
    val nombreActual by rememberUpdatedState(nombre)
    val agenda = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { resultado ->
        val uri = resultado.data?.data ?: return@rememberLauncherForActivityResult // salió sin escoger
        alcance.launch {
            val contacto = withContext(Dispatchers.IO) { leerContacto(contexto, uri) }
            val celular = contacto?.let { celularDeContacto(it.numero) }
            problema = when {
                contacto == null -> "No se pudo leer ese contacto. Escribe el número"
                celular == null -> "Ese contacto no tiene un número de 10 dígitos. Escríbelo"
                else -> null
            }
            if (contacto != null && celular != null) {
                alCambiar(celular)
                val queda = nombreTrasElegir(nombreActual, nombrePuesto, contacto.nombre)
                if (queda != nombreActual) {
                    nombrePuesto = queda
                    alCambiarNombre(queda)
                }
            }
        }
    }
    Campo(
        valor, { problema = null; alCambiar(limpiarCelular(it)) }, "Celular (opcional)",
        ayuda = ayuda,
        error = problema,
        teclado = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = accionTeclado),
        iconoFinal = {
            IconButton(onClick = {
                problema = null
                runCatching { agenda.launch(intentElegirContacto(contexto)) }
                    .onFailure { problema = "Este teléfono no deja abrir los contactos" }
            }) { Icon(Iconos.Contacto, contentDescription = "Escoger de los contactos") }
        },
    )
}
