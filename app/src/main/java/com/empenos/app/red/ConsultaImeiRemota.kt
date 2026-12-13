package com.empenos.app.red

/** Lo que el registro necesita para consultar un IMEI. Se separa para poder probarlo sin servidor. */
interface ConsultaImeiRemota {
    suspend fun consultar(imei: String): EstadoImei
}
