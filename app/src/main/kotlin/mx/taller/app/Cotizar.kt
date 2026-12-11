package mx.taller.app

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import taller.*

private data class Entrada(val key: String, val etiqueta: String)

private fun camposDe(p: Proceso): List<Entrada> = when (p) {
    Proceso.LASER -> listOf(Entrada("largo", "Largo (cm)"), Entrada("ancho", "Ancho (cm)"),
        Entrada("min_proceso", "Min. láser"), Entrada("min_trabajo", "Min. trabajo"))
    Proceso.RESINA -> listOf(Entrada("ml", "Resina (ml)"), Entrada("horas", "Horas impresora"),
        Entrada("min_trabajo", "Min. lavado/curado/soportes"))
    Proceso.FILAMENTO -> listOf(Entrada("gramos", "Filamento (g)"), Entrada("horas", "Horas impresora"),
        Entrada("min_trabajo", "Min. soportes y acabado"))
    Proceso.PLOTTER -> listOf(Entrada("largo", "Largo (cm)"), Entrada("ancho", "Ancho (cm)"),
        Entrada("min_proceso", "Min. corte, depilado y colocación"))
}

@Composable
fun CotizarScreen(
    s: Map<String, Double>, vm: TallerViewModel,
    avisar: (String, () -> Unit) -> Unit, alCrear: () -> Unit,
) {
    val materiales by vm.materiales.collectAsStateWithLifecycle()
    var materialId by remember { mutableStateOf<Long?>(null) }
    var proceso by remember { mutableStateOf(Proceso.LASER) }
    val campos = remember { mutableStateMapOf<String, String>() }
    var piezas by remember { mutableStateOf("1") }
    var margen by remember { mutableStateOf("") }
    var cliente by remember { mutableStateOf("") }
    var descripcion by remember { mutableStateOf("") }
    var anticipo by remember { mutableStateOf("") }
    var telefono by remember { mutableStateOf("") }
    var dias by remember { mutableStateOf("") }
    var origen by remember { mutableStateOf<String?>(null) }

    fun v(k: String) = (campos[k] ?: "").num()
    fun r(k: String) = s.getValue(k) // pesos
    fun c(k: String) = r(k) * 100.0 // centavos

    val costoPieza = when (proceso) {
        Proceso.LASER -> Pricing.laser(LaserInput(v("largo"), v("ancho"), c("laser_material_cm2"), r("laser_merma"),
            v("min_proceso"), c("laser_min"), v("min_trabajo"), c("trabajo_min")))
        Proceso.RESINA -> Pricing.resina(ResinaInput(v("ml"), c("resina_ml"), r("resina_fallas"), v("horas"),
            c("resina_hora"), c("resina_consumibles"), v("min_trabajo"), c("trabajo_min")))
        Proceso.FILAMENTO -> Pricing.filamento(FilamentoInput(v("gramos"), c("filamento_gr"), r("filamento_fallas"),
            v("horas"), c("filamento_hora"), v("min_trabajo"), c("trabajo_min")))
        Proceso.PLOTTER -> Pricing.plotter(PlotterInput(v("largo"), v("ancho"), r("plotter_merma"), c("vinilo_cm2"),
            c("transfer_cm2"), v("min_proceso"), c("trabajo_min")))
    }
    val piezasN = piezas.num().toInt().coerceAtLeast(1)
    // Material que gastará el pedido (con merma/fallas) y horas de máquina, para inventario y mantenimiento.
    val consumo = piezasN * when (proceso) {
        Proceso.LASER -> v("largo") * v("ancho") * (1 + r("laser_merma") / 100)
        Proceso.RESINA -> v("ml") * (1 + r("resina_fallas") / 100)
        Proceso.FILAMENTO -> v("gramos") * (1 + r("filamento_fallas") / 100)
        Proceso.PLOTTER -> v("largo") * v("ancho") * (1 + r("plotter_merma") / 100)
    }
    val horas = piezasN * when (proceso) {
        Proceso.RESINA, Proceso.FILAMENTO -> v("horas")
        else -> v("min_proceso") / 60.0
    }
    val margenPct = if (margen.isBlank()) r("margen") else margen.num()
    val q = Pricing.cotizar(costoPieza, piezas.num().toInt(), margenPct)

    Pantalla("Cotizar") {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Proceso.entries.forEach { p ->
                    FilterChip(selected = p == proceso, onClick = { proceso = p }, label = { Text(p.etiqueta) })
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                camposDe(proceso).forEach { e ->
                    Campo(e.etiqueta, campos[e.key] ?: "", { campos[e.key] = it }, Modifier.fillMaxWidth())
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Campo("Piezas", piezas, { piezas = it }, Modifier.weight(1f))
                    Campo("Margen % (${r("margen").toInt()})", margen, { margen = it }, Modifier.weight(1f))
                }
            }
        }
        // El ticket: desglose arriba, total grande.
        item {
            Tarjeta {
                Text("Costo por pieza  ${q.costoPieza.money()}")
                Text("Precio por pieza  ${q.precioPieza.money()}")
                Text("Ganancia  ${q.ganancia.money()}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                HorizontalDivider()
                Text("Total", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(q.total.money(), fontSize = 34.sp, fontWeight = FontWeight.Bold)
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val deEsteProceso = materiales.filter { it.proceso == proceso.etiqueta }
                if (deEsteProceso.isNotEmpty()) {
                    Text("Material que se descuenta al entregar (opcional)", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        deEsteProceso.forEach { m ->
                            FilterChip(selected = materialId == m.id, onClick = { materialId = if (materialId == m.id) null else m.id },
                                label = { Text(m.nombre) })
                        }
                    }
                }
                Campo("Cliente", cliente, { cliente = it }, Modifier.fillMaxWidth(), decimal = false)
                Campo("Descripción del trabajo", descripcion, { descripcion = it }, Modifier.fillMaxWidth(), decimal = false)
                Campo("Teléfono / WhatsApp (opcional)", telefono, { telefono = it }, Modifier.fillMaxWidth(), decimal = false)
                Campo("Entrega en (días, opcional)", dias, { dias = it }, Modifier.fillMaxWidth())
                Text("¿Cómo llegó esta venta?", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    origenes.forEach { o ->
                        FilterChip(selected = origen == o, onClick = { origen = if (origen == o) null else o }, label = { Text(o) })
                    }
                }
                Campo("Anticipo ($)", anticipo, { anticipo = it }, Modifier.fillMaxWidth())
                Button(
                    enabled = q.total > 0 && cliente.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        val pedido = Pedido(
                            cliente = cliente.trim(), descripcion = descripcion.trim(), proceso = proceso.etiqueta,
                            piezas = q.piezas, costoCents = q.costoTotal, precioCents = q.total,
                            origen = origen,
                            materialId = materialId?.takeIf { id -> materiales.any { it.id == id && it.proceso == proceso.etiqueta } },
                            consumo = if (consumo > 0) consumo else null,
                            horasMaquina = if (horas > 0) horas else null,
                            entrega = if (dias.isBlank()) null else inicioDeDia() + dias.num().toLong() * DIA,
                        )
                        val anticipoCents = Math.round(anticipo.num() * 100)
                        vm.crearPedido(pedido, anticipoCents, telefono.trim()) { id ->
                            avisar("Pedido creado") { vm.deshacerPedido(id) }
                        }
                        cliente = ""; descripcion = ""; anticipo = ""; telefono = ""; dias = ""; origen = null; materialId = null; campos.clear()
                        alCrear()
                    },
                ) { Text("Crear pedido") }
                if (cliente.isBlank()) Text("Escribe el cliente para crear el pedido.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
            }
        }
    }
}
