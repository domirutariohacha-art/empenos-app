package com.empenos.app.ui.registro

/** Campos del registro que pueden impedir guardar, en el orden en que salen en la pantalla. */
enum class CampoRegistro(val etiqueta: String) {
    MARCA("Marca"),
    PLACA("Placa"),
    IMEI("IMEI"),
    REPETIR_IMEI("Repetir IMEI"),
    CLAVE("Clave del teléfono"),
    AVALUO("Avalúo"),
    NOMBRE("Nombre completo"),
    MONTO("Monto prestado"),
    VENCE("Vence"),
}

/** Lo que hace falta del formulario para saber si se puede guardar. La cédula no está: es opcional. */
data class FormularioRegistro(
    val esCelular: Boolean,
    val esMoto: Boolean,
    val marca: String,
    val problemaPlaca: String?,
    val imei: String,
    val imeiRepetido: String,
    val escaneado: Boolean,
    val problemaClave: String?,
    val avaluo: String,
    val nombre: String,
    val monto: String,
    val fechasBien: Boolean,
)

/** Campos vacíos o mal escritos. Es la única lista: con ella se decide si se guarda y qué se marca. */
fun camposPendientes(f: FormularioRegistro): List<CampoRegistro> = buildList {
    if (f.marca.isBlank()) add(CampoRegistro.MARCA)
    if (f.esMoto && f.problemaPlaca != null) add(CampoRegistro.PLACA)
    if (f.esCelular) {
        if (f.imei.length != 15) add(CampoRegistro.IMEI)
        else if (!f.escaneado && f.imeiRepetido != f.imei) add(CampoRegistro.REPETIR_IMEI)
        if (f.problemaClave != null) add(CampoRegistro.CLAVE)
    }
    if (f.avaluo.isBlank()) add(CampoRegistro.AVALUO)
    if (f.nombre.isBlank()) add(CampoRegistro.NOMBRE)
    if (f.monto.isBlank()) add(CampoRegistro.MONTO)
    if (!f.fechasBien) add(CampoRegistro.VENCE)
}

/** "Falta llenar o corregir: Marca, IMEI y Avalúo." o null si no falta nada. */
fun mensajePendientes(campos: List<CampoRegistro>): String? {
    if (campos.isEmpty()) return null
    val nombres = campos.map { it.etiqueta }
    val lista = if (nombres.size == 1) nombres[0] else nombres.dropLast(1).joinToString(", ") + " y " + nombres.last()
    return "Falta llenar o corregir: $lista."
}
