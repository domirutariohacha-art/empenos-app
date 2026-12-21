package com.empenos.app.copia

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.empenos.app.AppConfig
import com.empenos.app.BuildConfig
import com.empenos.app.avisos.esperaHastaLas
import com.empenos.app.data.db.EmpenosDatabase
import com.empenos.app.red.SupabaseAuth
import com.empenos.app.seguridad.AlmacenPatron
import com.empenos.app.seguridad.ClaveKeystore
import com.empenos.app.seguridad.PreferenciasAndroid
import java.io.File
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Arma las piezas de la copia en el teléfono y guarda cómo salió la última. */
object Copias {
    private const val PREFS = "copia"
    private const val ULTIMA = "ultima"
    private const val ESPACIO = "espacio"
    private const val ERROR = "error"
    private const val RECUPERAR_OFRECIDO = "recuperarOfrecido"
    private const val TRABAJO = "copia-diaria"
    private const val TRABAJO_YA = "copia-ahora"
    private const val HORA = 2
    private val candado = Mutex()

    private fun prefs(contexto: Context) = PreferenciasAndroid(contexto.applicationContext, PREFS)

    private fun guarda(contexto: Context, nombre: String): GuardaSecreto? =
        runCatching { GuardaKeystore(prefs(contexto), nombre, ClaveKeystore.obtener(ClaveKeystore.ALIAS_COPIA)) }.getOrNull()

    /** null si el teléfono no deja usar el Keystore. */
    fun llaves(contexto: Context): LlavesCopia? = guarda(contexto, "llave")?.let { LlavesCopia(it, prefs(contexto)) }

    /** null si la app no tiene configurado Supabase o no hay Keystore. */
    fun sesion(contexto: Context): SesionCopia? {
        if (BuildConfig.SUPABASE_URL.isBlank() || BuildConfig.SUPABASE_CLAVE.isBlank()) return null
        val auth = SupabaseAuth(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_CLAVE, tiempoLimiteMs = 30_000)
        return guarda(contexto, "sesion")?.let { SesionCopia(it) { r -> auth.refrescar(r) } }
    }

    /** La copia lista para usar con la base [db]. */
    fun copia(contexto: Context, db: EmpenosDatabase): CopiaSeguridad? {
        val app = contexto.applicationContext
        val llaves = llaves(app) ?: return null
        val sesion = sesion(app) ?: return null
        val fotos = File(app.filesDir, "fotos")
        return CopiaSeguridad(
            servidor = ClienteCopias(AppConfig.SERVER_BASE_URL, AppConfig.SERVER_CLAVE),
            sesion = sesion,
            llaves = llaves,
            armarPaquete = { armarPaquete(app, db) },
            leerArchivo = { nombre -> File(fotos, nombre).takeIf { it.isFile }?.readBytes() },
        )
    }

    private suspend fun armarPaquete(contexto: Context, db: EmpenosDatabase): Paquete = withContext(Dispatchers.IO) {
        val foto = File(contexto.cacheDir, "copia-base.db")
        try {
            fotoDeLaBase(db, foto)
            val almacen = runCatching { AlmacenPatron(ClaveKeystore.obtener()) }.getOrNull()
            Paquete(
                base = foto.readBytes(),
                claves = almacen?.let { clavesDe(foto, it) }.orEmpty(),
                ajustes = exportarAjustes(contexto),
                archivos = archivosEnUso(db),
            )
        } finally {
            foto.delete()
        }
    }

    /** Hace la copia una vez (nunca dos a la vez) y anota cómo salió. */
    suspend fun hacer(contexto: Context, db: EmpenosDatabase, reemplazar: Boolean = false): ResultadoCopia = candado.withLock {
        val copia = copia(contexto, db) ?: return@withLock ResultadoCopia.Error("Este teléfono no permite guardar la llave de la copia")
        val r = withContext(Dispatchers.IO) { copia.hacer(reemplazar) }
        anotar(contexto, r)
        r
    }

    private fun anotar(contexto: Context, r: ResultadoCopia) {
        val p = prefs(contexto)
        when (r) {
            is ResultadoCopia.Hecha -> {
                p.ponerNumero(ULTIMA, r.fecha)
                p.ponerNumero(ESPACIO, r.espacio)
                p.ponerTexto(ERROR, null)
            }
            else -> p.ponerTexto(ERROR, textoDe(r))
        }
    }

    fun ultima(contexto: Context): Long? = prefs(contexto).numero(ULTIMA)
    fun espacio(contexto: Context): Long? = prefs(contexto).numero(ESPACIO)
    fun ultimoError(contexto: Context): String? = prefs(contexto).texto(ERROR)

    /** Ya se ofreció recuperar al abrir la app en un teléfono sin datos (se ofrece una vez). */
    fun recuperarOfrecido(contexto: Context): Boolean = prefs(contexto).texto(RECUPERAR_OFRECIDO) != null
    fun marcarRecuperarOfrecido(contexto: Context) = prefs(contexto).ponerTexto(RECUPERAR_OFRECIDO, "1")

    /** La copia de cada noche, a las 2, con internet y batería. */
    fun programar(contexto: Context) {
        val pedido = PeriodicWorkRequestBuilder<TrabajoCopia>(24, TimeUnit.HOURS)
            .setInitialDelay(esperaHastaLas(HORA, LocalDateTime.now()).toMinutes(), TimeUnit.MINUTES)
            .setConstraints(condiciones())
            .build()
        WorkManager.getInstance(contexto).enqueueUniquePeriodicWork(TRABAJO, ExistingPeriodicWorkPolicy.UPDATE, pedido)
    }

    /** Una copia apenas haya internet (por ejemplo, después de activarla). */
    fun pedirPronto(contexto: Context) {
        val pedido = OneTimeWorkRequestBuilder<TrabajoCopia>().setConstraints(condiciones()).build()
        WorkManager.getInstance(contexto).enqueueUniqueWork(TRABAJO_YA, ExistingWorkPolicy.REPLACE, pedido)
    }

    private fun condiciones() = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .setRequiresBatteryNotLow(true)
        .build()
}

/** Lo que se le dice al dueño cuando la copia no se hizo. */
fun textoDe(r: ResultadoCopia): String? = when (r) {
    is ResultadoCopia.Hecha -> null
    ResultadoCopia.SinGoogle -> "Vincula tu cuenta de Google para guardar la copia"
    ResultadoCopia.SesionVencida -> "Vuelve a vincular Google para seguir guardando la copia"
    ResultadoCopia.FaltaContrasena -> "Escribe tu contraseña una vez para activar la copia"
    ResultadoCopia.HayOtraCopia -> "En el servidor hay una copia de otro teléfono o de antes. Recupérala o empieza de cero."
    ResultadoCopia.SinInternet -> "No se pudo hacer la copia: sin internet"
    is ResultadoCopia.Error -> "No se pudo hacer la copia: ${r.motivo}"
}

class TrabajoCopia(contexto: Context, parametros: WorkerParameters) : CoroutineWorker(contexto, parametros) {
    override suspend fun doWork(): Result {
        val db = EmpenosDatabase.crear(applicationContext)
        return try {
            when (Copias.hacer(applicationContext, db)) {
                ResultadoCopia.SinInternet -> if (runAttemptCount < 3) Result.retry() else Result.failure()
                else -> Result.success()
            }
        } finally {
            db.close()
        }
    }
}
