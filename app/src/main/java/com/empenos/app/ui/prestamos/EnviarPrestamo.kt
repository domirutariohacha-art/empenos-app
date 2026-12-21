package com.empenos.app.ui.prestamos

import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import com.empenos.app.compartir.DatosDocumento
import com.empenos.app.compartir.DialogoEnviar
import com.empenos.app.compartir.guardarDocumento
import com.empenos.app.domain.EstadoCuenta
import java.io.File

/**
 * Envía por WhatsApp el estado de cuenta de un préstamo. La foto de la persona solo va si se marca;
 * la firma, si la hay, va pequeña al final del documento.
 */
@Composable
fun DialogoEnviarPrestamo(
    d: DetallePrestamo,
    estado: EstadoCuenta,
    foto: File?,
    firma: File?,
    alCerrar: () -> Unit,
    alAvisar: (String) -> Unit,
) {
    val p = d.prestamo
    DialogoEnviar(
        aviso = "Le llega cuánto debe hoy, mes por mes, con lo que abonó y lo que pidió de más.",
        fotos = listOfNotNull(foto?.takeIf(File::exists)),
        textoFotos = "Incluir la foto de la persona",
        telefono = p.celular,
        armar = { contexto, comoPdf ->
            val imagenFirma = firma?.takeIf(File::exists)?.let { BitmapFactory.decodeFile(it.path) }
            val datos = DatosDocumento(
                estado = estado,
                articulo = "Préstamo de dinero",
                cliente = p.nombre,
                vence = d.vence,
                logoMarca = null,
                titulo = "Cuenta del préstamo",
                firma = imagenFirma,
                nombreFirma = p.nombre,
            )
            guardarDocumento(contexto, datos, comoPdf, "estado-de-cuenta-prestamo-${p.id}")
        },
        alCerrar = alCerrar,
        alAvisar = alAvisar,
    )
}
