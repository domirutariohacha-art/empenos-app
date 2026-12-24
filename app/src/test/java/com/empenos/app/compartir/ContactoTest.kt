package com.empenos.app.compartir

import android.content.ComponentName
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInfo
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.Phone
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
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

    @Test
    fun `elegir contacto abre la agenda mostrando los numeros`() {
        val intent = intentElegirContacto(contexto)
        assertEquals(Intent.ACTION_PICK, intent.action)
        assertEquals(Phone.CONTENT_URI, intent.data)
        assertNull(intent.`package`)
    }

    @Test
    fun `va directo a los contactos aunque un administrador de archivos tambien se ofrezca`() {
        instalar("com.archivos", "*/*")
        instalar("com.contactos", Phone.CONTENT_TYPE)
        assertEquals("com.contactos", intentElegirContacto(contexto).`package`)
    }

    @Test
    fun `al escoger otro contacto el nombre cambia con el numero`() {
        assertEquals("Ana", nombreTrasElegir(actual = "", puesto = null, contacto = "Ana"))
        assertEquals("Luis", nombreTrasElegir(actual = "Ana", puesto = "Ana", contacto = "Luis"))
    }

    @Test
    fun `el nombre que escribio la persona no se cambia`() {
        assertEquals("Ana Pérez", nombreTrasElegir(actual = "Ana Pérez", puesto = null, contacto = "Luis"))
        assertEquals("Ana Pérez", nombreTrasElegir(actual = "Ana Pérez", puesto = "Ana", contacto = "Luis"))
    }

    @Test
    fun `un contacto sin nombre no deja puesto el del anterior`() {
        assertEquals("", nombreTrasElegir(actual = "Ana", puesto = "Ana", contacto = "300 123 4567"))
        assertEquals("Ana", nombreTrasElegir(actual = "Ana", puesto = null, contacto = "300 123 4567"))
    }

    private fun instalar(paquete: String, tipo: String) {
        val pantalla = ComponentName(paquete, "$paquete.Elegir")
        shadowOf(contexto.packageManager).run {
            addActivityIfNotPresent(pantalla)
            addIntentFilterForActivity(pantalla, IntentFilter(Intent.ACTION_PICK).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
                addDataType(tipo)
            })
        }
    }

    @Test
    fun `el numero del contacto queda en 10 digitos aunque venga con prefijo o separadores`() {
        assertEquals("3001234567", celularDeContacto("+57 300 123 4567"))
        assertEquals("3001234567", celularDeContacto("0057 300 1234567"))
        assertEquals("3001234567", celularDeContacto("573001234567"))
        assertEquals("3001234567", celularDeContacto("(300) 123-4567"))
    }

    @Test
    fun `un numero de otro pais o incompleto no se recorta a uno equivocado`() {
        assertNull(celularDeContacto("+58 412 123 4567"))
        assertNull(celularDeContacto("+1 305 123 4567"))
        assertNull(celularDeContacto("+45 12 34 56 78"))
        assertNull(celularDeContacto("727 1234"))
        assertNull(celularDeContacto(""))
    }

    @Test
    fun `se lee el nombre y el numero del contacto elegido`() {
        AgendaDePrueba.filas = listOf(arrayOf("Ana Pérez", "+57 300 123 4567"))
        assertEquals(ContactoElegido("Ana Pérez", "+57 300 123 4567"), leer())
    }

    @Test
    fun `un contacto que ya no esta o que falla no tumba la app`() {
        AgendaDePrueba.filas = emptyList()
        assertNull(leer())
        AgendaDePrueba.filas = null
        assertNull(leer())
    }

    private fun leer(): ContactoElegido? {
        Robolectric.setupContentProvider(AgendaDePrueba::class.java, "agenda.prueba")
        return leerContacto(contexto, Uri.parse("content://agenda.prueba/1"))
    }

    /** Agenda falsa: responde las filas puestas, o niega el permiso si son null. */
    class AgendaDePrueba : ContentProvider() {
        override fun onCreate() = true
        override fun query(uri: Uri, columnas: Array<String>?, s: String?, a: Array<String>?, o: String?): Cursor {
            val puestas = filas ?: throw SecurityException("sin permiso")
            return MatrixCursor(arrayOf(Phone.DISPLAY_NAME, Phone.NUMBER)).apply { puestas.forEach { addRow(it) } }
        }
        override fun getType(uri: Uri): String? = null
        override fun insert(uri: Uri, valores: ContentValues?): Uri? = null
        override fun delete(uri: Uri, s: String?, a: Array<String>?) = 0
        override fun update(uri: Uri, valores: ContentValues?, s: String?, a: Array<String>?) = 0

        companion object { var filas: List<Array<String>>? = emptyList() }
    }
}
