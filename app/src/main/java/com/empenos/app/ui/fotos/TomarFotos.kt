package com.empenos.app.ui.fotos

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.empenos.app.fotos.MAXIMO_FOTOS
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Botones para agregar fotos: [tomar] abre la cámara y [elegir] la galería. */
class TomarFotos(val tomar: () -> Unit, val elegir: () -> Unit)

/**
 * Cámara y galería listas para usar. Cada foto se reduce y se guarda en la carpeta de fotos;
 * [alAgregar] recibe los nombres de los archivos. Solo se aceptan hasta [faltan] fotos.
 */
@Composable
fun rememberTomarFotos(faltan: Int, alAgregar: (List<String>) -> Unit, alError: (String) -> Unit): TomarFotos {
    val contexto = LocalContext.current
    val alcance = rememberCoroutineScope()
    val almacen = remember { almacenFotos(contexto) }
    val cupo by rememberUpdatedState(faltan)
    val agregar by rememberUpdatedState(alAgregar)
    val error by rememberUpdatedState(alError)
    val archivoCamara = remember { File(contexto.cacheDir, "fotos").apply { mkdirs() }.resolve("nueva.jpg") }
    val uriCamara = remember { FileProvider.getUriForFile(contexto, "${contexto.packageName}.fotos", archivoCamara) }

    fun guardar(uris: List<android.net.Uri>, borrarDespues: Boolean) {
        alcance.launch {
            val nombres = withContext(Dispatchers.IO) {
                uris.take(cupo).mapNotNull { uri -> reducirFoto(contexto, uri)?.let(almacen::guardarJpeg) }
                    .also { if (borrarDespues) archivoCamara.delete() }
            }
            if (nombres.size < uris.take(cupo).size) error("No se pudo abrir una de las fotos")
            if (uris.size > cupo) error("Solo caben $MAXIMO_FOTOS fotos por artículo")
            if (nombres.isNotEmpty()) agregar(nombres)
        }
    }

    val camara = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { tomada ->
        if (tomada) guardar(listOf(uriCamara), borrarDespues = true)
    }
    val permiso = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { concedido ->
        if (concedido) camara.launch(uriCamara) else error("Sin permiso de cámara no se puede tomar la foto.")
    }
    val galeria = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(MAXIMO_FOTOS)) { uris ->
        if (uris.isNotEmpty()) guardar(uris, borrarDespues = false)
    }
    return remember {
        TomarFotos(
            tomar = {
                val tiene = ContextCompat.checkSelfPermission(contexto, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                if (tiene) camara.launch(uriCamara) else permiso.launch(Manifest.permission.CAMERA)
            },
            elegir = { galeria.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        )
    }
}
