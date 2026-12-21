package com.empenos.app.compartir

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.net.Uri
import androidx.core.content.IntentCompat
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class EnviarCuentaTest {

    private val contexto: Context = ApplicationProvider.getApplicationContext()
    private val documento = Uri.parse("content://prueba/compartir/cuenta-1.png")

    private fun instalar(paquete: String) {
        shadowOf(contexto.packageManager).installPackage(PackageInfo().apply { packageName = paquete })
    }

    @Test
    fun `con WhatsApp instalado va directo al chat del cliente`() {
        instalar("com.whatsapp")
        val intent = intentCuenta(contexto, documento, "image/png", emptyList(), "300 123 4567")
        assertEquals(Intent.ACTION_SEND, intent.action)
        assertEquals("com.whatsapp", intent.`package`)
        assertEquals("573001234567@s.whatsapp.net", intent.getStringExtra("jid"))
        assertEquals("image/png", intent.type)
        assertEquals(documento, IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java))
        assertEquals(Intent.FLAG_GRANT_READ_URI_PERMISSION, intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    @Test
    fun `WhatsApp Business sirve si no esta el normal`() {
        instalar("com.whatsapp.w4b")
        assertEquals("com.whatsapp.w4b", intentCuenta(contexto, documento, "image/png", emptyList(), "").`package`)
    }

    @Test
    fun `sin numero abre WhatsApp sin chat elegido`() {
        instalar("com.whatsapp")
        assertNull(intentCuenta(contexto, documento, "application/pdf", emptyList(), "").getStringExtra("jid"))
    }

    @Test
    fun `sin WhatsApp abre el menu de compartir`() {
        val intent = intentCuenta(contexto, documento, "image/png", emptyList(), "3001234567")
        assertEquals(Intent.ACTION_CHOOSER, intent.action)
    }

    @Test
    fun `con fotos manda varias imagenes`() {
        instalar("com.whatsapp")
        val fotos = listOf(Uri.parse("content://prueba/fotos/a.jpg"), Uri.parse("content://prueba/fotos/b.jpg"))
        val intent = intentCuenta(contexto, documento, "image/png", fotos, "3001234567")
        assertEquals(Intent.ACTION_SEND_MULTIPLE, intent.action)
        assertEquals(listOf(documento) + fotos, IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java))
        assertEquals("image/*", intent.type)
    }

    @Test
    fun `un PDF con fotos se manda como archivos varios`() {
        instalar("com.whatsapp")
        val intent = intentCuenta(contexto, documento, "application/pdf", listOf(Uri.parse("content://prueba/fotos/a.jpg")), "")
        assertEquals("*/*", intent.type)
    }
}
