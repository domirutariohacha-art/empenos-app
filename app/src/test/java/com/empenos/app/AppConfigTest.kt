package com.empenos.app

import org.junit.Assert.assertEquals
import org.junit.Test

class AppConfigTest {
    @Test
    fun `el nombre de trabajo esta definido`() {
        assertEquals("Empeños", AppConfig.APP_NAME)
    }
}
