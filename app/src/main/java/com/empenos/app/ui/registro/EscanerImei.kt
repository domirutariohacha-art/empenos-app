package com.empenos.app.ui.registro

import android.util.Log
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Vista de cámara que busca un código de 15 dígitos (IMEI) y llama a [onImeiDetectado] una sola vez.
 * Requiere que el permiso de cámara ya esté concedido.
 */
@Composable
fun EscanerImei(
    onImeiDetectado: (String) -> Unit,
    modifier: Modifier = Modifier,
    linterna: Boolean = false,
    alSaberSiHayLinterna: (Boolean) -> Unit = {},
) {
    val contexto = LocalContext.current
    val ciclo = LocalLifecycleOwner.current
    val analizador = remember { Executors.newSingleThreadExecutor() }
    val lector = remember { BarcodeScanning.getClient() }
    val yaDetectado = remember { AtomicBoolean(false) }
    var camara by remember { mutableStateOf<Camera?>(null) }

    LaunchedEffect(camara, linterna) {
        camara?.takeIf { it.cameraInfo.hasFlashUnit() }?.cameraControl?.enableTorch(linterna)
    }

    DisposableEffect(Unit) {
        onDispose {
            analizador.shutdown()
            lector.close()
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            // TextureView: se recorta dentro de su espacio y no se pinta encima de los textos.
            val vista = PreviewView(ctx).apply {
                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                scaleType = PreviewView.ScaleType.FILL_CENTER
            }
            val futuro = ProcessCameraProvider.getInstance(ctx)
            futuro.addListener({
                val proveedor = futuro.get()
                val vistaPrevia = Preview.Builder().build()
                    .also { it.surfaceProvider = vista.surfaceProvider }
                val analisis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                analisis.setAnalyzer(analizador) { imagen ->
                    val medio = imagen.image
                    if (medio == null || yaDetectado.get()) {
                        imagen.close()
                        return@setAnalyzer
                    }
                    val entrada = InputImage.fromMediaImage(medio, imagen.imageInfo.rotationDegrees)
                    lector.process(entrada)
                        .addOnSuccessListener { codigos ->
                            val imei = codigos
                                .mapNotNull { it.rawValue?.filter(Char::isDigit) }
                                .firstOrNull { it.length == 15 }
                            if (imei != null && yaDetectado.compareAndSet(false, true)) {
                                ContextCompat.getMainExecutor(ctx).execute { onImeiDetectado(imei) }
                            }
                        }
                        .addOnFailureListener { Log.w("EscanerImei", "Fallo al leer código", it) }
                        .addOnCompleteListener { imagen.close() }
                }
                proveedor.unbindAll()
                val enlazada = proveedor.bindToLifecycle(ciclo, CameraSelector.DEFAULT_BACK_CAMERA, vistaPrevia, analisis)
                camara = enlazada
                alSaberSiHayLinterna(enlazada.cameraInfo.hasFlashUnit())
            }, ContextCompat.getMainExecutor(ctx))
            vista
        },
    )
}
