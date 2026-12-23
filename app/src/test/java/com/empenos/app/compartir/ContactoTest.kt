package com.empenos.app.compartir

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class ContactoTest {

    private val contexto: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `escribir abre el chat del cliente con el mensaje puesto`() {
        shadowOf(contexto.packageManager).installPackage(PackageInfo().apply { packageName = "com.whatsapp" })
        val intent = intentEscribir(contexto, "300 123 4567", "Hola Ana & cía, ¿cómo vas?")!!
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals("com.whatsapp", intent.`package`)
        assertEquals("wa.me", intent.data!!.host)
        assertEquals("/573001234567", intent.data!!.path)
        assertEquals("Hola Ana & cía, ¿cómo vas?", intent.data!!.getQueryParameter("text"))
    }

    @Test
    fun `sin WhatsApp se escribe por mensaje de texto`() {
        val intent = intentEscribir(contexto, "3001234567", "Hola")!!
        assertEquals(Intent.ACTION_SENDTO, intent.action)
        assertEquals("smsto:3001234567", intent.data.toString())
        assertEquals("Hola", intent.getStringExtra("sms_body"))
    }

    @Test
    fun `con un celular incompleto no se puede escribir`() {
        assertNull(intentEscribir(contexto, "30012", "Hola"))
        assertNull(intentEscribir(contexto, "", "Hola"))
    }

    @Test
    fun `llamar abre el marcador sin marcar solo`() {
        val intent = intentLlamar("300 123 4567")
        assertEquals(Intent.ACTION_DIAL, intent.action)
        assertEquals("tel:3001234567", intent.data.toString())
    }

    @Test
    fun `un numero pegado con el 57 queda en sus 10 digitos`() {
        assertEquals("3001234567", limpiarCelular("+57 300 123 4567"))
        assertEquals("3001234567", limpiarCelular("300-123-4567"))
        assertEquals("5730", limpiarCelular("5730"))
    }
}
