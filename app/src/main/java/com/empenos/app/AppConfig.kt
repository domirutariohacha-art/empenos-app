package com.empenos.app

/**
 * Constantes de la app. El nombre, el paquete y la marca definitivos
 * se cambian solo aquí cuando estén decididos.
 */
object AppConfig {
    const val APP_NAME: String = "Empeños"
    const val PACKAGE: String = "com.empenos.app"
    // Servidor propio (IMEI y lectura de fotos). Se define en app/build.gradle.kts:
    // en pruebas apunta al computador por el cable USB; la URL real está pendiente.
    val SERVER_BASE_URL: String = BuildConfig.SERVER_BASE_URL
}
