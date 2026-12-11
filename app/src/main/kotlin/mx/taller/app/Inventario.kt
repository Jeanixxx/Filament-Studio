package mx.taller.app

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

val procesos = listOf("Láser", "Resina", "Filamento", "Plotter")
private fun unidadDe(p: String) = when (p) { "Resina" -> "ml"; "Filamento" -> "g"; else -> "cm²" }
fun Double.limpio(): String = if (this == Math.floor(this) && kotlin.math.abs(this) < 1e12) toLong().toString() else String.format(java.util.Locale.US, "%.1f", this)

@Composable
fun InventarioScreen(
    materiales: List<Material>, proveedores: List<Proveedor>, vm: TallerViewModel, avisar: (String, () -> Unit) -> Unit,
) {
    val ctx = LocalContext.current
    val faltan = materiales.filter { it.stock <= it.minimo }
    var nombre by remember { mutableStateOf("") }
    var proceso by remember { mutableStateOf(procesos[1]) }
    var stock by remember { mutableStateOf("") }
    var minimo by remember { mutableStateOf("") }
    var prov by remember { mutableStateOf("") }
    var pNombre by remember { mutableStateOf("") }
    var pTel by remember { mutableStateOf("") }
    var pNotas by remember { mutableStateOf("") }

    Pantalla("Inventario") {
        item { Text("Lista de compras", style = MaterialTheme.typography.titleMedium) }
        item {
            Tarjeta {
                if (faltan.isEmpty()) Text("Todo el material está arriba del mínimo.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                faltan.groupBy { it.proveedor.ifBlank { "Sin proveedor" } }.forEach { (pv, l) ->
                    Text(pv, fontWeight = FontWeight.Bold)
                    l.forEach { Text("• ${it.nombre}: quedan ${it.stock.limpio()} ${it.unidad} (mínimo ${it.minimo.limpio()})") }
                }
            }
        }
        item { Text("Materiales", style = MaterialTheme.typography.titleMedium) }
        if (materiales.isEmpty()) item { Text("Agrega tus materiales (resina, filamento, madera, vinil…).", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(materiales, key = { "m${it.id}" }) { m ->
            var cant by remember { mutableStateOf("") }
            val bajo = m.stock <= m.minimo
            Tarjeta {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(m.nombre, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Etiqueta(m.proceso, colorDe(m.proceso))
                    if (bajo) Etiqueta("Poco", MaterialTheme.colorScheme.error)
                }
                Text("Quedan ${m.stock.limpio()} ${m.unidad} · mínimo ${m.minimo.limpio()}" +
                    if (m.proveedor.isNotBlank()) " · ${m.proveedor}" else "")
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Campo("Cantidad (${m.unidad})", cant, { cant = it }, Modifier.weight(1f))
                    FilledTonalButton(enabled = cant.num() > 0, onClick = {
                        val antes = m; vm.guardar(m.copy(stock = m.stock + cant.num())); cant = ""
                        avisar("Entró material") { vm.guardar(antes) }
                    }) { Text("Entró") }
                    OutlinedButton(enabled = cant.num() > 0, onClick = {
                        val antes = m; vm.guardar(m.copy(stock = m.stock - cant.num())); cant = ""
                        avisar("Salió material") { vm.guardar(antes) }
                    }) { Text("Salió") }
                }
                TextButton(onClick = { vm.borrar(m); avisar("Material quitado") { vm.guardar(m) } }) { Text("Quitar material") }
            }
        }
        item {
            Tarjeta {
                Text("Nuevo material", fontWeight = FontWeight.SemiBold)
                Campo("Nombre (ej. Resina gris 1 L)", nombre, { nombre = it }, Modifier.fillMaxWidth(), decimal = false)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    procesos.forEach { p -> FilterChip(selected = p == proceso, onClick = { proceso = p }, label = { Text(p) }) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Campo("Stock (${unidadDe(proceso)})", stock, { stock = it }, Modifier.weight(1f))
                    Campo("Mínimo", minimo, { minimo = it }, Modifier.weight(1f))
                }
                Campo("Proveedor (opcional)", prov, { prov = it }, Modifier.fillMaxWidth(), decimal = false)
                Button(enabled = nombre.isNotBlank(), onClick = {
                    vm.guardar(Material(nombre = nombre.trim(), proceso = proceso, unidad = unidadDe(proceso),
                        stock = stock.num(), minimo = minimo.num(), proveedor = prov.trim()))
                    nombre = ""; stock = ""; minimo = ""; prov = ""
                }) { Text("Guardar material") }
            }
        }

        item { Text("Proveedores", style = MaterialTheme.typography.titleMedium) }
        items(proveedores, key = { "p${it.id}" }) { p ->
            Tarjeta {
                Text(p.nombre, fontWeight = FontWeight.Bold)
                if (p.notas.isNotBlank()) Text(p.notas, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (p.telefono.isNotBlank()) OutlinedButton(onClick = {
                        val pedir = faltan.filter { it.proveedor.equals(p.nombre, ignoreCase = true) }
                            .joinToString(", ") { it.nombre }.ifBlank { "material" }
                        abrirWhatsApp(ctx, p.telefono, "Hola, quiero cotizar: $pedir. ¿Precio y disponibilidad?")
                    }) { Text("WhatsApp") }
                    TextButton(onClick = { vm.borrar(p); avisar("Proveedor quitado") { vm.guardar(p) } }) { Text("Quitar") }
                }
            }
        }
        item {
            Tarjeta {
                Text("Nuevo proveedor", fontWeight = FontWeight.SemiBold)
                Campo("Nombre", pNombre, { pNombre = it }, Modifier.fillMaxWidth(), decimal = false)
                Campo("Teléfono (opcional)", pTel, { pTel = it }, Modifier.fillMaxWidth(), decimal = false)
                Campo("Dónde y a cuánto (notas)", pNotas, { pNotas = it }, Modifier.fillMaxWidth(), decimal = false)
                Button(enabled = pNombre.isNotBlank(), onClick = {
                    vm.guardar(Proveedor(nombre = pNombre.trim(), telefono = pTel.trim(), notas = pNotas.trim()))
                    pNombre = ""; pTel = ""; pNotas = ""
                }) { Text("Guardar proveedor") }
            }
        }
    }
}
