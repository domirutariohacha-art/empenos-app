package com.empenos.app.red

/** Saca un texto del JSON sin depender de org.json, que no está en las pruebas de JVM. */
internal fun campoJson(cuerpo: String, nombre: String): String {
    val crudo = Regex("\"$nombre\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").find(cuerpo)?.groupValues?.get(1) ?: return ""
    return Regex("\\\\(u[0-9a-fA-F]{4}|.)").replace(crudo) { m ->
        val s = m.groupValues[1]
        when {
            s.length == 5 -> s.substring(1).toInt(16).toChar().toString()
            s == "n" -> "\n"
            s == "t" || s == "r" -> " "
            else -> s
        }
    }.trim()
}

/** Un texto escrito como valor de JSON, con sus comillas. */
internal fun textoJson(texto: String): String = buildString {
    append('"')
    for (c in texto) {
        when {
            c == '"' -> append("\\\"")
            c == '\\' -> append("\\\\")
            c == '\n' -> append("\\n")
            c == '\r' -> append("\\r")
            c == '\t' -> append("\\t")
            c < ' ' -> append("\\u%04x".format(c.code))
            else -> append(c)
        }
    }
    append('"')
}
