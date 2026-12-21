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

/**
 * Versión 3 -> 4: intereses y movimientos de plata.
 * Los empeños que ya existen quedan al 20 %, con capital = lo prestado, el interés corriendo desde
 * su inicio y el plazo que tenían. A cada uno se le anota su PRESTAMO para que la plata en la calle cuadre.
 */
val MIGRACION_3_4_SQL = listOf(
    "ALTER TABLE empenos ADD COLUMN tasa INTEGER NOT NULL DEFAULT 20",
    "ALTER TABLE empenos ADD COLUMN capital INTEGER NOT NULL DEFAULT 0",
    "ALTER TABLE empenos ADD COLUMN inicioPeriodo INTEGER NOT NULL DEFAULT 0",
    "ALTER TABLE empenos ADD COLUMN plazoDias INTEGER NOT NULL DEFAULT 30",
    "UPDATE empenos SET capital = monto, inicioPeriodo = fechaInicio, " +
        "plazoDias = MAX(1, CAST(ROUND((fechaVencimiento - fechaInicio) / 86400000.0) AS INTEGER))",
    "CREATE TABLE IF NOT EXISTS `movimientos` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
        "`empenoId` INTEGER NOT NULL, `tipo` TEXT NOT NULL, `valor` INTEGER NOT NULL, `fecha` INTEGER NOT NULL, `nota` TEXT)",
    "CREATE INDEX IF NOT EXISTS `index_movimientos_empenoId` ON `movimientos` (`empenoId`)",
    "INSERT INTO movimientos (empenoId, tipo, valor, fecha, nota) SELECT id, 'PRESTAMO', monto, fechaInicio, NULL FROM empenos",
)

val MIGRACION_3_4 = object : Migration(3, 4) {
    override suspend fun migrate(connection: SQLiteConnection) {
        MIGRACION_3_4_SQL.forEach { connection.execSQL(it) }
    }
}

/** Versión 4 -> 5: fotos de los artículos (solo la referencia al archivo). */
val MIGRACION_4_5_SQL = listOf(
    "CREATE TABLE IF NOT EXISTS `fotos` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
        "`articuloId` INTEGER NOT NULL, `archivo` TEXT NOT NULL, `fecha` INTEGER NOT NULL, `portada` INTEGER NOT NULL)",
    "CREATE INDEX IF NOT EXISTS `index_fotos_articuloId` ON `fotos` (`articuloId`)",
)

val MIGRACION_4_5 = object : Migration(4, 5) {
    override suspend fun migrate(connection: SQLiteConnection) {
        MIGRACION_4_5_SQL.forEach { connection.execSQL(it) }
    }
}

/** Versión 5 -> 6: ficha técnica del teléfono (procesador, pantalla, batería...). */
val MIGRACION_5_6_SQL = listOf(
    "ALTER TABLE articulos ADD COLUMN fichaTecnica TEXT",
)

val MIGRACION_5_6 = object : Migration(5, 6) {
    override suspend fun migrate(connection: SQLiteConnection) {
        MIGRACION_5_6_SQL.forEach { connection.execSQL(it) }
    }
}

/** Versión 6 -> 7: imagen de referencia del modelo (de imei.info). */
val MIGRACION_6_7_SQL = listOf(
    "ALTER TABLE articulos ADD COLUMN imagenReferencia TEXT",
)

val MIGRACION_6_7 = object : Migration(6, 7) {
    override suspend fun migrate(connection: SQLiteConnection) {
        MIGRACION_6_7_SQL.forEach { connection.execSQL(it) }
    }
}

/** Versión 7 -> 8: placa, motor y chasis de las motos, y lo que salió en el RUNT. */
val MIGRACION_7_8_SQL = listOf(
    "ALTER TABLE articulos ADD COLUMN placa TEXT",
    "ALTER TABLE articulos ADD COLUMN numeroMotor TEXT",
    "ALTER TABLE articulos ADD COLUMN numeroChasis TEXT",
    "ALTER TABLE articulos ADD COLUMN consultaRunt TEXT",
)

val MIGRACION_7_8 = object : Migration(7, 8) {
    override suspend fun migrate(connection: SQLiteConnection) {
        MIGRACION_7_8_SQL.forEach { connection.execSQL(it) }
    }
}

/**
 * La cédula pasa a ser opcional: varios clientes pueden quedar sin cédula. El índice deja de ser único;
 * que una cédula escrita sea de un solo cliente lo cuida la app al guardar.
 */
val MIGRACION_8_9_SQL = listOf(
    "DROP INDEX IF EXISTS `index_clientes_cedula`",
    "CREATE INDEX IF NOT EXISTS `index_clientes_cedula` ON `clientes` (`cedula`)",
)

val MIGRACION_8_9 = object : Migration(8, 9) {
    override suspend fun migrate(connection: SQLiteConnection) {
        MIGRACION_8_9_SQL.forEach { connection.execSQL(it) }
    }
}

/** Versión 10: préstamos de dinero, en tablas propias. No toca los empeños. */
val MIGRACION_9_10_SQL = listOf(
    "CREATE TABLE IF NOT EXISTS `prestamos` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `lado` TEXT NOT NULL, " +
        "`nombre` TEXT NOT NULL, `celular` TEXT NOT NULL, `monto` INTEGER NOT NULL, `tasa` INTEGER NOT NULL, " +
        "`plazoDias` INTEGER NOT NULL, `fechaInicio` INTEGER NOT NULL, `fechaVencimiento` INTEGER NOT NULL, " +
        "`estado` TEXT NOT NULL, `nota` TEXT, `foto` TEXT, `firma` TEXT)",
    "CREATE TABLE IF NOT EXISTS `movimientos_prestamo` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
        "`prestamoId` INTEGER NOT NULL, `tipo` TEXT NOT NULL, `valor` INTEGER NOT NULL, `fecha` INTEGER NOT NULL)",
    "CREATE INDEX IF NOT EXISTS `index_movimientos_prestamo_prestamoId` ON `movimientos_prestamo` (`prestamoId`)",
)

val MIGRACION_9_10 = object : Migration(9, 10) {
    override suspend fun migrate(connection: SQLiteConnection) {
        MIGRACION_9_10_SQL.forEach { connection.execSQL(it) }
    }
}
