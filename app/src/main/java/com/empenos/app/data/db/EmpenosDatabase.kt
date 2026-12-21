package com.empenos.app.data.db

import android.content.Context
import androidx.room3.Database
import androidx.room3.Room
import androidx.room3.RoomDatabase

/** La versión de la base. Al subirla hay que agregar su migración. */
const val VERSION_BASE = 10

@Database(
    entities = [
        ClienteEntidad::class,
        ArticuloEntidad::class,
        EmpenoEntidad::class,
        ConsultaImeiEntidad::class,
        TiqueteEntidad::class,
        VistaClaveEntidad::class,
        MovimientoEntidad::class,
        FotoEntidad::class,
        PrestamoEntidad::class,
        MovimientoPrestamoEntidad::class,
    ],
    version = VERSION_BASE,
    exportSchema = false,
)
abstract class EmpenosDatabase : RoomDatabase() {

    abstract fun clienteDao(): ClienteDao
    abstract fun articuloDao(): ArticuloDao
    abstract fun empenoDao(): EmpenoDao
    abstract fun consultaDao(): ConsultaDao
    abstract fun listaDao(): ListaDao
    abstract fun cobroDao(): CobroDao
    abstract fun fotoDao(): FotoDao
    abstract fun prestamoDao(): PrestamoDao

    companion object {
        private const val NOMBRE = "empenos.db"

        /** Base de datos del dispositivo. Funciona sin internet. */
        fun crear(contexto: Context): EmpenosDatabase =
            Room.databaseBuilder(contexto, EmpenosDatabase::class.java, NOMBRE)
                .addMigrations(MIGRACION_1_2, MIGRACION_2_3, MIGRACION_3_4, MIGRACION_4_5, MIGRACION_5_6, MIGRACION_6_7, MIGRACION_7_8, MIGRACION_8_9, MIGRACION_9_10)
                .build()

        /** Base en memoria, para pruebas. */
        fun crearEnMemoria(contexto: Context): EmpenosDatabase =
            Room.inMemoryDatabaseBuilder(contexto, EmpenosDatabase::class.java)
                .allowMainThreadQueries()
                .build()
    }
}
