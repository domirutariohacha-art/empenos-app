package com.empenos.app.seguridad

import android.content.Context

/** Lo poco que la cuenta necesita guardar. En el teléfono son SharedPreferences; en las pruebas, un mapa. */
interface Preferencias {
    fun texto(clave: String): String?
    fun numero(clave: String): Long?
    fun ponerTexto(clave: String, valor: String?)
    fun ponerNumero(clave: String, valor: Long?)
}

class PreferenciasAndroid(contexto: Context, archivo: String = "cuenta") : Preferencias {
    private val prefs = contexto.getSharedPreferences(archivo, Context.MODE_PRIVATE)

    override fun texto(clave: String): String? = prefs.getString(clave, null)

    override fun numero(clave: String): Long? = if (prefs.contains(clave)) prefs.getLong(clave, 0) else null

    // commit (no apply): la espera por intentos debe quedar guardada aunque la app se cierre enseguida.
    override fun ponerTexto(clave: String, valor: String?) {
        prefs.edit().apply { if (valor == null) remove(clave) else putString(clave, valor) }.commit()
    }

    override fun ponerNumero(clave: String, valor: Long?) {
        prefs.edit().apply { if (valor == null) remove(clave) else putLong(clave, valor) }.commit()
    }
}
