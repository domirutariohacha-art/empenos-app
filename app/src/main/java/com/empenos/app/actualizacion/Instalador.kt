package com.empenos.app.actualizacion

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File

/**
 * Instala el APK encima de la app, como hace Play Store: sin desinstalar y sin perder los datos.
 * Android pide una confirmación; si la app misma instaló la versión anterior, desde Android 12 ya no.
 */
object Instalador {
    /** Último error de instalación, para mostrarlo en pantalla. Lo escribe [ReceptorInstalacion]. */
    var ultimoError by mutableStateOf<String?>(null)

    /** Android pide permitir una vez "Instalar apps desconocidas" para EmpeñosApp. */
    fun tienePermiso(contexto: Context): Boolean = contexto.packageManager.canRequestPackageInstalls()

    fun abrirPermiso(contexto: Context) {
        contexto.startActivity(
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${contexto.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    fun instalar(contexto: Context, apk: File) {
        ultimoError = null
        val instalador = contexto.packageManager.packageInstaller
        val parametros = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(contexto.packageName)
            setSize(apk.length())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
        }
        val id = instalador.createSession(parametros)
        instalador.openSession(id).use { sesion ->
            sesion.openWrite("empenos.apk", 0, apk.length()).use { salida ->
                apk.inputStream().use { it.copyTo(salida) }
                sesion.fsync(salida)
            }
            // Mutable: Android le agrega el resultado de la instalación.
            val aviso = PendingIntent.getBroadcast(
                contexto,
                id,
                Intent(contexto, ReceptorInstalacion::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
            )
            sesion.commit(aviso.intentSender)
        }
    }
}

/** Recibe lo que pasó con la instalación. Si Android quiere confirmación, abre su ventana. */
class ReceptorInstalacion : BroadcastReceiver() {
    override fun onReceive(contexto: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val confirmar = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                } else {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT)
                }
                confirmar?.let { contexto.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
            PackageInstaller.STATUS_SUCCESS -> Instalador.ultimoError = null
            PackageInstaller.STATUS_FAILURE_ABORTED -> Instalador.ultimoError = "Se canceló la instalación"
            PackageInstaller.STATUS_FAILURE_CONFLICT, PackageInstaller.STATUS_FAILURE_INCOMPATIBLE ->
                Instalador.ultimoError = "No se pudo instalar encima: esta app se instaló desde otro computador. Desinstálala una vez e instala la nueva."
            PackageInstaller.STATUS_FAILURE_STORAGE -> Instalador.ultimoError = "No hay espacio en el teléfono"
            else -> Instalador.ultimoError = "No se pudo instalar la versión nueva"
        }
    }
}
