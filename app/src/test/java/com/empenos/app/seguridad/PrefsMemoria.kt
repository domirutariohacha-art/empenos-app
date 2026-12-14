package com.empenos.app.seguridad

/** Preferencias en memoria: hacen de SharedPreferences en las pruebas. */
class PrefsMemoria : Preferencias {
    val datos = HashMap<String, Any>()
    override fun texto(clave: String) = datos[clave] as? String
    override fun numero(clave: String) = datos[clave] as? Long
    override fun ponerTexto(clave: String, valor: String?) { if (valor == null) datos.remove(clave) else datos[clave] = valor }
    override fun ponerNumero(clave: String, valor: Long?) { if (valor == null) datos.remove(clave) else datos[clave] = valor }
}
