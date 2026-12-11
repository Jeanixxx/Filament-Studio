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
fun FeriasScreen(ferias: List<Feria>, vm: TallerViewModel, avisar: (String, () -> Unit) -> Unit) {
    var nombre by remember { mutableStateOf("") }
    var llevado by remember { mutableStateOf("") }
    var gasto by remember { mutableStateOf("") }
    var ventas by remember { mutableStateOf("") }

    Pantalla("Ferias y eventos") {
        item {
            Tarjeta {
                Text("Nueva feria", fontWeight = FontWeight.SemiBold)
                Campo("Nombre del evento", nombre, { nombre = it }, Modifier.fillMaxWidth(), decimal = false)
                Campo("Qué llevaste", llevado, { llevado = it }, Modifier.fillMaxWidth(), decimal = false)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Campo("Gastos (stand, viáticos) $", gasto, { gasto = it }, Modifier.weight(1f))
                    Campo("Vendiste $", ventas, { ventas = it }, Modifier.weight(1f))
                }
                Button(enabled = nombre.isNotBlank(), onClick = {
                    vm.guardar(Feria(nombre = nombre.trim(), llevado = llevado.trim(),
                        gastoCents = Math.round(gasto.num() * 100), ventasCents = Math.round(ventas.num() * 100)))
                    nombre = ""; llevado = ""; gasto = ""; ventas = ""
                }) { Text("Guardar feria") }
            }
        }
        if (ferias.isEmpty()) item { Text("Aún no registras ferias.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(ferias, key = { it.id }) { f ->
            val ganancia = f.ventasCents - f.gastoCents
            Tarjeta {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(f.nombre, fontWeight = FontWeight.Bold)
                        Text(f.fecha.fechaCorta(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(ganancia.money(), fontWeight = FontWeight.Bold,
                        color = if (ganancia < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                }
                if (f.llevado.isNotBlank()) Text("Llevaste: ${f.llevado}")
                Text("Vendiste ${f.ventasCents.money()} · Gastaste ${f.gastoCents.money()}")
                TextButton(onClick = { vm.borrar(f); avisar("Feria borrada") { vm.guardar(f) } }) { Text("Borrar") }
            }
        }
    }
}
