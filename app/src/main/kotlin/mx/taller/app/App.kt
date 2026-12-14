package mx.taller.app

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch

private enum class Destino(val etiqueta: String, val icono: ImageVector) {
    HOY("Hoy", Icons.Default.Home),
    PEDIDOS("Pedidos", Icons.Default.DateRange),
    COTIZAR("Cotizar", Icons.Default.Add),
    DINERO("Dinero", Icons.Default.ShoppingCart),
    TALLER("Taller", Icons.Default.Build),
}

@Composable
fun TallerApp(vm: TallerViewModel = viewModel()) {
    var destino by remember { mutableStateOf(Destino.HOY) }
    var seccionTaller by rememberSaveable { mutableStateOf<String?>(null) }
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
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = {
            SnackbarHost(snackbar) { data ->
                Snackbar(
                    data, shape = RoundedCornerShape(18.dp),
                    containerColor = Color(0xFF14355A), contentColor = Color.White, actionColor = Color(0xFF6FA8E8),
                )
            }
        },
        bottomBar = { BarraInferior(destino) { destino = it } },
    ) { pad ->
        Box(Modifier.padding(bottom = pad.calculateBottomPadding()).fillMaxSize()) {
            AnimatedContent(
                targetState = destino,
                transitionSpec = {
                    val dir = if (targetState.ordinal > initialState.ordinal) 1 else -1
                    (slideInHorizontally(tween(300)) { it / 7 * dir } + fadeIn(tween(240))) togetherWith
                        (slideOutHorizontally(tween(200)) { -it / 9 * dir } + fadeOut(tween(140)))
                },
                label = "pestana",
            ) { d ->
                when (d) {
                    Destino.HOY -> HoyScreen(pedidos, gastos, pagos, recordatorios, vm, avisar,
                        irA = { destino = Destino.valueOf(it) }, irSeccion = { seccionTaller = it; destino = Destino.TALLER })
                    Destino.PEDIDOS -> PedidosScreen(pedidos, clientes, tareas, vm, avisar)
                    Destino.COTIZAR -> CotizarScreen(settings, vm, avisar, alCrear = { destino = Destino.PEDIDOS })
                    Destino.DINERO -> DineroScreen(pedidos, pagos, gastos, gastosFijos, vm, avisar)
                    Destino.TALLER -> TallerScreen(settings, vm, avisar, pedidos, pagos, gastos, seccionTaller) { seccionTaller = it }
                }
            }
        }
    }
}

/** Barra flotante de solo íconos, con Cotizar como botón central elevado. */
@Composable
private fun BarraInferior(actual: Destino, alElegir: (Destino) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Box(
        Modifier.fillMaxWidth().navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = 10.dp).height(88.dp),
    ) {
        Surface(
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(66.dp),
            shape = RoundedCornerShape(33.dp), color = cs.surface, shadowElevation = 14.dp,
        ) {
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Destino.entries.forEach { d ->
                    if (d == Destino.COTIZAR) Spacer(Modifier.weight(1f))
                    else ItemBarra(d, d == actual, Modifier.weight(1f)) { alElegir(d) }
                }
            }
        }
        BotonCentral(actual == Destino.COTIZAR, Modifier.align(Alignment.TopCenter)) { alElegir(Destino.COTIZAR) }
    }
}

@Composable
private fun ItemBarra(d: Destino, activo: Boolean, modifier: Modifier, alTocar: () -> Unit) {
    val fuente = remember { MutableInteractionSource() }
    val tinte by animateColorAsState(if (activo) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, tween(220), label = "tinte")
    val escala by animateFloatAsState(if (activo) 1.18f else 1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), label = "escala")
    val ancho by animateDpAsState(if (activo) 20.dp else 0.dp, spring(Spring.DampingRatioLowBouncy), label = "ancho")
    Column(
        modifier.fillMaxHeight().clickable(interactionSource = fuente, indication = null, onClick = alTocar).pulsable(fuente, 0.9f),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Icon(d.icono, contentDescription = d.etiqueta, tint = tinte,
            modifier = Modifier.size(26.dp).graphicsLayer { scaleX = escala; scaleY = escala })
        Spacer(Modifier.height(5.dp))
        Box(Modifier.height(4.dp).width(ancho).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
    }
}

@Composable
private fun BotonCentral(activo: Boolean, modifier: Modifier, alTocar: () -> Unit) {
    val fuente = remember { MutableInteractionSource() }
    val giro by animateFloatAsState(if (activo) 90f else 0f, spring(Spring.DampingRatioMediumBouncy), label = "giro")
    val aro by animateColorAsState(if (activo) Color.White else Color.Transparent, tween(220), label = "aro")
    Box(
        modifier.size(66.dp).pulsable(fuente, 0.9f)
            .shadow(16.dp, CircleShape, ambientColor = Color(0xFF1E4A7A), spotColor = Color(0xFF1E4A7A))
            .clip(CircleShape).background(GradAccion).border(3.dp, aro, CircleShape)
            .clickable(interactionSource = fuente, indication = null, onClick = alTocar),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Default.Add, contentDescription = "Cotizar", tint = Color.White,
            modifier = Modifier.size(32.dp).graphicsLayer { rotationZ = giro })
    }
}
