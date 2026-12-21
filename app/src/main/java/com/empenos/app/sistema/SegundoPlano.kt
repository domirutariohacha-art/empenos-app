package com.empenos.app.sistema

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings

/**
 * Que el teléfono no cierre la app para ahorrar batería. Android deja pedirlo desde la app con su propia
 * ventana. En los Xiaomi además está el "Inicio automático", que no se puede pedir: solo abrir su pantalla.
 */
data class AjusteSegundoPlano(val listo: Boolean, val detalle: String)

fun ajusteSegundoPlano(sinRestriccion: Boolean): AjusteSegundoPlano =
    if (sinRestriccion) AjusteSegundoPlano(true, "Listo: el teléfono no la cierra para ahorrar batería")
    else AjusteSegundoPlano(false, "El teléfono la puede cerrar para ahorrar batería")

/** El aviso sale una sola vez, y nunca si ya tiene el permiso. */
fun debeOfrecerSegundoPlano(ofrecido: Boolean, sinRestriccion: Boolean): Boolean = !ofrecido && !sinRestriccion

fun sinRestriccionBateria(contexto: Context): Boolean =
    contexto.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(contexto.packageName) == true

/** La ventana de Android que pregunta si la app puede seguir abierta. */
@SuppressLint("BatteryLife") // La app no está en la Play Store y su trabajo lo necesita: los avisos y no perder lo abierto.
fun intentPermisoBateria(contexto: Context): Intent =
    Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${contexto.packageName}"))

fun esXiaomi(): Boolean =
    listOf(Build.MANUFACTURER, Build.BRAND).any { it.lowercase() in setOf("xiaomi", "redmi", "poco") }

/** La pantalla de "Inicio automático" de los Xiaomi, o null en otras marcas. */
fun intentInicioAutomatico(): Intent? =
    if (!esXiaomi()) null
    else Intent().setComponent(
        ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")
    )

/** La información de la app en los ajustes, por si la pantalla de Xiaomi no abre en ese teléfono. */
fun intentInfoApp(contexto: Context): Intent =
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${contexto.packageName}"))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

/** Abre el inicio automático; si ese Xiaomi no lo tiene donde se espera, abre la información de la app. */
fun abrirInicioAutomatico(contexto: Context) {
    val intent = intentInicioAutomatico() ?: return
    try {
        contexto.startActivity(intent)
    } catch (_: Exception) {
        // Cada versión de MIUI/HyperOS lo puede mover o proteger: ActivityNotFound o SecurityException.
        runCatching { contexto.startActivity(intentInfoApp(contexto)) }
    }
}
