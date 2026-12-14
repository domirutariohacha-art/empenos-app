package com.empenos.app.data.db

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/**
 * Versión 1 -> 2: un cliente por cédula.
 * Antes cada empeño creaba un cliente nuevo aunque la cédula ya existiera.
 * Se deja el registro más antiguo de cada cédula, con el último teléfono que tenga,
 * se pasan a él todos sus empeños y luego se borran las copias. No se borra ningún empeño.
 */
val MIGRACION_1_2_SQL = listOf(
    """
    UPDATE clientes SET telefono = COALESCE(
        (SELECT c2.telefono FROM clientes c2
         WHERE c2.cedula = clientes.cedula AND c2.telefono <> ''
         ORDER BY c2.id DESC LIMIT 1),
        telefono)
    """.trimIndent(),
    """
    UPDATE empenos SET clienteId = (
        SELECT MIN(c2.id) FROM clientes c2
        WHERE c2.cedula = (SELECT c1.cedula FROM clientes c1 WHERE c1.id = empenos.clienteId))
    WHERE clienteId IN (SELECT id FROM clientes)
    """.trimIndent(),
    "DELETE FROM clientes WHERE id NOT IN (SELECT MIN(id) FROM clientes GROUP BY cedula)",
    "CREATE UNIQUE INDEX IF NOT EXISTS `index_clientes_cedula` ON `clientes` (`cedula`)",
)

val MIGRACION_1_2 = object : Migration(1, 2) {
    override suspend fun migrate(connection: SQLiteConnection) {
        MIGRACION_1_2_SQL.forEach { connection.execSQL(it) }
    }
}

/** Versión 2 -> 3: registro de quién mira la clave de un teléfono empeñado. No toca nada más. */
val MIGRACION_2_3_SQL = listOf(
    "CREATE TABLE IF NOT EXISTS `vistas_clave` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
        "`articuloId` INTEGER NOT NULL, `fechaHora` INTEGER NOT NULL)",
)

val MIGRACION_2_3 = object : Migration(2, 3) {
    override suspend fun migrate(connection: SQLiteConnection) {
        MIGRACION_2_3_SQL.forEach { connection.execSQL(it) }
    }
}
