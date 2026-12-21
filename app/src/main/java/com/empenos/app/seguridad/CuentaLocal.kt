package com.empenos.app.seguridad

import java.util.Base64

sealed interface ResultadoCrear {
    data object Lista : ResultadoCrear
    data class Error(val motivo: String) : ResultadoCrear
}

sealed interface ResultadoEntrada {
    data object Adentro : ResultadoEntrada
    data object Incorrecto : ResultadoEntrada
    data class Espera(val segundos: Long) : ResultadoEntrada
}

/**
 * El único usuario de la app, guardado solo en el teléfono.
 * Tras 5 intentos fallidos seguidos hay que esperar 30 segundos; la espera queda guardada
 * para que cerrar y abrir la app no la salte.
 */
class CuentaLocal(
    private val prefs: Preferencias,
    private val reloj: () -> Long = System::currentTimeMillis,
    private val iteraciones: Int = Contrasena.ITERACIONES,
    /** Se llama cuando se conoce la contraseña: [nueva] si se acaba de poner. La copia de seguridad la usa para su llave. */
    private val alConocerClave: (clave: CharArray, nueva: Boolean) -> Unit = { _, _ -> },
) {
    fun existe(): Boolean = prefs.texto(HASH) != null

    fun usuario(): String? = prefs.texto(USUARIO)

    fun crear(usuario: String, clave: CharArray, repetir: CharArray): ResultadoCrear {
        try {
            if (existe()) return ResultadoCrear.Error("Ya hay un usuario creado")
            val limpio = usuario.trim()
            if (limpio.isEmpty()) return ResultadoCrear.Error("Escribe un usuario")
            validarClave(clave, repetir)?.let { return it }
            prefs.ponerTexto(USUARIO, limpio)
            guardarClave(clave)
            alConocerClave(clave, true)
            return ResultadoCrear.Lista
        } finally {
            clave.fill('\u0000')
            repetir.fill('\u0000')
        }
    }

    /**
     * Pone una contraseña nueva sin pedir la vieja. Solo se llama después de confirmar
     * la cuenta de Google vinculada. Borra los fallos y la espera; no toca los datos ni la huella.
     */
    fun cambiarClave(nueva: CharArray, repetir: CharArray): ResultadoCrear {
        try {
            if (!existe()) return ResultadoCrear.Error("No hay un usuario creado")
            validarClave(nueva, repetir)?.let { return it }
            guardarClave(nueva)
            alConocerClave(nueva, true)
            return ResultadoCrear.Lista
        } finally {
            nueva.fill('\u0000')
            repetir.fill('\u0000')
        }
    }

    private fun validarClave(clave: CharArray, repetir: CharArray): ResultadoCrear.Error? = when {
        clave.size < MINIMO -> ResultadoCrear.Error("La contraseña debe tener al menos 6 caracteres")
        !clave.contentEquals(repetir) -> ResultadoCrear.Error("Las contraseñas no coinciden")
        else -> null
    }

    private fun guardarClave(clave: CharArray) {
        val sal = Contrasena.crearSal()
        prefs.ponerTexto(SAL, base64(sal))
        prefs.ponerNumero(ITERACIONES, iteraciones.toLong())
        prefs.ponerTexto(HASH, base64(Contrasena.hash(clave, sal, iteraciones)))
        prefs.ponerNumero(FALLOS, null)
        prefs.ponerNumero(BLOQUEADO_HASTA, null)
    }

    /** Cuenta de Google con la que se puede recuperar la contraseña (id de Supabase y correo). */
    fun vincularGoogle(id: String, correo: String) {
        prefs.ponerTexto(GOOGLE_ID, id)
        prefs.ponerTexto(GOOGLE_CORREO, correo)
    }

    fun googleId(): String? = prefs.texto(GOOGLE_ID)

    fun correoGoogle(): String? = prefs.texto(GOOGLE_CORREO)

    /** Ya se ofreció vincular Google una vez (se vinculara o no). */
    var vinculoOfrecido: Boolean
        get() = prefs.texto(VINCULO_OFRECIDO) != null
        set(valor) = prefs.ponerTexto(VINCULO_OFRECIDO, if (valor) "1" else null)

    fun entrar(usuario: String, clave: CharArray): ResultadoEntrada {
        try {
            val ahora = reloj()
            val hasta = prefs.numero(BLOQUEADO_HASTA)
            if (hasta != null) {
                // Si el reloj se atrasó, la espera guardada podría quedar a horas: nunca más de 30 s.
                val fin = minOf(hasta, ahora + ESPERA_MS)
                if (fin != hasta) prefs.ponerNumero(BLOQUEADO_HASTA, fin)
                if (ahora < fin) return ResultadoEntrada.Espera((fin - ahora + 999) / 1000)
                prefs.ponerNumero(BLOQUEADO_HASTA, null)
            }
            val guardado = prefs.texto(USUARIO)
            val sal = prefs.texto(SAL)?.let(::bytes)
            val hash = prefs.texto(HASH)?.let(::bytes)
            val vueltas = prefs.numero(ITERACIONES)?.toInt() ?: iteraciones
            val bien = guardado != null && sal != null && hash != null &&
                guardado.lowercase() == usuario.trim().lowercase() &&
                Contrasena.coincide(clave, sal, vueltas, hash)
            if (bien) {
                prefs.ponerNumero(FALLOS, null)
                alConocerClave(clave, false)
                return ResultadoEntrada.Adentro
            }
            val fallos = (prefs.numero(FALLOS) ?: 0) + 1
            if (fallos >= MAX_FALLOS) {
                prefs.ponerNumero(FALLOS, null)
                prefs.ponerNumero(BLOQUEADO_HASTA, ahora + ESPERA_MS)
            } else {
                prefs.ponerNumero(FALLOS, fallos)
            }
            return ResultadoEntrada.Incorrecto
        } finally {
            clave.fill('\u0000')
        }
    }

    var huellaActiva: Boolean
        get() = prefs.texto(HUELLA) != null
        set(valor) = prefs.ponerTexto(HUELLA, if (valor) "1" else null)

    var huellaOfrecida: Boolean
        get() = prefs.texto(HUELLA_OFRECIDA) != null
        set(valor) = prefs.ponerTexto(HUELLA_OFRECIDA, if (valor) "1" else null)

    /** Ya se ofreció que el teléfono no cierre la app para ahorrar batería (se ofrece una sola vez). */
    var segundoPlanoOfrecido: Boolean
        get() = prefs.texto(SEGUNDO_PLANO_OFRECIDO) != null
        set(valor) = prefs.ponerTexto(SEGUNDO_PLANO_OFRECIDO, if (valor) "1" else null)

    /** Las huellas del teléfono cambiaron: se apaga la huella y se vuelve a ofrecer al entrar con la contraseña. */
    fun olvidarHuella() {
        huellaActiva = false
        huellaOfrecida = false
    }

    private fun base64(datos: ByteArray) = Base64.getEncoder().encodeToString(datos)
    private fun bytes(texto: String) = Base64.getDecoder().decode(texto)

    private companion object {
        const val MINIMO = 6
        const val MAX_FALLOS = 5
        const val ESPERA_MS = 30_000L
        const val USUARIO = "usuario"
        const val SAL = "sal"
        const val HASH = "hash"
        const val ITERACIONES = "iteraciones"
        const val FALLOS = "fallos"
        const val BLOQUEADO_HASTA = "bloqueadoHasta"
        const val HUELLA = "huella"
        const val HUELLA_OFRECIDA = "huellaOfrecida"
        const val SEGUNDO_PLANO_OFRECIDO = "segundoPlanoOfrecido"
        const val GOOGLE_ID = "googleId"
        const val GOOGLE_CORREO = "googleCorreo"
        const val VINCULO_OFRECIDO = "vinculoOfrecido"
    }
}

/** True si la app estuvo en segundo plano más del límite (5 minutos) y hay que pedir entrar otra vez. */
fun debeBloquear(salioEn: Long?, ahora: Long, limiteMs: Long = 5 * 60_000L): Boolean =
    salioEn != null && ahora - salioEn > limiteMs
