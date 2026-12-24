package com.empenos.app.ui.registro

import com.empenos.app.domain.ConsultaRunt
import com.empenos.app.domain.normalizarPlaca
import com.empenos.app.domain.esPlacaColombiana
import com.empenos.app.domain.problemaPlacaMoto
import androidx.compose.animation.Crossfade
import com.empenos.app.ui.tema.LogoDeMarca
import com.empenos.app.ui.tema.LogosConNombre
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.empenos.app.data.db.FotoEntidad
import com.empenos.app.fotos.MAXIMO_FOTOS
import com.empenos.app.ui.fotos.SeccionFotos
import com.empenos.app.ui.fotos.VisorFotos
import com.empenos.app.ui.fotos.almacenFotos
import com.empenos.app.ui.fotos.reducirFoto
import com.empenos.app.ui.fotos.rememberTomarFotos
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import com.empenos.app.domain.ModeloTac
import com.empenos.app.ui.HojaPreguntasTelefono
import com.empenos.app.ui.FichaTecnicaPlegable
import com.empenos.app.ui.fotos.imagenAJpeg
import com.empenos.app.domain.ClaveGuardada
import com.empenos.app.seguridad.ResultadoEntrada
import com.empenos.app.ui.acceso.ConfirmarClaveDialogo
import com.empenos.app.domain.avisoCambioImei
import com.empenos.app.domain.sugerirMarcas
import com.empenos.app.red.EstadoImei
import com.empenos.app.red.ResultadoFoto
import com.empenos.app.ui.fechaCorta
import com.empenos.app.ui.formatoPesos
import com.empenos.app.ui.nombreTipo
import com.empenos.app.ui.tema.BotonPrincipal
import com.empenos.app.ui.tema.Campo
import com.empenos.app.ui.CampoCelular
import com.empenos.app.ui.tema.Iconos
import com.empenos.app.ui.tema.Marca
import com.empenos.app.ui.tema.MilesConPuntos
import com.empenos.app.ui.tema.SelectorOpciones
import com.empenos.app.ui.tema.Tarjeta
import com.empenos.app.ui.tema.TituloSeccion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

private val TIPOS = listOf("CELULAR", "MOTO", "BICICLETA")
private val PLAZOS = listOf(15L, 30L, 60L, 90L)

@Composable
fun RegistroScreen(
    viewModel: RegistroViewModel,
    alGuardar: (Long) -> Unit,
    modifier: Modifier = Modifier,
    editando: Long? = null,
    alEliminar: (Long) -> Unit = {},
    alCancelar: () -> Unit = {},
    alVerificarClave: (CharArray) -> ResultadoEntrada = { ResultadoEntrada.Incorrecto },
    confirmarConHuella: (titulo: String, alOk: () -> Unit, alUsarClave: () -> Unit) -> Unit = { _, _, usar -> usar() },
) {
    val contexto = LocalContext.current
    val alcance = rememberCoroutineScope()
    val desplazamiento = rememberScrollState()
    val foco = LocalFocusManager.current

    var tipo by rememberSaveable { mutableStateOf(RegistroViewModel.TIPO_CELULAR) }
    var marca by rememberSaveable { mutableStateOf("") }
    var modelo by rememberSaveable { mutableStateOf("") }
    var imei by rememberSaveable { mutableStateOf("") }
    var imeiRepetido by rememberSaveable { mutableStateOf("") }
    var placa by rememberSaveable { mutableStateOf("") }
    var numeroMotor by rememberSaveable { mutableStateOf("") }
    var numeroChasis by rememberSaveable { mutableStateOf("") }
    // Lo que se vio en el RUNT, con la placa consultada: si la placa cambia, ya no vale.
    var consultaRunt by remember { mutableStateOf<Pair<String, ConsultaRunt>?>(null) }
    var verRunt by remember { mutableStateOf(false) }
    var metodoImei by rememberSaveable { mutableStateOf("MANUAL") }
    var avaluo by rememberSaveable { mutableStateOf("") }
    var nombre by rememberSaveable { mutableStateOf("") }
    var cedula by rememberSaveable { mutableStateOf("") }
    var telefono by rememberSaveable { mutableStateOf("") }
    var monto by rememberSaveable { mutableStateOf("") }
    var inicio by rememberSaveable { mutableStateOf(LocalDate.now()) }
    var vencimiento by rememberSaveable { mutableStateOf(LocalDate.now().plusDays(30)) }

    var intentado by rememberSaveable { mutableStateOf(false) }
    var guardando by remember { mutableStateOf(false) }
    var errorGeneral by remember { mutableStateOf<String?>(null) }
    var pedirConfirmacion by remember { mutableStateOf<EstadoImei?>(null) }
    var escaneando by remember { mutableStateOf(false) }

    // Modelo reconocido por el IMEI (base TAC de Osmocom) y si la marca y el modelo los puso eso.
    var porImei by remember { mutableStateOf<ModeloTac?>(null) }
    // Lo que se vio en IMEI Colombia, junto con el IMEI consultado: si el IMEI cambia, ya no vale.
    var consultaColombia by remember { mutableStateOf<Pair<String, EstadoImei>?>(null) }
    var verImeiColombia by remember { mutableStateOf(false) }
    var verImeiInfo by remember { mutableStateOf(false) }
    var verRevisar by remember { mutableStateOf(false) }
    var verPreguntas by remember { mutableStateOf(false) }
    // Ficha técnica traída de imei.info, con el IMEI del que salió: si el IMEI cambia, ya no vale.
    var fichaTecnica by remember { mutableStateOf<Pair<String, List<Pair<String, String>>>?>(null) }
    // Clave del teléfono. Con remember y no rememberSaveable: no se guarda fuera de la pantalla.
    var tipoClave by remember { mutableStateOf(SIN_CLAVE) }
    var puntosClave by remember { mutableStateOf(listOf<Int>()) }
    var pinClave by remember { mutableStateOf("") }
    var textoClave by remember { mutableStateOf("") }
    var claveProbada by remember { mutableStateOf(false) }
    var claveTocada by remember { mutableStateOf(false) }
    var claveGuardada by remember { mutableStateOf<String?>(null) }
    var pedirClaveApp by remember { mutableStateOf(false) }
    var claveVista by remember { mutableStateOf<ClaveGuardada?>(null) }
    fun mostrarClave() {
        val id = editando ?: return
        alcance.launch {
            when (val vista = viewModel.verClave(id)) {
                is VistaClave.Mostrar -> claveVista = vista.clave
                VistaClave.SinClave -> errorGeneral = "Este empeño no tiene clave guardada"
                VistaClave.NoSePuedeLeer -> errorGeneral = "La clave se guardó en otro teléfono y aquí no se puede leer"
            }
        }
    }
    var llenadoPorImei by rememberSaveable { mutableStateOf(false) }
    var tacLlenado by rememberSaveable { mutableStateOf<String?>(null) } // IMEI (8 dígitos) del que salieron marca y modelo

    // Marcas ya registradas de este tipo; se recargan al cambiar de tipo o después de guardar.
    var guardados by remember { mutableIntStateOf(0) }
    var usadas by remember { mutableStateOf(emptyList<String>()) }
    LaunchedEffect(tipo, guardados) { usadas = viewModel.marcasUsadas(tipo) }

    // Cliente que ya vino: se busca al escribir la cédula.
    var conocido by remember { mutableStateOf<ClienteConocido?>(null) }
    var llenadoCon by rememberSaveable { mutableStateOf<String?>(null) } // cédula con la que se llenaron los datos
    LaunchedEffect(cedula) {
        if (llenadoCon != null && cedula != llenadoCon) {
            // Cambió la cédula: se quitan los datos que se habían llenado solos.
            nombre = ""; telefono = ""; llenadoCon = null
        }
        conocido = null
        if (cedula.length < 5) return@LaunchedEffect
        delay(350) // espera a que termine de escribir
        val encontrado = viewModel.buscarCliente(cedula) ?: return@LaunchedEffect
        conocido = encontrado
        if (nombre.isBlank() && telefono.isBlank()) {
            nombre = encontrado.nombre
            telefono = encontrado.telefono
            llenadoCon = cedula
        }
    }
    var eligiendoFecha by remember { mutableStateOf<String?>(null) } // "inicio" o "vence"

    // Fotos del artículo: las guardadas (al corregir) ya no se quitan; las pendientes se guardan con el empeño.
    val almacen = remember { almacenFotos(contexto) }
    var fotosPendientes by rememberSaveable { mutableStateOf(listOf<String>()) }
    var fotosGuardadas by remember { mutableStateOf(listOf<FotoEntidad>()) }
    var verFoto by remember { mutableStateOf<Int?>(null) }
    var preguntarSinFotos by remember { mutableStateOf(false) }
    LaunchedEffect(editando) { fotosGuardadas = editando?.let { viewModel.fotos(it) }.orEmpty() }
    // Al corregir se ve la ficha que ya tenía; una nueva de imei.info la reemplaza.
    var fichaGuardada by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var imagenGuardada by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(editando) {
        fichaGuardada = editando?.let { viewModel.fichaTecnica(it) }.orEmpty()
        imagenGuardada = editando?.let { viewModel.imagenReferencia(it) }
    }
    // Imagen del modelo traída de imei.info (ya en la carpeta de fotos), con el IMEI del que salió.
    var imagenModelo by remember { mutableStateOf<Pair<String, String>?>(null) }
    val tomarFotos = rememberTomarFotos(
        faltan = MAXIMO_FOTOS - fotosGuardadas.size - fotosPendientes.size,
        alAgregar = { fotosPendientes = fotosPendientes + it },
        alError = { errorGeneral = it },
    )

    // Al corregir un empeño, el formulario se llena una sola vez con lo guardado.
    var listo by rememberSaveable { mutableStateOf(editando == null) }
    var confirmarEliminar by remember { mutableStateOf(false) }
    LaunchedEffect(editando) {
        if (editando == null || listo) return@LaunchedEffect
        val guardado = viewModel.cargar(editando)
        if (guardado == null) {
            alCancelar()
            return@LaunchedEffect
        }
        tipo = guardado.tipo; marca = guardado.marca; modelo = guardado.modelo
        imei = guardado.imei; imeiRepetido = guardado.imei; metodoImei = guardado.metodoImei
        avaluo = guardado.valorAvaluo.toString()
        cedula = guardado.cedula; nombre = guardado.nombreCliente; telefono = guardado.telefono
        placa = guardado.placa; numeroMotor = guardado.numeroMotor; numeroChasis = guardado.numeroChasis
        viewModel.datosMoto(editando)?.consultaRunt?.let { consultaRunt = guardado.placa to it }
        monto = guardado.monto.toString()
        inicio = guardado.fechaInicio; vencimiento = guardado.fechaVencimiento
        claveGuardada = viewModel.tipoDeClave(editando)
        listo = true
    }
    if (!listo) return

    val esCelular = tipo == RegistroViewModel.TIPO_CELULAR
    val esMoto = tipo == RegistroViewModel.TIPO_MOTO

    // Con los primeros 8 dígitos del IMEI se busca el modelo. Solo llena si los campos están vacíos
    // o si los había llenado el IMEI anterior; lo que escribió la persona no se toca.
    val tac = imei.take(8)
    LaunchedEffect(tac, esCelular) {
        val encontrado = if (esCelular && tac.length == 8) viewModel.modeloPorImei(tac) else null
        porImei = encontrado
        llenarPorTac(encontrado, marca, modelo, llenadoPorImei, tacLlenado, tac)?.let {
            marca = it.marca; modelo = it.modelo; llenadoPorImei = it.porImei; tacLlenado = it.tac
        }
    }
    val escaneado = metodoImei == "ESCANEADO"

    // Errores por campo: solo se muestran después del primer intento de guardar.
    fun obligatorio(valor: String) = if (intentado && valor.isBlank()) "Obligatorio" else null
    val errorMarca = obligatorio(marca)
    val errorImei = when {
        !esCelular || !intentado -> null
        imei.isBlank() -> "Obligatorio"
        imei.length != 15 -> "Debe tener 15 dígitos"
        else -> null
    }
    val errorRepetido = when {
        !esCelular || escaneado -> null
        imeiRepetido.length == 15 && imeiRepetido != imei -> "No coincide con el IMEI"
        intentado && imeiRepetido != imei -> "No coincide con el IMEI"
        else -> null
    }
    val errorAvaluo = obligatorio(avaluo)
    val errorNombre = obligatorio(nombre)
    val errorMonto = obligatorio(monto)
    val errorFechas = if (!vencimiento.isAfter(inicio)) "Debe ser posterior al inicio" else null
    val problemaClave = if (esCelular) claveDelFormulario(tipoClave, puntosClave, pinClave, textoClave)?.problema() else null
    // Una sola lista decide si se puede guardar y qué se le dice a la persona que falta.
    val pendientes = camposPendientes(
        FormularioRegistro(
            esCelular = esCelular, esMoto = esMoto, marca = marca, problemaPlaca = problemaPlacaMoto(placa),
            imei = imei, imeiRepetido = imeiRepetido, escaneado = escaneado, problemaClave = problemaClave,
            avaluo = avaluo, nombre = nombre, monto = monto, fechasBien = vencimiento.isAfter(inicio),
        )
    )
    val hayErrores = pendientes.isNotEmpty()
    // Para llevar la pantalla hasta el primer campo que falta.
    val irA = remember { CampoRegistro.entries.associateWith { BringIntoViewRequester() } }

    val permisoCamara = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { concedido ->
        escaneando = concedido
        if (!concedido) errorGeneral = "Sin permiso de cámara no se puede escanear. Escribe el IMEI a mano."
    }

    // Foto del artículo: el servidor le pregunta a la IA la marca y el modelo.
    var leyendoFoto by remember { mutableStateOf(false) }
    var avisoFoto by remember { mutableStateOf<AvisoFoto?>(null) }
    val archivoFoto = remember { File(contexto.cacheDir, "fotos").apply { mkdirs() }.resolve("articulo.jpg") }
    val uriFoto = remember { FileProvider.getUriForFile(contexto, "${contexto.packageName}.fotos", archivoFoto) }
    val tomarFoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { tomada ->
        if (!tomada) return@rememberLauncherForActivityResult
        leyendoFoto = true
        avisoFoto = null
        alcance.launch {
            // La misma foto queda guardada como foto del artículo (si todavía cabe).
            val cabe = fotosGuardadas.size + fotosPendientes.size < MAXIMO_FOTOS
            val (guardada, jpeg) = withContext(Dispatchers.IO) {
                val grande = if (cabe) reducirFoto(contexto, uriFoto)?.let(almacen::guardarJpeg) else null
                grande to fotoReducida(contexto, uriFoto).also { archivoFoto.delete() }
            }
            guardada?.let { fotosPendientes = fotosPendientes + it }
            val resultado = if (jpeg == null) ResultadoFoto.NoLeido("No se pudo abrir la foto") else viewModel.leerFoto(jpeg, tipo)
            avisoFoto = when {
                resultado is ResultadoFoto.NoLeido ->
                    AvisoFoto("No se pudo leer la foto (${resultado.motivo.lowercase()}). Escribe la marca y el modelo.", true)
                resultado is ResultadoFoto.Leido && resultado.marca.isBlank() && resultado.modelo.isBlank() ->
                    AvisoFoto("No se reconoció la marca en la foto. Prueba otra más cerca o escríbela.", true)
                else -> {
                    resultado as ResultadoFoto.Leido
                    llenadoPorImei = false
                    if (resultado.marca.isNotBlank()) marca = resultado.marca
                    if (resultado.modelo.isNotBlank()) modelo = resultado.modelo
                    AvisoFoto("Leído de la foto. Revisa que esté bien antes de guardar.", false)
                }
            }
            leyendoFoto = false
        }
    }
    val permisoFoto = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { concedido ->
        if (concedido) tomarFoto.launch(uriFoto)
        else avisoFoto = AvisoFoto("Sin permiso de cámara no se puede tomar la foto.", true)
    }

    fun limpiar() {
        fichaTecnica = null; imagenModelo = null
        fotosPendientes.forEach(almacen::borrar)
        fotosPendientes = emptyList(); fotosGuardadas = emptyList()
        avisoFoto = null; llenadoPorImei = false; tacLlenado = null
        marca = ""; modelo = ""; imei = ""; imeiRepetido = ""; metodoImei = "MANUAL"; avaluo = ""
        consultaColombia = null
        placa = ""; numeroMotor = ""; numeroChasis = ""; consultaRunt = null
        tipoClave = SIN_CLAVE; puntosClave = emptyList(); pinClave = ""; textoClave = ""
        claveProbada = false; claveTocada = false
        nombre = ""; cedula = ""; telefono = ""; monto = ""
        inicio = LocalDate.now(); vencimiento = LocalDate.now().plusDays(30)
        intentado = false; errorGeneral = null
    }

    fun intentarGuardar(confirmado: Boolean, sinFotosAceptado: Boolean = false) {
        // Dos toques seguidos no guardan dos veces.
        if (guardando) return
        intentado = true
        errorGeneral = null
        if (pendientes.isNotEmpty()) {
            // Lleva la pantalla hasta el primer campo que falta, que ya queda marcado en rojo.
            alcance.launch { irA.getValue(pendientes.first()).bringIntoView() }
            return
        }
        if (fotosGuardadas.isEmpty() && fotosPendientes.isEmpty() && !sinFotosAceptado) {
            preguntarSinFotos = true
            return
        }
        val datos = DatosRegistro(
            tipo = tipo,
            marca = marca.trim(),
            modelo = modelo.trim(),
            imei = if (esCelular) imei else "",
            metodoImei = metodoImei,
            valorAvaluo = avaluo.toLongOrNull() ?: 0,
            nombreCliente = nombre.trim(),
            cedula = cedula,
            telefono = telefono,
            monto = monto.toLongOrNull() ?: 0,
            fechaInicio = inicio,
            fechaVencimiento = vencimiento,
            consultaColombia = consultaColombia?.takeIf { it.first == imei }?.second,
            claveNueva = if (!claveTocada && editando != null) null else
                claveDelFormulario(tipoClave, puntosClave, pinClave, textoClave)
                    ?.let { ClaveNueva(ClaveGuardada(it, claveProbada)) }
                    ?: if (editando != null) ClaveNueva(null) else null,
            fotosNuevas = fotosPendientes,
            fichaTecnica = fichaTecnica?.takeIf { it.first == imei }?.second,
            imagenReferencia = imagenModelo?.takeIf { it.first == imei }?.second,
            placa = if (esMoto) placa else "",
            numeroMotor = if (esMoto) numeroMotor else "",
            numeroChasis = if (esMoto) numeroChasis else "",
            consultaRunt = consultaRunt?.takeIf { esMoto && it.first == normalizarPlaca(placa) }?.second,
        )
        guardando = true
        alcance.launch {
            when (val resultado = viewModel.guardar(datos, confirmado, editando)) {
                is ResultadoGuardado.Guardado -> if (editando != null) {
                    fotosPendientes = emptyList()
                    foco.clearFocus()
                    alGuardar(resultado.empenoId)
                } else {
                    foco.clearFocus()
                    fotosPendientes = emptyList() // ya son del empeño: limpiar() no debe borrarlas
                    limpiar()
                    guardados++
                    desplazamiento.animateScrollTo(0)
                    alGuardar(resultado.empenoId)
                }
                is ResultadoGuardado.Error -> errorGeneral = resultado.motivo
                is ResultadoGuardado.RequiereConfirmacion -> pedirConfirmacion = resultado.estado
            }
            guardando = false
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(desplazamiento)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            if (editando == null) "Nuevo empeño" else "Corregir empeño · tiquete $editando",
            style = MaterialTheme.typography.titleLarge,
            color = Marca.GrisOscuro,
        )

        Tarjeta {
            TituloSeccion("Artículo")
            Spacer(Modifier.height(12.dp))
            SelectorOpciones(TIPOS, tipo, { nuevo ->
                // Marca y modelo son de un tipo de artículo: al cambiar de tipo se empiezan de cero.
                if (nuevo != tipo) {
                    tipo = nuevo
                    marca = ""
                    modelo = ""
                    llenadoPorImei = false
                }
            }, texto = ::nombreTipo)
            Spacer(Modifier.height(4.dp))
            BotonFoto(leyendoFoto, avisoFoto) {
                val tienePermiso = ContextCompat.checkSelfPermission(contexto, Manifest.permission.CAMERA) ==
                    PackageManager.PERMISSION_GRANTED
                if (tienePermiso) tomarFoto.launch(uriFoto) else permisoFoto.launch(Manifest.permission.CAMERA)
            }
            Spacer(Modifier.height(8.dp))
            Campo(
                marca, { marca = it; llenadoPorImei = false }, "Marca", error = errorMarca,
                modifier = Modifier.bringIntoViewRequester(irA.getValue(CampoRegistro.MARCA)),
                teclado = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                // El logo de la marca elegida queda a la derecha del campo, si lo tenemos.
                iconoFinal = if (LogosConNombre.tieneLogo(marca)) {
                    {
                        Crossfade(marca.trim(), label = "logo de la marca") { actual ->
                            LogoDeMarca(
                                actual,
                                modifier = Modifier.padding(end = 14.dp),
                                tamano = 22.dp,
                                maxProporcion = 4f,
                                descripcion = "Logo de $actual",
                            )
                        }
                    }
                } else null,
            )
            // Se puede escribir cualquier marca; estas son atajos para tocar.
            val sugerencias = sugerirMarcas(tipo, marca, usadas)
            if (sugerencias.isNotEmpty()) {
                SugerenciasMarca(sugerencias) { elegida ->
                    marca = elegida
                    foco.moveFocus(FocusDirection.Next)
                }
                Spacer(Modifier.height(4.dp))
            }
            Campo(
                modelo, { modelo = it; llenadoPorImei = false }, "Modelo (opcional)",
                teclado = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
            )
            if (esMoto) {
                Campo(
                    placa, { placa = normalizarPlaca(it).take(7) }, "Placa",
                    modifier = Modifier.bringIntoViewRequester(irA.getValue(CampoRegistro.PLACA)),
                    error = if (intentado) problemaPlacaMoto(placa) else null,
                    ayuda = if (problemaPlacaMoto(placa) == null && !esPlacaColombiana(placa)) {
                        "Placa de Venezuela: el RUNT no la tiene. Revisa bien los papeles."
                    } else {
                        "Como ABC12D"
                    },
                    teclado = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, imeAction = ImeAction.Next),
                )
                if (problemaPlacaMoto(placa) != null || esPlacaColombiana(placa)) {
                    BotonRunt(activo = problemaPlacaMoto(placa) == null) { verRunt = true }
                }
                consultaRunt?.takeIf { it.first == normalizarPlaca(placa) }?.let { (_, resultado) ->
                    ResultadoRunt(resultado, Modifier.padding(bottom = 8.dp).semantics { liveRegion = LiveRegionMode.Polite })
                }
                Campo(
                    numeroMotor, { numeroMotor = it.uppercase().take(25) }, "Número de motor (opcional)",
                    teclado = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, imeAction = ImeAction.Next),
                )
                Campo(
                    numeroChasis, { numeroChasis = it.uppercase().take(25) }, "Número de chasis (opcional)",
                    ayuda = "Compáralos con la tarjeta de propiedad y con el RUNT",
                    teclado = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, imeAction = ImeAction.Next),
                )
                if (verRunt) {
                    HojaRunt(
                        placa = placa,
                        documento = cedula,
                        alElegir = { resultado -> consultaRunt = normalizarPlaca(placa) to resultado; verRunt = false },
                        alCerrar = { verRunt = false },
                    )
                }
            }
            if (esCelular) {
                Campo(
                    valor = imei,
                    alCambiar = { nuevo ->
                        imei = nuevo.filter(Char::isDigit).take(15)
                        metodoImei = "MANUAL"
                    },
                    etiqueta = "IMEI",
                    modifier = Modifier.bringIntoViewRequester(irA.getValue(CampoRegistro.IMEI)),
                    error = errorImei,
                    ayuda = porImei?.let { "Es un ${"${it.marca} ${it.modelo}".trim()} · según la ${it.fuente}" }
                        ?: if (escaneado) "Leído con la cámara" else "${imei.length} de 15 dígitos · marca *#06# en el celular",
                    teclado = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                    iconoFinal = {
                        IconButton(onClick = {
                            val tienePermiso = ContextCompat.checkSelfPermission(contexto, Manifest.permission.CAMERA) ==
                                PackageManager.PERMISSION_GRANTED
                            if (tienePermiso) escaneando = true else permisoCamara.launch(Manifest.permission.CAMERA)
                        }) {
                            Icon(Iconos.Escanear, contentDescription = "Escanear IMEI con la cámara")
                        }
                    },
                )
                avisoCambioImei(marca, porImei)?.let { aviso ->
                    Text(
                        aviso,
                        color = Marca.AvisoTexto,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 4.dp, bottom = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                BotonRevisarTelefono(activo = imei.length == 15) { verRevisar = true }
                consultaColombia?.takeIf { it.first == imei }?.let { (_, estado) ->
                    val reportado = estado == EstadoImei.Robado
                    Text(
                        if (reportado) "Reportado en IMEI Colombia. No recibas este teléfono."
                        else "IMEI Colombia: no está reportado.",
                        color = if (reportado) Marca.ErrorTexto else Marca.ExitoTexto,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(bottom = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                val fichaVisible = fichaTecnica?.takeIf { it.first == imei }?.second ?: fichaGuardada
                if (fichaVisible.isNotEmpty()) {
                    val imagenVisible = imagenModelo?.takeIf { it.first == imei }?.second ?: imagenGuardada
                    FichaTecnicaPlegable(
                        fichaVisible,
                        imagen = imagenVisible?.let(almacen::archivo),
                        modifier = Modifier.padding(bottom = 8.dp),
                        nota = "Según imei.info, para este modelo. Se guarda con el empeño.",
                    )
                }
                if (verRevisar) {
                    HojaRevisarTelefono(
                        imei = imei,
                        marca = marca,
                        modelo = modelo,
                        alElegir = { herramienta ->
                            verRevisar = false
                            when (herramienta) {
                                Herramienta.COLOMBIA -> verImeiColombia = true
                                Herramienta.IMEI_INFO -> verImeiInfo = true
                                Herramienta.PREGUNTAR -> verPreguntas = true
                            }
                        },
                        alCerrar = { verRevisar = false },
                    )
                }
                if (verPreguntas) HojaPreguntasTelefono(marca, modelo, alCerrar = { verPreguntas = false })
                if (verImeiInfo) {
                    HojaImeiInfo(
                        imei = imei,
                        alUsar = { equipo, caracteristicas, imagenDatos ->
                            imagenDatos?.let(::imagenAJpeg)?.let { imagenModelo = imei to almacen.guardarJpeg(it) }
                            // Vienen de este IMEI: si se pone el IMEI de otro teléfono, se cambian.
                            marca = equipo.marca; modelo = equipo.modelo; llenadoPorImei = true; tacLlenado = imei.take(8)
                            if (caracteristicas.isNotEmpty()) fichaTecnica = imei to caracteristicas
                            verImeiInfo = false
                        },
                        alCerrar = { verImeiInfo = false },
                    )
                }
                if (verImeiColombia) {
                    HojaImeiColombia(
                        imei = imei,
                        alElegir = { estado -> consultaColombia = imei to estado; verImeiColombia = false },
                        alCerrar = { verImeiColombia = false },
                    )
                }
                if (!escaneado) {
                    Campo(
                        imeiRepetido, { imeiRepetido = it.filter(Char::isDigit).take(15) }, "Repetir IMEI",
                        modifier = Modifier.bringIntoViewRequester(irA.getValue(CampoRegistro.REPETIR_IMEI)),
                        error = errorRepetido,
                        ayuda = if (imeiRepetido.length == 15 && imeiRepetido == imei) "Coincide" else "Escríbelo otra vez para evitar errores",
                        teclado = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                    )
                }
                Box(Modifier.bringIntoViewRequester(irA.getValue(CampoRegistro.CLAVE))) { SeccionClave(
                    tipo = tipoClave,
                    alTipo = { tipoClave = it; claveTocada = true },
                    puntos = puntosClave,
                    alPuntos = { puntosClave = it; claveTocada = true },
                    pin = pinClave,
                    alPin = { pinClave = it; claveTocada = true },
                    contrasena = textoClave,
                    alContrasena = { textoClave = it; claveTocada = true },
                    probada = claveProbada,
                    alProbada = { claveProbada = it },
                    error = if (intentado) problemaClave else null,
                    guardada = claveGuardada.takeIf { !claveTocada },
                    alCambiarGuardada = { claveTocada = true; tipoClave = claveGuardada ?: SIN_CLAVE },
                    alVerGuardada = {
                        confirmarConHuella("Ver clave del teléfono", ::mostrarClave) { pedirClaveApp = true }
                    },
                ) }
            }
            Campo(
                avaluo, { avaluo = it.filter(Char::isDigit).take(12) }, "Avalúo",
                modifier = Modifier.bringIntoViewRequester(irA.getValue(CampoRegistro.AVALUO)),
                error = errorAvaluo, prefijo = "$", transformacion = MilesConPuntos,
                ayuda = "Lo que vale el artículo hoy",
                teclado = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
            )
        }

        Tarjeta {
            SeccionFotos(
                guardadas = fotosGuardadas.map { almacen.archivo(it.archivo) },
                pendientes = fotosPendientes.map(almacen::archivo),
                tipo = tipo,
                tomarFotos = tomarFotos,
                alQuitar = { i ->
                    almacen.borrar(fotosPendientes[i])
                    fotosPendientes = fotosPendientes.filterIndexed { j, _ -> j != i }
                },
                alVer = { verFoto = it },
            )
        }

        Tarjeta {
            TituloSeccion("Cliente")
            Spacer(Modifier.height(12.dp))
            // La cédula va primero: si el cliente ya vino, se llenan solos el nombre y el celular.
            Campo(
                cedula, { cedula = it.filter(Char::isDigit).take(12) }, "Cédula (opcional)",
                ayuda = if (conocido == null) "Si ya vino antes con su cédula, sus datos se llenan solos" else null,
                teclado = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
            )
            conocido?.takeIf { editando == null }?.let { cliente ->
                AvisoCliente(cliente)
                Spacer(Modifier.height(12.dp))
            }
            Campo(
                nombre, { nombre = it }, "Nombre completo", error = errorNombre,
                modifier = Modifier.bringIntoViewRequester(irA.getValue(CampoRegistro.NOMBRE)),
                teclado = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
            )
            CampoCelular(
                telefono, { telefono = it },
                nombre = nombre, alCambiarNombre = { nombre = it },
                accionTeclado = ImeAction.Next,
            )
        }

        Tarjeta {
            TituloSeccion("Préstamo")
            Spacer(Modifier.height(12.dp))
            val montoNumero = monto.toLongOrNull() ?: 0
            val avaluoNumero = avaluo.toLongOrNull() ?: 0
            val tasaHoy = viewModel.tasa()
            Campo(
                monto, { monto = it.filter(Char::isDigit).take(12) }, "Monto prestado",
                modifier = Modifier.bringIntoViewRequester(irA.getValue(CampoRegistro.MONTO)),
                error = errorMonto, prefijo = "$", transformacion = MilesConPuntos,
                ayuda = when {
                    avaluoNumero > 0 && montoNumero > avaluoNumero -> "Ojo: supera el avalúo (${formatoPesos(avaluoNumero)})"
                    // Vista previa con la tasa de hoy; al corregir, el empeño conserva la suya.
                    editando == null && montoNumero > 0 -> {
                        val interes = (montoNumero * tasaHoy + 50) / 100
                        "Devuelve ${formatoPesos(montoNumero + interes)} al mes · ${formatoPesos(interes)} de interés ($tasaHoy %)"
                    }
                    else -> null
                },
                teclado = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            )
            CampoFecha("Fecha de inicio", inicio, error = null) { eligiendoFecha = "inicio" }
            Spacer(Modifier.height(8.dp))
            Text("Plazo", style = MaterialTheme.typography.labelMedium, color = Marca.Suave)
            Spacer(Modifier.height(6.dp))
            val dias = ChronoUnit.DAYS.between(inicio, vencimiento)
            SelectorOpciones(
                opciones = PLAZOS.map { it.toString() },
                elegida = dias.toString().takeIf { dias in PLAZOS },
                alElegir = { vencimiento = inicio.plusDays(it.toLong()) },
                texto = { "$it días" },
            )
            Spacer(Modifier.height(12.dp))
            Box(Modifier.bringIntoViewRequester(irA.getValue(CampoRegistro.VENCE))) {
                CampoFecha("Vence", vencimiento, error = errorFechas) { eligiendoFecha = "vence" }
            }
        }

        // El aviso de campos pendientes desaparece solo cuando ya no queda nada marcado.
        if (intentado) mensajePendientes(pendientes)?.let { MensajeError(it) }
        errorGeneral?.let { MensajeError(it) }
        if (!hayErrores && errorGeneral == null && esCelular) {
            Text(
                "Al guardar se consulta si el IMEI está reportado.",
                style = MaterialTheme.typography.bodySmall,
                color = Marca.Suave,
            )
        }
        BotonPrincipal(
            texto = if (editando == null) "Guardar empeño" else "Guardar cambios",
            alPulsar = { intentarGuardar(confirmado = false) },
            cargando = guardando,
            textoCargando = if (esCelular) "Consultando IMEI…" else "Guardando…",
        )
        if (editando != null) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = alCancelar, enabled = !guardando) { Text("Cancelar") }
                TextButton(onClick = { confirmarEliminar = true }, enabled = !guardando) {
                    Text("Eliminar empeño", color = Marca.ErrorTexto)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }

    if (escaneando) {
        PantallaEscaner(
            alDetectar = { detectado ->
                imei = detectado
                imeiRepetido = detectado
                metodoImei = "ESCANEADO"
                escaneando = false
            },
            alCerrar = { escaneando = false },
        )
    }

    eligiendoFecha?.let { cual ->
        SelectorFecha(
            inicial = if (cual == "inicio") inicio else vencimiento,
            alCerrar = { eligiendoFecha = null },
            alElegir = { fecha ->
                if (cual == "inicio") {
                    val plazo = ChronoUnit.DAYS.between(inicio, vencimiento)
                    inicio = fecha
                    vencimiento = fecha.plusDays(plazo.coerceAtLeast(1))
                } else {
                    vencimiento = fecha
                }
                eligiendoFecha = null
            },
        )
    }

    if (pedirClaveApp) {
        ConfirmarClaveDialogo(
            titulo = "Ver clave del teléfono",
            alVerificar = alVerificarClave,
            alConfirmar = { pedirClaveApp = false; mostrarClave() },
            alCancelar = { pedirClaveApp = false },
        )
    }
    claveVista?.let { VentanaClave(it) { claveVista = null } }

    if (confirmarEliminar && editando != null) {
        AlertDialog(
            onDismissRequest = { confirmarEliminar = false },
            title = { Text("¿Eliminar este empeño?") },
            text = {
                Text(
                    "Sale de la lista de empeños. Justo después puedes tocar Deshacer si te equivocaste.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmarEliminar = false
                    alcance.launch {
                        viewModel.eliminar(editando)
                        alEliminar(editando)
                    }
                }) { Text("Eliminar", color = Marca.ErrorTexto) }
            },
            dismissButton = { TextButton(onClick = { confirmarEliminar = false }) { Text("Cancelar") } },
            shape = RoundedCornerShape(5.dp),
            containerColor = Marca.Blanco,
        )
    }

    verFoto?.let { inicial ->
        VisorFotos(
            archivos = fotosGuardadas.map { almacen.archivo(it.archivo) } + fotosPendientes.map(almacen::archivo),
            inicial = inicial,
            fechas = fotosGuardadas.map { it.fecha },
            alCerrar = { verFoto = null },
        )
    }

    if (preguntarSinFotos) {
        AlertDialog(
            onDismissRequest = { preguntarSinFotos = false },
            title = { Text("No tiene fotos") },
            text = {
                Text(
                    "Las fotos sirven de prueba de cómo llegó el artículo. ¿Guardar el empeño sin fotos?",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    preguntarSinFotos = false
                    intentarGuardar(confirmado = false, sinFotosAceptado = true)
                }) { Text("Guardar sin fotos") }
            },
            dismissButton = {
                TextButton(onClick = { preguntarSinFotos = false; tomarFotos.tomar() }) { Text("Tomar foto") }
            },
            shape = RoundedCornerShape(5.dp),
            containerColor = Marca.Blanco,
        )
    }

    pedirConfirmacion?.let { estado ->
        AlertDialog(
            onDismissRequest = { pedirConfirmacion = null },
            icon = { Icon(Iconos.Alerta, contentDescription = null, tint = Marca.ErrorTexto) },
            title = {
                Text(if (estado == EstadoImei.Robado) "Celular reportado como robado" else "Celular bloqueado por mora")
            },
            text = {
                Text(
                    "Este IMEI tiene un reporte. Si guardas el empeño de todos modos, quedará registrado que lo confirmaste.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    pedirConfirmacion = null
                    intentarGuardar(confirmado = true, sinFotosAceptado = true)
                }) { Text("Guardar de todos modos", color = Marca.ErrorTexto) }
            },
            dismissButton = {
                TextButton(onClick = { pedirConfirmacion = null }) { Text("No guardar") }
            },
            shape = RoundedCornerShape(5.dp),
            containerColor = Marca.Blanco,
        )
    }
}

/** Campo de fecha de solo lectura: al tocarlo abre el calendario. */
@Composable
private fun CampoFecha(etiqueta: String, fecha: LocalDate, error: String?, alTocar: () -> Unit) {
    Box {
        Campo(
            valor = fechaCorta(fecha),
            alCambiar = {},
            etiqueta = etiqueta,
            error = error,
            soloLectura = true,
            iconoFinal = { Icon(Iconos.Calendario, contentDescription = null) },
        )
        Box(
            Modifier
                .matchParentSize()
                .clickable(onClickLabel = "Cambiar $etiqueta", onClick = alTocar),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectorFecha(inicial: LocalDate, alCerrar: () -> Unit, alElegir: (LocalDate) -> Unit) {
    val estado = rememberDatePickerState(
        initialSelectedDateMillis = inicial.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
    )
    DatePickerDialog(
        onDismissRequest = alCerrar,
        confirmButton = {
            TextButton(onClick = {
                estado.selectedDateMillis?.let { ms ->
                    alElegir(Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate())
                } ?: alCerrar()
            }) { Text("Aceptar") }
        },
        dismissButton = { TextButton(onClick = alCerrar) { Text("Cancelar") } },
        shape = RoundedCornerShape(5.dp),
    ) {
        DatePicker(state = estado, showModeToggle = false)
    }
}

@Composable
private fun MensajeError(texto: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Iconos.Alerta, contentDescription = null, tint = Marca.ErrorTexto, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(texto, color = Marca.ErrorTexto, style = MaterialTheme.typography.bodyMedium)
    }
}

/** Marcas sugeridas para tocar, en una fila que se desliza de lado. */
@Composable
private fun SugerenciasMarca(marcas: List<String>, alElegir: (String) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        marcas.forEach { marca ->
            Box(
                modifier = Modifier
                    .height(48.dp)
                    .clickable(onClickLabel = "Usar la marca $marca") { alElegir(marca) },
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .background(Marca.Blanco, RoundedCornerShape(5.dp))
                        .border(1.dp, Marca.BordeCampo, RoundedCornerShape(5.dp))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    if (LogosConNombre.incluye(marca)) {
                        // El logo ya dice la marca: no se repite el nombre.
                        LogoDeMarca(marca, tamano = 20.dp, maxProporcion = 5f, descripcion = marca)
                    } else {
                        LogoDeMarca(marca, modifier = Modifier.padding(end = 8.dp))
                        Text(marca, color = Marca.Azul, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

/**
 * Aviso de cliente que ya vino. Si tiene empeños vencidos se muestra como aviso,
 * para revisarlo antes de prestarle otra vez.
 */
@Composable
private fun AvisoCliente(cliente: ClienteConocido) {
    val veces = if (cliente.total == 1) "1 empeño" else "${cliente.total} empeños"
    val pendientes = buildList {
        if (cliente.activos > 0) add(if (cliente.activos == 1) "1 activo" else "${cliente.activos} activos")
        if (cliente.vencidos > 0) add(if (cliente.vencidos == 1) "1 vencido" else "${cliente.vencidos} vencidos")
    }.joinToString(" · ").ifEmpty { "nada pendiente" }
    val conAviso = cliente.vencidos > 0

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (conAviso) Marca.AvisoFondo else Marca.GrisClaro, RoundedCornerShape(5.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            if (conAviso) Iconos.Alerta else Iconos.Check,
            contentDescription = null,
            tint = if (conAviso) Marca.AvisoTexto else Marca.ExitoTexto,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                "Cliente conocido · $veces antes",
                style = MaterialTheme.typography.labelLarge,
                color = if (conAviso) Marca.AvisoTexto else Marca.ExitoTexto,
            )
            Text(
                if (conAviso) "Tiene $pendientes. Revísalo antes de prestarle otra vez." else "Ahora tiene $pendientes.",
                style = MaterialTheme.typography.bodyMedium,
                color = if (conAviso) Marca.AvisoTexto else Marca.GrisOscuro,
            )
        }
    }
}