package com.empenos.app.data.db

import android.database.sqlite.SQLiteDatabase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Prueba el SQL de la migración 1 -> 2 sobre una base con las tablas de la versión 1. */
@RunWith(RobolectricTestRunner::class)
class MigracionesTest {

    private lateinit var db: SQLiteDatabase

    @Before
    fun crearVersion1() {
        db = SQLiteDatabase.create(null)
        db.execSQL("CREATE TABLE clientes (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, nombre TEXT NOT NULL, cedula TEXT NOT NULL, telefono TEXT NOT NULL)")
        db.execSQL("CREATE TABLE empenos (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, articuloId INTEGER NOT NULL, clienteId INTEGER NOT NULL, monto INTEGER NOT NULL, fechaInicio INTEGER NOT NULL, fechaVencimiento INTEGER NOT NULL, estado TEXT NOT NULL)")
        // El mismo cliente guardado tres veces, y otro cliente distinto.
        db.execSQL("INSERT INTO clientes (id, nombre, cedula, telefono) VALUES (1, 'Andrés', '177', '')")
        db.execSQL("INSERT INTO clientes (id, nombre, cedula, telefono) VALUES (2, 'Andrés', '177', '3001234567')")
        db.execSQL("INSERT INTO clientes (id, nombre, cedula, telefono) VALUES (3, 'Andres', '177', '')")
        db.execSQL("INSERT INTO clientes (id, nombre, cedula, telefono) VALUES (4, 'Luis', '111', '')")
        for (cliente in listOf(1, 2, 3, 4)) {
            db.execSQL("INSERT INTO empenos (articuloId, clienteId, monto, fechaInicio, fechaVencimiento, estado) VALUES (1, $cliente, 1000, 0, 1, 'ACTIVO')")
        }
        MIGRACION_1_2_SQL.forEach(db::execSQL)
    }

    @After
    fun cerrar() = db.close()

    private fun entero(sql: String): Int = db.rawQuery(sql, null).use { it.moveToFirst(); it.getInt(0) }

    @Test
    fun `une los clientes repetidos en uno por cedula`() {
        assertEquals(2, entero("SELECT COUNT(*) FROM clientes"))
        assertEquals(1, entero("SELECT COUNT(*) FROM clientes WHERE cedula = '177'"))
    }

    @Test
    fun `no se pierde ningun empeno y todos apuntan al cliente que quedo`() {
        assertEquals(4, entero("SELECT COUNT(*) FROM empenos"))
        assertEquals(3, entero("SELECT COUNT(*) FROM empenos WHERE clienteId = 1"))
        assertEquals(0, entero("SELECT COUNT(*) FROM empenos WHERE clienteId NOT IN (SELECT id FROM clientes)"))
    }

    @Test
    fun `conserva el telefono que tenia alguna de las copias`() {
        val telefono = db.rawQuery("SELECT telefono FROM clientes WHERE cedula = '177'", null)
            .use { it.moveToFirst(); it.getString(0) }
        assertEquals("3001234567", telefono)
    }

    @Test
    fun `despues no deja guardar otra cedula repetida`() {
        val fallo = runCatching {
            db.execSQL("INSERT INTO clientes (nombre, cedula, telefono) VALUES ('Otro', '111', '')")
        }.isFailure
        assertTrue(fallo)
    }

    @Test
    fun `la version 3 agrega donde anotar quien ve la clave sin tocar los empenos`() {
        MIGRACION_2_3_SQL.forEach(db::execSQL)
        assertEquals(4, entero("SELECT COUNT(*) FROM empenos"))
        db.execSQL("INSERT INTO vistas_clave (articuloId, fechaHora) VALUES (1, 123)")
        assertEquals(1, entero("SELECT COUNT(*) FROM vistas_clave"))
    }

    @Test
    fun `la version 4 pone tasa, capital, periodo y un prestamo a cada empeno`() {
        MIGRACION_2_3_SQL.forEach(db::execSQL)
        // Un empeño de 30 días que empezó el 1 de diciembre de 2026 (en milisegundos).
        val inicio = 1_796_083_200_000L
        db.execSQL("UPDATE empenos SET monto = 250000, fechaInicio = $inicio, fechaVencimiento = ${inicio + 30L * 86_400_000L} WHERE id = 1")
        MIGRACION_3_4_SQL.forEach(db::execSQL)
        assertEquals(20, entero("SELECT tasa FROM empenos WHERE id = 1"))
        assertEquals(250000, entero("SELECT capital FROM empenos WHERE id = 1"))
        assertEquals(30, entero("SELECT plazoDias FROM empenos WHERE id = 1"))
        assertEquals(1, entero("SELECT COUNT(*) FROM empenos WHERE id = 1 AND inicioPeriodo = $inicio"))
        assertEquals(4, entero("SELECT COUNT(*) FROM movimientos WHERE tipo = 'PRESTAMO'"))
        assertEquals(250000, entero("SELECT valor FROM movimientos WHERE empenoId = 1"))
        assertEquals(4, entero("SELECT COUNT(*) FROM empenos"))
    }

    @Test
    fun `la version 5 crea la tabla de fotos sin tocar los empenos`() {
        MIGRACION_2_3_SQL.forEach(db::execSQL)
        MIGRACION_3_4_SQL.forEach(db::execSQL)
        MIGRACION_4_5_SQL.forEach(db::execSQL)
        db.execSQL("INSERT INTO fotos (articuloId, archivo, fecha, portada) VALUES (1, 'a.jpg', 5, 1)")
        assertEquals(1, entero("SELECT COUNT(*) FROM fotos WHERE portada = 1"))
        assertEquals(4, entero("SELECT COUNT(*) FROM empenos"))
    }

    @Test
    fun `la version 6 agrega la ficha tecnica sin tocar los articulos`() {
        MIGRACION_2_3_SQL.forEach(db::execSQL)
        MIGRACION_3_4_SQL.forEach(db::execSQL)
        MIGRACION_4_5_SQL.forEach(db::execSQL)
        db.execSQL("CREATE TABLE articulos (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, tipo TEXT NOT NULL, marca TEXT NOT NULL)")
        db.execSQL("INSERT INTO articulos (tipo, marca) VALUES ('CELULAR', 'Tecno')")
        MIGRACION_5_6_SQL.forEach(db::execSQL)
        assertEquals(1, entero("SELECT COUNT(*) FROM articulos WHERE marca = 'Tecno' AND fichaTecnica IS NULL"))
        assertEquals(4, entero("SELECT COUNT(*) FROM empenos"))
    }

    @Test
    fun `la version 7 agrega la imagen de referencia del modelo`() {
        MIGRACION_2_3_SQL.forEach(db::execSQL)
        MIGRACION_3_4_SQL.forEach(db::execSQL)
        MIGRACION_4_5_SQL.forEach(db::execSQL)
        db.execSQL("CREATE TABLE articulos (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, tipo TEXT NOT NULL, marca TEXT NOT NULL)")
        db.execSQL("INSERT INTO articulos (tipo, marca) VALUES ('CELULAR', 'Tecno')")
        MIGRACION_5_6_SQL.forEach(db::execSQL)
        MIGRACION_6_7_SQL.forEach(db::execSQL)
        assertEquals(1, entero("SELECT COUNT(*) FROM articulos WHERE marca = 'Tecno' AND imagenReferencia IS NULL"))
    }

    @Test
    fun `la version 8 agrega placa, motor, chasis y la consulta del RUNT`() {
        MIGRACION_2_3_SQL.forEach(db::execSQL)
        MIGRACION_3_4_SQL.forEach(db::execSQL)
        MIGRACION_4_5_SQL.forEach(db::execSQL)
        db.execSQL("CREATE TABLE articulos (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, tipo TEXT NOT NULL, marca TEXT NOT NULL)")
        db.execSQL("INSERT INTO articulos (tipo, marca) VALUES ('MOTO', 'Yamaha')")
        MIGRACION_5_6_SQL.forEach(db::execSQL)
        MIGRACION_6_7_SQL.forEach(db::execSQL)
        MIGRACION_7_8_SQL.forEach(db::execSQL)
        assertEquals(
            1,
            entero("SELECT COUNT(*) FROM articulos WHERE placa IS NULL AND numeroMotor IS NULL AND numeroChasis IS NULL AND consultaRunt IS NULL"),
        )
    }

    @Test
    fun `la version 9 deja guardar varios clientes sin cedula y no toca los que habia`() {
        MIGRACION_8_9_SQL.forEach(db::execSQL)
        db.execSQL("INSERT INTO clientes (nombre, cedula, telefono) VALUES ('Sin cédula 1', '', '')")
        db.execSQL("INSERT INTO clientes (nombre, cedula, telefono) VALUES ('Sin cédula 2', '', '')")
        assertEquals(2, entero("SELECT COUNT(*) FROM clientes WHERE cedula = ''"))
        assertEquals(1, entero("SELECT COUNT(*) FROM clientes WHERE cedula = '177'"))
        // La cédula sigue con su índice para buscar rápido.
        assertEquals(1, entero("SELECT COUNT(*) FROM sqlite_master WHERE type = 'index' AND name = 'index_clientes_cedula'"))
    }

    @Test
    fun `la version 10 crea las tablas de prestamos y no toca los empenos`() {
        MIGRACION_8_9_SQL.forEach(db::execSQL)
        val clientes = entero("SELECT COUNT(*) FROM clientes")
        MIGRACION_9_10_SQL.forEach(db::execSQL)
        db.execSQL(
            "INSERT INTO prestamos (lado, nombre, celular, monto, tasa, plazoDias, fechaInicio, fechaVencimiento, estado) " +
                "VALUES ('ME_DEBEN', 'Juan Pérez', '', 1000000, 10, 30, 0, 0, 'ACTIVO')"
        )
        db.execSQL("INSERT INTO movimientos_prestamo (prestamoId, tipo, valor, fecha) VALUES (1, 'PRESTAMO', 1000000, 0)")
        assertEquals(1, entero("SELECT COUNT(*) FROM prestamos WHERE nota IS NULL AND foto IS NULL AND firma IS NULL"))
        assertEquals(1, entero("SELECT COUNT(*) FROM movimientos_prestamo"))
        assertEquals(clientes, entero("SELECT COUNT(*) FROM clientes"))
        assertEquals(1, entero("SELECT COUNT(*) FROM sqlite_master WHERE type = 'index' AND name = 'index_movimientos_prestamo_prestamoId'"))
    }
}
