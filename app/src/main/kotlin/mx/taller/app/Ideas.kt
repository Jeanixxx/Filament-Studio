package mx.taller.app

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private val estadosIdea = listOf("Idea", "Prueba", "A la venta")
private val licencias = listOf("Comercial", "Personal", "Sin revisar")

@Composable
fun IdeasScreen(
    ideas: List<Idea>, disenos: List<Diseno>, vm: TallerViewModel, avisar: (String, () -> Unit) -> Unit,
) {
    var titulo by remember { mutableStateOf("") }
    var nota by remember { mutableStateOf("") }
    var dNombre by remember { mutableStateOf("") }
    var dFuente by remember { mutableStateOf("") }
    var dLic by remember { mutableStateOf(licencias.last()) }

    Pantalla("Ideas y diseños") {
        item { Text("Banco de ideas", style = MaterialTheme.typography.titleMedium) }
        item {
            Tarjeta {
                Campo("Idea o producto nuevo", titulo, { titulo = it }, Modifier.fillMaxWidth(), decimal = false)
                Campo("Nota (material, precio posible…)", nota, { nota = it }, Modifier.fillMaxWidth(), decimal = false)
                Button(enabled = titulo.isNotBlank(), onClick = {
                    vm.guardar(Idea(titulo = titulo.trim(), nota = nota.trim())); titulo = ""; nota = ""
                }) { Text("Guardar idea") }
            }
        }
        items(ideas, key = { "i${it.id}" }) { i ->
            Tarjeta {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(i.titulo, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Etiqueta(i.estado)
                }
                if (i.nota.isNotBlank()) Text(i.nota, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    estadosIdea.forEach { e -> FilterChip(selected = e == i.estado, onClick = { vm.guardar(i.copy(estado = e)) }, label = { Text(e) }) }
                    TextButton(onClick = { vm.borrar(i); avisar("Idea borrada") { vm.guardar(i) } }) { Text("Borrar") }
                }
            }
        }

        item { Text("Archivos de diseño y licencias", style = MaterialTheme.typography.titleMedium) }
        item {
            Tarjeta {
                Campo("Nombre del archivo o modelo", dNombre, { dNombre = it }, Modifier.fillMaxWidth(), decimal = false)
                Campo("De dónde lo bajaste", dFuente, { dFuente = it }, Modifier.fillMaxWidth(), decimal = false)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    licencias.forEach { l -> FilterChip(selected = l == dLic, onClick = { dLic = l }, label = { Text(l) }) }
                }
                Button(enabled = dNombre.isNotBlank(), onClick = {
                    vm.guardar(Diseno(nombre = dNombre.trim(), fuente = dFuente.trim(), licencia = dLic)); dNombre = ""; dFuente = ""
                }) { Text("Guardar archivo") }
            }
        }
        items(disenos, key = { "d${it.id}" }) { d ->
            Tarjeta {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(d.nombre, fontWeight = FontWeight.Bold)
                        if (d.fuente.isNotBlank()) Text(d.fuente, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Etiqueta(if (d.licencia == "Comercial") "Se puede vender" else if (d.licencia == "Personal") "Solo uso personal" else "Revisar licencia",
                        if (d.licencia == "Comercial") androidx.compose.ui.graphics.Color(0xFF2E7D4F) else MaterialTheme.colorScheme.error)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    licencias.forEach { l -> FilterChip(selected = l == d.licencia, onClick = { vm.guardar(d.copy(licencia = l)) }, label = { Text(l) }) }
                    TextButton(onClick = { vm.borrar(d); avisar("Archivo borrado") { vm.guardar(d) } }) { Text("Borrar") }
                }
            }
        }
    }
}
