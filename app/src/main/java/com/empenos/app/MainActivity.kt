package com.empenos.app

import androidx.activity.compose.BackHandler
import androidx.compose.material3.SnackbarDuration
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import com.empenos.app.ui.irA
import com.empenos.app.ui.volver
import android.os.Bundle
import androidx.activity.ComponentActivity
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
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.empenos.app.red.ClienteImei
import com.empenos.app.ui.lista.ListaScreen
import com.empenos.app.ui.lista.ListaViewModel
import com.empenos.app.ui.registro.RegistroScreen
import com.empenos.app.ui.registro.RegistroViewModel
import com.empenos.app.ui.tema.Iconos
import com.empenos.app.ui.tema.LogoBlanco
import com.empenos.app.ui.tema.Marca
import com.empenos.app.ui.tema.TemaEmpenos
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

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
        // Pantalla completa: la app pinta detrás de las barras del sistema y reserva sus márgenes.
        // Barra de estado azul profundo con íconos claros; barra de navegación clara con íconos oscuros.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Marca.AzulProfundo.toArgb()),
            navigationBarStyle = SystemBarStyle.light(Color.White.toArgb(), Color.White.toArgb()),
        )
        super.onCreate(savedInstanceState)
        setContent {
            TemaEmpenos {
                val registro = remember {
                    RegistroViewModel(
                        clienteDao = base.clienteDao(),
                        articuloDao = base.articuloDao(),
                        empenoDao = base.empenoDao(),
                        consultaDao = base.consultaDao(),
                        consultaRemota = ClienteImei(AppConfig.SERVER_BASE_URL),
                        lecturaFoto = ClienteFoto(AppConfig.SERVER_BASE_URL),
                        buscarTac = { basesTac.buscar(it) },
                    )
                }
                val lista = remember { ListaViewModel(listaDao = base.listaDao()) }
                Aplicacion(registro, lista)
            }
        }
    }
}

private enum class Pantalla(val texto: String) { REGISTRO("Nuevo empeño"), LISTA("Empeños") }

@Composable
private fun Aplicacion(registro: RegistroViewModel, lista: ListaViewModel) {
    var pantalla by rememberSaveable { mutableStateOf(Pantalla.REGISTRO) }
    val avisos = remember { SnackbarHostState() }
    val alcance = rememberCoroutineScope()
    // Cada pestaña guarda lo que tenía (formulario a medias, búsqueda, filtros) al cambiar de una a otra.
    val estados = rememberSaveableStateHolder()

    // Pestañas visitadas, para que atrás vuelva a la anterior. Se guarda como texto para sobrevivir a giros.
    var historialTexto by rememberSaveable { mutableStateOf("") }
    val historial = historialTexto.split(",").filter { it.isNotEmpty() }.map { Pantalla.valueOf(it) }
    fun cambiar(nueva: Pantalla) {
        historialTexto = irA(historial, pantalla, nueva).joinToString(",") { it.name }
        pantalla = nueva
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

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Marca.GrisClaro,
        topBar = { BarraSuperior() },
        bottomBar = { MenuInferior(pantalla) { cambiar(it) } },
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
            estados.SaveableStateProvider(pantalla.name) {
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
                )
            }
            }
        }
    }
}

/** Franja azul profundo detrás de la barra de estado y barra azul con el logo blanco. */
@Composable
private fun BarraSuperior() {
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
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            LogoBlanco()
        }
    }
}

/** Menú inferior de dos destinos; el activo en azul, sin fondo de color. */
@Composable
private fun MenuInferior(actual: Pantalla, alElegir: (Pantalla) -> Unit) {
    Column {
        HorizontalDivider(color = Marca.Linea)
        NavigationBar(containerColor = Marca.Blanco, tonalElevation = 0.dp) {
            Pantalla.entries.forEach { destino ->
                NavigationBarItem(
                    selected = actual == destino,
                    onClick = { alElegir(destino) },
                    icon = {
                        Icon(
                            if (destino == Pantalla.REGISTRO) Iconos.Mas else Iconos.Lista,
                            contentDescription = null,
                        )
                    },
                    label = { Text(destino.texto) },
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
