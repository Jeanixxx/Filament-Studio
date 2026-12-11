package mx.taller.app

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

private val secciones = listOf("Inventario", "Mantenimiento", "Fallas", "Redes", "Ferias", "Ideas", "Reporte", "Ajustes")

/** La pestaña Taller agrupa los módulos de apoyo. */
@Composable
fun TallerScreen(
    s: Map<String, Double>, vm: TallerViewModel, avisar: (String, () -> Unit) -> Unit,
    pedidos: List<PedidoUi>, pagos: List<Pago>, gastos: List<Gasto>,
) {
    var seccion by remember { mutableStateOf("Inventario") }
    val materiales by vm.materiales.collectAsStateWithLifecycle()
    val proveedores by vm.proveedores.collectAsStateWithLifecycle()
    val mantenimientos by vm.mantenimientos.collectAsStateWithLifecycle()
    val fallas by vm.fallas.collectAsStateWithLifecycle()
    val publicaciones by vm.publicaciones.collectAsStateWithLifecycle()
    val textos by vm.textos.collectAsStateWithLifecycle()
    val promociones by vm.promociones.collectAsStateWithLifecycle()
    val ferias by vm.ferias.collectAsStateWithLifecycle()
    val ideas by vm.ideas.collectAsStateWithLifecycle()
    val disenos by vm.disenos.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.statusBarsPadding().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            secciones.forEach { n -> FilterChip(selected = n == seccion, onClick = { seccion = n }, label = { Text(n) }) }
        }
        Box(Modifier.weight(1f)) {
            when (seccion) {
                "Inventario" -> InventarioScreen(materiales, proveedores, vm, avisar)
                "Mantenimiento" -> MantenimientoScreen(mantenimientos, pedidos, vm, avisar)
                "Fallas" -> FallasScreen(fallas, vm, avisar)
                "Redes" -> RedesScreen(publicaciones, textos, promociones, vm, avisar)
                "Ferias" -> FeriasScreen(ferias, vm, avisar)
                "Ideas" -> IdeasScreen(ideas, disenos, vm, avisar)
                "Reporte" -> ReporteScreen(s, pedidos, pagos, gastos, fallas, ferias)
                else -> AjustesScreen(s, vm, avisar)
            }
        }
    }
}
