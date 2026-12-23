package com.empenos.app.ui.acceso

import com.empenos.app.seguridad.sirvePatron
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.painterResource
import com.empenos.app.R
import com.empenos.app.seguridad.ResultadoCrear
import com.empenos.app.seguridad.ResultadoEntrada
import com.empenos.app.ui.tema.BotonPrincipal
import com.empenos.app.ui.tema.Campo
import com.empenos.app.ui.tema.Iconos
import com.empenos.app.ui.tema.LogoBlanco
import com.empenos.app.ui.tema.Marca
import com.empenos.app.ui.tema.Tarjeta
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Primera vez: se crea el único usuario de la app. [alCrear] es lento (cifra la contraseña): se llama fuera del hilo de la pantalla. */
@Composable
fun CrearUsuarioScreen(alCrear: (usuario: String, clave: CharArray, repetir: CharArray) -> ResultadoCrear) {
    var usuario by rememberSaveable { mutableStateOf("") }
    var clave by remember { mutableStateOf("") }
    var repetir by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var cargando by remember { mutableStateOf(false) }
    val alcance = rememberCoroutineScope()
    val foco = LocalFocusManager.current

    fun crear() {
        if (cargando) return
        foco.clearFocus()
        cargando = true
        alcance.launch {
            val resultado = withContext(Dispatchers.Default) { alCrear(usuario, clave.toCharArray(), repetir.toCharArray()) }
            cargando = false
            if (resultado is ResultadoCrear.Error) error = resultado.motivo
        }
    }

    PantallaAcceso(titulo = "Crea tu usuario", texto = "Solo tú vas a poder abrir la app.") {
        Campo(
            valor = usuario,
            alCambiar = { usuario = it.take(40); error = null },
            etiqueta = "Usuario",
            teclado = KeyboardOptions(imeAction = ImeAction.Next),
        )
        CampoClave(clave, { clave = it; error = null }, "Contraseña", ayuda = "Mínimo 6 caracteres", accion = ImeAction.Next)
        CampoClave(repetir, { repetir = it; error = null }, "Repite la contraseña", error = error, accion = ImeAction.Done, alTerminar = ::crear)
        Spacer(Modifier.height(4.dp))
        BotonPrincipal("Crear y entrar", ::crear, cargando = cargando, textoCargando = "Creando…")
        Text(
            "Después podrás vincular tu cuenta de Google para recuperarla si se te olvida.",
            style = MaterialTheme.typography.bodySmall,
            color = Marca.Suave,
        )
    }
}

/** Pantalla para entrar con la contraseña o la huella. [mensaje] es un aviso que viene de afuera. */
@Composable
fun EntrarScreen(
    usuarioGuardado: String,
    alEntrar: (usuario: String, clave: CharArray) -> ResultadoEntrada,
    huellaDisponible: Boolean,
    alPedirHuella: () -> Unit,
    mensaje: String?,
    alOlvidar: () -> Unit = {},
    revisando: Boolean = false,
) {
    var usuario by rememberSaveable { mutableStateOf(usuarioGuardado) }
    var clave by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var cargando by remember { mutableStateOf(false) }
    val alcance = rememberCoroutineScope()
    val foco = LocalFocusManager.current

    fun entrar() {
        if (cargando) return
        foco.clearFocus()
        cargando = true
        alcance.launch {
            val resultado = withContext(Dispatchers.Default) { alEntrar(usuario, clave.toCharArray()) }
            cargando = false
            when (resultado) {
                ResultadoEntrada.Adentro -> clave = ""
                ResultadoEntrada.Incorrecto -> { clave = ""; error = "Usuario o contraseña incorrectos" }
                is ResultadoEntrada.Espera -> { clave = ""; error = "Demasiados intentos. Espera ${resultado.segundos} segundos" }
            }
        }
    }

    PantallaAcceso(titulo = "Entrar", texto = "Escribe tu usuario y contraseña.") {
        if (mensaje != null) MensajeAviso(mensaje)
        Campo(
            valor = usuario,
            alCambiar = { usuario = it.take(40); error = null },
            etiqueta = "Usuario",
            teclado = KeyboardOptions(imeAction = ImeAction.Next),
        )
        CampoClave(clave, { clave = it; error = null }, "Contraseña", error = error, accion = ImeAction.Done, alTerminar = ::entrar)
        Spacer(Modifier.height(4.dp))
        BotonPrincipal("Entrar", ::entrar, cargando = cargando, textoCargando = "Entrando…")
        if (huellaDisponible) {
            TextButton(
                onClick = alPedirHuella,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Icon(Iconos.Huella, contentDescription = null, tint = Marca.Azul)
                Spacer(Modifier.width(8.dp))
                Text(if (sirvePatron()) "Entrar con huella o patrón" else "Entrar con huella", color = Marca.Azul, style = MaterialTheme.typography.labelLarge)
            }
        }
        TextButton(
            onClick = alOlvidar,
            enabled = !revisando,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            Text(
                if (revisando) "Revisando con Google…" else "¿Olvidaste tu contraseña?",
                color = Marca.Azul,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

/**
 * Se ofrece una vez: vincular la cuenta de Google para poder recuperar la contraseña.
 * Saltarlo pide confirmar; después se puede vincular desde el menú de la app.
 */
@Composable
fun VincularGoogleScreen(cargando: Boolean, mensaje: String?, alVincular: () -> Unit, alSaltar: () -> Unit) {
    var confirmarSalto by remember { mutableStateOf(false) }
    PantallaAcceso(
        titulo = "Vincula tu cuenta de Google",
        texto = "Si olvidas la contraseña, la recuperas con esta cuenta. Tus datos no salen del teléfono.",
    ) {
        if (mensaje != null) MensajeAviso(mensaje)
        BotonPrincipal(
            "Vincular con Google",
            alVincular,
            cargando = cargando,
            textoCargando = "Revisando con Google…",
            icono = painterResource(R.drawable.ic_google),
        )
        TextButton(
            onClick = { confirmarSalto = true },
            enabled = !cargando,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            Text("Ahora no", color = Marca.Azul, style = MaterialTheme.typography.labelLarge)
        }
    }
    if (confirmarSalto) {
        AlertDialog(
            onDismissRequest = { confirmarSalto = false },
            title = { Text("¿Seguir sin vincular?") },
            text = { Text("Mientras no la vincules, no hay forma de recuperar la contraseña. Puedes hacerlo después desde la pestaña Más.") },
            confirmButton = { TextButton(onClick = { confirmarSalto = false; alSaltar() }) { Text("Saltar", color = Marca.Azul) } },
            dismissButton = { TextButton(onClick = { confirmarSalto = false }) { Text("Volver", color = Marca.Azul) } },
            containerColor = Marca.Blanco,
        )
    }
}

/** Después de confirmar la cuenta de Google: se pone una contraseña nueva. Los datos no se tocan. */
@Composable
fun NuevaClaveScreen(alGuardar: (clave: CharArray, repetir: CharArray) -> ResultadoCrear, alCancelar: () -> Unit) {
    var clave by remember { mutableStateOf("") }
    var repetir by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var cargando by remember { mutableStateOf(false) }
    val alcance = rememberCoroutineScope()
    val foco = LocalFocusManager.current

    fun guardar() {
        if (cargando) return
        foco.clearFocus()
        cargando = true
        alcance.launch {
            val resultado = withContext(Dispatchers.Default) { alGuardar(clave.toCharArray(), repetir.toCharArray()) }
            cargando = false
            if (resultado is ResultadoCrear.Error) error = resultado.motivo
        }
    }

    PantallaAcceso(titulo = "Nueva contraseña", texto = "Google confirmó tu cuenta. Escribe la contraseña nueva.") {
        CampoClave(clave, { clave = it; error = null }, "Contraseña nueva", ayuda = "Mínimo 6 caracteres", accion = ImeAction.Next)
        CampoClave(repetir, { repetir = it; error = null }, "Repite la contraseña", error = error, accion = ImeAction.Done, alTerminar = ::guardar)
        Spacer(Modifier.height(4.dp))
        BotonPrincipal("Guardar y entrar", ::guardar, cargando = cargando, textoCargando = "Guardando…")
        TextButton(
            onClick = alCancelar,
            enabled = !cargando,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            Text("Cancelar", color = Marca.Azul, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/**
 * Pide la contraseña actual antes de algo delicado (vincular o cambiar la cuenta de Google).
 * Usa los mismos intentos y esperas que la pantalla de entrar.
 */
@Composable
fun ConfirmarClaveDialogo(
    titulo: String,
    alVerificar: (CharArray) -> ResultadoEntrada,
    alConfirmar: () -> Unit,
    alCancelar: () -> Unit,
) {
    var clave by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var cargando by remember { mutableStateOf(false) }
    val alcance = rememberCoroutineScope()

    fun confirmar() {
        if (cargando || clave.isEmpty()) return
        cargando = true
        alcance.launch {
            val resultado = withContext(Dispatchers.Default) { alVerificar(clave.toCharArray()) }
            cargando = false
            clave = ""
            when (resultado) {
                ResultadoEntrada.Adentro -> alConfirmar()
                ResultadoEntrada.Incorrecto -> error = "Contraseña incorrecta"
                is ResultadoEntrada.Espera -> error = "Demasiados intentos. Espera ${resultado.segundos} segundos"
            }
        }
    }

    AlertDialog(
        onDismissRequest = alCancelar,
        title = { Text(titulo) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Escribe tu contraseña para continuar.", style = MaterialTheme.typography.bodyMedium, color = Marca.Suave)
                CampoClave(clave, { clave = it; error = null }, "Contraseña", error = error, accion = ImeAction.Done, alTerminar = ::confirmar)
            }
        },
        confirmButton = {
            TextButton(onClick = ::confirmar, enabled = !cargando) { Text(if (cargando) "Revisando…" else "Continuar", color = Marca.Azul) }
        },
        dismissButton = { TextButton(onClick = alCancelar, enabled = !cargando) { Text("Cancelar", color = Marca.Azul) } },
        containerColor = Marca.Blanco,
    )
}

/** Aviso simple con un solo botón. */
@Composable
fun AvisoDialogo(titulo: String, texto: String, alCerrar: () -> Unit) {
    AlertDialog(
        onDismissRequest = alCerrar,
        title = { Text(titulo) },
        text = { Text(texto) },
        confirmButton = { TextButton(onClick = alCerrar) { Text("Entendido", color = Marca.Azul) } },
        containerColor = Marca.Blanco,
    )
}

@Composable
private fun MensajeAviso(texto: String) {
    Text(
        texto,
        style = MaterialTheme.typography.bodyMedium,
        color = Marca.AvisoTexto,
        modifier = Modifier
            .fillMaxWidth()
            .background(Marca.AvisoFondo, MaterialTheme.shapes.extraSmall)
            .padding(12.dp),
    )
}

/** Después del primer ingreso con contraseña: ofrece activar la huella. */
@Composable
fun OfrecerHuellaDialogo(alActivar: () -> Unit, alNoAhora: () -> Unit) {
    AlertDialog(
        onDismissRequest = alNoAhora,
        icon = { Icon(Iconos.Huella, contentDescription = null, tint = Marca.Azul) },
        title = { Text(if (sirvePatron()) "¿Entrar con huella o patrón?" else "¿Activar la huella?") },
        text = {
            Text(
                if (sirvePatron()) "Entra más rápido con tu huella o el patrón del teléfono. La contraseña sigue sirviendo."
                else "Entra más rápido con tu huella. La contraseña sigue sirviendo.",
            )
        },
        confirmButton = { TextButton(onClick = alActivar) { Text("Activar", color = Marca.Azul) } },
        dismissButton = { TextButton(onClick = alNoAhora) { Text("Ahora no", color = Marca.Azul) } },
        containerColor = Marca.Blanco,
    )
}

/** Campo de contraseña con el ojo para verla u ocultarla. */
@Composable
private fun CampoClave(
    valor: String,
    alCambiar: (String) -> Unit,
    etiqueta: String,
    ayuda: String? = null,
    error: String? = null,
    accion: ImeAction,
    alTerminar: () -> Unit = {},
) {
    var visible by remember { mutableStateOf(false) }
    Campo(
        valor = valor,
        alCambiar = { alCambiar(it.take(64)) },
        etiqueta = etiqueta,
        ayuda = ayuda,
        error = error,
        teclado = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = accion, autoCorrectEnabled = false),
        acciones = KeyboardActions(onDone = { alTerminar() }),
        transformacion = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        iconoFinal = {
            IconButton(onClick = { visible = !visible }) {
                Icon(
                    if (visible) Iconos.OjoTachado else Iconos.Ojo,
                    contentDescription = if (visible) "Ocultar contraseña" else "Mostrar contraseña",
                    tint = Marca.Suave,
                )
            }
        },
    )
}

/** Franja azul con el logo y debajo la tarjeta del formulario. */
@Composable
private fun PantallaAcceso(titulo: String, texto: String, contenido: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Marca.GrisClaro)
            .imePadding()
            .verticalScroll(rememberScrollState()),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .windowInsetsTopHeight(WindowInsets.statusBars)
                .background(Marca.AzulProfundo),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
                .background(Marca.Azul),
            contentAlignment = Alignment.Center,
        ) {
            LogoBlanco(alto = 40.dp, modifier = Modifier.offset(y = (-16).dp))
        }
        Tarjeta(
            modifier = Modifier
                .padding(PaddingValues(horizontal = 16.dp))
                .offset(y = (-40).dp)
                .navigationBarsPadding(),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    titulo,
                    style = MaterialTheme.typography.titleLarge,
                    color = Marca.GrisOscuro,
                    modifier = Modifier.semantics { heading() },
                )
                Text(texto, style = MaterialTheme.typography.bodyMedium, color = Marca.Suave)
                contenido()
            }
        }
    }
}
