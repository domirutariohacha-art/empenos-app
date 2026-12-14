package com.empenos.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.empenos.app.data.db.EmpenosDatabase
import com.empenos.app.red.ClienteImei
import com.empenos.app.ui.lista.ListaScreen
import com.empenos.app.ui.lista.ListaViewModel
import com.empenos.app.ui.registro.RegistroScreen
import com.empenos.app.ui.registro.RegistroViewModel

class MainActivity : ComponentActivity() {

    private val base: EmpenosDatabase by lazy { EmpenosDatabase.crear(applicationContext) }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Pantalla completa: el contenido llega hasta los bordes y los márgenes del sistema
        // (barra de estado, botones de navegación, muesca) se reservan en innerPadding.
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                val registro = remember {
                    RegistroViewModel(
                        clienteDao = base.clienteDao(),
                        articuloDao = base.articuloDao(),
                        empenoDao = base.empenoDao(),
                        consultaDao = base.consultaDao(),
                        consultaRemota = ClienteImei(AppConfig.SERVER_BASE_URL),
                    )
                }
                val lista = remember { ListaViewModel(listaDao = base.listaDao()) }
                var pantalla by remember { mutableStateOf(Pantalla.REGISTRO) }

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    contentWindowInsets = WindowInsets.safeDrawing,
                ) { margenes ->
                    Column(modifier = Modifier.fillMaxSize().padding(margenes)) {
                        Row(modifier = Modifier.fillMaxWidth().padding(8.dp)) {
                            BotonPestana("Registro", pantalla == Pantalla.REGISTRO) { pantalla = Pantalla.REGISTRO }
                            BotonPestana(
                                "Lista",
                                pantalla == Pantalla.LISTA,
                                Modifier.padding(start = 8.dp),
                            ) { pantalla = Pantalla.LISTA }
                        }
                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            when (pantalla) {
                                Pantalla.REGISTRO -> RegistroScreen(registro)
                                Pantalla.LISTA -> ListaScreen(lista)
                            }
                        }
                    }
                }
            }
        }
    }

    private enum class Pantalla { REGISTRO, LISTA }
}

/** Botón de pestaña: relleno cuando está activa, con borde cuando no. */
@Composable
private fun BotonPestana(
    texto: String,
    activa: Boolean,
    modifier: Modifier = Modifier,
    alPulsar: () -> Unit,
) {
    if (activa) {
        Button(onClick = alPulsar, modifier = modifier) { Text(texto) }
    } else {
        OutlinedButton(onClick = alPulsar, modifier = modifier) { Text(texto) }
    }
}
