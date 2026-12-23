package mx.taller.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

private class Mosaico(val clave: String, val icono: ImageVector, val detalle: String, val alerta: Boolean)

/** La pestaña Taller es un menú de mosaicos; al tocar uno se abre su sección con «‹ Taller» para volver. */
@Composable
fun TallerScreen(
    s: Map<String, Double>, vm: TallerViewModel, avisar: (String, () -> Unit) -> Unit,
    pedidos: List<PedidoUi>, pagos: List<Pago>, gastos: List<Gasto>,
    seccion: String?, alCambiarSeccion: (String?) -> Unit,
) {
    val prospectos by vm.prospectos.collectAsStateWithLifecycle()
    val perfiles by vm.perfiles.collectAsStateWithLifecycle()
    val capas by vm.capas.collectAsStateWithLifecycle()
    val ajustes by vm.ajustes.collectAsStateWithLifecycle()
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

    BackHandler(enabled = seccion != null) { alCambiarSeccion(null) }

    AnimatedContent(
        targetState = seccion,
        transitionSpec = {
            if (targetState != null)
                (slideInHorizontally(tween(300)) { it / 4 } + fadeIn(tween(240))) togetherWith
                    (slideOutHorizontally(tween(220)) { -it / 6 } + fadeOut(tween(140)))
            else
                (slideInHorizontally(tween(300)) { -it / 6 } + fadeIn(tween(240))) togetherWith
                    (slideOutHorizontally(tween(220)) { it / 4 } + fadeOut(tween(140)))
        },
        label = "taller",
    ) { sec ->
        if (sec == null) {
            val (ini, fin) = rangoMes(0)
            val hoyFin = inicioDeDia() + DIA
            val bajos = materiales.count { it.stock <= it.minimo }
            val tocanMant = mantenimientos.count { horasDeUso(it, pedidos) >= it.cadaHoras }
            val perdido = fallas.filter { it.fecha in ini until fin }.sumOf { it.costoCents }
            val publicar = publicaciones.count { it.estado != Contenido.PUBLICADO && it.fecha < hoyFin }
            val ventas = pedidos.filter { it.pedido.creado in ini until fin }.sumOf { it.pedido.precioCents }
            val meta = Math.round(s.getValue("meta_mes") * 100)
            val pct = if (meta > 0) (ventas * 100 / meta).toInt() else 0

            val ahora = System.currentTimeMillis()
            val tocan = prospectos.count { (it.proximo ?: Long.MAX_VALUE) <= ahora && !it.noContactar && it.etapa != taller.Etapas.PERDIDO }
            val mosaicos = listOf(
                Mosaico("Seguimiento", Icons.Default.Phone, if (tocan > 0) "Te toca escribir a $tocan" else "${prospectos.size} prospectos", tocan > 0),
                Mosaico("Inventario", Icons.Default.AccountBox, if (bajos > 0) "$bajos por comprar" else "Todo en orden", bajos > 0),
                Mosaico("Mantenimiento", Icons.Default.Build, if (tocanMant > 0) "$tocanMant por hacer" else "Al corriente", tocanMant > 0),
                Mosaico("Parámetros", Icons.Default.Create, if (perfiles.isEmpty()) "Velocidad y potencia por material" else "${perfiles.size} perfiles", false),
                Mosaico("Fallas", Icons.Default.Warning, "Perdido: ${perdido.money()}", false),
                Mosaico("Redes", Icons.Default.Share, if (publicar > 0) "$publicar para hoy" else "Sin pendientes", publicar > 0),
                Mosaico("Ferias", Icons.Default.Place, "${ferias.size} registradas", false),
                Mosaico("Ideas", Icons.Default.Star, "${ideas.size} ideas · ${disenos.size} archivos", false),
                Mosaico("Reporte", Icons.Default.Info, "Meta del mes: $pct %", false),
                Mosaico("Ajustes", Icons.Default.Settings, "Tarifas, respaldo y avisos", false),
            )
            Pantalla("Taller", subtitulo = "Todo lo que apoya tus pedidos") {
                items(mosaicos.chunked(2), key = { fila -> fila.first().clave }) { fila ->
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth()) {
                        fila.forEach { m -> TarjetaMosaico(m, Modifier.weight(1f)) { alCambiarSeccion(m.clave) } }
                        if (fila.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        } else {
            CompositionLocalProvider(LocalAtras provides { alCambiarSeccion(null) }) {
                when (sec) {
                    "Seguimiento" -> SeguimientoScreen(prospectos, vm, avisar)
                    "Parámetros" -> ParametrosScreen(perfiles, capas, ajustes, vm, avisar)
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
}

@Composable
private fun TarjetaMosaico(m: Mosaico, modifier: Modifier, alTocar: () -> Unit) {
    val fuente = remember { MutableInteractionSource() }
    val forma = RoundedCornerShape(24.dp)
    val sobre = if (m.alerta) Color.White else MaterialTheme.colorScheme.onSurface
    val suave = if (m.alerta) Color.White.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier.height(138.dp).pulsable(fuente, 0.96f)
            .shadow(if (m.alerta) 10.dp else 5.dp, forma, ambientColor = Color(0xFF1E4A7A), spotColor = Color(0xFF1E4A7A))
            .clip(forma)
            .background(if (m.alerta) GradDestacado else androidx.compose.ui.graphics.Brush.linearGradient(listOf(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.surface)))
            .clickable(interactionSource = fuente, indication = null, onClick = alTocar)
            .padding(16.dp),
    ) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            BurbujaIcono(if (m.alerta) Color.White.copy(alpha = 0.18f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)) {
                Icon(m.icono, contentDescription = null, tint = if (m.alerta) Color.White else MaterialTheme.colorScheme.primary)
            }
            Column {
                Text(m.clave, color = sobre, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text(m.detalle, color = suave, fontSize = 13.sp, maxLines = 2)
            }
        }
    }
}
