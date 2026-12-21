package com.empenos.app.copia

/** Hace de Keystore en las pruebas. */
class GuardaMemoria(var valor: String? = null) : GuardaSecreto {
    override fun guardar(texto: String?) { valor = texto }
    override fun leer(): String? = valor
}
