package com.empenos.app.domain

import java.io.Reader

/** Marca y modelo de un teléfono según el TAC (primeros 8 dígitos del IMEI). */
data class ModeloTac(val marca: String, val modelo: String)

/**
 * Base TAC de Osmocom (CC-BY-SA 3.0), guardada en assets/tac_osmocom.tsv.
 * Cada línea: tac<TAB>marca<TAB>modelo. Las que empiezan por # son comentarios.
 * Es una base comunitaria y vieja: sirve sobre todo para teléfonos de hace años.
 */
class BaseTac private constructor(private val entradas: Map<String, ModeloTac>) {

    val tamano: Int get() = entradas.size

    /** Busca por los primeros 8 dígitos; null si no hay 8 dígitos o el TAC no está. */
    fun buscar(imei: String): ModeloTac? {
        val digitos = imei.filter(Char::isDigit)
        if (digitos.length < 8) return null
        return entradas[digitos.take(8)]
    }

    companion object {
        const val ARCHIVO = "tac_osmocom.tsv"
        const val CREDITO = "base TAC de Osmocom, CC-BY-SA"

        fun leer(lector: Reader): BaseTac {
            val entradas = HashMap<String, ModeloTac>(32_768)
            lector.buffered().forEachLine { linea ->
                if (linea.startsWith("#")) return@forEachLine
                val partes = linea.split('\t')
                val tac = partes.getOrNull(0)?.trim().orEmpty()
                val marca = partes.getOrNull(1)?.trim().orEmpty()
                if (tac.length != 8 || !tac.all(Char::isDigit) || marca.isEmpty()) return@forEachLine
                entradas[tac] = ModeloTac(marca, partes.getOrNull(2)?.trim().orEmpty())
            }
            return BaseTac(entradas)
        }
    }
}
