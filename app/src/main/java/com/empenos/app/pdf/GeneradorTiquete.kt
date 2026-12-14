package com.empenos.app.pdf

import com.empenos.app.data.db.ArticuloEntidad
import com.empenos.app.data.db.EmpenoEntidad
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Genera el tiquete del empeño como PDF de una página, sin depender de la API de gráficos de Android.
 * El número consecutivo es el id del empeño.
 */
class GeneradorTiquete {

    /** Renglones del tiquete. Separados de la escritura del PDF para poder probarlos. */
    fun contenido(empeno: EmpenoEntidad, articulo: ArticuloEntidad): List<String> = listOf(
        "TIQUETE DE EMPEÑO Nº ${empeno.id}",
        "",
        "Fecha de inicio: ${fecha(empeno.fechaInicio)}",
        "Fecha de vencimiento: ${fecha(empeno.fechaVencimiento)}",
        "Estado: ${empeno.estado}",
        "",
        "Artículo: ${articulo.tipo} ${articulo.marca} ${articulo.modelo}".trim(),
    ) + identificacion(articulo) + listOf(
        "Avalúo: ${formatear(articulo.valorAvaluo)}",
        "",
        "Monto prestado: ${formatear(empeno.monto)}",
        "",
        "Cláusula del patrón de desbloqueo:",
        "Si el equipo tiene patrón de desbloqueo, el cliente autoriza guardarlo cifrado",
        "para verificar el equipo al recibirlo. El patrón no se imprime ni se comparte.",
    )

    /** Lo que identifica el artículo: IMEI del celular; placa, motor y chasis de la moto. */
    private fun identificacion(articulo: ArticuloEntidad): List<String> = when {
        articulo.imei != null -> listOf("IMEI: ${articulo.imei}")
        articulo.tipo == "MOTO" -> listOf(
            "Placa: ${articulo.placa ?: "No registrada"}",
            "Motor: ${articulo.numeroMotor ?: "No registrado"}",
            "Chasis: ${articulo.numeroChasis ?: "No registrado"}",
        )
        else -> emptyList()
    }

    fun generar(empeno: EmpenoEntidad, articulo: ArticuloEntidad, salida: File): File {
        salida.writeBytes(pdf(contenido(empeno, articulo)))
        return salida
    }

    private fun pdf(lineas: List<String>): ByteArray {
        val flujo = ByteArrayOutputStream()
        val contenido = buildString {
            append("BT\n/F1 11 Tf\n50 760 Td\n14 TL\n")
            lineas.forEach { append("(${escapar(it)}) Tj T*\n") }
            append("ET")
        }.toByteArray(Charsets.ISO_8859_1)

        val objetos = listOf(
            "<< /Type /Catalog /Pages 2 0 R >>",
            "<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
            "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Contents 4 0 R " +
                "/Resources << /Font << /F1 5 0 R >> >> >>",
            "<< /Length ${contenido.size} >>\nstream\n${String(contenido, Charsets.ISO_8859_1)}\nendstream",
            "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>",
        )
        val posiciones = mutableListOf<Int>()
        flujo.write("%PDF-1.4\n".toByteArray(Charsets.ISO_8859_1))
        objetos.forEachIndexed { indice, cuerpo ->
            posiciones += flujo.size()
            flujo.write("${indice + 1} 0 obj\n$cuerpo\nendobj\n".toByteArray(Charsets.ISO_8859_1))
        }
        val inicioXref = flujo.size()
        val xref = StringBuilder("xref\n0 ${objetos.size + 1}\n0000000000 65535 f \n")
        posiciones.forEach { xref.append(String.format("%010d 00000 n \n", it)) }
        xref.append("trailer\n<< /Size ${objetos.size + 1} /Root 1 0 R >>\nstartxref\n$inicioXref\n%%EOF\n")
        flujo.write(xref.toString().toByteArray(Charsets.ISO_8859_1))
        return flujo.toByteArray()
    }

    companion object {
        private val FORMATO_FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy")

        /** Pesos colombianos con separador de miles: 250000 → "$250.000". */
        fun formatear(valor: Long): String {
            val digitos = valor.toString().reversed().chunked(3).joinToString(".").reversed()
            return "$$digitos"
        }

        fun fecha(milis: Long): String =
            Instant.ofEpochMilli(milis).atZone(ZoneId.systemDefault()).toLocalDate().format(FORMATO_FECHA)

        /** Escapa los caracteres que tienen significado en una cadena PDF. */
        private fun escapar(texto: String): String =
            texto.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)")
    }
}
