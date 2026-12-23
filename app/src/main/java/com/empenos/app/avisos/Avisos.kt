package com.empenos.app.avisos

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.empenos.app.MainActivity
import com.empenos.app.R
import com.empenos.app.data.db.EmpenosDatabase
import com.empenos.app.domain.Alerta
import com.empenos.app.domain.estadoAlerta
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/** Aviso de cada mañana con los empeños vencidos y por vencer. */
object Avisos {
    const val EXTRA_ABRIR = "abrirFiltro"
    private const val ABRIR_PRESTAMOS = "PRESTAMOS"
    private const val CANAL = "vencimientos"
    private const val TRABAJO = "aviso-vencimientos"
    private const val HORA = 8
    private const val PREFERENCIAS = "avisos"
    private const val ACTIVO = "diarioActivo"

    fun activo(contexto: Context): Boolean =
        contexto.getSharedPreferences(PREFERENCIAS, Context.MODE_PRIVATE).getBoolean(ACTIVO, true)

    fun cambiar(contexto: Context, activo: Boolean) {
        contexto.getSharedPreferences(PREFERENCIAS, Context.MODE_PRIVATE).edit().putBoolean(ACTIVO, activo).apply()
        programar(contexto)
    }

    /** Se llama al abrir la app: deja programado (o quitado) el aviso de las 8 de la mañana. */
    fun programar(contexto: Context) {
        val trabajos = WorkManager.getInstance(contexto)
        if (!activo(contexto)) {
            trabajos.cancelUniqueWork(TRABAJO)
            return
        }
        val espera = esperaHastaLas(HORA, LocalDateTime.now())
        val pedido = PeriodicWorkRequestBuilder<TrabajoAviso>(24, TimeUnit.HOURS)
            .setInitialDelay(espera.toMinutes(), TimeUnit.MINUTES)
            .build()
        // UPDATE: si la hora cambió, se acomoda sin duplicar el aviso.
        trabajos.enqueueUniquePeriodicWork(TRABAJO, ExistingPeriodicWorkPolicy.UPDATE, pedido)
    }

    /** El permiso de notificaciones se pide sola una vez al entrar; después se cambia en Más. */
    fun tocaPedirPermiso(contexto: Context): Boolean {
        val preferencias = contexto.getSharedPreferences(PREFERENCIAS, Context.MODE_PRIVATE)
        if (!activo(contexto) || tienePermiso(contexto) || preferencias.getBoolean("permisoPedido", false)) return false
        preferencias.edit().putBoolean("permisoPedido", true).apply()
        return true
    }

    fun tienePermiso(contexto: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(contexto, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** Revisa la base y, si hay algo vencido o por vencer, muestra la notificación. */
    fun revisarYAvisar(contexto: Context) {
        if (!activo(contexto) || !tienePermiso(contexto)) return
        val hoy = LocalDate.now()
        val base = EmpenosDatabase.crear(contexto)
        val zona = ZoneId.systemDefault()
        val (alertas, prestamos) = try {
            // Los que ya están en venta no se avisan: ya se decidió qué hacer con ellos.
            base.listaDao().activos().filter { it.estado == "ACTIVO" }.map {
                estadoAlerta(Instant.ofEpochMilli(it.vencimiento).atZone(zona).toLocalDate(), hoy)
            } to base.prestamoDao().activos("ME_DEBEN").map {
                estadoAlerta(Instant.ofEpochMilli(it.fechaVencimiento).atZone(zona).toLocalDate(), hoy)
            }
        } finally {
            base.close()
        }
        val aviso = avisoVencimientos(alertas, prestamos) ?: return
        mostrar(contexto, aviso)
    }

    private fun mostrar(contexto: Context, aviso: AvisoVencimientos) {
        val gestor = contexto.getSystemService(NotificationManager::class.java)
        gestor.createNotificationChannel(
            NotificationChannel(CANAL, "Empeños por vencer", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Un aviso cada mañana con los empeños vencidos y los que vencen esta semana"
            },
        )
        val abrir = PendingIntent.getActivity(
            contexto,
            0,
            Intent(contexto, MainActivity::class.java)
                .putExtra(EXTRA_ABRIR, if (aviso.abrePrestamos) ABRIR_PRESTAMOS else aviso.abrir.name)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val texto = if (aviso.abrePrestamos) "Toca para ver a quién cobrarle." else "Toca para verlos y cobrar o llamar al cliente."
        // En la pantalla bloqueada no se muestran las cifras.
        val publica = NotificationCompat.Builder(contexto, CANAL)
            .setSmallIcon(R.drawable.ic_notificacion)
            .setContentTitle("EmpeñosApp")
            .setContentText("Tienes empeños para revisar")
            .build()
        val notificacion = NotificationCompat.Builder(contexto, CANAL)
            .setSmallIcon(R.drawable.ic_notificacion)
            .setColor(0xFF005198.toInt())
            .setContentTitle(aviso.titulo)
            .setContentText(texto)
            .setContentIntent(abrir)
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publica)
            .build()
        try {
            NotificationManagerCompat.from(contexto).notify(1, notificacion)
        } catch (e: SecurityException) {
            // Quitaron el permiso justo ahora: no hay nada que hacer.
        }
    }

    /** True si la notificación pide abrir la lista de préstamos. */
    fun abrePrestamos(intent: Intent?): Boolean = intent?.getStringExtra(EXTRA_ABRIR) == ABRIR_PRESTAMOS

    /** Filtro que pide la notificación al abrir la app, o null. */
    fun filtroDe(intent: Intent?): Alerta? =
        intent?.getStringExtra(EXTRA_ABRIR)?.let { nombre -> Alerta.entries.firstOrNull { it.name == nombre } }
}

class TrabajoAviso(contexto: Context, parametros: WorkerParameters) : CoroutineWorker(contexto, parametros) {
    override suspend fun doWork(): Result {
        Avisos.revisarYAvisar(applicationContext)
        return Result.success()
    }
}
