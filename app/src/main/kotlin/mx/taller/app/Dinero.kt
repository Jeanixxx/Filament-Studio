package mx.taller.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

val categorias = listOf("Material", "Luz", "Renta", "Refacciones", "Otros")
val origenes = listOf("Instagram", "Facebook", "WhatsApp", "Feria", "Otro")

@Composable
fun DineroScreen(
    pedidos: List<PedidoUi>, pagos: List<Pago>, gastos: List<Gasto>, gastosFijos: List<GastoFijo>,
    vm: TallerViewModel, avisar: (String, () -> Unit) -> Unit,
) {
    var offset by remember { mutableStateOf(0) }
    val (ini, fin) = rangoMes(offset)
    val ingresos = pagos.filter { it.fecha in ini until fin }.sumOf { it.montoCents }
    val gastosMes = gastos.filter { it.fecha in ini until fin }
    val egresos = gastosMes.sumOf { it.montoCents }
    val delMes = pedidos.filter { it.pedido.creado in ini until fin }.map { it.pedido }
    val porCobrar = pedidos.filter { it.saldo > 0 }.sortedBy { it.pedido.creado }

    var concepto by remember { mutableStateOf("") }
    var monto by remember { mutableStateOf("") }
    var categoria by remember { mutableStateOf(categorias.first()) }
    var fijo by remember { mutableStateOf(false) }

    Pantalla("Dinero") {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = { offset -= 1 }) { Text("◀ Anterior") }
                Text(etiquetaMes(offset), fontWeight = FontWeight.Bold)
                TextButton(enabled = offset < 0, onClick = { offset += 1 }) { Text("Siguiente ▶") }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Dato("Ingresos cobrados", ingresos.money(), Modifier.weight(1f))
                Dato("Gastos", egresos.money(), Modifier.weight(1f))
            }
        }
        item { Dato("Balance (ingresos − gastos)", (ingresos - egresos).money(), destacado = true) }

        item { Text("Por máquina (pedidos del mes)", style = MaterialTheme.typography.titleMedium) }
        item {
            Tarjeta {
                taller.Proceso.entries.forEach { pr ->
                    val l = delMes.filter { it.proceso == pr.etiqueta }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Etiqueta(pr.etiqueta, colorDe(pr.etiqueta))
                        Text("Ventas ${l.sumOf { it.precioCents }.money()} · Ganancia est. ${l.sumOf { it.precioCents - it.costoCents }.money()}")
                    }
                }
            }
        }
        item { Text("Origen de las ventas (pedidos del mes)", style = MaterialTheme.typography.titleMedium) }
        item {
            Tarjeta {
                val sinOrigen = delMes.filter { it.origen == null }
                origenes.forEach { o ->
                    val l = delMes.filter { it.origen == o }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(o); Text("${l.size} pedido(s) · ${l.sumOf { it.precioCents }.money()}")
                    }
                }
                if (sinOrigen.isNotEmpty()) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Sin indicar", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${sinOrigen.size} pedido(s) · ${sinOrigen.sumOf { it.precioCents }.money()}")
                }
            }
        }

        item { Text("Cuentas por cobrar: ${porCobrar.sumOf { it.saldo }.money()}", style = MaterialTheme.typography.titleMedium) }
        if (porCobrar.isEmpty()) item { Text("Nadie te debe nada.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(porCobrar, key = { "c${it.pedido.id}" }) { ui ->
            val dias = ((System.currentTimeMillis() - ui.pedido.creado) / DIA).toInt()
            Tarjeta {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(ui.pedido.cliente, fontWeight = FontWeight.SemiBold)
                        Text("Hace $dias día(s) · ${ui.pedido.proceso} · ${ui.pedido.estado}",
                            color = if (dias > 30) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(ui.saldo.money(), fontWeight = FontWeight.Bold)
                }
                OutlinedButton(onClick = {
                    vm.cobrar(ui.pedido.id, ui.saldo) { id -> avisar("Cobrado ${ui.saldo.money()}") { vm.deshacerPago(id) } }
                }) { Text("Marcar cobrado") }
            }
        }

        item { Text("Gastos fijos del mes", style = MaterialTheme.typography.titleMedium) }
        if (gastosFijos.isEmpty()) item {
            Text("Registra un gasto y marca «Se repite cada mes» (renta, luz, internet…).",
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(gastosFijos, key = { "f${it.id}" }) { g ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("${g.concepto} (${g.categoria})", modifier = Modifier.weight(1f))
                Text(g.montoCents.money(), fontWeight = FontWeight.SemiBold)
                TextButton(onClick = { vm.borrarGastoFijo(g.id) }) { Text("Quitar") }
            }
        }
        if (gastosFijos.isNotEmpty()) item {
            Button(onClick = {
                vm.aplicarGastosFijos { n -> avisar(if (n == 0) "Ya estaban registrados este mes" else "Se registraron $n gasto(s) fijo(s)") {} }
            }) { Text("Registrar los fijos de este mes") }
        }

        item { Text("Registrar gasto", style = MaterialTheme.typography.titleMedium) }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Campo("Concepto", concepto, { concepto = it }, Modifier.fillMaxWidth(), decimal = false)
                Campo("Monto ($)", monto, { monto = it }, Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    categorias.take(3).forEach { c -> FilterChip(selected = c == categoria, onClick = { categoria = c }, label = { Text(c) }) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    categorias.drop(3).forEach { c -> FilterChip(selected = c == categoria, onClick = { categoria = c }, label = { Text(c) }) }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = fijo, onCheckedChange = { fijo = it }); Text("Se repite cada mes")
                }
                Button(
                    enabled = monto.num() > 0 && concepto.isNotBlank(),
                    onClick = {
                        val cents = Math.round(monto.num() * 100)
                        vm.agregarGasto(Gasto(concepto = concepto.trim(), categoria = categoria, montoCents = cents))
                        if (fijo) vm.agregarGastoFijo(concepto.trim(), categoria, cents)
                        concepto = ""; monto = ""; fijo = false
                    },
                ) { Text("Guardar gasto") }
            }
        }
        item { Text("Gastos de ${etiquetaMes(offset)}", style = MaterialTheme.typography.titleMedium) }
        if (gastosMes.isEmpty()) item { Text("Sin gastos este mes.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(gastosMes, key = { it.id }) { g ->
            Tarjeta {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(g.concepto, fontWeight = FontWeight.SemiBold)
                        Text("${g.categoria} · ${g.fecha.fechaCorta()}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(g.montoCents.money(), fontWeight = FontWeight.Bold)
                    TextButton(onClick = {
                        vm.borrarGasto(g.id)
                        avisar("Gasto borrado") { vm.agregarGasto(g.copy(id = 0)) }
                    }) { Text("Borrar") }
                }
            }
        }
    }
}
