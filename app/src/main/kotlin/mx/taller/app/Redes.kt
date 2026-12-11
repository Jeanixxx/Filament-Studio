package mx.taller.app

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

private val plataformas = listOf("Instagram", "Facebook", "TikTok", "WhatsApp")

/** Días que faltan para la próxima vez que cae la temporada (0 = hoy). */
fun diasParaTemporada(p: Promocion): Long {
    val hoy = LocalDate.now()
    var d = LocalDate.of(hoy.year, p.mes, p.dia)
    if (d.isBefore(hoy)) d = d.plusYears(1)
    return ChronoUnit.DAYS.between(hoy, d)
}

private fun proximaFecha(p: Promocion): Long {
    val d = LocalDate.now().plusDays(diasParaTemporada(p))
    return d.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
}

private val modosRedes = listOf("Tablero", "Calendario", "Textos", "Temporadas")

@Composable
fun RedesScreen(
    publicaciones: List<Publicacion>, textos: List<Texto>, promociones: List<Promocion>,
    vm: TallerViewModel, avisar: (String, () -> Unit) -> Unit,
) {
    var modo by remember { mutableStateOf("Tablero") }
    var titulo by remember { mutableStateOf("") }
    var plataforma by remember { mutableStateOf(plataformas.first()) }
    var dias by remember { mutableStateOf("0") }
    var material by remember { mutableStateOf("") }
    val hoy = inicioDeDia()

    Pantalla("Redes") {
        item {
            Text("La app te recuerda publicar; tú publicas desde tu teléfono.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                modosRedes.forEach { m -> FilterChip(selected = m == modo, onClick = { modo = m }, label = { Text(m) }) }
            }
        }
        if (modo == "Tablero" || modo == "Calendario") item {
            Tarjeta {
                Text("Nueva publicación", fontWeight = FontWeight.SemiBold)
                Campo("Título o idea", titulo, { titulo = it }, Modifier.fillMaxWidth(), decimal = false)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    plataformas.forEach { p -> FilterChip(selected = p == plataforma, onClick = { plataforma = p }, label = { Text(p) }) }
                }
                Campo("Publicar en cuántos días (0 = hoy)", dias, { dias = it }, Modifier.fillMaxWidth())
                Campo("Dónde están las fotos/videos (opcional)", material, { material = it }, Modifier.fillMaxWidth(), decimal = false)
                Button(enabled = titulo.isNotBlank(), onClick = {
                    vm.guardar(Publicacion(titulo = titulo.trim(), plataforma = plataforma,
                        fecha = hoy + dias.num().toLong().coerceAtLeast(0) * DIA, material = material.trim()))
                    titulo = ""; dias = "0"; material = ""
                }) { Text("Guardar publicación") }
            }
        }
        when (modo) {
            "Tablero" -> item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    Contenido.orden.forEach { estado ->
                        val col = publicaciones.filter { it.estado == estado }
                        Column(Modifier.width(230.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("$estado (${col.size})", fontWeight = FontWeight.Bold)
                            col.forEach { p ->
                                val sig = Contenido.siguiente(p.estado)
                                Tarjeta {
                                    Text(p.titulo, fontWeight = FontWeight.SemiBold)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { Etiqueta(p.plataforma) }
                                    Text(p.fecha.fechaCorta(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (p.material.isNotBlank()) Text(p.material, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (sig != null) FilledTonalButton(onClick = {
                                        vm.guardar(p.copy(estado = sig)); avisar("Pasó a «$sig»") { vm.guardar(p) }
                                    }) { Text("→ $sig") }
                                    TextButton(onClick = { vm.borrar(p); avisar("Publicación borrada") { vm.guardar(p) } }) { Text("Borrar") }
                                }
                            }
                            if (col.isEmpty()) Text("—", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            "Calendario" -> {
                val pend = publicaciones.filter { it.estado != Contenido.PUBLICADO }
                if (pend.isEmpty()) item { Text("No hay publicaciones pendientes.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                items(pend, key = { "c${it.id}" }) { p ->
                    val atrasada = p.fecha < hoy
                    Tarjeta {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(Modifier.weight(1f)) {
                                Text(p.titulo, fontWeight = FontWeight.Bold)
                                Text((if (atrasada) "ATRASADA · " else if (p.fecha == hoy) "HOY · " else "") + p.fecha.fechaCorta(),
                                    color = if (atrasada) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Etiqueta(p.plataforma); Etiqueta(p.estado)
                        }
                        FilledTonalButton(onClick = {
                            vm.guardar(p.copy(estado = Contenido.PUBLICADO)); avisar("Publicado") { vm.guardar(p) }
                        }) { Text("Ya publiqué") }
                    }
                }
            }
            "Textos" -> textosLista(textos, vm, avisar)
            else -> temporadas(promociones, vm, avisar)
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.textosLista(
    textos: List<Texto>, vm: TallerViewModel, avisar: (String, () -> Unit) -> Unit,
) {
    item { TextoNuevo(vm) }
    items(textos, key = { "t${it.id}" }) { t ->
        val portapapeles = LocalClipboardManager.current
        Tarjeta {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(t.titulo, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Etiqueta(t.tipo)
            }
            Text(t.contenido, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = {
                    portapapeles.setText(AnnotatedString(t.contenido)); avisar("Copiado, pégalo al publicar") {}
                }) { Text("Copiar") }
                TextButton(onClick = { vm.borrar(t); avisar("Texto borrado") { vm.guardar(t) } }) { Text("Borrar") }
            }
        }
    }
}

@Composable
private fun TextoNuevo(vm: TallerViewModel) {
    var titulo by remember { mutableStateOf("") }
    var contenido by remember { mutableStateOf("") }
    var tipo by remember { mutableStateOf("Texto") }
    Tarjeta {
        Text("Nuevo texto o hashtags", fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Texto", "Hashtags").forEach { t -> FilterChip(selected = t == tipo, onClick = { tipo = t }, label = { Text(t) }) }
        }
        Campo("Título (ej. Descripción llaveros)", titulo, { titulo = it }, Modifier.fillMaxWidth(), decimal = false)
        OutlinedTextField(value = contenido, onValueChange = { contenido = it }, label = { Text("Contenido") },
            minLines = 3, modifier = Modifier.fillMaxWidth())
        Button(enabled = titulo.isNotBlank() && contenido.isNotBlank(), onClick = {
            vm.guardar(Texto(titulo = titulo.trim(), contenido = contenido.trim(), tipo = tipo)); titulo = ""; contenido = ""
        }) { Text("Guardar") }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.temporadas(
    promociones: List<Promocion>, vm: TallerViewModel, avisar: (String, () -> Unit) -> Unit,
) {
    item {
        Text("Cada temporada te avisa con anticipación para que prepares inventario, diseños y publicaciones.",
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (promociones.isEmpty()) item {
        Button(onClick = {
            listOf(Promocion(nombre = "Día de Reyes", mes = 1, dia = 6), Promocion(nombre = "San Valentín", mes = 2, dia = 14),
                Promocion(nombre = "Día de las Madres", mes = 5, dia = 10), Promocion(nombre = "Día del Padre", mes = 6, dia = 21),
                Promocion(nombre = "Día de Muertos", mes = 11, dia = 2), Promocion(nombre = "Navidad", mes = 12, dia = 25))
                .forEach { vm.guardar(it) }
        }) { Text("Agregar temporadas sugeridas") }
    }
    items(promociones.sortedBy { diasParaTemporada(it) }, key = { "pr${it.id}" }) { p ->
        val faltan = diasParaTemporada(p)
        val preparar = faltan <= p.anticipoDias
        Tarjeta {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(p.nombre, fontWeight = FontWeight.Bold)
                    Text("${proximaFecha(p).fechaCorta()} · faltan $faltan días", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (preparar) Etiqueta("Hora de preparar", MaterialTheme.colorScheme.error)
            }
            var notas by remember(p.notas) { mutableStateOf(p.notas) }
            Campo("Plan (ofertas, productos, diseños)", notas, { notas = it }, Modifier.fillMaxWidth(), decimal = false)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (notas != p.notas) FilledTonalButton(onClick = { vm.guardar(p.copy(notas = notas.trim())) }) { Text("Guardar plan") }
                TextButton(onClick = { vm.borrar(p); avisar("Temporada quitada") { vm.guardar(p) } }) { Text("Quitar") }
            }
        }
    }
}
