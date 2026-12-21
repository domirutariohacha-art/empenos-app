package com.empenos.app.sistema

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowBuild

@RunWith(RobolectricTestRunner::class)
class SegundoPlanoTest {

    private val contexto: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `se ofrece una sola vez y solo si falta el permiso`() {
        assertTrue(debeOfrecerSegundoPlano(ofrecido = false, sinRestriccion = false))
        assertFalse(debeOfrecerSegundoPlano(ofrecido = true, sinRestriccion = false))
        assertFalse(debeOfrecerSegundoPlano(ofrecido = false, sinRestriccion = true))
    }

    @Test
    fun `el texto dice si ya esta permitido`() {
        assertEquals(
            AjusteSegundoPlano(false, "El teléfono la puede cerrar para ahorrar batería"),
            ajusteSegundoPlano(sinRestriccion = false),
        )
        assertEquals(
            AjusteSegundoPlano(true, "Listo: el teléfono no la cierra para ahorrar batería"),
            ajusteSegundoPlano(sinRestriccion = true),
        )
    }

    @Test
    fun `el permiso de bateria se pide para esta app`() {
        val intent = intentPermisoBateria(contexto)
        assertEquals(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, intent.action)
        assertEquals("package:${contexto.packageName}", intent.dataString)
    }

    @Test
    fun `en un Xiaomi abre la pantalla de inicio automatico`() {
        ShadowBuild.setManufacturer("Xiaomi")
        val intent = intentInicioAutomatico()!!
        assertEquals("com.miui.securitycenter", intent.component?.packageName)
        assertEquals("com.miui.permcenter.autostart.AutoStartManagementActivity", intent.component?.className)
    }

    @Test
    fun `en otras marcas no hay inicio automatico`() {
        ShadowBuild.setManufacturer("samsung")
        ShadowBuild.setBrand("samsung")
        assertNull(intentInicioAutomatico())
        assertFalse(esXiaomi())
    }

    @Test
    fun `Redmi y POCO tambien son Xiaomi`() {
        ShadowBuild.setManufacturer("unknown")
        ShadowBuild.setBrand("Redmi")
        assertTrue(esXiaomi())
        ShadowBuild.setBrand("POCO")
        assertTrue(esXiaomi())
    }

    @Test
    fun `si no abre lo de Xiaomi queda la informacion de la app`() {
        val intent = intentInfoApp(contexto)
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, intent.action)
        assertEquals("package:${contexto.packageName}", intent.dataString)
        assertEquals(Intent.FLAG_ACTIVITY_NEW_TASK, intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
