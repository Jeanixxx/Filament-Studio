package mx.taller.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun PedidoTarjeta(ui: PedidoUi, acciones: (@Composable RowScope.() -> Unit)?) {
    val p = ui.pedido
    Tarjeta {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(p.cliente.ifBlank { "Sin nombre" }, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Etiqueta(p.proceso, colorDe(p.proceso))
            Etiqueta(p.estado)
        }
        if (p.descripcion.isNotBlank()) Text(p.descripcion, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("${p.piezas} pza · Total ${p.precioCents.money()} · Saldo ${ui.saldo.money()}")
        if (acciones != null) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), content = acciones)
    }
}

@Composable
fun PedidosScreen(pedidos: List<PedidoUi>, vm: TallerViewModel, avisar: (String, () -> Unit) -> Unit) {
    Pantalla("Pedidos") {
        if (pedidos.isEmpty()) item {
            Text("Aún no hay pedidos. Crea uno desde Cotizar.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(pedidos, key = { it.pedido.id }) { ui ->
            val p = ui.pedido
            PedidoTarjeta(ui) {
                val sig = Estados.siguiente(p.estado)
                if (sig != null) FilledTonalButton(onClick = {
                    vm.cambiarEstado(p, sig)
                    avisar("Pasó a «$sig»") { vm.cambiarEstado(p, p.estado) }
                }) { Text("Pasar a $sig") }
                if (ui.saldo > 0) OutlinedButton(onClick = {
                    vm.cobrar(p.id, ui.saldo) { pagoId -> avisar("Cobrado ${ui.saldo.money()}") { vm.deshacerPago(pagoId) } }
                }) { Text("Cobrar saldo") }
            }
        }
    }
}
