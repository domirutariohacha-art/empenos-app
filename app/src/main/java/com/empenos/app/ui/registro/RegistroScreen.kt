package com.empenos.app.ui.registro

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import com.empenos.app.red.EstadoImei
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeParseException

@Composable
fun RegistroScreen(viewModel: RegistroViewModel, modifier: Modifier = Modifier) {
    val contexto = LocalContext.current
    val alcance = rememberCoroutineScope()

    var tipo by remember { mutableStateOf(RegistroViewModel.TIPO_CELULAR) }
    var marca by remember { mutableStateOf("") }
    var modelo by remember { mutableStateOf("") }
    var imei by remember { mutableStateOf("") }
    var imeiRepetido by remember { mutableStateOf("") }
    var metodoImei by remember { mutableStateOf("MANUAL") }
    var avaluo by remember { mutableStateOf("") }
    var nombre by remember { mutableStateOf("") }
    var cedula by remember { mutableStateOf("") }
    var telefono by remember { mutableStateOf("") }
    var monto by remember { mutableStateOf("") }
    var inicio by remember { mutableStateOf(LocalDate.now().toString()) }
    var vencimiento by remember { mutableStateOf(LocalDate.now().plusDays(30).toString()) }
    var mensaje by remember { mutableStateOf<String?>(null) }
    var pedirConfirmacion by remember { mutableStateOf<EstadoImei?>(null) }
    var escaneando by remember { mutableStateOf(false) }

    val permisoCamara = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { concedido ->
        escaneando = concedido
    }

    fun intentarGuardar(confirmado: Boolean) {
        val fechaInicio = runCatching { LocalDate.parse(inicio) }.getOrNull()
        val fechaVencimiento = runCatching { LocalDate.parse(vencimiento) }.getOrNull()
        if (fechaInicio == null || fechaVencimiento == null) {
            mensaje = "Las fechas deben tener formato AAAA-MM-DD"
            return
        }
        if (tipo == RegistroViewModel.TIPO_CELULAR && metodoImei == "MANUAL" && imei != imeiRepetido) {
            mensaje = "El IMEI repetido no coincide"
            return
        }
        val datos = DatosRegistro(
            tipo = tipo,
            marca = marca,
            modelo = modelo,
            imei = imei,
            metodoImei = metodoImei,
            valorAvaluo = avaluo.toLongOrNull() ?: 0,
            nombreCliente = nombre,
            cedula = cedula,
            telefono = telefono,
            monto = monto.toLongOrNull() ?: 0,
            fechaInicio = fechaInicio,
            fechaVencimiento = fechaVencimiento,
        )
        alcance.launch {
            when (val resultado = viewModel.guardar(datos, confirmado)) {
                is ResultadoGuardado.Guardado -> mensaje = "Empeño guardado (Nº ${resultado.empenoId})"
                is ResultadoGuardado.Error -> mensaje = resultado.motivo
                is ResultadoGuardado.RequiereConfirmacion -> pedirConfirmacion = resultado.estado
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Text("Registro de empeño", style = androidx.compose.material3.MaterialTheme.typography.headlineSmall)
        Spacer16()

        Row {
            listOf("CELULAR", "MOTO", "BICICLETA").forEach { opcion ->
                FilterChip(
                    selected = tipo == opcion,
                    onClick = { tipo = opcion },
                    label = { Text(opcion) },
                    modifier = Modifier.padding(end = 8.dp),
                )
            }
        }
        Spacer16()

        OutlinedTextField(value = marca, onValueChange = { marca = it }, label = { Text("Marca") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = modelo, onValueChange = { modelo = it }, label = { Text("Modelo") }, modifier = Modifier.fillMaxWidth())

        if (tipo == RegistroViewModel.TIPO_CELULAR) {
            OutlinedTextField(
                value = imei,
                onValueChange = { imei = it.filter(Char::isDigit); metodoImei = "MANUAL" },
                label = { Text("IMEI (15 dígitos)") },
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = imeiRepetido,
                onValueChange = { imeiRepetido = it.filter(Char::isDigit) },
                label = { Text("Repetir IMEI") },
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedButton(onClick = {
                val tienePermiso = ContextCompat.checkSelfPermission(contexto, Manifest.permission.CAMERA) == android.content.pm.PackageManager.PERMISSION_GRANTED
                if (tienePermiso) escaneando = true else permisoCamara.launch(Manifest.permission.CAMERA)
            }) { Text("Escanear IMEI") }
        }

        OutlinedTextField(value = avaluo, onValueChange = { avaluo = it.filter(Char::isDigit) }, label = { Text("Avalúo (COP)") }, modifier = Modifier.fillMaxWidth())
        Spacer16()

        OutlinedTextField(value = nombre, onValueChange = { nombre = it }, label = { Text("Nombre del cliente") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = cedula, onValueChange = { cedula = it.filter(Char::isDigit) }, label = { Text("Cédula") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = telefono, onValueChange = { telefono = it.filter(Char::isDigit) }, label = { Text("Teléfono") }, modifier = Modifier.fillMaxWidth())
        Spacer16()

        OutlinedTextField(value = monto, onValueChange = { monto = it.filter(Char::isDigit) }, label = { Text("Monto prestado (COP)") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = inicio, onValueChange = { inicio = it }, label = { Text("Fecha de inicio (AAAA-MM-DD)") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = vencimiento, onValueChange = { vencimiento = it }, label = { Text("Fecha de vencimiento (AAAA-MM-DD)") }, modifier = Modifier.fillMaxWidth())
        Spacer16()

        Button(onClick = { intentarGuardar(confirmado = false) }, modifier = Modifier.fillMaxWidth()) {
            Text("Guardar empeño")
        }
        mensaje?.let {
            Spacer16()
            Text(it)
        }
    }

    if (escaneando) {
        Dialog(onDismissRequest = { escaneando = false }) {
            Surface {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("Apunta la cámara al código de barras del IMEI")
                    EscanerImei(
                        onImeiDetectado = { detectado ->
                            imei = detectado
                            imeiRepetido = detectado
                            metodoImei = "ESCANEADO"
                            escaneando = false
                        },
                        modifier = Modifier.fillMaxWidth().height(320.dp),
                    )
                    TextButton(onClick = { escaneando = false }) { Text("Cancelar") }
                }
            }
        }
    }

    pedirConfirmacion?.let { estado ->
        AlertDialog(
            onDismissRequest = { pedirConfirmacion = null },
            title = { Text("IMEI con alerta") },
            text = {
                Text(
                    when (estado) {
                        EstadoImei.Robado -> "Este celular aparece reportado como robado. ¿Confirmas que quieres guardar el empeño igual? Quedará registrado."
                        EstadoImei.BloqueadoPorMora -> "Este celular tiene bloqueo por mora o falta de pago. ¿Confirmas que quieres guardar el empeño igual? Quedará registrado."
                        else -> ""
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    pedirConfirmacion = null
                    intentarGuardar(confirmado = true)
                }) { Text("Confirmar y guardar") }
            },
            dismissButton = {
                TextButton(onClick = { pedirConfirmacion = null }) { Text("Cancelar") }
            },
        )
    }
}

@Composable
private fun Spacer16() {
    androidx.compose.foundation.layout.Spacer(Modifier.height(16.dp))
}
