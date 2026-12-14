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

    /** Google confirmó la cuenta vinculada: se puede poner una contraseña nueva. No sobrevive a irse del teléfono. */
    var nuevaClavePermitida by mutableStateOf(false)
        private set

    fun permitirNuevaClave() {
        nuevaClavePermitida = true
    }

    /** Entró con la contraseña y falta ofrecer vincular Google antes de abrir la app. */
    var pidiendoVinculo by mutableStateOf(false)
        private set

    fun pedirVinculo() {
        pidiendoVinculo = true
    }

    fun entro() {
        abierta = true
        nuevaClavePermitida = false
        pidiendoVinculo = false
    }

    fun bloquear() {
        abierta = false
        nuevaClavePermitida = false
        pidiendoVinculo = false
    }

    fun alIrAlFondo() {
        salioEn = reloj()
    }

    fun alVolver() {
        if (debeBloquear(salioEn, reloj())) bloquear()
        salioEn = null
    }
}

/** Guarda el estado de acceso para que girar la pantalla no pida entrar otra vez. */
class AccesoViewModel : ViewModel() {
    // Tiempo desde que se prendió el teléfono: cambiar la hora no salta el bloqueo de 5 minutos.
    val estado = EstadoAcceso(SystemClock::elapsedRealtime)
}
