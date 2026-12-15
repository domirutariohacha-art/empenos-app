package com.empenos.app.actualizacion

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.empenos.app.ui.tema.BotonPrincipal
import com.empenos.app.ui.tema.Marca
import java.io.File
import java.util.Locale

sealed interface EstadoActualizacion {
    data object Nada : EstadoActualizacion
    data object Buscando : EstadoActualizacion
    data object AlDia : EstadoActualizacion
    data class Disponible(val version: VersionServidor) : EstadoActualizacion
    data class Bajando(val version: VersionServidor, val avance: Float) : EstadoActualizacion
    /** El APK ya está bajado y revisado; falta que Android lo instale. */
    data class Lista(val version: VersionServidor, val apk: File) : EstadoActualizacion
    data class Error(val motivo: String, val version: VersionServidor? = null) : EstadoActualizacion
}

/** Busca, baja e instala la versión nueva. Lo usan el aviso al abrir la app y la pestaña Más. */
class Actualizador(
    private val cliente: ClienteVersion,
    private val versionActual: Int,
    private val carpeta: File,
    private val descargador: Descargador = Descargador(),
) {
    var estado by mutableStateOf<EstadoActualizacion>(EstadoActualizacion.Nada)
        private set

    /** Si el usuario dijo "Después", el aviso no vuelve a salir hasta que abra la app otra vez. */
    var avisoCerrado by mutableStateOf(false)

    suspend fun buscar() {
        if (estado is EstadoActualizacion.Bajando) return
        estado = EstadoActualizacion.Buscando
        estado = when (val r = cliente.buscar(versionActual)) {
            is BusquedaVersion.Nueva -> EstadoActualizacion.Disponible(r.version)
            BusquedaVersion.AlDia -> EstadoActualizacion.AlDia
            is BusquedaVersion.Fallo -> EstadoActualizacion.Error(r.motivo)
        }
    }

    suspend fun actualizar(contexto: Context, version: VersionServidor) {
        if (!Instalador.tienePermiso(contexto)) {
            Instalador.abrirPermiso(contexto)
            estado = EstadoActualizacion.Error(
                "Activa \"Permitir de esta fuente\" para EmpeñosApp, vuelve y toca Actualizar otra vez.",
                version,
            )
            return
        }
        val listo = (estado as? EstadoActualizacion.Lista)?.takeIf { it.version == version && it.apk.exists() }
        val apk = listo?.apk ?: run {
            estado = EstadoActualizacion.Bajando(version, 0f)
            when (val d = descargador.bajar(version, carpeta) { estado = EstadoActualizacion.Bajando(version, it) }) {
                is Descarga.Lista -> d.archivo
                is Descarga.Fallo -> {
                    estado = EstadoActualizacion.Error(d.motivo, version)
                    return
                }
            }
        }
        estado = EstadoActualizacion.Lista(version, apk)
        try {
            Instalador.instalar(contexto, apk)
        } catch (e: Exception) {
            estado = EstadoActualizacion.Error("No se pudo instalar la versión nueva", version)
        }
    }
}

fun megas(bytes: Long): String = String.format(Locale.forLanguageTag("es-CO"), "%.1f MB", bytes / 1_048_576.0)

/** Lo que se muestra mientras hay una versión nueva: notas, avance de la descarga y errores. */
@Composable
fun DetalleActualizacion(estado: EstadoActualizacion) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when (estado) {
            is EstadoActualizacion.Disponible -> NotasVersion(estado.version)
            is EstadoActualizacion.Bajando -> {
                NotasVersion(estado.version)
                LinearProgressIndicator(
                    progress = { estado.avance },
                    modifier = Modifier.fillMaxWidth(),
                    color = Marca.Azul,
                    trackColor = Marca.Linea,
                )
                Text(
                    "Bajando… ${(estado.avance * 100).toInt()} % de ${megas(estado.version.tamano)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Marca.Suave,
                )
            }
            is EstadoActualizacion.Lista -> {
                NotasVersion(estado.version)
                Text(
                    Instalador.ultimoError ?: "Confirma en la ventana de Android. La app se cierra y se abre con la versión nueva; tus empeños no se borran.",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (Instalador.ultimoError != null) Marca.ErrorTexto else Marca.Suave,
                )
            }
            is EstadoActualizacion.Error -> {
                estado.version?.let { NotasVersion(it) }
                Text(estado.motivo, style = MaterialTheme.typography.bodyMedium, color = Marca.ErrorTexto)
            }
            else -> Unit
        }
    }
}

@Composable
private fun NotasVersion(v: VersionServidor) {
    Text("Versión ${v.versionName} · ${megas(v.tamano)}", style = MaterialTheme.typography.bodyMedium, color = Marca.GrisOscuro)
    if (v.notas.isNotBlank()) Text(v.notas, style = MaterialTheme.typography.bodySmall, color = Marca.Suave)
}

/** Texto del botón según lo que esté pasando. */
fun textoBotonActualizar(estado: EstadoActualizacion): String = when (estado) {
    is EstadoActualizacion.Bajando -> "Bajando…"
    is EstadoActualizacion.Lista -> "Instalar"
    else -> "Actualizar"
}

fun versionDe(estado: EstadoActualizacion): VersionServidor? = when (estado) {
    is EstadoActualizacion.Disponible -> estado.version
    is EstadoActualizacion.Bajando -> estado.version
    is EstadoActualizacion.Lista -> estado.version
    is EstadoActualizacion.Error -> estado.version
    else -> null
}

/** Aviso al abrir la app cuando hay una versión nueva. */
@Composable
fun AvisoActualizacion(actualizador: Actualizador, alActualizar: (VersionServidor) -> Unit) {
    val estado = actualizador.estado
    val version = versionDe(estado) ?: return
    if (actualizador.avisoCerrado) return
    val bajando = estado is EstadoActualizacion.Bajando
    AlertDialog(
        onDismissRequest = { if (!bajando) actualizador.avisoCerrado = true },
        title = { Text("Hay una versión nueva") },
        text = { DetalleActualizacion(estado) },
        confirmButton = {
            BotonPrincipal(
                texto = textoBotonActualizar(estado),
                alPulsar = { alActualizar(version) },
                cargando = bajando,
                textoCargando = "Bajando…",
            )
        },
        dismissButton = {
            if (!bajando) TextButton(onClick = { actualizador.avisoCerrado = true }) { Text("Después", color = Marca.Azul) }
        },
        containerColor = Marca.Blanco,
    )
}
