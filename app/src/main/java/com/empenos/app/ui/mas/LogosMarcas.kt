package com.empenos.app.ui.mas

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.empenos.app.logos.LogosPropios
import com.empenos.app.ui.tema.BotonPrincipal
import com.empenos.app.ui.tema.Campo
import com.empenos.app.ui.tema.Iconos
import com.empenos.app.ui.tema.LogoDeArticulo
import com.empenos.app.ui.tema.Marca
import com.empenos.app.ui.tema.Tarjeta
import com.empenos.app.ui.tema.TituloSeccion
import com.empenos.app.ui.tema.hayLogoDeMarca
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val SECCIONES = listOf("CELULAR" to "Celulares", "MOTO" to "Motos", "BICICLETA" to "Bicicletas")

/**
 * Pantalla para ponerle logo a una marca: las marcas ya registradas por tipo, y un campo
 * para una marca que todavía no se ha usado. La imagen se elige de la galería del teléfono.
 */
@Composable
fun PantallaLogosMarcas(marcasUsadas: suspend (String) -> List<String>, alCerrar: () -> Unit) {
    val contexto = LocalContext.current
    val alcance = rememberCoroutineScope()
    var marcas by remember { mutableStateOf<Map<String, List<String>>>(emptyMap()) }
    var paraMarca by remember { mutableStateOf<String?>(null) }
    var otra by remember { mutableStateOf("") }
    var mensaje by remember { mutableStateOf<Pair<String, Boolean>?>(null) }

    LaunchedEffect(Unit) {
        marcas = SECCIONES.associate { (tipo, _) -> tipo to marcasUsadas(tipo).filter { it.isNotBlank() } }
        LogosPropios.sincronizar() // por si pusieron logos en otro teléfono
    }
    // Después de guardar o quitar, se comparte con los demás teléfonos.
    fun compartir(hecho: String) {
        alcance.launch {
            mensaje = "$hecho Compartiendo con los demás teléfonos…" to true
            mensaje = if (LogosPropios.sincronizar()) {
                "$hecho Ya lo ven los demás teléfonos." to true
            } else {
                "$hecho Sin conexión: se comparte cuando haya internet." to true
            }
        }
    }

    val galeria = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { imagen: Uri? ->
        val marca = paraMarca
        paraMarca = null
        if (imagen == null || marca == null) return@rememberLauncherForActivityResult
        alcance.launch {
            val ok = withContext(Dispatchers.IO) { runCatching { LogosPropios.guardar(contexto, marca, imagen) }.getOrDefault(false) }
            if (ok) {
                otra = ""
                compartir("Logo guardado para $marca.")
            } else {
                mensaje = "No se pudo leer esa imagen. Prueba con otra." to false
            }
        }
    }
    fun elegir(marca: String) {
        paraMarca = marca
        galeria.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    Dialog(onDismissRequest = alCerrar, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(Modifier.fillMaxSize().background(Marca.GrisClaro)) {
            // Detrás de la barra de estado va el azul profundo, como en el resto de la app.
            Spacer(Modifier.fillMaxWidth().background(Marca.AzulProfundo).windowInsetsTopHeight(WindowInsets.statusBars))
            Row(
                Modifier.fillMaxWidth().background(Marca.Azul).padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = alCerrar, modifier = Modifier.size(48.dp)) {
                    Icon(Iconos.Cerrar, contentDescription = "Cerrar", tint = Marca.Blanco)
                }
                Text("Logos de marcas", color = Marca.Blanco, style = MaterialTheme.typography.titleLarge)
            }
            Column(
                Modifier.fillMaxSize().navigationBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    "Si una marca no tiene logo, la lista muestra el dibujo del celular, la moto o la bicicleta. " +
                        "Aquí le puedes poner su logo con una imagen de la galería; " +
                        "le llega también a los demás teléfonos.",
                    color = Marca.Suave,
                    style = MaterialTheme.typography.bodyMedium,
                )
                mensaje?.let { (texto, ok) ->
                    Text(texto, color = if (ok) Marca.ExitoTexto else Marca.ErrorTexto, style = MaterialTheme.typography.bodyMedium)
                }

                Tarjeta {
                    TituloSeccion("Otra marca")
                    Campo(valor = otra, alCambiar = { otra = it }, etiqueta = "Nombre de la marca", ayuda = "Por ejemplo: Blu, Starmax, Jialing")
                    Spacer(Modifier.size(8.dp))
                    BotonPrincipal(
                        texto = "Elegir logo de la galería",
                        alPulsar = {
                            val limpia = otra.trim().replace(Regex("\\s+"), " ")
                            if (limpia.isEmpty()) mensaje = "Escribe primero el nombre de la marca." to false else elegir(limpia)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                SECCIONES.forEach { (tipo, titulo) ->
                    val deTipo = marcas[tipo].orEmpty()
                    if (deTipo.isNotEmpty()) {
                        Tarjeta {
                            TituloSeccion(titulo)
                            deTipo.forEachIndexed { i, marca ->
                                if (i > 0) HorizontalDivider(color = Marca.Linea)
                                FilaMarca(tipo, marca, alElegir = { elegir(marca) }, alQuitar = {
                                    LogosPropios.quitar(marca)
                                    compartir("Logo quitado de $marca.")
                                })
                            }
                        }
                    }
                }
                if (marcas.isNotEmpty() && marcas.values.all { it.isEmpty() }) {
                    Text(
                        "Todavía no hay empeños registrados. Las marcas que uses aparecerán aquí.",
                        color = Marca.Suave,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
    }
}

@Composable
private fun FilaMarca(tipo: String, marca: String, alElegir: () -> Unit, alQuitar: () -> Unit) {
    val propio = LogosPropios.tiene(marca)
    val conLogo = hayLogoDeMarca(marca)
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        // Los logos anchos (Tecno, Nokia) ocupan hasta tres veces su alto: 22 x 3 = 66.
        Box(Modifier.width(78.dp), contentAlignment = Alignment.CenterStart) {
            LogoDeArticulo(marca, "", tamano = 22.dp, tipo = tipo)
        }
        Column(Modifier.weight(1f)) {
            Text(marca, color = Marca.GrisOscuro, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium))
            Text(
                when {
                    propio -> "Logo propio"
                    conLogo -> "Logo de la app"
                    else -> "Sin logo"
                },
                color = Marca.Suave,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        if (propio) {
            TextButton(onClick = alQuitar) { Text("Quitar", color = Marca.Azul) }
        }
        TextButton(onClick = alElegir) {
            Text(if (conLogo) "Cambiar" else "Poner logo", color = Marca.Azul)
        }
    }
}
