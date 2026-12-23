package mx.taller.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

private val modosLaser = listOf("Line", "Fill", "Fill+Line", "Offset Fill", "Image")

private val sugerencias = mapOf(
    "Láser" to listOf("Pasadas", "Foco / altura (mm)", "Intervalo de líneas (mm)"),
    "Resina" to listOf("Exposición base (s)", "Exposición por capa (s)", "Altura de capa (mm)", "Capas base", "Curado (min)"),
    "Filamento" to listOf("Temp. boquilla (°C)", "Temp. cama (°C)", "Velocidad (mm/s)", "Retracción (mm)", "Ventilador (%)"),
    "Plotter" to listOf("Fuerza (g)", "Velocidad (cm/s)", "Offset de cuchilla", "Pasadas", "Tipo de vinil"),
)

/** 6000 -> «6,000»; 90 -> «90»; 92.5 -> «92.5». */
fun Double.miles(): String =
    String.format(Locale.US, if (this == Math.floor(this)) "%,.0f" else "%,.1f", this)

private fun colorDeHex(hex: String): Color =
    try { Color(android.graphics.Color.parseColor(hex)) } catch (e: Exception) { Color.Gray }

/** Perfiles de parámetros por máquina y material. Para el láser replica el panel Cuts / Layers de LightBurn. */
@Composable
fun ParametrosScreen(
    perfiles: List<Perfil>, capas: List<Capa>, ajustes: List<Ajuste>,
    vm: TallerViewModel, avisar: (String, () -> Unit) -> Unit,
) {
    var filtro by remember { mutableStateOf("Todos") }
    var creando by remember { mutableStateOf(false) }
    val visibles = perfiles.filter { filtro == "Todos" || it.proceso == filtro }

    Pantalla("Parámetros", subtitulo = "Velocidad, potencia y ajustes por material") {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                (listOf("Todos") + procesos).forEach { f -> FilterChip(selected = f == filtro, onClick = { filtro = f }, label = { Text(f) }) }
            }
        }
        item {
            if (creando) NuevoPerfil(vm, filtro, alTerminar = { creando = false })
            else Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                Button(onClick = { creando = true }) { Text("+ Nuevo perfil") }
                if (perfiles.isEmpty()) OutlinedButton(onClick = { vm.cargarPerfilDeLightBurn() }) { Text("Cargar mis capas de LightBurn") }
            }
        }
        if (visibles.isEmpty()) item {
            Text("Aún no hay perfiles. Guarda aquí la velocidad y potencia de cada material para no buscarlas en el software.",
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(visibles, key = { it.id }) { p ->
            PerfilTarjeta(p, capas.filter { it.perfilId == p.id }, ajustes.filter { it.perfilId == p.id }, vm, avisar)
        }
    }
}

@Composable
private fun NuevoPerfil(vm: TallerViewModel, filtro: String, alTerminar: () -> Unit) {
    var proceso by remember { mutableStateOf(if (filtro in procesos) filtro else "Láser") }
    var nombre by remember { mutableStateOf("") }
    var notas by remember { mutableStateOf("") }
    Tarjeta {
        Text("Nuevo perfil", fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            procesos.forEach { p -> FilterChip(selected = p == proceso, onClick = { proceso = p }, label = { Text(p) }) }
        }
        Campo("Material (ej. MDF 3 mm, Resina gris)", nombre, { nombre = it }, Modifier.fillMaxWidth(), decimal = false)
        Campo("Notas (opcional)", notas, { notas = it }, Modifier.fillMaxWidth(), decimal = false)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = nombre.isNotBlank(), onClick = {
                vm.nuevoPerfil(Perfil(proceso = proceso, nombre = nombre.trim(), notas = notas.trim())); alTerminar()
            }) { Text("Crear") }
            TextButton(onClick = alTerminar) { Text("Cancelar") }
        }
    }
}

@Composable
private fun PerfilTarjeta(p: Perfil, capas: List<Capa>, ajustes: List<Ajuste>, vm: TallerViewModel, avisar: (String, () -> Unit) -> Unit) {
    var editandoCapa by remember { mutableStateOf<Long?>(null) }
    var nuevaCapa by remember { mutableStateOf(false) }
    var nombre by remember(p.id) { mutableStateOf(p.nombre) }
    var unidad by remember(p.id) { mutableStateOf(p.unidad) }
    var aNombre by remember { mutableStateOf("") }
    var aValor by remember { mutableStateOf("") }

    Tarjeta {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(p.nombre, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Etiqueta(p.proceso, colorDe(p.proceso))
        }
        if (p.notas.isNotBlank()) Text(p.notas, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)

        if (p.proceso == "Láser") {
            Text("Capas (Velocidad / Potencia %, en ${p.unidad})", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            if (capas.isEmpty()) Text("Sin capas todavía.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            capas.forEach { c ->
                if (editandoCapa == c.id) EditarCapa(c, vm, avisar) { editandoCapa = null }
                else FilaCapa(c) { editandoCapa = c.id }
            }
            if (nuevaCapa) EditarCapa(Capa(perfilId = p.id, etiqueta = "C%02d".format(capas.size + 1), capa = "%02d".format(capas.size + 1),
                color = "#0000FF", modo = "Line", velocidad = 0.0, potencia = 0.0), vm, avisar, esNueva = true) { nuevaCapa = false }
            else TextButton(onClick = { nuevaCapa = true }) { Text("+ Capa") }
        }

        if (ajustes.isNotEmpty() || p.proceso != "Láser") Text("Ajustes", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        ajustes.forEach { a ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(a.nombre, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(a.valor, fontWeight = FontWeight.SemiBold)
                TextButton(onClick = { vm.borrar(a); avisar("Ajuste quitado") { vm.guardar(a) } }) { Text("Quitar") }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            (sugerencias[p.proceso] ?: emptyList()).filter { s -> ajustes.none { it.nombre == s } }.forEach { s ->
                AssistChip(onClick = { aNombre = s }, label = { Text(s) })
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Campo("Ajuste", aNombre, { aNombre = it }, Modifier.weight(1.4f), decimal = false)
            Campo("Valor", aValor, { aValor = it }, Modifier.weight(1f), decimal = false)
        }
        if (aNombre.isNotBlank() && aValor.isNotBlank()) FilledTonalButton(onClick = {
            vm.guardar(Ajuste(perfilId = p.id, nombre = aNombre.trim(), valor = aValor.trim())); aNombre = ""; aValor = ""
        }) { Text("Guardar ajuste") }

        HorizontalDivider()
        Campo("Material", nombre, { nombre = it }, Modifier.fillMaxWidth(), decimal = false)
        if (p.proceso == "Láser") Campo("Unidad de velocidad (mm/min o mm/s)", unidad, { unidad = it }, Modifier.fillMaxWidth(), decimal = false)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (nombre != p.nombre || unidad != p.unidad) FilledTonalButton(
                enabled = nombre.isNotBlank(),
                onClick = { vm.guardar(p.copy(nombre = nombre.trim(), unidad = unidad.trim().ifBlank { "mm/min" })) },
            ) { Text("Guardar cambios") }
            TextButton(onClick = {
                vm.borrarPerfil(p); avisar("Perfil borrado") { vm.restaurarPerfil(p, capas, ajustes) }
            }) { Text("Borrar perfil") }
        }
    }
}

/** Una fila como en LightBurn: color y número de capa, modo, velocidad / potencia, salida y aire. */
@Composable
private fun FilaCapa(c: Capa, alEditar: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            Modifier.size(width = 40.dp, height = 28.dp).clip(RoundedCornerShape(6.dp)).background(colorDeHex(c.color)),
            contentAlignment = Alignment.Center,
        ) { Text(c.capa, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
        Column(Modifier.weight(1f)) {
            Text("${c.etiqueta} · ${c.modo}", fontWeight = FontWeight.SemiBold)
            Text("${c.velocidad.miles()} / ${c.potencia.miles()} %", fontSize = 15.sp)
        }
        Etiqueta(if (c.salida) "Salida" else "Sin salida", if (c.salida) Color(0xFF2E7D4F) else MaterialTheme.colorScheme.onSurfaceVariant)
        if (c.aire) Etiqueta("Aire")
        TextButton(onClick = alEditar) { Text("Editar") }
    }
}

@Composable
private fun EditarCapa(c: Capa, vm: TallerViewModel, avisar: (String, () -> Unit) -> Unit, esNueva: Boolean = false, alTerminar: () -> Unit) {
    var etiqueta by remember(c.id) { mutableStateOf(c.etiqueta) }
    var capa by remember(c.id) { mutableStateOf(c.capa) }
    var modo by remember(c.id) { mutableStateOf(c.modo) }
    var vel by remember(c.id) { mutableStateOf(if (c.velocidad > 0) c.velocidad.limpio() else "") }
    var pot by remember(c.id) { mutableStateOf(if (c.potencia > 0) c.potencia.limpio() else "") }
    var salida by remember(c.id) { mutableStateOf(c.salida) }
    var aire by remember(c.id) { mutableStateOf(c.aire) }
    var color by remember(c.id) { mutableStateOf(c.color) }
    val colores = listOf("#0000FF", "#00264D", "#FF0000", "#00C800", "#FF8800", "#9C27B0", "#00BCD4", "#FFD400")

    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.primary.copy(alpha = 0.07f)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Campo("Capa (C01)", etiqueta, { etiqueta = it }, Modifier.weight(1f), decimal = false)
                Campo("N.º (00-29)", capa, { capa = it }, Modifier.weight(1f), decimal = false)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                modosLaser.forEach { m -> FilterChip(selected = m == modo, onClick = { modo = m }, label = { Text(m) }) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Campo("Velocidad", vel, { vel = it }, Modifier.weight(1f))
                Campo("Potencia %", pot, { pot = it }, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                colores.forEach { hex ->
                    Box(
                        Modifier.size(if (hex == color) 36.dp else 30.dp).clip(RoundedCornerShape(50)).background(colorDeHex(hex))
                            .then(if (hex == color) Modifier.background(colorDeHex(hex)) else Modifier)
                            .clickableSinRipple { color = hex },
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = salida, onCheckedChange = { salida = it }); Text("Salida")
                Spacer(Modifier.width(16.dp))
                Checkbox(checked = aire, onCheckedChange = { aire = it }); Text("Aire")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                Button(enabled = etiqueta.isNotBlank(), onClick = {
                    vm.guardar(c.copy(etiqueta = etiqueta.trim(), capa = capa.trim(), modo = modo, velocidad = vel.num(),
                        potencia = pot.num().coerceIn(0.0, 100.0), salida = salida, aire = aire, color = color))
                    alTerminar()
                }) { Text("Guardar") }
                TextButton(onClick = alTerminar) { Text("Cancelar") }
                if (!esNueva) TextButton(onClick = { vm.borrar(c); avisar("Capa quitada") { vm.guardar(c) }; alTerminar() }) { Text("Quitar capa") }
            }
        }
    }
}

private fun Modifier.clickableSinRipple(onClick: () -> Unit): Modifier = this.then(
    Modifier.clickable(interactionSource = MutableInteractionSource(), indication = null, onClick = onClick)
)
