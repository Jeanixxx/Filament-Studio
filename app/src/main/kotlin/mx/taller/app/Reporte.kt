package mx.taller.app

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun ReporteScreen(
    s: Map<String, Double>, pedidos: List<PedidoUi>, pagos: List<Pago>, gastos: List<Gasto>,
    fallas: List<Falla>, ferias: List<Feria>,
) {
    var offset by remember { mutableStateOf(0) }
    val (ini, fin) = rangoMes(offset)
    val delMes = pedidos.filter { it.pedido.creado in ini until fin }
    val ventas = delMes.sumOf { it.pedido.precioCents }
    val meta = Math.round(s.getValue("meta_mes") * 100)
    val avance = if (meta > 0) (ventas / meta.toDouble()).toFloat().coerceIn(0f, 1f) else 0f
    val ingresos = pagos.filter { it.fecha in ini until fin }.sumOf { it.montoCents }
    val egresos = gastos.filter { it.fecha in ini until fin }.sumOf { it.montoCents }
    val perdido = fallas.filter { it.fecha in ini until fin }.sumOf { it.costoCents }
    val feriasMes = ferias.filter { it.fecha in ini until fin }.sumOf { it.ventasCents - it.gastoCents }
    val porCliente = delMes.groupBy { it.pedido.cliente }.mapValues { e -> e.value.sumOf { it.pedido.precioCents } }
        .entries.sortedByDescending { it.value }.take(3)
    val porMaquina = taller.Proceso.entries.map { pr ->
        pr.etiqueta to delMes.filter { it.pedido.proceso == pr.etiqueta }.sumOf { it.pedido.precioCents - it.pedido.costoCents }
    }.sortedByDescending { it.second }

    Pantalla("Reporte del mes") {
        item {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = { offset -= 1 }) { Text("◀ Anterior") }
                Text(etiquetaMes(offset), fontWeight = FontWeight.Bold)
                TextButton(enabled = offset < 0, onClick = { offset += 1 }) { Text("Siguiente ▶") }
            }
        }
        item {
            Tarjeta {
                Text("Meta de ventas", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${ventas.money()} de ${meta.money()}", fontWeight = FontWeight.Bold)
                LinearProgressIndicator(progress = { avance }, modifier = Modifier.fillMaxWidth())
                Text(if (meta > 0 && ventas >= meta) "¡Meta cumplida!" else "Faltan ${(meta - ventas).coerceAtLeast(0).money()}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("La meta se cambia en Ajustes → Tarifas.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item {
            Tarjeta {
                Text("Resumen", fontWeight = FontWeight.SemiBold)
                Text("Pedidos del mes: ${delMes.size}")
                Text("Cobrado: ${ingresos.money()}")
                Text("Gastos: ${egresos.money()}")
                Text("Perdido en mermas y reposiciones: ${perdido.money()}")
                Text("Ferias (ventas − gastos): ${feriasMes.money()}")
                HorizontalDivider()
                Text("Resultado: ${(ingresos - egresos - perdido + feriasMes).money()}", fontWeight = FontWeight.Bold)
            }
        }
        item {
            Tarjeta {
                Text("Mejores clientes", fontWeight = FontWeight.SemiBold)
                if (porCliente.isEmpty()) Text("Sin pedidos este mes.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                porCliente.forEach { Text("${it.key.ifBlank { "Sin nombre" }}: ${it.value.money()}") }
            }
        }
        item {
            Tarjeta {
                Text("Qué máquina deja más (ganancia estimada)", fontWeight = FontWeight.SemiBold)
                porMaquina.forEach { Text("${it.first}: ${it.second.money()}") }
            }
        }
    }
}
