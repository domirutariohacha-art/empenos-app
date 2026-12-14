package com.empenos.app.ui.registro

import com.empenos.app.domain.ModeloTac
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ImeiInfoTest {

    @Test
    fun `la direccion lleva solo los digitos del IMEI`() {
        assertEquals("https://www.imei.info/es/?imei=352629450101886", ImeiInfo.direccion("352629450101886"))
        assertEquals("https://www.imei.info/es/?imei=4901", ImeiInfo.direccion("4901&x=<b>"))
    }

    @Test
    fun `solo se navega dentro de imei info y la verificacion de seguridad`() {
        assertTrue(ImeiInfo.esDeLaPagina("https://www.imei.info/es/?imei=1"))
        assertTrue(ImeiInfo.esDeLaPagina("https://imei.info/"))
        assertTrue(ImeiInfo.esDeLaPagina("https://challenges.cloudflare.com/x"))
        assertFalse(ImeiInfo.esDeLaPagina("https://anuncios.com/imei.info"))
    }

    @Test
    fun `con las etiquetas Marca y Modelo usa esas`() {
        val ficha = FichaCruda(titulo = "352629450101886 - IMEI.info", pares = mapOf("Marca" to "TECNO", "Modelo" to "Camon 40 Pro 5G"))
        assertEquals(ModeloTac("Tecno", "Camon 40 Pro 5G", "imei.info"), ImeiInfo.leerFicha(ficha))
    }

    @Test
    fun `tambien entiende las etiquetas en ingles`() {
        val ficha = FichaCruda(pares = mapOf("Brand:" to "SAMSUNG", "Model:" to "Galaxy A15"))
        assertEquals(ModeloTac("Samsung", "Galaxy A15", "imei.info"), ImeiInfo.leerFicha(ficha))
    }

    @Test
    fun `sin etiquetas saca marca y modelo del titulo grande`() {
        val ficha = FichaCruda(titulo = "IMEI.info", encabezados = listOf("TECNO CAMON 40 Pro 5G"))
        assertEquals(ModeloTac("Tecno", "CAMON 40 Pro 5G", "imei.info"), ImeiInfo.leerFicha(ficha))
    }

    @Test
    fun `quita del titulo el IMEI y el nombre de la pagina`() {
        val ficha = FichaCruda(titulo = "TECNO CAMON 40 Pro - 352629450101886 | IMEI.info")
        assertEquals(ModeloTac("Tecno", "CAMON 40 Pro", "imei.info"), ImeiInfo.leerFicha(ficha))
    }

    @Test
    fun `lee la ficha real de imei info`() {
        // Así venía la página para un TECNO Camon 40 Pro (diciembre de 2026).
        val ficha = FichaCruda(
            titulo = "Detalles del IMEI: 352629450101886 TECNO Camon 40 Pro - IMEI.info",
            encabezados = listOf("CAMON 40 PRO", "TECNO / CM7 CM6", "35262945", "010188", "6", "Comparte esta página con código QR"),
        )
        assertEquals(ModeloTac("Tecno", "Camon 40 Pro", "imei.info"), ImeiInfo.leerFicha(ficha))
    }

    @Test
    fun `sin el titulo usa la marca del subtitulo y el modelo del titulo grande`() {
        val ficha = FichaCruda(titulo = "IMEI.info", encabezados = listOf("CAMON 40 PRO", "TECNO / CM7 CM6"))
        assertEquals(ModeloTac("Tecno", "CAMON 40 PRO", "imei.info"), ImeiInfo.leerFicha(ficha))
    }

    @Test
    fun `una marca que no esta en el catalogo tambien sirve si la pagina la dice`() {
        val ficha = FichaCruda(
            titulo = "Detalles del IMEI: 351234567890123 FAIRPHONE Fairphone 5 - IMEI.info",
            encabezados = listOf("FAIRPHONE 5", "FAIRPHONE / FP5"),
        )
        assertEquals(ModeloTac("Fairphone", "Fairphone 5", "imei.info"), ImeiInfo.leerFicha(ficha))
    }

    @Test
    fun `mientras sale la verificacion no hay ficha`() {
        assertNull(ImeiInfo.leerFicha(FichaCruda(titulo = "Un momento…")))
        assertNull(ImeiInfo.leerFicha(FichaCruda(titulo = "Just a moment...")))
        assertNull(ImeiInfo.leerFicha(FichaCruda(titulo = "IMEI.info", encabezados = listOf("Verificación de seguridad en curso"))))
        assertNull(ImeiInfo.leerFicha(FichaCruda(titulo = "IMEI.info - Comprobación de IMEI gratuita")))
    }

    @Test
    fun `lee lo que devuelve la pagina`() {
        val json = """{"titulo":"IMEI.info","encabezados":["TECNO CAMON 40 Pro 5G"],"pares":[["Marca","TECNO"],["Modelo","CAMON 40 Pro 5G"]]}"""
        val ficha = ImeiInfo.datosDeJson(json)
        assertEquals("IMEI.info", ficha.titulo)
        assertEquals(listOf("TECNO CAMON 40 Pro 5G"), ficha.encabezados)
        assertEquals("TECNO", ficha.pares["Marca"])
        assertEquals(FichaCruda(), ImeiInfo.datosDeJson("null"))
        assertEquals(FichaCruda(), ImeiInfo.datosDeJson("basura"))
    }

    @Test
    fun `limpia las caracteristicas tal como vienen de la pagina`() {
        val ficha = FichaCruda(
            especificaciones = listOf(
                "Tipo de dispositivo" to "Smartphone",
                "Lanzado" to "03 2025",
                "Chipset" to "Mediatek  Dimensity 7300",
                "Tamaño de la tarjeta SIM" to "Nano Sim , Nano Sim",
                "Colores disponibles" to "Emerald Lake Green, Galaxy Black",
                "Batería" to "Li-Po, 5200.0 mah",
                "NFC incorporado" to "Sí",
                "Cámara frontal" to "50MPx / px",
                "Memoria disponible x" to "256GB",
                "Dimensiones (H/L/A)" to "164.4 x x 74.6 mm",
                "Vacío" to "  ",
            ),
        )
        assertEquals(
            listOf(
                "Tipo de dispositivo" to "Smartphone",
                "Lanzado" to "03 2025",
                "Chipset" to "Mediatek Dimensity 7300",
                "Tamaño de la tarjeta SIM" to "Nano Sim, Nano Sim",
                "Batería" to "Li-Po, 5200 mah",
                "NFC incorporado" to "Sí",
                "Cámara frontal" to "50MPx",
                "Memoria disponible" to "256GB",
                "Dimensiones (H/L/A)" to "164.4 x 74.6 mm",
            ),
            ImeiInfo.leerEspecificaciones(ficha),
        )
    }

    @Test
    fun `lee las caracteristicas que devuelve la pagina`() {
        val json = """{"titulo":"x","especificaciones":[["Chipset","Mediatek Dimensity 7300"],["NFC incorporado","Sí"]]}"""
        assertEquals(
            listOf("Chipset" to "Mediatek Dimensity 7300", "NFC incorporado" to "Sí"),
            ImeiInfo.datosDeJson(json).especificaciones,
        )
    }

    @Test
    fun `saca la direccion original de la imagen del modelo`() {
        val ficha = FichaCruda(imagen = "https://www.imei.info/_next/image/?url=https%3A%2F%2Fwww.imei.info%2Fmedia%2Ft%2Fgsm-cache%2FT%2Fk%2F7KnQJW-d.jpg&w=384&q=75")
        assertEquals("https://www.imei.info/media/t/gsm-cache/T/k/7KnQJW-d.jpg", ImeiInfo.direccionImagen(ficha))
        assertEquals(
            "https://www.imei.info/media/t/gsm-cache/T/k/7KnQJW-d.jpg",
            ImeiInfo.direccionImagen(FichaCruda(imagen = "https://www.imei.info/media/t/gsm-cache/T/k/7KnQJW-d.jpg")),
        )
    }

    @Test
    fun `solo acepta imagenes de imei info`() {
        assertNull(ImeiInfo.direccionImagen(FichaCruda(imagen = "https://anuncios.com/x.jpg")))
        assertNull(ImeiInfo.direccionImagen(FichaCruda(imagen = "http://www.imei.info/x.jpg")))
        assertNull(ImeiInfo.direccionImagen(FichaCruda(imagen = "")))
    }

    @Test
    fun `lee la imagen ya descargada que manda la pagina`() {
        val json = """{"titulo":"x","imagenDatos":"data:image/jpeg;base64,/9j/AA=="}"""
        assertEquals(listOf(0xFF, 0xD8, 0xFF, 0x00), ImeiInfo.datosDeJson(json).imagenDatos!!.map { it.toInt() and 0xFF })
        assertNull(ImeiInfo.datosDeJson("""{"titulo":"x","imagenDatos":"basura"}""").imagenDatos)
    }
}
