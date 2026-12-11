package mx.taller.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun FallasScreen(fallas: List<Falla>, vm: TallerViewModel, avisar: (String, () -> Unit) -> Unit) {
    val (ini, fin) = rangoMes(0)
    val delMes = fallas.filter { it.fecha in ini until fin }
    var tipo by remember { mutableStateOf("Merma") }
    var proceso by remember { mutableStateOf(procesos[1]) }
    var desc by remember { mutableStateOf("") }
    var costo by remember { mutableStateOf("") }

    Pantalla("Fallas y reposiciones") {
        item { Dato("Perdido este mes", delMes.sumOf { it.costoCents }.money()) }
        item {
            Tarjeta {
                Text("Registrar", fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Merma", "Reposición").forEach { t -> FilterChip(selected = t == tipo, onClick = { tipo = t }, label = { Text(t) }) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    procesos.forEach { p -> FilterChip(selected = p == proceso, onClick = { proceso = p }, label = { Text(p) }) }
                }
                Campo("¿Qué pasó?", desc, { desc = it }, Modifier.fillMaxWidth(), decimal = false)
                Campo("Cuánto costó rehacerlo ($)", costo, { costo = it }, Modifier.fillMaxWidth())
                Button(enabled = desc.isNotBlank() && costo.num() > 0, onClick = {
                    vm.guardar(Falla(tipo = tipo, proceso = proceso, descripcion = desc.trim(), costoCents = Math.round(costo.num() * 100)))
                    desc = ""; costo = ""
                }) { Text("Guardar") }
            }
        }
        if (fallas.isEmpty()) item { Text("Sin registros.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(fallas.take(40), key = { it.id }) { f ->
            Tarjeta {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(f.descripcion, fontWeight = FontWeight.SemiBold)
                        Text("${f.tipo} · ${f.proceso} · ${f.fecha.fechaCorta()}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(f.costoCents.money(), fontWeight = FontWeight.Bold)
                    TextButton(onClick = { vm.borrar(f); avisar("Registro borrado") { vm.guardar(f) } }) { Text("Borrar") }
                }
            }
        }
    }
}
