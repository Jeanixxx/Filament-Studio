package mx.taller.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun HoyScreen(pedidos: List<PedidoUi>, gastos: List<Gasto>, pagos: List<Pago>, irA: (String) -> Unit) {
    val activos = pedidos.filter { it.pedido.estado != Estados.ENTREGADO }
    val porCobrar = pedidos.sumOf { it.saldo }
    val mes = inicioDeMes()
    val ganancia = pagos.filter { it.fecha >= mes }.sumOf { it.montoCents } -
        gastos.filter { it.fecha >= mes }.sumOf { it.montoCents }

    Pantalla("Hoy") {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Dato("Por cobrar", porCobrar.money(), Modifier.weight(1f))
                Dato("Ganancia del mes", ganancia.money(), Modifier.weight(1f))
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()) {
                Text("Pedidos en curso (${activos.size})", style = MaterialTheme.typography.titleMedium)
                Button(onClick = { irA("COTIZAR") }) { Text("Nueva cotización") }
            }
        }
        if (activos.isEmpty()) item {
            Text("No hay pedidos pendientes. Empieza cotizando un trabajo.",
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(activos, key = { it.pedido.id }) { PedidoTarjeta(it, acciones = null) }
    }
}
