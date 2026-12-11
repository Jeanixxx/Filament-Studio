package mx.taller.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Horas de uso desde el último servicio, sumando los pedidos listos o entregados de esa máquina. */
fun horasDeUso(m: Mantenimiento, pedidos: List<PedidoUi>): Double =
    pedidos.filter { it.pedido.proceso == m.proceso && it.pedido.creado >= m.desde &&
        (it.pedido.estado == Estados.LISTO || it.pedido.estado == Estados.ENTREGADO) }
        .sumOf { it.pedido.horasMaquina ?: 0.0 }

@Composable
fun MantenimientoScreen(
    lista: List<Mantenimiento>, pedidos: List<PedidoUi>, vm: TallerViewModel, avisar: (String, () -> Unit) -> Unit,
) {
    var proceso by remember { mutableStateOf(procesos[1]) }
    var tarea by remember { mutableStateOf("") }
    var horas by remember { mutableStateOf("") }

    Pantalla("Mantenimiento") {
        item {
            Text("Cuenta las horas de máquina de tus pedidos y te avisa cuándo toca revisar FEP, lentes, boquilla o cuchilla.",
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (lista.isEmpty()) item {
            Button(onClick = {
                listOf(Mantenimiento(proceso = "Resina", tarea = "Revisar FEP", cadaHoras = 50.0),
                    Mantenimiento(proceso = "Láser", tarea = "Limpiar lentes y espejos", cadaHoras = 40.0),
                    Mantenimiento(proceso = "Filamento", tarea = "Limpiar boquilla", cadaHoras = 100.0),
                    Mantenimiento(proceso = "Plotter", tarea = "Cambiar cuchilla", cadaHoras = 30.0)).forEach { vm.guardar(it) }
            }) { Text("Agregar tareas sugeridas") }
        }
        items(lista, key = { it.id }) { m ->
            val uso = horasDeUso(m, pedidos)
            val avance = (uso / m.cadaHoras).toFloat().coerceIn(0f, 1f)
            val toca = uso >= m.cadaHoras
            Tarjeta {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(m.tarea, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Etiqueta(m.proceso, colorDe(m.proceso))
                    if (toca) Etiqueta("Toca", MaterialTheme.colorScheme.error)
                }
                LinearProgressIndicator(progress = { avance }, modifier = Modifier.fillMaxWidth())
                Text("${uso.limpio()} de ${m.cadaHoras.limpio()} h de uso desde el último servicio (${m.desde.fechaCorta()})",
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = {
                        vm.guardar(m.copy(desde = System.currentTimeMillis()))
                        avisar("Servicio registrado") { vm.guardar(m) }
                    }) { Text("Ya lo hice") }
                    TextButton(onClick = { vm.borrar(m); avisar("Tarea quitada") { vm.guardar(m) } }) { Text("Quitar") }
                }
            }
        }
        item {
            Tarjeta {
                Text("Nueva tarea", fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    procesos.forEach { p -> FilterChip(selected = p == proceso, onClick = { proceso = p }, label = { Text(p) }) }
                }
                Campo("Tarea", tarea, { tarea = it }, Modifier.fillMaxWidth(), decimal = false)
                Campo("Cada cuántas horas de uso", horas, { horas = it }, Modifier.fillMaxWidth())
                Button(enabled = tarea.isNotBlank() && horas.num() > 0, onClick = {
                    vm.guardar(Mantenimiento(proceso = proceso, tarea = tarea.trim(), cadaHoras = horas.num()))
                    tarea = ""; horas = ""
                }) { Text("Guardar tarea") }
            }
        }
    }
}
