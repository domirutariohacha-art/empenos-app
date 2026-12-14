package com.empenos.app.pdf

import com.empenos.app.data.db.ArticuloEntidad
import com.empenos.app.data.db.EmpenoEntidad
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.time.LocalDate
import java.time.ZoneId

class GeneradorTiqueteTest {

    @get:Rule
    val carpeta = TemporaryFolder()

    private val generador = GeneradorTiquete()

    private val inicio = LocalDate.of(2026, 12, 13).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val vencimiento = LocalDate.of(2027, 1, 13).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private val empeno = EmpenoEntidad(
        id = 7, articuloId = 1, clienteId = 1, monto = 250_000,
        fechaInicio = inicio, fechaVencimiento = vencimiento, estado = "ACTIVO",
    )

    private val articulo = ArticuloEntidad(
        tipo = "CELULAR", marca = "Samsung", modelo = "A14", imei = "490154203237518",
        metodoImei = "ESCANEADO", valorAvaluo = 400_000, tipoBloqueo = "NINGUNO",
        patronCifrado = null, patronIv = null, creadoEn = 0,
    )

    @Test
    fun `el contenido trae numero consecutivo, IMEI, monto y fechas`() {
        val lineas = generador.contenido(empeno, articulo)
        assertTrue(lineas.contains("TIQUETE DE EMPEÑO Nº 7"))
        assertTrue(lineas.contains("IMEI: 490154203237518"))
        assertTrue(lineas.contains("Monto prestado: $250.000"))
        assertTrue(lineas.contains("Fecha de inicio: 13/12/2026"))
        assertTrue(lineas.contains("Fecha de vencimiento: 13/01/2027"))
    }

    @Test
    fun `el contenido incluye la clausula del patron`() {
        val texto = generador.contenido(empeno, articulo).joinToString("\n")
        assertTrue(texto.contains("patrón de desbloqueo"))
        assertTrue(texto.contains("cifrado"))
    }

    @Test
    fun `una moto lleva placa, motor y chasis en vez de IMEI`() {
        val moto = articulo.copy(tipo = "MOTO", imei = null, placa = "ABC12D", numeroMotor = "JC52E123", numeroChasis = null)
        val lineas = generador.contenido(empeno, moto)
        assertTrue(lineas.contains("Placa: ABC12D"))
        assertTrue(lineas.contains("Motor: JC52E123"))
        assertTrue(lineas.contains("Chasis: No registrado"))
        assertTrue(lineas.none { it.startsWith("IMEI") })
    }

    @Test
    fun `una bicicleta no lleva IMEI ni placa`() {
        val bici = articulo.copy(tipo = "BICICLETA", imei = null)
        assertTrue(generador.contenido(empeno, bici).none { it.startsWith("IMEI") || it.startsWith("Placa") })
    }

    @Test
    fun `el PDF empieza con la cabecera y termina con EOF`() {
        val salida = carpeta.newFile("tiquete.pdf")
        generador.generar(empeno, articulo, salida)
        val texto = salida.readBytes().toString(Charsets.ISO_8859_1)
        assertTrue(texto.startsWith("%PDF-1.4"))
        assertTrue(texto.trimEnd().endsWith("%%EOF"))
    }

    @Test
    fun `el PDF contiene el IMEI como texto`() {
        val salida = carpeta.newFile("tiquete2.pdf")
        generador.generar(empeno, articulo, salida)
        val texto = salida.readBytes().toString(Charsets.ISO_8859_1)
        assertTrue(texto.contains("(IMEI: 490154203237518) Tj"))
    }

    @Test
    fun `formatea montos en pesos con puntos de miles`() {
        assertEquals("$250.000", GeneradorTiquete.formatear(250_000))
        assertEquals("$1.250.000", GeneradorTiquete.formatear(1_250_000))
        assertEquals("$950", GeneradorTiquete.formatear(950))
    }
}
