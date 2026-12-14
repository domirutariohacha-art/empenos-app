package com.empenos.app.ui.acceso

import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.empenos.app.seguridad.debeBloquear

/**
 * Si la app está abierta o hay que pedir entrar. Empieza cerrada; se vuelve a cerrar
 * con el candado o al volver después de más de 5 minutos en segundo plano.
 */
class EstadoAcceso(private val reloj: () -> Long = System::currentTimeMillis) {
    var abierta by mutableStateOf(false)
        private set
    private var salioEn: Long? = null

    fun entro() {
        abierta = true
    }

    fun bloquear() {
        abierta = false
    }

    fun alIrAlFondo() {
        salioEn = reloj()
    }

    fun alVolver() {
        if (debeBloquear(salioEn, reloj())) abierta = false
        salioEn = null
    }
}

/** Guarda el estado de acceso para que girar la pantalla no pida entrar otra vez. */
class AccesoViewModel : ViewModel() {
    // Tiempo desde que se prendió el teléfono: cambiar la hora no salta el bloqueo de 5 minutos.
    val estado = EstadoAcceso(SystemClock::elapsedRealtime)
}
