package com.empenos.app.fotos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AlmacenFotosTest {

    @get:Rule
    val carpeta = TemporaryFolder()

    @Test
    fun `medida reducida respeta 1600 y la proporcion`() {
        assertEquals(1600 to 1200, medidaReducida(4000, 3000))
        assertEquals(900 to 1600, medidaReducida(2700, 4800))
    }

    @Test
    fun `no agranda fotos pequenas`() {
        assertEquals(800 to 600, medidaReducida(800, 600))
    }

    @Test
    fun `guarda el jpeg con un nombre nuevo y lo puede borrar`() {
        val almacen = AlmacenFotos(carpeta.root.resolve("fotos"))
        val nombre = almacen.guardarJpeg(byteArrayOf(1, 2, 3))
        assertTrue(nombre.endsWith(".jpg"))
        assertEquals(3L, almacen.archivo(nombre).length())
        almacen.borrar(nombre)
        assertFalse(almacen.archivo(nombre).exists())
    }

    @Test
    fun `limpiar huerfanas deja las que estan en uso y las recientes`() {
        val almacen = AlmacenFotos(carpeta.root.resolve("fotos"))
        val enUso = almacen.guardarJpeg(byteArrayOf(1))
        val vieja = almacen.guardarJpeg(byteArrayOf(2))
        val reciente = almacen.guardarJpeg(byteArrayOf(3))
        almacen.archivo(enUso).setLastModified(1_000)
        almacen.archivo(vieja).setLastModified(1_000)
        almacen.archivo(reciente).setLastModified(10_000)

        almacen.limpiarHuerfanas(enUso = setOf(enUso), antesDe = 5_000)

        assertTrue(almacen.archivo(enUso).exists())
        assertFalse(almacen.archivo(vieja).exists())
        assertTrue(almacen.archivo(reciente).exists())
    }
}
