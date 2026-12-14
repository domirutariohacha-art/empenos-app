package com.empenos.app.ui.registro

import com.empenos.app.domain.ModeloTac

/** Marca y modelo que pone el formulario; [tac] es el del IMEI del que salieron (null si no salieron del IMEI). */
data class Llenado(val marca: String, val modelo: String, val porImei: Boolean, val tac: String?)

/**
 * Qué hacer con marca y modelo cuando cambia el IMEI. Devuelve null si no se tocan.
 * Lo que salió del IMEI (base TAC o imei.info) se cambia al poner el IMEI de otro teléfono;
 * lo que escribió la persona se deja quieto.
 */
fun llenarPorTac(
    encontrado: ModeloTac?,
    marca: String,
    modelo: String,
    llenadoPorImei: Boolean,
    tacLlenado: String?,
    tac: String,
): Llenado? = when {
    llenadoPorImei && tacLlenado == tac -> null
    encontrado != null && (llenadoPorImei || (marca.isBlank() && modelo.isBlank())) ->
        Llenado(encontrado.marca, encontrado.modelo, porImei = true, tac = tac)
    encontrado == null && llenadoPorImei -> Llenado("", "", porImei = false, tac = null)
    else -> null
}
