package com.empenos.app

import com.empenos.app.logos.ClienteLogos
import com.empenos.app.logos.LogosPropios
import com.empenos.app.avisos.Avisos
import com.empenos.app.domain.Alerta
import android.content.Intent
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.empenos.app.ui.fotos.almacenFotos
import kotlinx.coroutines.Dispatchers
import androidx.lifecycle.lifecycleScope
import androidx.activity.compose.BackHandler
import androidx.compose.material3.SnackbarDuration
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import com.empenos.app.ui.irA
import com.empenos.app.ui.volver
import android.os.Bundle
import androidx.fragment.app.FragmentActivity
import androidx.compose.material3.IconButton
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import com.empenos.app.seguridad.ocultarCorreo
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.lifecycle.ViewModelProvider
import com.empenos.app.seguridad.CuentaLocal
import com.empenos.app.seguridad.PreferenciasAndroid
import com.empenos.app.seguridad.ResultadoCrear
import com.empenos.app.seguridad.ResultadoEntrada
import com.empenos.app.seguridad.pedirHuella
import com.empenos.app.seguridad.AlmacenPatron
import com.empenos.app.seguridad.AjustesCobro
import com.empenos.app.ui.detalle.AjustesDialogo
import com.empenos.app.ui.detalle.DetalleScreen
import com.empenos.app.ui.detalle.DetalleViewModel
import com.empenos.app.seguridad.ClaveKeystore
import com.empenos.app.seguridad.puedeUsarHuella
import com.empenos.app.ui.acceso.AccesoViewModel
import com.empenos.app.ui.acceso.ConfirmarClaveDialogo
import com.empenos.app.ui.acceso.CrearUsuarioScreen
import com.empenos.app.ui.acceso.EntrarScreen
import com.empenos.app.ui.acceso.EstadoAcceso
import com.empenos.app.ui.acceso.OfrecerHuellaDialogo
import com.empenos.app.sistema.OfrecerSegundoPlanoDialogo
import com.empenos.app.sistema.debeOfrecerSegundoPlano
import com.empenos.app.sistema.rememberPedirSegundoPlano
import com.empenos.app.sistema.sinRestriccionBateria
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.rememberDrawerState
import com.empenos.app.ui.prestamos.DetallePrestamoScreen
import com.empenos.app.ui.prestamos.NuevoPrestamoScreen
import com.empenos.app.ui.prestamos.PrestamosScreen
import com.empenos.app.ui.prestamos.PrestamosViewModel
import com.empenos.app.ui.prestamos.textosLado
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.empenos.app.data.db.EmpenosDatabase
import com.empenos.app.domain.BaseTac
import com.empenos.app.domain.BasesTac
import com.empenos.app.red.ClienteFoto
import com.empenos.app.red.ClientePreguntas
import com.empenos.app.red.despertarServidor
import com.empenos.app.ui.LocalPreguntas
import androidx.compose.runtime.CompositionLocalProvider
import com.empenos.app.red.ClienteImei
import com.empenos.app.ui.acceso.VincularGoogleScreen
import com.empenos.app.ui.acceso.NuevaClaveScreen
import com.empenos.app.ui.acceso.AvisoDialogo
import com.empenos.app.seguridad.pedirTokenGoogle
import com.empenos.app.seguridad.TokenGoogle
import com.empenos.app.seguridad.ResultadoVincular
import com.empenos.app.seguridad.ResultadoRecuperar
import com.empenos.app.seguridad.Recuperacion
import com.empenos.app.red.SupabaseAuth
import com.empenos.app.ui.lista.ListaScreen
import com.empenos.app.ui.mas.MasScreen
import com.empenos.app.ui.lista.ListaViewModel
import com.empenos.app.ui.registro.RegistroScreen
import com.empenos.app.ui.registro.RegistroViewModel
import com.empenos.app.ui.tema.Iconos
import com.empenos.app.ui.tema.LogoBlanco
import com.empenos.app.ui.tema.Marca
import com.empenos.app.ui.tema.TemaEmpenos
import kotlinx.coroutines.launch
import com.empenos.app.actualizacion.Actualizador
import com.empenos.app.actualizacion.AvisoActualizacion
import com.empenos.app.actualizacion.ClienteVersion
import com.empenos.app.actualizacion.VersionServidor
import java.io.File
import com.empenos.app.copia.AccionesCopia
import com.empenos.app.copia.CopiaDanada
import com.empenos.app.copia.Copias
import com.empenos.app.copia.OfertaRecuperar
import com.empenos.app.copia.ResultadoBajar
import com.empenos.app.copia.aplicarPaquete
import com.empenos.app.copia.contarDatos
import com.empenos.app.copia.DatosLocales
import com.empenos.app.copia.tieneDatos
import com.empenos.app.copia.textoNombreCopia
import kotlinx.coroutines.withContext

class MainActivity : FragmentActivity() {

    private val cuenta: CuentaLocal by lazy {
        CuentaLocal(PreferenciasAndroid(applicationContext), alConocerClave = { clave, nueva ->
            // La llave de la copia se envuelve con la contraseña: al ponerla, o la primera vez que se escribe.
            val llaves = Copias.llaves(applicationContext)
            if (llaves != null && (nueva || !llaves.activa())) {
                runCatching { llaves.envolverCon(clave) }.onSuccess { Copias.pedirPronto(applicationContext) }
            }
        })
    }
    private val ajustes: AjustesCobro by lazy { AjustesCobro(PreferenciasAndroid(applicationContext, "ajustes")) }
    private val recuperacion: Recuperacion by lazy {
        val configurado = BuildConfig.SUPABASE_URL.isNotBlank() && BuildConfig.SUPABASE_CLAVE.isNotBlank()
        Recuperacion(
            cuenta,
            if (configurado) SupabaseAuth(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_CLAVE) else null,
            Copias.sesion(applicationContext),
        )
    }
    private var acceso: EstadoAcceso? = null
    // Filtro que pide la notificación de vencimientos al tocarla (vencidos o por vencer).
    private var filtroAviso by mutableStateOf<Alerta?>(null)
    // La notificación pide abrir la lista de préstamos (solo había préstamos para cobrar).
    private var avisoPrestamos by mutableStateOf(false)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (Avisos.abrePrestamos(intent)) avisoPrestamos = true else Avisos.filtroDe(intent)?.let { filtroAviso = it }
    }

    // Girar la pantalla también pasa por onStop: eso no cuenta como irse al fondo.
    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) acceso?.alIrAlFondo()
    }

    override fun onStart() {
        super.onStart()
        acceso?.alVolver()
    }

    private val base: EmpenosDatabase by lazy { EmpenosDatabase.crear(applicationContext) }
    // Bases de TAC: primero la moderna; si no está, la de Osmocom (teléfonos viejos). Se leen la primera vez que se usan.
    private val basesTac: BasesTac by lazy {
        BasesTac(
            listOf(
                assets.open(BaseTac.ARCHIVO_MODERNA).reader().use { BaseTac.leer(it, BaseTac.FUENTE_MODERNA) },
                assets.open(BaseTac.ARCHIVO_OSMOCOM).reader().use { BaseTac.leer(it, BaseTac.FUENTE_OSMOCOM) },
            )
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        if (savedInstanceState == null) {
            filtroAviso = Avisos.filtroDe(intent)
            avisoPrestamos = Avisos.abrePrestamos(intent)
        }
        Avisos.programar(applicationContext)
        Copias.programar(applicationContext)
        LogosPropios.iniciar(applicationContext, ClienteLogos(AppConfig.SERVER_BASE_URL, AppConfig.SERVER_CLAVE))
        // Fotos que quedaron de formularios sin guardar (de hace más de un día) se borran.
        lifecycleScope.launch(Dispatchers.IO) {
            runCatching {
                almacenFotos(applicationContext).limpiarHuerfanas(
                    enUso = (base.fotoDao().archivos() + base.prestamoDao().archivos()).toSet(),
                    antesDe = System.currentTimeMillis() - 24L * 60 * 60 * 1000,
                )
            }
        }
        // Pantalla completa: la app pinta detrás de las barras del sistema y reserva sus márgenes.
        // Barra de estado azul profundo con íconos claros; barra de navegación clara con íconos oscuros.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Marca.AzulProfundo.toArgb()),
            navigationBarStyle = SystemBarStyle.light(Color.White.toArgb(), Color.White.toArgb()),
        )
        super.onCreate(savedInstanceState)
        // Se toma antes de dibujar: si la pantalla se rehízo en segundo plano, onStart ya debe poder bloquear.
        val estado = ViewModelProvider(this)[AccesoViewModel::class.java].estado
        acceso = estado
        setContent {
            TemaEmpenos {
                val registro = remember {
                    RegistroViewModel(
                        clienteDao = base.clienteDao(),
                        articuloDao = base.articuloDao(),
                        empenoDao = base.empenoDao(),
                        consultaDao = base.consultaDao(),
                        consultaRemota = ClienteImei(AppConfig.SERVER_BASE_URL, AppConfig.SERVER_CLAVE),
                        lecturaFoto = ClienteFoto(AppConfig.SERVER_BASE_URL, AppConfig.SERVER_CLAVE),
                        buscarTac = { basesTac.buscar(it) },
                        almacenClave = runCatching { AlmacenPatron(ClaveKeystore.obtener()) }.getOrNull(),
                        cobroDao = base.cobroDao(),
                        tasaActual = { ajustes.tasa },
                        fotoDao = base.fotoDao(),
                    )
                }
                val detalle = remember {
                    DetalleViewModel(
                        empenoDao = base.empenoDao(),
                        articuloDao = base.articuloDao(),
                        clienteDao = base.clienteDao(),
                        cobroDao = base.cobroDao(),
                        fotoDao = base.fotoDao(),
                        diasEspera = { ajustes.diasEspera },
                    )
                }
                val lista = remember { ListaViewModel(listaDao = base.listaDao()) }
                val prestamos = remember { PrestamosViewModel(base.prestamoDao()) }
                val preguntas = remember { ClientePreguntas(AppConfig.SERVER_BASE_URL, AppConfig.SERVER_CLAVE) }
                val actualizador = remember {
                    Actualizador(
                        ClienteVersion(AppConfig.SERVER_BASE_URL, AppConfig.SERVER_CLAVE),
                        versionActual = BuildConfig.VERSION_CODE,
                        carpeta = File(cacheDir, "actualizacion"),
                    )
                }
                val alcanceActualizar = rememberCoroutineScope()
                val actualizar: (VersionServidor) -> Unit = { v ->
                    alcanceActualizar.launch { actualizador.actualizar(this@MainActivity, v) }
                }
                // El servidor gratis duerme cuando no se usa: se despierta apenas se abre la app,
                // y de una vez se pregunta si hay una versión nueva.
                LaunchedEffect(Unit) {
                    despertarServidor(AppConfig.SERVER_BASE_URL)
                    actualizador.buscar()
                    // Logos de marcas que pusieron en otros teléfonos (y los de aquí que faltaba subir).
                    LogosPropios.sincronizar()
                }
                // Bloqueada, la app no se dibuja (ni sus ventanas, cámara o teclado); lo escrito se guarda aparte.
                val guardado = rememberSaveableStateHolder()
                if (estado.abierta) {
                    guardado.SaveableStateProvider("app") { CompositionLocalProvider(LocalPreguntas provides preguntas) { Aplicacion(
                            registro,
                            lista,
                            detalle,
                            prestamos,
                            ajustes,
                            alBloquear = { estado.bloquear() },
                            correoGoogle = { cuenta.correoGoogle() },
                            alVincular = ::vincularDesdeMenu,
                            alVerificarClave = { clave -> cuenta.entrar(cuenta.usuario().orEmpty(), clave) },
                            actualizador = actualizador,
                            alActualizar = actualizar,
                            filtroAviso = filtroAviso,
                            alUsarFiltroAviso = { filtroAviso = null },
                            avisoPrestamos = avisoPrestamos,
                            alUsarAvisoPrestamos = { avisoPrestamos = false },
                            confirmarConHuella = { titulo, alOk, alUsarClave ->
                                // Con huella activa se pide la huella; si se cancela o falla, la contraseña.
                                if (cuenta.huellaActiva && puedeUsarHuella(this)) {
                                    pedirHuella(
                                        actividad = this,
                                        alEntrar = alOk,
                                        alFallar = { alUsarClave() },
                                        alInvalidarse = { alUsarClave() },
                                        titulo = titulo,
                                        alCancelar = alUsarClave,
                                    )
                                } else {
                                    alUsarClave()
                                }
                            },
                            huellaActiva = { cuenta.huellaActiva },
                            hayHuella = { puedeUsarHuella(this) },
                            alCambiarHuella = ::cambiarHuella,
                            copia = accionesCopia,
                        ) } }
                    AvisoActualizacion(actualizador, actualizar)
                    val permisoAvisos = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
                    LaunchedEffect(Unit) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && Avisos.tocaPedirPermiso(this@MainActivity)) {
                            permisoAvisos.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                }
                Acceso(estado)
            }
        }
    }

    private val accionesCopia: AccionesCopia by lazy {
        val archivoBase = { getDatabasePath("empenos.db") }
        AccionesCopia(
            vinculado = { Copias.sesion(applicationContext)?.hay() == true },
            activa = { Copias.llaves(applicationContext)?.activa() == true },
            activar = { clave ->
                withContext(Dispatchers.IO) {
                    when (val r = cuenta.entrar(cuenta.usuario().orEmpty(), clave)) {
                        ResultadoEntrada.Adentro ->
                            if (Copias.llaves(applicationContext)?.activa() == true) null else "Este teléfono no deja guardar la llave de la copia"
                        ResultadoEntrada.Incorrecto -> "Contraseña incorrecta"
                        is ResultadoEntrada.Espera -> "Espera ${r.segundos} segundos e intenta otra vez"
                    }
                }
            },
            hacerAhora = { reemplazar -> Copias.hacer(applicationContext, base, reemplazar) },
            datosLocales = {
                withContext(Dispatchers.IO) {
                    val (e, p) = contarDatos(archivoBase())
                    DatosLocales(e, p, tieneDatos(archivoBase()))
                }
            },
            recuperar = ::recuperarCopia,
            paraOfrecer = {
                withContext(Dispatchers.IO) {
                    val sesion = Copias.sesion(applicationContext)
                    if (Copias.recuperarOfrecido(applicationContext) || sesion?.hay() != true || tieneDatos(archivoBase())) {
                        null
                    } else {
                        Copias.copia(applicationContext, base)?.estado()?.bases?.firstOrNull()?.let(::textoNombreCopia)
                    }
                }
            },
            noOfrecerMas = { Copias.marcarRecuperarOfrecido(applicationContext) },
        )
    }

    /** Baja la copia, pone sus fotos y su base en lugar de las de aquí y reinicia la app. Devuelve qué pasó si no quedó. */
    private suspend fun recuperarCopia(clave: CharArray): String? = withContext(Dispatchers.IO) {
        val copia = Copias.copia(applicationContext, base) ?: return@withContext "Este teléfono no deja guardar la llave de la copia"
        val fotos = File(filesDir, "fotos").apply { mkdirs() }
        val r = copia.bajar(clave) { nombre, datos ->
            if (!nombre.contains('/') && !nombre.contains("..")) File(fotos, nombre).writeBytes(datos)
        }
        when (r) {
            is ResultadoBajar.Recuperada -> {
                val almacen = runCatching { AlmacenPatron(ClaveKeystore.obtener()) }.getOrNull()
                    ?: return@withContext "Este teléfono no deja guardar las claves de los teléfonos"
                try {
                    aplicarPaquete(applicationContext, r.paquete, almacen, cerrarBase = { base.close() }) {
                        // Se sigue con la llave de la copia; se envuelve con la contraseña al entrar otra vez.
                        Copias.llaves(applicationContext)?.usar(r.llave)
                        Copias.marcarRecuperarOfrecido(applicationContext)
                        val abrir = packageManager.getLaunchIntentForPackage(packageName)?.let { Intent.makeRestartActivityTask(it.component) }
                        if (abrir != null) startActivity(abrir)
                        Runtime.getRuntime().exit(0)
                    }
                    null
                } catch (e: CopiaDanada) {
                    e.message
                }
            }
            ResultadoBajar.ContrasenaErrada -> "Esa no es la contraseña con la que se hizo la copia"
            ResultadoBajar.NoHayCopia -> "No hay copias guardadas en el servidor"
            ResultadoBajar.SinGoogle -> "Vuelve a vincular Google"
            ResultadoBajar.SinInternet -> "Sin internet. Revisa la conexión e intenta otra vez."
            is ResultadoBajar.Error -> r.motivo
        }
    }

    /** Vincular (o cambiar) la cuenta de Google desde el menú, ya adentro. Devuelve el aviso para mostrar. */
    private suspend fun vincularDesdeMenu(): String? =
        when (val token = pedirTokenGoogle(this, BuildConfig.GOOGLE_WEB_CLIENT_ID)) {
            TokenGoogle.Cancelado -> null
            is TokenGoogle.Fallo -> token.motivo
            is TokenGoogle.Listo -> when (val r = recuperacion.vincular(token.idToken, token.nonce)) {
                is ResultadoVincular.Vinculada -> "Cuenta de Google vinculada: ${ocultarCorreo(r.correo)}"
                ResultadoVincular.SinInternet -> "Necesitas internet para vincular la cuenta de Google"
                is ResultadoVincular.Error -> r.motivo
            }
        }

    /**
     * Prender o apagar la huella desde Más. Para prenderla se pide la huella una vez: así queda la llave
     * lista y se sabe que funciona. Si las huellas del teléfono cambiaron, la llave vieja se borra y se pide otra vez.
     */
    private fun cambiarHuella(prender: Boolean, listo: (Boolean) -> Unit) {
        if (!prender) {
            cuenta.huellaActiva = false
            cuenta.huellaOfrecida = true
            listo(false)
            return
        }
        fun pedir(reintento: Boolean) {
            pedirHuella(
                actividad = this,
                alEntrar = { cuenta.huellaActiva = true; cuenta.huellaOfrecida = true; listo(true) },
                alFallar = { listo(cuenta.huellaActiva) },
                alInvalidarse = { if (reintento) listo(false) else pedir(reintento = true) },
                titulo = if (com.empenos.app.seguridad.sirvePatron()) "Activar huella o patrón" else "Activar la huella",
                alCancelar = { listo(cuenta.huellaActiva) },
            )
        }
        pedir(reintento = false)
    }

    /** Pantalla de crear usuario o de entrar, encima de la app mientras esté bloqueada. */
    @Composable
    private fun Acceso(estado: EstadoAcceso) {
        // Se vuelve a leer cada vez que se bloquea: un giro a mitad de "Creando…" no deja la pantalla de crear.
        var existe by remember(estado.abierta) { mutableStateOf(cuenta.existe()) }
        var mensaje by remember { mutableStateOf<String?>(null) }
        var ofrecerHuella by remember { mutableStateOf(false) }
        var ofrecerSegundoPlano by remember { mutableStateOf(false) }
        val pedirSegundoPlano = rememberPedirSegundoPlano()

        // Después de entrar (y de la huella, si se ofreció): que el teléfono no cierre la app. Una sola vez.
        fun revisarSegundoPlano() {
            if (debeOfrecerSegundoPlano(cuenta.segundoPlanoOfrecido, sinRestriccionBateria(this@MainActivity))) {
                ofrecerSegundoPlano = true
            }
        }
        // También se vuelve a leer al bloquear: la huella se puede prender o apagar en Más.
        var huellaActiva by remember(estado.abierta) { mutableStateOf(cuenta.huellaActiva) }

        fun conHuella() = pedirHuella(
            actividad = this,
            alEntrar = { mensaje = null; estado.entro(); revisarSegundoPlano() },
            alFallar = { mensaje = it },
            alInvalidarse = {
                cuenta.olvidarHuella()
                huellaActiva = false
                mensaje = "Tus huellas cambiaron. Entra con tu contraseña"
            },
        )

        // Vincular Google se ofrece una vez, antes de abrir la app. Va en EstadoAcceso (no en el disco):
        // si Android cierra la app, no se puede volver directo a esta pantalla y saltarse la contraseña.
        var revisando by remember { mutableStateOf(false) }
        var aviso by remember { mutableStateOf<Pair<String, String>?>(null) }
        val alcance = rememberCoroutineScope()

        fun abrir() {
            estado.entro()
            if (!cuenta.huellaOfrecida && puedeUsarHuella(this)) ofrecerHuella = true else revisarSegundoPlano()
        }

        fun entroConClave() {
            if (cuenta.googleId() == null && !cuenta.vinculoOfrecido) estado.pedirVinculo() else abrir()
        }

        fun vincular() {
            if (revisando) return
            revisando = true
            mensaje = null
            alcance.launch {
                when (val token = pedirTokenGoogle(this@MainActivity, BuildConfig.GOOGLE_WEB_CLIENT_ID)) {
                    TokenGoogle.Cancelado -> Unit
                    is TokenGoogle.Fallo -> mensaje = token.motivo
                    is TokenGoogle.Listo -> when (val r = recuperacion.vincular(token.idToken, token.nonce)) {
                        is ResultadoVincular.Vinculada -> {
                            cuenta.vinculoOfrecido = true
                            // Si mientras tanto se bloqueó (más de 5 minutos afuera), no se abre sin contraseña.
                            if (estado.pidiendoVinculo) abrir()
                        }
                        ResultadoVincular.SinInternet -> mensaje = "Necesitas internet para vincular la cuenta de Google"
                        is ResultadoVincular.Error -> mensaje = r.motivo
                    }
                }
                revisando = false
            }
        }

        fun olvide() {
            if (revisando) return
            if (cuenta.googleId() == null) {
                aviso = "No se puede recuperar" to
                    "No vinculaste una cuenta de Google, así que no hay forma de recuperar la contraseña sin borrar los datos de la app."
                return
            }
            revisando = true
            mensaje = null
            alcance.launch {
                when (val token = pedirTokenGoogle(this@MainActivity, BuildConfig.GOOGLE_WEB_CLIENT_ID)) {
                    TokenGoogle.Cancelado -> Unit
                    is TokenGoogle.Fallo -> mensaje = token.motivo
                    is TokenGoogle.Listo -> when (val r = recuperacion.recuperar(token.idToken, token.nonce)) {
                        // Si mientras tanto entró con huella o contraseña, ya no hace falta.
                        ResultadoRecuperar.Permitida -> if (!estado.abierta) estado.permitirNuevaClave()
                        is ResultadoRecuperar.OtraCuenta -> mensaje = "Esta cuenta de Google no es la vinculada (${r.vinculada})"
                        ResultadoRecuperar.SinVincular -> mensaje = "No hay una cuenta de Google vinculada"
                        ResultadoRecuperar.SinInternet -> mensaje = "Necesitas internet para recuperar la contraseña"
                        is ResultadoRecuperar.Error -> mensaje = r.motivo
                    }
                }
                revisando = false
            }
        }

        if (ofrecerHuella && estado.abierta) {
            OfrecerHuellaDialogo(
                alActivar = {
                    ofrecerHuella = false
                    // Solo queda como ofrecida si se activó; si falla o se cancela, se ofrece la próxima vez.
                    pedirHuella(
                        actividad = this,
                        alEntrar = {
                            cuenta.huellaActiva = true; cuenta.huellaOfrecida = true; huellaActiva = true
                            revisarSegundoPlano()
                        },
                        alFallar = { revisarSegundoPlano() },
                        alInvalidarse = { revisarSegundoPlano() },
                        alCancelar = { revisarSegundoPlano() },
                    )
                },
                alNoAhora = { cuenta.huellaOfrecida = true; ofrecerHuella = false; revisarSegundoPlano() },
            )
        }
        if (ofrecerSegundoPlano && estado.abierta) {
            OfrecerSegundoPlanoDialogo(
                alPermitir = {
                    cuenta.segundoPlanoOfrecido = true
                    ofrecerSegundoPlano = false
                    pedirSegundoPlano()
                },
                alNoAhora = { cuenta.segundoPlanoOfrecido = true; ofrecerSegundoPlano = false },
            )
        }
        if (estado.abierta) return

        // Con la pantalla de acceso a la vista, atrás cierra la app en vez de moverse entre pestañas.
        BackHandler { finish() }
        aviso?.let { (titulo, texto) -> AvisoDialogo(titulo, texto) { aviso = null } }
        if (estado.nuevaClavePermitida) {
            NuevaClaveScreen(
                alGuardar = { clave, repetir ->
                    cuenta.cambiarClave(clave, repetir).also {
                        if (it == ResultadoCrear.Lista) runOnUiThread { mensaje = null; abrir() }
                    }
                },
                alCancelar = { estado.bloquear() },
            )
            return
        }
        if (estado.pidiendoVinculo) {
            VincularGoogleScreen(
                cargando = revisando,
                mensaje = mensaje,
                alVincular = ::vincular,
                alSaltar = {
                    cuenta.vinculoOfrecido = true
                    mensaje = null
                    abrir()
                },
            )
            return
        }
        if (!existe) {
            CrearUsuarioScreen(
                alCrear = { usuario, clave, repetir ->
                    cuenta.crear(usuario, clave, repetir).also {
                        if (it == ResultadoCrear.Lista) runOnUiThread { existe = true; entroConClave() }
                    }
                },
            )
            return
        }
        val huellaDisponible = huellaActiva && puedeUsarHuella(this)
        // Al aparecer la pantalla de entrar, la huella se pide sola una vez.
        LaunchedEffect(Unit) { if (huellaDisponible) conHuella() }
        EntrarScreen(
            usuarioGuardado = cuenta.usuario().orEmpty(),
            alEntrar = { usuario, clave ->
                cuenta.entrar(usuario, clave).also {
                    if (it == ResultadoEntrada.Adentro) runOnUiThread { mensaje = null; entroConClave() }
                }
            },
            huellaDisponible = huellaDisponible,
            alPedirHuella = ::conHuella,
            mensaje = mensaje,
            alOlvidar = ::olvide,
            revisando = revisando,
        )
    }
}

private enum class Pantalla(val texto: String, val textoPrestamos: String) {
    REGISTRO("Nuevo empeño", "Nuevo préstamo"), LISTA("Empeños", "Préstamos"), MAS("Más", "Más"),
}

/** Las dos partes de la app, que se eligen en el menú ☰. */
private enum class Seccion(val texto: String) { EMPENOS("Empeños"), PRESTAMOS("Préstamos de dinero") }

@Composable
private fun Aplicacion(
    registro: RegistroViewModel,
    lista: ListaViewModel,
    detalle: DetalleViewModel,
    prestamos: PrestamosViewModel,
    ajustes: AjustesCobro,
    alBloquear: () -> Unit,
    correoGoogle: () -> String?,
    alVincular: suspend () -> String?,
    alVerificarClave: (CharArray) -> ResultadoEntrada,
    confirmarConHuella: (titulo: String, alOk: () -> Unit, alUsarClave: () -> Unit) -> Unit,
    actualizador: Actualizador,
    alActualizar: (VersionServidor) -> Unit,
    filtroAviso: Alerta?,
    alUsarFiltroAviso: () -> Unit,
    avisoPrestamos: Boolean,
    alUsarAvisoPrestamos: () -> Unit,
    huellaActiva: () -> Boolean,
    hayHuella: () -> Boolean,
    alCambiarHuella: (prender: Boolean, listo: (Boolean) -> Unit) -> Unit,
    copia: AccionesCopia,
) {
    var pantalla by rememberSaveable { mutableStateOf(Pantalla.REGISTRO) }
    var seccion by rememberSaveable { mutableStateOf(Seccion.EMPENOS) }
    // Préstamo abierto en su detalle; null si no hay ninguno.
    var viendoPrestamo by rememberSaveable { mutableStateOf<Long?>(null) }
    val menu = rememberDrawerState(DrawerValue.Closed)
    val avisos = remember { SnackbarHostState() }
    val alcance = rememberCoroutineScope()
    // Cada pestaña guarda lo que tenía (formulario a medias, búsqueda, filtros) al cambiar de una a otra.
    val estados = rememberSaveableStateHolder()

    // Pestañas visitadas, para que atrás vuelva a la anterior. Se guarda como texto para sobrevivir a giros.
    var historialTexto by rememberSaveable { mutableStateOf("") }
    val historial = historialTexto.split(",").filter { it.isNotEmpty() }.map { Pantalla.valueOf(it) }
    // Empeño que se está corrigiendo (se abre desde la lista); null si no se corrige ninguno.
    var editando by rememberSaveable { mutableStateOf<Long?>(null) }
    // Empeño abierto en el detalle (se abre al tocarlo en la lista); null si no hay ninguno.
    var viendo by rememberSaveable { mutableStateOf<Long?>(null) }
    var versionLista by remember { mutableIntStateOf(0) }
    var verAjustes by remember { mutableStateOf(false) }
    fun cerrarEdicion() {
        editando?.let { estados.removeState("EDITAR-$it") }
        editando = null
        versionLista++
    }
    fun cambiar(nueva: Pantalla) {
        cerrarEdicion()
        viendo = null
        viendoPrestamo = null
        historialTexto = irA(historial, pantalla, nueva).joinToString(",") { it.name }
        pantalla = nueva
    }
    fun cambiarSeccion(nueva: Seccion) {
        alcance.launch { menu.close() }
        if (nueva == seccion) return
        cerrarEdicion()
        viendo = null
        viendoPrestamo = null
        historialTexto = ""
        seccion = nueva
        pantalla = if (nueva == Seccion.PRESTAMOS) Pantalla.LISTA else Pantalla.REGISTRO
    }
    // Si el aviso era solo de préstamos, se abre la lista de préstamos.
    LaunchedEffect(avisoPrestamos) {
        if (avisoPrestamos) {
            if (seccion != Seccion.PRESTAMOS) cambiarSeccion(Seccion.PRESTAMOS)
            if (pantalla != Pantalla.LISTA) cambiar(Pantalla.LISTA)
            alUsarAvisoPrestamos()
        }
    }
    // Al tocar la notificación de vencimientos se abre la lista de empeños con ese filtro.
    LaunchedEffect(filtroAviso) {
        if (filtroAviso != null) {
            if (seccion != Seccion.EMPENOS) cambiarSeccion(Seccion.EMPENOS)
            if (pantalla != Pantalla.LISTA) cambiar(Pantalla.LISTA)
        }
    }
    BackHandler(enabled = historial.isNotEmpty()) {
        volver(historial)?.let {
            historialTexto = it.historial.joinToString(",") { p -> p.name }
            pantalla = it.pantalla
        }
    }
    // Sin pestaña a la cual volver, el primer atrás avisa y el segundo cierra: así no se pierde lo escrito por error.
    var salirPendiente by remember { mutableStateOf(false) }
    BackHandler(enabled = historial.isEmpty() && !salirPendiente) {
        salirPendiente = true
        alcance.launch {
            avisos.currentSnackbarData?.dismiss()
            avisos.showSnackbar("Toca atrás otra vez para salir", duration = SnackbarDuration.Short)
            salirPendiente = false
        }
    }

    // En Préstamos, atrás vuelve a Empeños antes de ofrecer salir.
    BackHandler(enabled = historial.isEmpty() && seccion == Seccion.PRESTAMOS) { cambiarSeccion(Seccion.EMPENOS) }

    // Va después de los otros: mientras se corrige, atrás vuelve a la lista sin guardar.
    BackHandler(enabled = editando == null && viendo != null) { viendo = null }
    BackHandler(enabled = editando != null) { cerrarEdicion() }
    BackHandler(enabled = viendoPrestamo != null) { viendoPrestamo = null; versionLista++ }
    BackHandler(enabled = menu.isOpen) { alcance.launch { menu.close() } }

    fun avisar(texto: String) {
        alcance.launch {
            avisos.currentSnackbarData?.dismiss()
            avisos.showSnackbar(texto, duration = SnackbarDuration.Long)
        }
    }
    if (verAjustes) {
        AjustesDialogo(ajustes) { guardado ->
            verAjustes = false
            if (guardado) avisar("Ajustes guardados: ${ajustes.tasa} % mensual, ${ajustes.diasEspera} días de espera")
        }
    }

    // Vincular o cambiar la cuenta de Google pide la contraseña: si alguien toma la app abierta,
    // no puede poner su propia cuenta para "recuperar" la contraseña después.
    var confirmarVinculo by rememberSaveable { mutableStateOf(false) }
    // Sube al terminar de vincular, para que la pestaña Más muestre el correo nuevo.
    var cuentaCambiada by remember { mutableIntStateOf(0) }
    if (confirmarVinculo) {
        ConfirmarClaveDialogo(
            titulo = if (correoGoogle() == null) "Vincular cuenta de Google" else "Cambiar cuenta de Google",
            alVerificar = alVerificarClave,
            alConfirmar = {
                confirmarVinculo = false
                alcance.launch {
                    val mensaje = alVincular()
                    cuentaCambiada++
                    mensaje?.let {
                        avisos.currentSnackbarData?.dismiss()
                        avisos.showSnackbar(it, duration = SnackbarDuration.Long)
                    }
                }
            },
            alCancelar = { confirmarVinculo = false },
        )
    }
    // En un teléfono sin datos, apenas hay Google vinculado, se ofrece recuperar la copia del servidor.
    OfertaRecuperar(copia, cuentaCambiada)

    ModalNavigationDrawer(
        drawerState = menu,
        drawerContent = { MenuLateral(seccion, ::cambiarSeccion) },
    ) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Marca.GrisClaro,
        topBar = {
            BarraSuperior(alAbrirMenu = { alcance.launch { menu.open() } }, alBloquear = alBloquear)
        },
        bottomBar = { MenuInferior(pantalla, seccion == Seccion.PRESTAMOS) { cambiar(it) } },
        snackbarHost = {
            SnackbarHost(avisos) { datos ->
                Snackbar(
                    snackbarData = datos,
                    containerColor = Marca.GrisOscuro,
                    contentColor = Color.White,
                    actionColor = Color.White,
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(5.dp),
                )
            }
        },
    ) { margenes ->
        // consumeWindowInsets + imePadding: con el teclado abierto solo se suma lo que
        // el teclado tapa por encima del menú inferior, no su alto completo.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(margenes)
                .consumeWindowInsets(margenes)
                .imePadding(),
        ) {
            val enEdicion = editando
            if (enEdicion != null) {
                estados.SaveableStateProvider("EDITAR-$enEdicion") {
                    RegistroScreen(
                        viewModel = registro,
                        editando = enEdicion,
                        alVerificarClave = alVerificarClave,
                        confirmarConHuella = confirmarConHuella,
                        alGuardar = { id ->
                            cerrarEdicion()
                            alcance.launch {
                                avisos.currentSnackbarData?.dismiss()
                                avisos.showSnackbar("Cambios guardados · tiquete $id", duration = SnackbarDuration.Short)
                            }
                        },
                        alEliminar = { id ->
                            cerrarEdicion()
                            viendo = null
                            alcance.launch {
                                avisos.currentSnackbarData?.dismiss()
                                val respuesta = avisos.showSnackbar(
                                    message = "Empeño eliminado · tiquete $id",
                                    actionLabel = "Deshacer",
                                    duration = SnackbarDuration.Long,
                                )
                                if (respuesta == SnackbarResult.ActionPerformed) {
                                    registro.deshacerEliminar(id)
                                    versionLista++
                                }
                            }
                        },
                        alCancelar = ::cerrarEdicion,
                    )
                }
            } else if (seccion == Seccion.PRESTAMOS && viendoPrestamo != null) {
                DetallePrestamoScreen(
                    viewModel = prestamos,
                    prestamoId = viendoPrestamo!!,
                    alVolver = { viendoPrestamo = null; versionLista++ },
                    alTerminar = { mensaje -> viendoPrestamo = null; versionLista++; avisar(mensaje) },
                    alAvisar = ::avisar,
                    alAnular = { id ->
                        viendoPrestamo = null
                        versionLista++
                        alcance.launch {
                            avisos.currentSnackbarData?.dismiss()
                            val respuesta = avisos.showSnackbar(
                                message = "Préstamo anulado",
                                actionLabel = "Deshacer",
                                duration = SnackbarDuration.Long,
                            )
                            if (respuesta == SnackbarResult.ActionPerformed) {
                                prestamos.deshacerAnular(id)
                                versionLista++
                            }
                        }
                    },
                )
            } else if (seccion == Seccion.PRESTAMOS && pantalla != Pantalla.MAS) estados.SaveableStateProvider("PRESTAMOS-${pantalla.name}") {
                if (pantalla == Pantalla.REGISTRO) {
                    NuevoPrestamoScreen(
                        viewModel = prestamos,
                        tasaInicial = ajustes.tasa,
                        alGuardar = { id, lado ->
                            versionLista++
                            alcance.launch {
                                val respuesta = avisos.showSnackbar(
                                    message = "Préstamo guardado en ${textosLado(lado).titulo}",
                                    actionLabel = "Ver",
                                    withDismissAction = false,
                                )
                                if (respuesta == SnackbarResult.ActionPerformed) {
                                    cambiar(Pantalla.LISTA)
                                    viendoPrestamo = id
                                }
                            }
                        },
                        alAvisar = ::avisar,
                    )
                } else {
                    PrestamosScreen(
                        viewModel = prestamos,
                        alAbrir = { id -> viendoPrestamo = id },
                        alNuevo = { cambiar(Pantalla.REGISTRO) },
                        version = versionLista,
                    )
                }
            } else if (viendo != null) {
                DetalleScreen(
                    viewModel = detalle,
                    empenoId = viendo!!,
                    alVolver = { viendo = null; versionLista++ },
                    alCorregir = { id -> editando = id },
                    alTerminar = { mensaje -> viendo = null; versionLista++; avisar(mensaje) },
                    alAvisar = ::avisar,
                    version = versionLista,
                )
            } else estados.SaveableStateProvider(pantalla.name) {
            when (pantalla) {
                Pantalla.REGISTRO -> RegistroScreen(
                    viewModel = registro,
                    alGuardar = { id ->
                        alcance.launch {
                            val respuesta = avisos.showSnackbar(
                                message = "Empeño guardado · tiquete $id",
                                actionLabel = "Ver lista",
                                withDismissAction = false,
                            )
                            if (respuesta == SnackbarResult.ActionPerformed) cambiar(Pantalla.LISTA)
                        }
                    },
                )
                Pantalla.LISTA -> ListaScreen(
                    viewModel = lista,
                    alIrARegistro = { cambiar(Pantalla.REGISTRO) },
                    alEditar = { id -> viendo = id },
                    version = versionLista,
                    filtroPedido = filtroAviso,
                    alUsarFiltro = alUsarFiltroAviso,
                )
                Pantalla.MAS -> {
                    val correo = remember(cuentaCambiada) { correoGoogle() }
                    MasScreen(
                    buscarModelo = { registro.modeloPorImei(it) },
                    resumenCobro = "${ajustes.tasa} % mensual · ${ajustes.diasEspera} días de espera",
                    correoGoogle = correo?.let(::ocultarCorreo),
                    alAjustesCobro = { verAjustes = true },
                    marcasUsadas = { registro.marcasUsadas(it) },
                    alCuentaGoogle = { confirmarVinculo = true },
                    actualizador = actualizador,
                    alActualizar = alActualizar,
                    huellaActiva = huellaActiva,
                    hayHuella = hayHuella,
                    alCambiarHuella = alCambiarHuella,
                    copia = copia,
                )
                }
            }
            }
        }
    }
    }
}

/** El menú ☰: elige entre empeños y préstamos de dinero. */
@Composable
private fun MenuLateral(actual: Seccion, alElegir: (Seccion) -> Unit) {
    ModalDrawerSheet(
        drawerContainerColor = Marca.Blanco,
        drawerShape = androidx.compose.foundation.shape.RoundedCornerShape(topEnd = 5.dp, bottomEnd = 5.dp),
    ) {
        Box(
            Modifier.fillMaxWidth().background(Marca.Azul).windowInsetsPadding(WindowInsets.statusBars).padding(16.dp),
        ) { LogoBlanco() }
        Spacer(Modifier.height(8.dp))
        Seccion.entries.forEach { s ->
            NavigationDrawerItem(
                label = { Text(s.texto) },
                selected = s == actual,
                onClick = { alElegir(s) },
                icon = { Icon(if (s == Seccion.EMPENOS) Iconos.Lista else Iconos.Plata, contentDescription = null) },
                shape = androidx.compose.foundation.shape.RoundedCornerShape(5.dp),
                modifier = Modifier.padding(horizontal = 12.dp),
                colors = NavigationDrawerItemDefaults.colors(
                    selectedContainerColor = Marca.GrisClaro,
                    selectedTextColor = Marca.Azul,
                    selectedIconColor = Marca.Azul,
                    unselectedTextColor = Marca.GrisOscuro,
                    unselectedIconColor = Marca.Suave,
                ),
            )
        }
    }
}

/** Franja azul profundo detrás de la barra de estado y barra azul con el logo blanco. */
@Composable
private fun BarraSuperior(alAbrirMenu: () -> Unit, alBloquear: () -> Unit) {
    Column {
        Box(
            Modifier
                .fillMaxWidth()
                .windowInsetsTopHeight(WindowInsets.statusBars)
                .background(Marca.AzulProfundo),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .background(Marca.Azul)
                .padding(start = 4.dp, end = 4.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = alAbrirMenu) {
                    Icon(Iconos.Menu, contentDescription = "Abrir el menú", tint = Color.White)
                }
                LogoBlanco()
                Spacer(Modifier.weight(1f))
                IconButton(onClick = alBloquear) {
                    Icon(Iconos.Candado, contentDescription = "Bloquear la app", tint = Color.White)
                }
            }
        }
    }
}

/** Menú inferior de tres destinos; el activo en azul, sin fondo de color. */
@Composable
private fun MenuInferior(actual: Pantalla, prestamos: Boolean, alElegir: (Pantalla) -> Unit) {
    Column {
        HorizontalDivider(color = Marca.Linea)
        NavigationBar(containerColor = Marca.Blanco, tonalElevation = 0.dp) {
            Pantalla.entries.forEach { destino ->
                NavigationBarItem(
                    selected = actual == destino,
                    onClick = { alElegir(destino) },
                    icon = {
                        Icon(
                            when (destino) {
                                Pantalla.REGISTRO -> Iconos.Mas
                                Pantalla.LISTA -> Iconos.Lista
                                Pantalla.MAS -> Iconos.Opciones
                            },
                            contentDescription = null,
                        )
                    },
                    label = { Text(if (prestamos) destino.textoPrestamos else destino.texto) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Marca.Azul,
                        selectedTextColor = Marca.Azul,
                        indicatorColor = Color.Transparent,
                        unselectedIconColor = Marca.Suave,
                        unselectedTextColor = Marca.Suave,
                    ),
                )
            }
        }
    }
}
