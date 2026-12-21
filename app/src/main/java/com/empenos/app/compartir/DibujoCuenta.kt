package com.empenos.app.compartir

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import java.io.ByteArrayOutputStream
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.empenos.app.R
import com.empenos.app.domain.EstadoCuenta
import com.empenos.app.domain.TipoFila
import com.empenos.app.ui.formatoPesos
import java.io.File
import java.time.LocalDate
import java.util.Locale
import java.util.zip.Deflater
import java.util.zip.DeflaterOutputStream

/** Lo que va en el documento, ya listo para pintar. */
data class DatosDocumento(
    val estado: EstadoCuenta,
    val articulo: String,
    val cliente: String,
    val vence: LocalDate,
    val logoMarca: Bitmap?,
    /** "Cuenta del empeño" o "Cuenta del préstamo". */
    val titulo: String = "Cuenta del empeño",
    /** Firma de la persona (préstamos), si firmó. */
    val firma: Bitmap? = null,
    val nombreFirma: String = "",
)

/**
 * Pinta el estado de cuenta en un Canvas: el mismo dibujo sale como imagen (PNG) para WhatsApp o como PDF.
 * Ancho fijo de 1080 px; el alto crece con las filas de la tabla.
 */
class DibujoCuenta(private val contexto: Context) {

    private val azul = Color.parseColor("#005198")
    private val azulProfundo = Color.parseColor("#003A73")
    private val naranja = Color.parseColor("#F28C1B")
    private val grisOscuro = Color.parseColor("#1F2933")
    private val suave = Color.parseColor("#5B6670")
    private val linea = Color.parseColor("#E3E7EC")
    private val grisClaro = Color.parseColor("#F2F4F7")
    private val exito = Color.parseColor("#1E7A44")

    // Si la letra no se puede cargar (por ejemplo en las pruebas), se usa la del sistema.
    private fun letra(id: Int, respaldo: Typeface) = runCatching { ResourcesCompat.getFont(contexto, id) }.getOrNull() ?: respaldo
    private val poppinsBold = letra(R.font.poppins_bold, Typeface.DEFAULT_BOLD)
    private val poppinsSemi = letra(R.font.poppins_semibold, Typeface.DEFAULT_BOLD)
    private val inter = letra(R.font.inter_regular, Typeface.DEFAULT)
    private val interSemi = letra(R.font.inter_semibold, Typeface.DEFAULT_BOLD)

    fun alto(datos: DatosDocumento): Int = pintar(null, datos).toInt()

    fun dibujar(canvas: Canvas, datos: DatosDocumento) {
        pintar(canvas, datos)
    }

    fun png(datos: DatosDocumento, salida: File): File {
        val imagen = Bitmap.createBitmap(ANCHO, alto(datos), Bitmap.Config.ARGB_8888)
        dibujar(Canvas(imagen), datos)
        salida.outputStream().use { imagen.compress(Bitmap.CompressFormat.PNG, 100, it) }
        imagen.recycle()
        return salida
    }

    /**
     * Una sola página del ancho de una hoja carta (612 pt), tan alta como haga falta.
     * Lleva el mismo dibujo como imagen al doble de tamaño, para que se vea nítido al imprimir.
     * Se arma a mano, como el tiquete, para no depender del motor de PDF del teléfono.
     */
    fun pdf(datos: DatosDocumento, salida: File): File {
        val alto = alto(datos)
        val imagen = Bitmap.createBitmap(ANCHO * 2, alto * 2, Bitmap.Config.ARGB_8888)
        dibujar(Canvas(imagen).apply { scale(2f, 2f) }, datos)
        val ancho = imagen.width
        val filas = imagen.height
        val pixeles = IntArray(ancho)
        val crudo = ByteArrayOutputStream()
        DeflaterOutputStream(crudo, Deflater(Deflater.BEST_COMPRESSION)).use { z ->
            val fila = ByteArray(ancho * 3)
            for (y in 0 until filas) {
                imagen.getPixels(pixeles, 0, ancho, 0, y, ancho, 1)
                for (x in 0 until ancho) {
                    val p = pixeles[x]
                    fila[x * 3] = (p shr 16).toByte(); fila[x * 3 + 1] = (p shr 8).toByte(); fila[x * 3 + 2] = p.toByte()
                }
                z.write(fila)
            }
        }
        imagen.recycle()

        val altoPdf = alto * ANCHO_PDF / ANCHO.toFloat()
        val dibujo = "q $ANCHO_PDF 0 0 ${"%.2f".format(Locale.US, altoPdf)} 0 0 cm /Im0 Do Q".toByteArray(Charsets.US_ASCII)
        val pdf = ByteArrayOutputStream()
        val posiciones = mutableListOf<Int>()
        fun escribir(t: String) = pdf.write(t.toByteArray(Charsets.US_ASCII))
        fun objeto(cabeza: String, flujo: ByteArray? = null) {
            posiciones += pdf.size()
            escribir("${posiciones.size} 0 obj\n$cabeza")
            if (flujo != null) { escribir("\nstream\n"); pdf.write(flujo); escribir("\nendstream") }
            escribir("\nendobj\n")
        }
        escribir("%PDF-1.4\n")
        objeto("<< /Type /Catalog /Pages 2 0 R >>")
        objeto("<< /Type /Pages /Kids [3 0 R] /Count 1 >>")
        objeto(
            "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 $ANCHO_PDF ${"%.2f".format(Locale.US, altoPdf)}] " +
                "/Resources << /XObject << /Im0 4 0 R >> >> /Contents 5 0 R >>"
        )
        val bytes = crudo.toByteArray()
        objeto(
            "<< /Type /XObject /Subtype /Image /Width $ancho /Height $filas /ColorSpace /DeviceRGB " +
                "/BitsPerComponent 8 /Filter /FlateDecode /Length ${bytes.size} >>", bytes,
        )
        objeto("<< /Length ${dibujo.size} >>", dibujo)
        val xref = pdf.size()
        escribir("xref\n0 ${posiciones.size + 1}\n0000000000 65535 f \n")
        posiciones.forEach { escribir("%010d 00000 n \n".format(it)) }
        escribir("trailer\n<< /Size ${posiciones.size + 1} /Root 1 0 R >>\nstartxref\n$xref\n%%EOF\n")
        salida.writeBytes(pdf.toByteArray())
        return salida
    }

    private fun pincel(tipo: Typeface, tamano: Float, color: Int, alinear: Paint.Align = Paint.Align.LEFT) =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tipo; textSize = tamano; this.color = color; textAlign = alinear
        }

    private fun relleno(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }

    private fun texto(c: Canvas?, t: String, x: Float, y: Float, p: TextPaint, ancho: Float = Float.MAX_VALUE) {
        val cabe = if (ancho == Float.MAX_VALUE) t else TextUtils.ellipsize(t, p, ancho, TextUtils.TruncateAt.END).toString()
        c?.drawText(cabe, x, y, p)
    }

    /** Pinta (si [c] no es null) y devuelve el alto total. Medir y pintar usan el mismo recorrido. */
    private fun pintar(c: Canvas?, d: DatosDocumento): Float {
        val e = d.estado
        val der = ANCHO - MARGEN
        c?.drawColor(Color.WHITE)

        // Encabezado: la etiqueta de la app y el nombre en blanco sobre azul.
        c?.drawRect(0f, 0f, ANCHO.toFloat(), 150f, relleno(azul))
        if (c != null) {
            runCatching { ContextCompat.getDrawable(contexto, R.drawable.ic_launcher_foreground) }.getOrNull()?.let {
                it.setBounds(MARGEN.toInt() - 40, 5, MARGEN.toInt() + 100, 145)
                it.draw(c)
            }
        }
        texto(c, "EmpeñosApp", MARGEN + 110f, 95f, pincel(poppinsBold, 50f, Color.WHITE))
        texto(c, "Estado de cuenta", der, 92f, pincel(inter, 30f, Color.WHITE, Paint.Align.RIGHT))

        // Título con la fecha del préstamo.
        var y = 240f
        texto(c, fechaLarga(e.inicio), MARGEN, y, pincel(poppinsBold, 56f, grisOscuro))
        y += 56f
        val meses = if (e.meses == 1) "1 mes" else "${e.meses} meses"
        texto(c, "${d.titulo} ($meses)", MARGEN, y, pincel(inter, 30f, suave))
        texto(c, "Corte: ${fechaLarga(e.corte)}", der, y, pincel(interSemi, 30f, grisOscuro, Paint.Align.RIGHT))
        y += 32f
        c?.drawRect(MARGEN, y, der, y + 4f, relleno(azulProfundo))

        // El artículo con el logo de su marca, el cliente y el préstamo.
        y += 74f
        var x = MARGEN
        d.logoMarca?.let { logo ->
            val alto = 44f
            val ancho = (logo.width * alto / logo.height).coerceAtMost(180f)
            c?.drawBitmap(logo, null, RectF(x, y - 36f, x + ancho, y - 36f + alto), Paint(Paint.FILTER_BITMAP_FLAG))
            x += ancho + 16f
        }
        texto(c, d.articulo, x, y, pincel(interSemi, 34f, grisOscuro), der - x)
        y += 50f
        texto(c, "Cliente: ${d.cliente}", MARGEN, y, pincel(inter, 30f, suave), der - MARGEN)
        y += 64f
        val etiqueta = pincel(interSemi, 30f, grisOscuro)
        val prestamo = "Préstamo inicial: "
        texto(c, prestamo, MARGEN, y, etiqueta)
        texto(
            c, "${formatoPesos(e.capitalInicial)} · Interés ${e.tasa} % mensual",
            MARGEN + etiqueta.measureText(prestamo), y, pincel(inter, 30f, grisOscuro),
        )

        // Tabla de meses y pagos.
        y += 44f
        val colNumero = MARGEN + 24f
        val colMes = MARGEN + 110f
        val colInteres = ANCHO * 0.64f
        val colAcumulado = der - 24f
        c?.drawRoundRect(RectF(MARGEN, y, der, y + ALTO_FILA), 5f, 5f, relleno(azul))
        val cabecera = pincel(poppinsSemi, 26f, Color.WHITE)
        val base = y + ALTO_FILA / 2 + 9f
        texto(c, "N.º", colNumero, base, cabecera)
        texto(c, "Mes", colMes, base, cabecera)
        texto(c, "Interés del mes", colInteres, base, pincel(poppinsSemi, 26f, Color.WHITE, Paint.Align.RIGHT))
        texto(c, "Acumulado", colAcumulado, base, pincel(poppinsSemi, 26f, Color.WHITE, Paint.Align.RIGHT))
        y += ALTO_FILA

        val normal = pincel(inter, 28f, grisOscuro)
        val numero = pincel(interSemi, 28f, grisOscuro)
        val derecha = pincel(inter, 28f, grisOscuro, Paint.Align.RIGHT)
        val pago = pincel(interSemi, 28f, exito, Paint.Align.RIGHT)
        val separador = relleno(linea)
        for (f in e.filas) {
            val b = y + ALTO_FILA / 2 + 10f
            when (f.tipo) {
                TipoFila.MES -> {
                    texto(c, f.numero.toString(), colNumero, b, numero)
                    texto(c, fechaCorta(f.fecha) + " " + f.fecha.year, colMes, b, normal, colInteres - 200f - colMes)
                    texto(c, formatoPesos(f.valor), colInteres, b, derecha)
                }
                TipoFila.PRESTAMO_MAS -> {
                    texto(c, "${fechaCorta(f.fecha)} · Prestó más", colMes, b, pincel(interSemi, 28f, grisOscuro), colInteres - 200f - colMes)
                    texto(c, "+ " + formatoPesos(f.valor), colInteres, b, pincel(interSemi, 28f, grisOscuro, Paint.Align.RIGHT))
                }
                else -> {
                    val que = if (f.tipo == TipoFila.ABONO) "Abono al capital" else "Pagó intereses"
                    texto(c, "${fechaCorta(f.fecha)} · $que", colMes, b, pincel(interSemi, 28f, exito), colInteres - 200f - colMes)
                    texto(c, "− " + formatoPesos(f.valor), colInteres, b, pago)
                }
            }
            texto(c, formatoPesos(f.acumulado), colAcumulado, b, derecha)
            y += ALTO_FILA
            c?.drawRect(MARGEN, y - 2f, der, y, separador)
        }
        // Total de intereses que corrieron, como en la cuenta de papel.
        c?.drawRect(MARGEN, y, der, y + ALTO_FILA, relleno(grisClaro))
        val bTotal = y + ALTO_FILA / 2 + 10f
        texto(c, "Total intereses ($meses)", colNumero, bTotal, pincel(interSemi, 28f, grisOscuro))
        texto(
            c, formatoPesos(e.filas.filter { it.tipo == TipoFila.MES }.sumOf { it.valor }),
            colInteres, bTotal, pincel(interSemi, 28f, grisOscuro, Paint.Align.RIGHT),
        )
        y += ALTO_FILA

        // Recuadro con lo que debe hoy: aquí va el único acento naranja.
        y += 40f
        val arriba = y
        y += 64f
        val fila = pincel(inter, 30f, grisOscuro)
        val valor = pincel(inter, 30f, grisOscuro, Paint.Align.RIGHT)
        val renglones = listOfNotNull(
            "Capital que debe" to e.capitalHoy,
            "Intereses pendientes" to e.interesesPendientes,
            ("Pagos recibidos" to e.pagosRecibidos).takeIf { e.pagosRecibidos > 0 },
        )
        for ((nombre, monto) in renglones) {
            texto(c, nombre, MARGEN + 36f, y, fila)
            texto(c, formatoPesos(monto), der - 36f, y, valor)
            y += 50f
        }
        y += 6f
        c?.drawRect(MARGEN + 36f, y, der - 36f, y + 3f, relleno(azulProfundo))
        y += 30f
        c?.drawRect(MARGEN + 36f, y, MARGEN + 86f, y + 6f, relleno(naranja))
        y += 58f
        texto(c, "DEBE HOY", MARGEN + 36f, y, pincel(poppinsBold, 44f, grisOscuro))
        texto(c, formatoPesos(e.debeHoy), der - 36f, y + 4f, pincel(poppinsBold, 54f, grisOscuro, Paint.Align.RIGHT))
        y += 52f
        texto(c, "Vence: ${fechaLarga(d.vence)}", MARGEN + 36f, y, pincel(inter, 28f, suave))
        y += 40f
        c?.drawRoundRect(
            RectF(MARGEN, arriba, der, y), 5f, 5f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 3f; color = azulProfundo },
        )

        // Firma de la persona, pequeña, antes del pie.
        d.firma?.let { firma ->
            y += 48f
            val alto = 120f
            val ancho = (firma.width * alto / firma.height).coerceAtMost(der - MARGEN)
            c?.drawBitmap(firma, null, RectF(MARGEN, y, MARGEN + ancho, y + alto), Paint(Paint.FILTER_BITMAP_FLAG))
            y += alto
            c?.drawRect(MARGEN, y, MARGEN + 420f, y + 2f, relleno(suave))
            y += 36f
            texto(c, "Firma de ${d.nombreFirma}", MARGEN, y, pincel(inter, 26f, suave), der - MARGEN)
        }

        // Pie.
        y += 60f
        c?.drawRect(MARGEN, y, der, y + 2f, separador)
        y += 44f
        texto(c, "${d.titulo} — del ${fechaLarga(e.inicio)} al ${fechaLarga(e.corte)}", MARGEN, y, pincel(inter, 24f, suave), der - MARGEN - 180f)
        texto(c, "EmpeñosApp", der, y, pincel(poppinsSemi, 24f, suave, Paint.Align.RIGHT))
        return y + 56f
    }

    private companion object {
        const val ANCHO = 1080
        const val ANCHO_PDF = 612
        const val MARGEN = 64f
        const val ALTO_FILA = 64f
    }
}
