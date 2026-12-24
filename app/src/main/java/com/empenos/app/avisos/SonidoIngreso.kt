package com.empenos.app.avisos

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import com.empenos.app.R

/** Sonido corto cuando se registra plata que entra. Con el teléfono en silencio no suena. */
object SonidoIngreso {
    private const val PREFERENCIAS = "sonidos"
    private const val ACTIVO = "ingreso"

    fun activo(contexto: Context): Boolean =
        contexto.getSharedPreferences(PREFERENCIAS, Context.MODE_PRIVATE).getBoolean(ACTIVO, true)

    fun cambiar(contexto: Context, activo: Boolean) =
        contexto.getSharedPreferences(PREFERENCIAS, Context.MODE_PRIVATE).edit().putBoolean(ACTIVO, activo).apply()

    /** Si algo falla no suena y ya: el cobro quedó guardado y eso es lo importante. */
    fun sonar(contexto: Context) {
        if (!activo(contexto)) return
        runCatching {
            // Como sonido del sistema: respeta el modo silencio y no corta la música.
            val como = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            MediaPlayer.create(contexto.applicationContext, R.raw.ingreso, como, 0)?.apply {
                setOnCompletionListener { it.release() }
                setOnErrorListener { reproductor, _, _ -> reproductor.release(); true }
                start()
            }
        }
    }
}
