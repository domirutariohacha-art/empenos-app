package com.empenos.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface {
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

                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(modifier = Modifier.fillMaxWidth().padding(8.dp)) {
                            Button(onClick = { pantalla = Pantalla.REGISTRO }) { Text("Registro") }
                            OutlinedButton(
                                onClick = { pantalla = Pantalla.LISTA },
                                modifier = Modifier.padding(start = 8.dp),
                            ) { Text("Lista") }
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
