package com.empenos.app.ui.mas

import android.os.Build
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import com.empenos.app.avisos.SonidoIngreso
import com.empenos.app.avisos.Avisos
import com.empenos.app.copia.AccionesCopia
import com.empenos.app.copia.TarjetaCopia
import com.empenos.app.BuildConfig
import com.empenos.app.actualizacion.Actualizador
import com.empenos.app.actualizacion.DetalleActualizacion
import com.empenos.app.actualizacion.EstadoActualizacion
import com.empenos.app.actualizacion.VersionServidor
import com.empenos.app.actualizacion.textoBotonActualizar
import com.empenos.app.actualizacion.versionDe
import com.empenos.app.ui.tema.BotonPrincipal
import androidx.compose.material3.TextButton
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.layout.height
import kotlinx.coroutines.launch
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.empenos.app.R
import com.empenos.app.domain.ModeloTac
import com.empenos.app.red.EstadoImei
import com.empenos.app.ui.FichaTecnicaPlegable
import com.empenos.app.ui.HojaPreguntasTelefono
import com.empenos.app.ui.registro.HojaImeiColombia
import com.empenos.app.ui.registro.HojaImeiInfo
import com.empenos.app.ui.registro.Herramienta
import com.empenos.app.ui.registro.ListaHerramientas
import com.empenos.app.ui.registro.PantallaEscaner
import com.empenos.app.ui.tema.Campo
import com.empenos.app.ui.tema.Iconos
import com.empenos.app.seguridad.ajusteHuella
import com.empenos.app.seguridad.sirvePatron
import com.empenos.app.sistema.TarjetaSegundoPlano
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.empenos.app.ui.tema.Marca
import com.empenos.app.ui.tema.Tarjeta
import com.empenos.app.ui.tema.TituloSeccion

/**
 * Pestaña "Más": revisar un teléfono sin crear un empeño (alguien que solo viene a preguntar)
 * y los ajustes que antes estaban en el menú de tres puntos.
 */
@Composable
fun MasScreen(
    buscarModelo: suspend (String) -> ModeloTac?,
    resumenCobro: String,
    correoGoogle: String?,
    alAjustesCobro: () -> Unit,
    marcasUsadas: suspend (String) -> List<String> = { emptyList() },
    alCuentaGoogle: () -> Unit,
    actualizador: Actualizador,
    alActualizar: (VersionServidor) -> Unit,
    huellaActiva: () -> Boolean = { false },
    hayHuella: () -> Boolean = { false },
    alCambiarHuella: (prender: Boolean, listo: (Boolean) -> Unit) -> Unit = { _, _ -> },
    copia: AccionesCopia? = null,
) {
    var verLogos by rememberSaveable { mutableStateOf(false) }
    val contexto = LocalContext.current
    var imei by rememberSaveable { mutableStateOf("") }
    var escaneando by remember { mutableStateOf(false) }
    var herramienta by remember { mutableStateOf<Herramienta?>(null) }
    // Lo que se averigua vale solo para el IMEI con el que se averiguó.
    var porImei by remember { mutableStateOf<ModeloTac?>(null) }
    var deImeiInfo by remember { mutableStateOf<Pair<String, ModeloTac>?>(null) }
    var ficha by remember { mutableStateOf<Pair<String, List<Pair<String, String>>>?>(null) }
    var colombia by remember { mutableStateOf<Pair<String, EstadoImei>?>(null) }

    val tac = imei.take(8)
    LaunchedEffect(tac) { porImei = if (tac.length == 8) buscarModelo(tac) else null }
    val equipo = deImeiInfo?.takeIf { it.first == imei }?.second ?: porImei
    val completo = imei.length == 15

    val permisoCamara = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { escaneando = it }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Más", style = MaterialTheme.typography.headlineSmall, color = Marca.GrisOscuro)

        Tarjeta {
            TituloSeccion("Revisar un teléfono")
            Text(
                "Para cuando alguien solo viene a preguntar. No se crea ningún empeño.",
                color = Marca.Suave,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
            )
            Campo(
                valor = imei,
                alCambiar = { imei = it.filter(Char::isDigit).take(15) },
                etiqueta = "IMEI",
                ayuda = equipo?.let { "Es un ${"${it.marca} ${it.modelo}".trim()}" }
                    ?: "${imei.length} de 15 dígitos · marca *#06# en el celular",
                teclado = KeyboardOptions(keyboardType = KeyboardType.Number),
                iconoFinal = {
                    IconButton(onClick = {
                        val tiene = ContextCompat.checkSelfPermission(contexto, Manifest.permission.CAMERA) ==
                            PackageManager.PERMISSION_GRANTED
                        if (tiene) escaneando = true else permisoCamara.launch(Manifest.permission.CAMERA)
                    }) { Icon(Iconos.Escanear, contentDescription = "Escanear IMEI con la cámara") }
                },
            )
            colombia?.takeIf { it.first == imei }?.let { (_, estado) ->
                val reportado = estado == EstadoImei.Robado
                Text(
                    if (reportado) "Reportado en IMEI Colombia. No recibas este teléfono." else "IMEI Colombia: no está reportado.",
                    color = if (reportado) Marca.ErrorTexto else Marca.ExitoTexto,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            ficha?.takeIf { it.first == imei }?.let { (_, lista) ->
                FichaTecnicaPlegable(lista, modifier = Modifier.padding(top = 8.dp), nota = "Según imei.info, para este modelo.")
            }
            Spacer(Modifier.size(4.dp))
            ListaHerramientas(
                imeiCompleto = completo,
                marca = equipo?.marca.orEmpty(),
                modelo = equipo?.modelo.orEmpty(),
                alElegir = { herramienta = it },
            )
        }

        Tarjeta {
            TituloSeccion("Ajustes")
            FilaAjuste(
                titulo = "Ajustes de cobro",
                detalle = resumenCobro,
                alTocar = alAjustesCobro,
            )
            HorizontalDivider(color = Marca.Linea)
            FilaAjuste(
                titulo = "Logos de marcas",
                detalle = "Ponle logo a las marcas que la app no trae",
                alTocar = { verLogos = true },
            )
            HorizontalDivider(color = Marca.Linea)
            FilaAjuste(
                titulo = if (correoGoogle == null) "Vincular cuenta de Google" else "Cambiar cuenta de Google",
                detalle = correoGoogle?.let { "Recuperas la contraseña con $it" }
                    ?: "Para recuperar la contraseña si la olvidas",
                alTocar = alCuentaGoogle,
                icono = { Image(painterResource(R.drawable.ic_google), contentDescription = null, modifier = Modifier.size(20.dp)) },
            )
        }

        copia?.let { TarjetaCopia(it, alVincular = alCuentaGoogle) }

        TarjetaHuella(huellaActiva, hayHuella, alCambiarHuella)

        TarjetaSegundoPlano()
        TarjetaAvisos()

        TarjetaVersion(actualizador, alActualizar)
    }

    if (verLogos) PantallaLogosMarcas(marcasUsadas, alCerrar = { verLogos = false })

    when (herramienta) {
        Herramienta.COLOMBIA -> HojaImeiColombia(
            imei = imei,
            alElegir = { estado -> colombia = imei to estado; herramienta = null },
            alCerrar = { herramienta = null },
        )
        Herramienta.IMEI_INFO -> HojaImeiInfo(
            imei = imei,
            alUsar = { encontrado, caracteristicas, _ ->
                deImeiInfo = imei to encontrado
                if (caracteristicas.isNotEmpty()) ficha = imei to caracteristicas
                herramienta = null
            },
            alCerrar = { herramienta = null },
        )
        Herramienta.PREGUNTAR -> equipo?.let {
            HojaPreguntasTelefono(it.marca, it.modelo, alCerrar = { herramienta = null })
        }
        null -> Unit
    }
    if (escaneando) {
        PantallaEscaner(alDetectar = { imei = it; escaneando = false }, alCerrar = { escaneando = false })
    }
}

@Composable
private fun FilaAjuste(titulo: String, detalle: String, alTocar: () -> Unit, icono: (@Composable () -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button, onClick = alTocar).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icono != null) {
            Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) { icono() }
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(titulo, color = Marca.GrisOscuro, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium))
            Text(detalle, color = Marca.Suave, style = MaterialTheme.typography.bodySmall)
        }
        Icon(Iconos.Flecha, contentDescription = null, tint = Marca.Suave, modifier = Modifier.size(20.dp).rotate(-90f))
    }
}

/** Versión instalada y botón para buscar o instalar la nueva, como en Play Store. */
@Composable
private fun TarjetaVersion(actualizador: Actualizador, alActualizar: (VersionServidor) -> Unit) {
    val alcance = rememberCoroutineScope()
    val estado = actualizador.estado
    val nueva = versionDe(estado)
    Tarjeta {
        TituloSeccion("Versión de la app")
        Text("Tienes la versión ${BuildConfig.VERSION_NAME}", color = Marca.GrisOscuro, style = MaterialTheme.typography.bodyLarge)
        when {
            nueva != null -> {
                DetalleActualizacion(estado)
                Spacer(Modifier.height(4.dp))
                BotonPrincipal(
                    texto = textoBotonActualizar(estado),
                    alPulsar = { alActualizar(nueva) },
                    cargando = estado is EstadoActualizacion.Bajando,
                    textoCargando = "Bajando…",
                )
            }
            else -> {
                when (estado) {
                    EstadoActualizacion.AlDia -> Text("Ya tienes la última versión.", color = Marca.ExitoTexto, style = MaterialTheme.typography.bodyMedium)
                    is EstadoActualizacion.Error -> Text(estado.motivo, color = Marca.ErrorTexto, style = MaterialTheme.typography.bodyMedium)
                    else -> Unit
                }
                TextButton(
                    onClick = { alcance.launch { actualizador.buscar() } },
                    enabled = estado != EstadoActualizacion.Buscando,
                ) {
                    Text(if (estado == EstadoActualizacion.Buscando) "Buscando…" else "Buscar actualización", color = Marca.Azul)
                }
            }
        }
    }
}

/** Interruptor para entrar con la huella. Al prenderlo se pide la huella una vez para confirmar. */
@Composable
private fun TarjetaHuella(
    huellaActiva: () -> Boolean,
    hayHuella: () -> Boolean,
    alCambiar: (prender: Boolean, listo: (Boolean) -> Unit) -> Unit,
) {
    var activa by remember { mutableStateOf(huellaActiva()) }
    var hay by remember { mutableStateOf(hayHuella()) }
    // Al volver de los ajustes del teléfono (donde pudo guardar una huella), se revisa de nuevo.
    LifecycleResumeEffect(Unit) {
        hay = hayHuella()
        activa = huellaActiva()
        onPauseOrDispose {}
    }
    val ajuste = ajusteHuella(activa, hay, conPatron = sirvePatron())
    Tarjeta {
        TituloSeccion("Seguridad")
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .toggleable(
                    value = ajuste.prendido,
                    enabled = ajuste.sePuedeTocar,
                    role = Role.Switch,
                    onValueChange = { nuevo -> alCambiar(nuevo) { activa = it } },
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Iconos.Huella, contentDescription = null, tint = if (ajuste.sePuedeTocar) Marca.Azul else Marca.Suave)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    ajuste.titulo,
                    color = if (ajuste.sePuedeTocar) Marca.GrisOscuro else Marca.Suave,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                )
                Text(ajuste.detalle, color = Marca.Suave, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.width(12.dp))
            Switch(
                checked = ajuste.prendido,
                onCheckedChange = null,
                enabled = ajuste.sePuedeTocar,
                colors = SwitchDefaults.colors(checkedTrackColor = Marca.Azul, checkedThumbColor = Marca.Blanco),
            )
        }
    }
}

/** Interruptores del aviso de cada mañana y del sonido cuando entra plata. */
@Composable
private fun TarjetaAvisos() {
    val contexto = LocalContext.current
    var activo by remember { mutableStateOf(Avisos.activo(contexto) && Avisos.tienePermiso(contexto)) }
    var sonido by remember { mutableStateOf(SonidoIngreso.activo(contexto)) }
    val permiso = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        Avisos.cambiar(contexto, ok)
        activo = ok
    }
    fun cambiar(nuevo: Boolean) {
        if (nuevo && !Avisos.tienePermiso(contexto) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permiso.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            Avisos.cambiar(contexto, nuevo)
            activo = nuevo
        }
    }
    Tarjeta {
        TituloSeccion("Avisos")
        FilaInterruptor(
            "Empeños por vencer", "Cada mañana a las 8, si hay vencidos o que vencen esta semana",
            prendido = activo, alCambiar = ::cambiar,
        )
        FilaInterruptor(
            "Sonido cuando entra plata", "Al registrar un pago, un abono o una venta. No suena si el teléfono está en silencio",
            prendido = sonido,
            alCambiar = {
                sonido = it
                SonidoIngreso.cambiar(contexto, it)
                SonidoIngreso.sonar(contexto) // al prenderlo se escucha cómo es
            },
        )
    }
}

@Composable
private fun FilaInterruptor(titulo: String, detalle: String, prendido: Boolean, alCambiar: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(value = prendido, role = Role.Switch, onValueChange = alCambiar),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(titulo, color = Marca.GrisOscuro, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium))
            Text(detalle, color = Marca.Suave, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = prendido,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(checkedTrackColor = Marca.Azul, checkedThumbColor = Marca.Blanco),
        )
    }
}
