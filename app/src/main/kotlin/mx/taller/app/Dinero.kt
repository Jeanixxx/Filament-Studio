package mx.taller.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val categorias = listOf("Material", "Luz", "Refacciones", "Otros")

@Composable
fun DineroScreen(
    pedidos: List<PedidoUi>, pagos: List<Pago>, gastos: List<Gasto>,
    vm: TallerViewModel, avisar: (String, () -> Unit) -> Unit,
) {
    val mes = inicioDeMes()
    val ingresos = pagos.filter { it.fecha >= mes }.sumOf { it.montoCents }
    val gastosMes = gastos.filter { it.fecha >= mes }
    val egresos = gastosMes.sumOf { it.montoCents }
    val delMes = pedidos.filter { it.pedido.creado >= mes }.map { it.pedido }

    var concepto by remember { mutableStateOf("") }
    var monto by remember { mutableStateOf("") }
    var categoria by remember { mutableStateOf(categorias.first()) }
    val fecha = remember { SimpleDateFormat("d MMM", Locale("es", "MX")) }

    Pantalla("Dinero") {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Dato("Ingresos del mes", ingresos.money(), Modifier.weight(1f))
                Dato("Gastos del mes", egresos.money(), Modifier.weight(1f))
            }
        }
        item { Dato("Balance (ingresos − gastos)", (ingresos - egresos).money()) }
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
        item { Text("Registrar gasto", style = MaterialTheme.typography.titleMedium) }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Campo("Concepto", concepto, { concepto = it }, Modifier.fillMaxWidth(), decimal = false)
                Campo("Monto ($)", monto, { monto = it }, Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    categorias.forEach { c ->
                        FilterChip(selected = c == categoria, onClick = { categoria = c }, label = { Text(c) })
                    }
                }
                Button(
                    enabled = monto.num() > 0 && concepto.isNotBlank(),
                    onClick = {
                        vm.agregarGasto(Gasto(concepto = concepto.trim(), categoria = categoria,
                            montoCents = Math.round(monto.num() * 100)))
                        concepto = ""; monto = ""
                    },
                ) { Text("Guardar gasto") }
            }
        }
        item { Text("Gastos recientes", style = MaterialTheme.typography.titleMedium) }
        items(gastos.take(30), key = { it.id }) { g ->
            Tarjeta {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(g.concepto, fontWeight = FontWeight.SemiBold)
                        Text("${g.categoria} · ${fecha.format(Date(g.fecha))}",
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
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
