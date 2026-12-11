package mx.taller.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

// ---------- WhatsApp y plantillas ----------

fun abrirWhatsApp(ctx: Context, telefono: String, texto: String) {
    val d = telefono.filter { it.isDigit() }
    val intent = if (d.isBlank()) {
        Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, texto), null)
    } else {
        // 10 dígitos = número de México sin lada de país
        val num = if (d.length == 10) "52$d" else d
        Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$num?text=${Uri.encode(texto)}"))
    }
    ctx.startActivity(intent)
}

private fun plantillaCotizacion(u: PedidoUi) =
    "Hola ${u.pedido.cliente}, te comparto tu cotización: ${u.pedido.piezas} pza " +
        "(${u.pedido.proceso}${if (u.pedido.descripcion.isBlank()) "" else " – " + u.pedido.descripcion}). " +
        "Total ${u.pedido.precioCents.money()}. Para apartar tu fecha, anticipo sugerido de ${(u.pedido.precioCents / 2).money()}. ¡Gracias!"

private fun plantillaListo(u: PedidoUi) =
    "Hola ${u.pedido.cliente}, tu pedido ya está listo. " +
        if (u.saldo > 0) "Saldo pendiente: ${u.saldo.money()}. ¿Cuándo pasas por él?" else "Ya está pagado. ¿Cuándo pasas por él?"

private fun plantillaCobro(u: PedidoUi) =
    "Hola ${u.pedido.cliente}, te recuerdo el saldo pendiente de ${u.saldo.money()} de tu pedido. ¡Gracias!"

// ---------- Tarjeta de pedido ----------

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
        if (p.entrega != null) Text("Entrega: ${p.entrega.fechaCorta()}", color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (acciones != null) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), content = acciones)
    }
}

@Composable
private fun PedidoDetalle(
    ui: PedidoUi, telefono: String, tareas: List<Tarea>,
    vm: TallerViewModel, avisar: (String, () -> Unit) -> Unit,
) {
    val p = ui.pedido
    val ctx = LocalContext.current
    var abierto by remember { mutableStateOf(false) }
    var nuevoPaso by remember { mutableStateOf("") }

    Tarjeta {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(p.cliente.ifBlank { "Sin nombre" }, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Etiqueta(p.proceso, colorDe(p.proceso))
            Etiqueta(p.estado)
        }
        if (p.descripcion.isNotBlank()) Text(p.descripcion, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("${p.piezas} pza · Total ${p.precioCents.money()} · Saldo ${ui.saldo.money()}")
        if (p.entrega != null) Text("Entrega: ${p.entrega.fechaCorta()}", color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (tareas.isNotEmpty()) {
            val hechas = tareas.count { it.hecha }
            LinearProgressIndicator(progress = { hechas / tareas.size.toFloat() }, modifier = Modifier.fillMaxWidth())
            Text("Pasos: $hechas de ${tareas.size}", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val sig = Estados.siguiente(p.estado)
            if (sig != null) FilledTonalButton(onClick = {
                vm.cambiarEstado(p, sig)
                avisar("Pasó a «$sig»") { vm.cambiarEstado(p, p.estado) }
            }) { Text("Pasar a $sig") }
            if (ui.saldo > 0) OutlinedButton(onClick = {
                vm.cobrar(p.id, ui.saldo) { pagoId -> avisar("Cobrado ${ui.saldo.money()}") { vm.deshacerPago(pagoId) } }
            }) { Text("Cobrar saldo") }
        }
        TextButton(onClick = { abierto = !abierto }) { Text(if (abierto) "Ocultar detalles" else "Pasos y mensajes") }
        if (abierto) {
            Text("Pasos del pedido", fontWeight = FontWeight.SemiBold)
            tareas.forEach { t ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = t.hecha, onCheckedChange = { vm.marcarTarea(t) })
                    Text(t.texto, modifier = Modifier.weight(1f))
                    TextButton(onClick = { vm.borrarTarea(t.id) }) { Text("Quitar") }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Campo("Nuevo paso", nuevoPaso, { nuevoPaso = it }, Modifier.weight(1f), decimal = false)
                Button(enabled = nuevoPaso.isNotBlank(), onClick = { vm.agregarTarea(p.id, nuevoPaso.trim()); nuevoPaso = "" }) { Text("Añadir") }
            }
            Text(if (telefono.isBlank()) "Mensajes (sin teléfono: se elige la app al enviar)" else "Mensajes por WhatsApp a $telefono",
                fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                AssistChip(onClick = { abrirWhatsApp(ctx, telefono, plantillaCotizacion(ui)) }, label = { Text("Cotización") })
                AssistChip(onClick = { abrirWhatsApp(ctx, telefono, plantillaListo(ui)) }, label = { Text("Pedido listo") })
                AssistChip(onClick = { abrirWhatsApp(ctx, telefono, plantillaCobro(ui)) }, label = { Text("Cobro") })
                AssistChip(onClick = { compartirCotizacionPdf(ctx, ui) }, label = { Text("Cotización PDF") })
            }
        }
    }
}

// ---------- Pantalla ----------

private val modos = listOf("Lista", "Tablero", "Agenda", "Clientes")

@Composable
fun PedidosScreen(
    pedidos: List<PedidoUi>, clientes: List<Cliente>, tareas: List<Tarea>,
    vm: TallerViewModel, avisar: (String, () -> Unit) -> Unit,
) {
    var modo by remember { mutableStateOf("Lista") }
    var q by remember { mutableStateOf("") }
    val tel = clientes.associate { it.nombre.lowercase() to it.telefono }

    // Búsqueda general: cliente, descripción, máquina o estado.
    val filtrados = if (q.isBlank()) pedidos else pedidos.filter {
        val p = it.pedido
        listOf(p.cliente, p.descripcion, p.proceso, p.estado).any { t -> t.contains(q.trim(), ignoreCase = true) }
    }

    Pantalla("Pedidos") {
        item { Campo("Buscar cliente, pedido o máquina", q, { q = it }, Modifier.fillMaxWidth(), decimal = false) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                modos.forEach { m -> FilterChip(selected = m == modo, onClick = { modo = m }, label = { Text(m) }) }
            }
        }
        when (modo) {
            "Lista" -> {
                if (filtrados.isEmpty()) item {
                    Text(if (q.isBlank()) "Aún no hay pedidos. Crea uno desde Cotizar." else "Sin resultados.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                items(filtrados, key = { it.pedido.id }) { ui ->
                    PedidoDetalle(ui, tel[ui.pedido.cliente.lowercase()] ?: "", tareas.filter { it.pedidoId == ui.pedido.id }, vm, avisar)
                }
            }
            "Tablero" -> item { Tablero(filtrados, vm, avisar) }
            "Agenda" -> agenda(filtrados)
            else -> clientesLista(pedidos, clientes, q, vm)
        }
    }
}

@Composable
private fun Tablero(pedidos: List<PedidoUi>, vm: TallerViewModel, avisar: (String, () -> Unit) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
        Estados.orden.forEach { estado ->
            val col = pedidos.filter { it.pedido.estado == estado }
            Column(Modifier.width(230.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("$estado (${col.size})", fontWeight = FontWeight.Bold)
                col.forEach { ui ->
                    val p = ui.pedido
                    val sig = Estados.siguiente(p.estado)
                    Tarjeta {
                        Text(p.cliente.ifBlank { "Sin nombre" }, fontWeight = FontWeight.SemiBold)
                        Etiqueta(p.proceso, colorDe(p.proceso))
                        Text("${p.precioCents.money()} · saldo ${ui.saldo.money()}")
                        if (p.entrega != null) Text("Entrega ${p.entrega.fechaCorta()}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (sig != null) FilledTonalButton(onClick = {
                            vm.cambiarEstado(p, sig)
                            avisar("Pasó a «$sig»") { vm.cambiarEstado(p, p.estado) }
                        }) { Text("→ $sig") }
                    }
                }
                if (col.isEmpty()) Text("—", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.agenda(pedidos: List<PedidoUi>) {
    val pendientes = pedidos.filter { it.pedido.estado != Estados.ENTREGADO }
    val hoy = inicioDeDia()
    val conFecha = pendientes.filter { it.pedido.entrega != null }.sortedBy { it.pedido.entrega }
    val sinFecha = pendientes.filter { it.pedido.entrega == null }

    item { Text("Calendario de entregas", style = MaterialTheme.typography.titleMedium) }
    if (pendientes.isEmpty()) item { Text("No hay entregas pendientes.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
    conFecha.groupBy { inicioDeDia(it.pedido.entrega!!) }.forEach { (dia, lista) ->
        item(key = "dia$dia") {
            Tarjeta {
                val atrasado = dia < hoy
                Text(
                    (if (atrasado) "ATRASADO · " else if (dia == hoy) "HOY · " else "") + dia.fechaCorta(),
                    fontWeight = FontWeight.Bold,
                    color = if (atrasado) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                )
                lista.forEach {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Etiqueta(it.pedido.proceso, colorDe(it.pedido.proceso))
                        Text("${it.pedido.cliente} · ${it.pedido.estado}")
                    }
                }
            }
        }
    }
    if (sinFecha.isNotEmpty()) item(key = "sinfecha") {
        Tarjeta {
            Text("Sin fecha de entrega", fontWeight = FontWeight.Bold)
            sinFecha.forEach { Text("${it.pedido.cliente} · ${it.pedido.proceso}") }
        }
    }

    item { Text("Agenda por máquina", style = MaterialTheme.typography.titleMedium) }
    taller.Proceso.entries.forEach { pr ->
        val cola = pendientes.filter { it.pedido.proceso == pr.etiqueta }.sortedBy { it.pedido.entrega ?: Long.MAX_VALUE }
        item(key = "maq${pr.name}") {
            Tarjeta {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Etiqueta(pr.etiqueta, colorDe(pr.etiqueta)); Text("${cola.size} en cola")
                }
                cola.forEach {
                    Text("• ${it.pedido.cliente} (${it.pedido.estado})" + (it.pedido.entrega?.let { e -> " – ${e.fechaCorta()}" } ?: ""))
                }
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.clientesLista(
    pedidos: List<PedidoUi>, clientes: List<Cliente>, q: String, vm: TallerViewModel,
) {
    val nombres = (clientes.map { it.nombre } + pedidos.map { it.pedido.cliente })
        .filter { it.isNotBlank() }.distinctBy { it.lowercase() }
        .filter { q.isBlank() || it.contains(q.trim(), ignoreCase = true) }.sorted()
    if (nombres.isEmpty()) item { Text("Aún no hay clientes.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
    items(nombres, key = { it.lowercase() }) { nombre ->
        val suyos = pedidos.filter { it.pedido.cliente.equals(nombre, ignoreCase = true) }
        val tel = clientes.firstOrNull { it.nombre.equals(nombre, ignoreCase = true) }?.telefono ?: ""
        FichaCliente(nombre, tel, suyos, vm)
    }
}

@Composable
private fun FichaCliente(nombre: String, telefono: String, pedidos: List<PedidoUi>, vm: TallerViewModel) {
    val ctx = LocalContext.current
    var tel by remember(telefono) { mutableStateOf(telefono) }
    Tarjeta {
        Text(nombre, fontWeight = FontWeight.Bold)
        Text("${pedidos.size} pedido(s) · Comprado ${pedidos.sumOf { it.pedido.precioCents }.money()} · Debe ${pedidos.sumOf { it.saldo }.money()}")
        pedidos.take(3).forEach {
            Text("• ${it.pedido.proceso}: ${it.pedido.descripcion.ifBlank { "sin descripción" }} (${it.pedido.estado})",
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Campo("Teléfono", tel, { tel = it }, Modifier.weight(1f), decimal = false)
            Button(enabled = tel != telefono, onClick = { vm.guardarCliente(nombre, tel.trim()) }) { Text("Guardar") }
        }
        val debe = pedidos.sumOf { it.saldo }
        if (debe > 0) OutlinedButton(onClick = {
            abrirWhatsApp(ctx, tel, "Hola $nombre, te recuerdo el saldo pendiente de ${debe.money()}. ¡Gracias!")
        }) { Text("Recordar cobro por WhatsApp") }
    }
}
