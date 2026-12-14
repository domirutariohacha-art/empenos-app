package com.empenos.app.domain

import java.io.Reader

/** Marca y modelo de un teléfono según el TAC (primeros 8 dígitos del IMEI), y de qué base salió. */
data class ModeloTac(val marca: String, val modelo: String, val fuente: String = "")

/**
 * Una base de TAC leída de assets. Entiende dos formatos de línea:
 * - tac<TAB>marca<TAB>modelo (base de Osmocom)
 * - @marca<TAB>modelo para definir modelos, y tac<TAB>número que apunta a uno de ellos (base moderna, más liviana)
 * Las líneas que empiezan por # son comentarios (ahí va la licencia).
 * Los TAC se guardan como números ordenados y cada modelo una sola vez, para gastar poca memoria.
 */
class BaseTac private constructor(
    private val tacs: IntArray,
    private val indices: IntArray,
    private val modelos: Array<ModeloTac>,
) {
    val tamano: Int get() = tacs.size

    /** Busca por los primeros 8 dígitos; null si no hay 8 dígitos o el TAC no está. */
    fun buscar(imei: String): ModeloTac? {
        val digitos = imei.filter(Char::isDigit)
        if (digitos.length < 8) return null
        val pos = tacs.binarySearch(digitos.take(8).toInt())
        return if (pos >= 0) modelos[indices[pos]] else null
    }

    companion object {
        const val ARCHIVO_MODERNA = "tac_moderna.tsv"
        const val ARCHIVO_OSMOCOM = "tac_osmocom.tsv"
        const val FUENTE_MODERNA = "base TAC de Moaz Ebrahem (MIT)"
        const val FUENTE_OSMOCOM = "base TAC de Osmocom, CC-BY-SA"

        fun leer(lector: Reader, fuente: String = ""): BaseTac {
            val modelos = ArrayList<ModeloTac>()
            val porNombre = HashMap<String, Int>()
            val pares = ArrayList<Long>() // tac * 2^32 + número de modelo, para ordenar juntos

            fun modelo(marca: String, nombre: String): Int =
                porNombre.getOrPut("$marca\t$nombre") { modelos.add(ModeloTac(marca, nombre, fuente)); modelos.size - 1 }

            lector.buffered().forEachLine { linea ->
                when {
                    linea.startsWith("#") -> Unit
                    linea.startsWith("@") -> {
                        val partes = linea.substring(1).split('\t')
                        // Se agrega aunque se repita, para que los números del archivo coincidan.
                        modelos.add(ModeloTac(partes[0].trim(), partes.getOrNull(1)?.trim().orEmpty(), fuente))
                    }
                    else -> {
                        val partes = linea.split('\t')
                        val tac = partes.getOrNull(0)?.trim().orEmpty()
                        if (tac.length != 8 || !tac.all(Char::isDigit)) return@forEachLine
                        val segunda = partes.getOrNull(1)?.trim().orEmpty()
                        // Si la segunda columna es un número, es el formato compacto; si no, es la marca.
                        val indice = if (segunda.isNotEmpty() && segunda.all(Char::isDigit)) {
                            segunda.toInt()
                        } else {
                            if (segunda.isEmpty()) return@forEachLine
                            modelo(segunda, partes.getOrNull(2)?.trim().orEmpty())
                        }
                        pares.add((tac.toLong() shl 32) or indice.toLong())
                    }
                }
            }

            pares.sort()
            val tacs = ArrayList<Int>(pares.size)
            val indices = ArrayList<Int>(pares.size)
            for (par in pares) {
                val tac = (par ushr 32).toInt()
                val indice = (par and 0xFFFFFFFFL).toInt()
                if (indice !in modelos.indices) continue // apunta a un modelo que no existe
                if (tacs.isNotEmpty() && tacs.last() == tac) continue // repetido: queda el primero
                tacs.add(tac); indices.add(indice)
            }
            return BaseTac(tacs.toIntArray(), indices.toIntArray(), modelos.toTypedArray())
        }
    }
}

/** Varias bases en orden: se usa la primera que reconozca el TAC. */
class BasesTac(private val bases: List<BaseTac>) {
    fun buscar(imei: String): ModeloTac? = bases.firstNotNullOfOrNull { it.buscar(imei) }
}
