package com.empenos.app.seguridad

import org.junit.Assert.assertEquals
import org.junit.Test

class LoginGoogleTest {

    @Test
    fun `cancelar a mano no es un error`() {
        assertEquals(TokenGoogle.Cancelado, cancelacion("[16] Cancelled by user."))
        assertEquals(TokenGoogle.Cancelado, cancelacion(null))
        assertEquals(TokenGoogle.Cancelado, cancelacion("activity is cancelled by the user."))
    }

    @Test
    fun `un fallo de Google disfrazado de cancelacion se muestra`() {
        assertEquals(
            TokenGoogle.Fallo("Google no devolvió la cuenta: [16] Account reauth failed."),
            cancelacion("[16] Account reauth failed."),
        )
    }
}
