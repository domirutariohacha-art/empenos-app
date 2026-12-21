package com.empenos.app.sistema

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.empenos.app.ui.tema.Marca
import com.empenos.app.ui.tema.Tarjeta
import com.empenos.app.ui.tema.TituloSeccion

/**
 * Abre la ventana de Android del permiso y, al volver, en un Xiaomi, la pantalla de inicio automático.
 * Devuelve la función que lo arranca.
 */
@Composable
fun rememberPedirSegundoPlano(alVolver: () -> Unit = {}): () -> Unit {
    val contexto = LocalContext.current
    val lanzador = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (esXiaomi()) abrirInicioAutomatico(contexto)
        alVolver()
    }
    return {
        try {
            lanzador.launch(intentPermisoBateria(contexto))
        } catch (_: Exception) {
            // Si el teléfono no tiene esa ventana, al menos se abre la información de la app.
            runCatching { contexto.startActivity(intentInfoApp(contexto)) }
        }
    }
}

/** Se ofrece una sola vez después de entrar. */
@Composable
fun OfrecerSegundoPlanoDialogo(alPermitir: () -> Unit, alNoAhora: () -> Unit) {
    AlertDialog(
        onDismissRequest = alNoAhora,
        containerColor = Marca.Blanco,
        shape = RoundedCornerShape(5.dp),
        title = { Text("Que la app no se cierre sola", color = Marca.GrisOscuro) },
        text = {
            Text(
                "El teléfono cierra las apps para ahorrar batería. Si das permiso, EmpeñosApp sigue abierta " +
                    "y los avisos de la mañana llegan." +
                    if (esXiaomi()) "\n\nDespués se abre el \"Inicio automático\": prende EmpeñosApp ahí." else "",
                color = Marca.GrisOscuro,
            )
        },
        confirmButton = { TextButton(onClick = alPermitir) { Text("Permitir", color = Marca.Azul) } },
        dismissButton = { TextButton(onClick = alNoAhora) { Text("Ahora no", color = Marca.Azul) } },
    )
}

/** Fila en Más para hacerlo después, o si se dijo "Ahora no". */
@Composable
fun TarjetaSegundoPlano() {
    val contexto = LocalContext.current
    var sinRestriccion by remember { mutableStateOf(sinRestriccionBateria(contexto)) }
    // Al volver de la ventana del permiso o de los ajustes, se revisa de nuevo.
    LifecycleResumeEffect(Unit) {
        sinRestriccion = sinRestriccionBateria(contexto)
        onPauseOrDispose {}
    }
    val pedir = rememberPedirSegundoPlano { sinRestriccion = sinRestriccionBateria(contexto) }
    val ajuste = ajusteSegundoPlano(sinRestriccion)
    Tarjeta {
        TituloSeccion("Batería")
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "Que no se cierre sola",
                    color = Marca.GrisOscuro,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                )
                Text(
                    ajuste.detalle,
                    color = if (ajuste.listo) Marca.ExitoTexto else Marca.Suave,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (!ajuste.listo) TextButton(onClick = pedir) { Text("Permitir", color = Marca.Azul) }
        }
        if (esXiaomi()) {
            TextButton(onClick = { abrirInicioAutomatico(contexto) }) {
                Text("Abrir inicio automático (Xiaomi)", color = Marca.Azul)
            }
        }
    }
}
