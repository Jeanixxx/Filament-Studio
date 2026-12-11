package mx.taller.app

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch

private enum class Destino(val etiqueta: String, val icono: ImageVector) {
    HOY("Hoy", Icons.Default.Home),
    PEDIDOS("Pedidos", Icons.Default.Menu),
    COTIZAR("Cotizar", Icons.Default.Add),
    DINERO("Dinero", Icons.Default.ShoppingCart),
    TALLER("Taller", Icons.Default.Build),
}

@Composable
fun TallerApp(vm: TallerViewModel = viewModel()) {
    var destino by remember { mutableStateOf(Destino.HOY) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val pedidos by vm.pedidos.collectAsStateWithLifecycle()
    val pagos by vm.pagos.collectAsStateWithLifecycle()
    val gastos by vm.gastos.collectAsStateWithLifecycle()
    val clientes by vm.clientes.collectAsStateWithLifecycle()
    val tareas by vm.tareas.collectAsStateWithLifecycle()
    val recordatorios by vm.recordatorios.collectAsStateWithLifecycle()
    val gastosFijos by vm.gastosFijos.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()

    // Aviso con "Deshacer", como en los bocetos.
    val avisar: (String, () -> Unit) -> Unit = { msg, deshacer ->
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            if (snackbar.showSnackbar(msg, actionLabel = "Deshacer", duration = SnackbarDuration.Short)
                == SnackbarResult.ActionPerformed
            ) deshacer()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            NavigationBar {
                Destino.entries.forEach { d ->
                    NavigationBarItem(
                        selected = d == destino,
                        onClick = { destino = d },
                        icon = { Icon(d.icono, contentDescription = null) },
                        label = { Text(d.etiqueta) },
                    )
                }
            }
        },
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (destino) {
                Destino.HOY -> HoyScreen(pedidos, gastos, pagos, recordatorios, vm, avisar, irA = { destino = Destino.valueOf(it) })
                Destino.PEDIDOS -> PedidosScreen(pedidos, clientes, tareas, vm, avisar)
                Destino.COTIZAR -> CotizarScreen(settings, vm, avisar, alCrear = { destino = Destino.PEDIDOS })
                Destino.DINERO -> DineroScreen(pedidos, pagos, gastos, gastosFijos, vm, avisar)
                Destino.TALLER -> TallerScreen(settings, vm, avisar, pedidos, pagos, gastos)
            }
        }
    }
}
