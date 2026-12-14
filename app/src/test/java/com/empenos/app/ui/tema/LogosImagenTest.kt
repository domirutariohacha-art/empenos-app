package com.empenos.app.ui.tema

import com.empenos.app.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LogosImagenTest {

    @Test
    fun `Bera y Empire Keeway tienen logo en imagen`() {
        assertEquals(R.drawable.logo_bera, LogosImagen.deMarca("bera"))
        assertEquals(R.drawable.logo_empire_keeway, LogosImagen.deMarca("Empire Keeway"))
        assertEquals(R.drawable.logo_empire_keeway, LogosImagen.deMarca("EMPIRE"))
        assertEquals(R.drawable.logo_akt_electric, LogosImagen.deMarca("AKT Electric"))
    }

    @Test
    fun `Infinix, Alcatel y Honor tienen logo en imagen`() {
        assertEquals(R.drawable.logo_infinix, LogosImagen.deMarca("Infinix"))
        assertEquals(R.drawable.logo_alcatel, LogosImagen.deMarca("alcatel"))
        assertEquals(R.drawable.logo_honor, LogosImagen.deMarca("HONOR"))
    }

    @Test
    fun `los modelos de AKT se reconocen por como empiezan`() {
        assertEquals(R.drawable.logo_nkd125, LogosImagen.deModelo("NKD 125"))
        assertEquals(R.drawable.logo_nkd125, LogosImagen.deModelo("nkd"))
        assertEquals(R.drawable.logo_ttr200, LogosImagen.deModelo("TTR 200"))
        assertEquals(R.drawable.logo_cr4, LogosImagen.deModelo("CR4 125"))
    }

    @Test
    fun `sin logo da null`() {
        assertNull(LogosImagen.deMarca("Samsung"))
        assertNull(LogosImagen.deModelo("Galaxy A15"))
        assertNull(LogosImagen.deModelo(""))
    }
}
