package mx.taller.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun HoyScreen(
    pedidos: List<PedidoUi>, gastos: List<Gasto>, pagos: List<Pago>, recordatorios: List<Recordatorio>,
    vm: TallerViewModel, avisar: (String, () -> Unit) -> Unit, irA: (String) -> Unit, irSeccion: (String) -> Unit,
) {
    val activos = pedidos.filter { it.pedido.estado != Estados.ENTREGADO }
    val porCobrar = pedidos.sumOf { it.saldo }
    val mes = inicioDeMes()
    val ganancia = pagos.filter { it.fecha >= mes }.sumOf { it.montoCents } -
        gastos.filter { it.fecha >= mes }.sumOf { it.montoCents }
    val finDeHoy = inicioDeDia() + DIA
    val paraHoy = activos.filter { (it.pedido.entrega ?: Long.MAX_VALUE) < finDeHoy }
    val pendientes = recordatorios.filter { !it.hecho }
    val publicaciones by vm.publicaciones.collectAsStateWithLifecycle()
    val prospectos by vm.prospectos.collectAsStateWithLifecycle()
    val ahora = System.currentTimeMillis()
    val tocaEscribir = prospectos.filter {
        (it.proximo ?: Long.MAX_VALUE) <= ahora && !it.noContactar && it.etapa != taller.Etapas.PERDIDO
    }
    val deAurora by vm.anotacionesAurora.collectAsStateWithLifecycle()
    val auroraHoy = deAurora.filter { it.cuando >= inicioDeDia() }
    val paraPublicar = publicaciones.filter { it.estado != Contenido.PUBLICADO && it.fecha < finDeHoy }

    var titulo by remember { mutableStateOf("") }
    var dias by remember { mutableStateOf("0") }
    var repite by remember { mutableStateOf("") }

    Pantalla("Hoy", subtitulo = System.currentTimeMillis().fechaCorta().replaceFirstChar { it.uppercase() }) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Dato("Por cobrar", porCobrar.money(), Modifier.weight(1f))
                Dato("Ganancia del mes", ganancia.money(), Modifier.weight(1f), destacado = true)
            }
        }
        // Lo que Aurora anotó hoy, claro y con «Deshacer» (docs/aurora.md).
        if (auroraHoy.isNotEmpty()) item {
            Tarjeta {
                Text("Anotado por Aurora hoy", fontWeight = FontWeight.Bold)
                auroraHoy.forEach { a ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(a.texto)
                            Text(horaCorta(a.cuando), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = {
                            vm.deshacerAurora(a) { ok -> avisar(if (ok) "Deshecho: ${a.texto}" else "Ya no se podía deshacer.") {} }
                        }) { Text("Deshacer") }
                    }
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()) {
                Text("Entregas de hoy y atrasadas (${paraHoy.size})", style = MaterialTheme.typography.titleMedium)
                Button(onClick = { irA("COTIZAR") }) { Text("Cotizar") }
            }
        }
        if (paraHoy.isEmpty()) item {
            Text("Nada vence hoy.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(paraHoy, key = { "e${it.pedido.id}" }) { PedidoTarjeta(it, acciones = null) }

        if (tocaEscribir.isNotEmpty()) {
            item {
                Tarjeta {
                    Text("Te toca escribir a ${tocaEscribir.size} cliente(s)", fontWeight = FontWeight.Bold)
                    Text(tocaEscribir.take(4).joinToString(", ") { it.nombre.substringBefore(' ') },
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(onClick = { irSeccion("Seguimiento") }) { Text("Abrir seguimiento") }
                }
            }
        }
        if (paraPublicar.isNotEmpty()) {
            item { Text("Publicar hoy (${paraPublicar.size})", style = MaterialTheme.typography.titleMedium) }
            items(paraPublicar, key = { "p${it.id}" }) { p ->
                Tarjeta {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(p.titulo, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Etiqueta(p.plataforma); Etiqueta(p.estado)
                    }
                    FilledTonalButton(onClick = {
                        vm.guardar(p.copy(estado = Contenido.PUBLICADO))
                        avisar("Publicado: ${p.titulo}") { vm.guardar(p) }
                    }) { Text("Ya publiqué") }
                }
            }
        }
        item { Text("Recordatorios", style = MaterialTheme.typography.titleMedium) }
        if (pendientes.isEmpty()) item { Text("Sin recordatorios.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(pendientes, key = { "r${it.id}" }) { r ->
            val vencido = r.fecha < finDeHoy
            Tarjeta {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(r.titulo, fontWeight = FontWeight.SemiBold)
                        Text((if (vencido) "Hoy o atrasado · " else "") + r.fecha.fechaCorta() +
                            (if (r.repite.isNotBlank()) " · se repite ${r.repite.lowercase()}" else ""),
                            color = if (vencido) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    FilledTonalButton(onClick = {
                        vm.completarRecordatorio(r)
                        avisar("Hecho: ${r.titulo}") { vm.restaurarRecordatorio(r) }
                    }) { Text("Hecho") }
                    TextButton(onClick = { vm.borrarRecordatorio(r.id) }) { Text("Quitar") }
                }
            }
        }
        item {
            Tarjeta {
                Text("Nuevo recordatorio", fontWeight = FontWeight.SemiBold)
                Campo("Qué hay que hacer (cobro, limpieza, pedir material…)", titulo, { titulo = it }, Modifier.fillMaxWidth(), decimal = false)
                Campo("¿En cuántos días? (0 = hoy)", dias, { dias = it }, Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("" to "No se repite", "Semanal" to "Semanal", "Mensual" to "Mensual").forEach { (v, et) ->
                        FilterChip(selected = repite == v, onClick = { repite = v }, label = { Text(et) })
                    }
                }
                Button(enabled = titulo.isNotBlank(), onClick = {
                    vm.agregarRecordatorio(titulo.trim(), dias.num().toInt().coerceAtLeast(0), repite)
                    titulo = ""; dias = "0"
                }) { Text("Guardar recordatorio") }
            }
        }
    }
}

private val fmtHora = java.text.SimpleDateFormat("HH:mm", java.util.Locale("es", "MX"))
private fun horaCorta(t: Long): String = fmtHora.format(java.util.Date(t))
