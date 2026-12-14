package mx.taller.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import taller.Cadencia
import taller.Calor
import taller.Etapas
import taller.Plantillas
import java.text.SimpleDateFormat
import java.time.ZoneId
import java.util.Date
import java.util.Locale

private val fmtHora = SimpleDateFormat("EEE d MMM, HH:mm", Locale("es", "MX"))
private fun Long.fechaHora(): String = fmtHora.format(Date(this))

private val vistas = listOf("Hoy", "Atrasados", "Semana", "Enfriándose", "Tablero")

/**
 * Asistente de seguimiento por WhatsApp: te dice a quién escribirle, te da el mensaje listo y abre el chat.
 * La app NUNCA envía nada: tú das enviar en WhatsApp y marcas «Hecho».
 */
@Composable
fun SeguimientoScreen(prospectos: List<Prospecto>, vm: TallerViewModel, avisar: (String, () -> Unit) -> Unit) {
    var vista by remember { mutableStateOf("Hoy") }
    var abierto by remember { mutableStateOf<Long?>(null) }
    val hoyIni = inicioDeDia()
    val hoyFin = hoyIni + DIA

    val activos = prospectos.filter { it.etapa != Etapas.PERDIDO && !it.noContactar }
    fun cae(p: Prospecto, desde: Long, hasta: Long) = p.proximo?.let { it in desde until hasta } == true
    val hoy = activos.filter { cae(it, hoyIni, hoyFin) }
    val atrasados = activos.filter { cae(it, Long.MIN_VALUE, hoyIni) }
    val semana = activos.filter { cae(it, hoyFin, hoyFin + 6 * DIA) }
    val enfriando = activos.filter { it.etapa != Etapas.GANADO && (it.calor == Calor.FRIO || it.sinRespuesta >= 3) }
    val conteo = mapOf("Hoy" to hoy.size, "Atrasados" to atrasados.size, "Semana" to semana.size, "Enfriándose" to enfriando.size)

    Pantalla("Seguimiento", subtitulo = "Tú siempre envías el mensaje") {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                vistas.forEach { v ->
                    FilterChip(selected = v == vista, onClick = { vista = v },
                        label = { Text(if (conteo[v] != null) "$v (${conteo[v]})" else v) })
                }
            }
        }
        item { NuevoProspecto(vm) }
        val lista = when (vista) { "Hoy" -> hoy; "Atrasados" -> atrasados; "Semana" -> semana; "Enfriándose" -> enfriando; else -> emptyList() }
        if (vista == "Tablero") {
            item { Tablero(prospectos, vm, avisar) }
        } else {
            if (lista.isEmpty()) item {
                Text(
                    when (vista) {
                        "Hoy" -> "Nadie te toca hoy. Agrega prospectos con «Nuevo prospecto»."
                        "Atrasados" -> "Nada atrasado."
                        "Semana" -> "No hay toques en los próximos días."
                        else -> "Nadie se está enfriando."
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(lista, key = { it.id }) { p ->
                ProspectoTarjeta(p, abierto == p.id, { abierto = if (abierto == p.id) null else p.id }, vm, avisar)
            }
        }
    }
}

@Composable
private fun NuevoProspecto(vm: TallerViewModel) {
    var abierto by remember { mutableStateOf(false) }
    var nombre by remember { mutableStateOf("") }
    var whatsapp by remember { mutableStateOf("") }
    var producto by remember { mutableStateOf("") }
    var detalle by remember { mutableStateOf("") }
    var presupuesto by remember { mutableStateOf("") }
    var etapa by remember { mutableStateOf(Etapas.INTERESADO) }
    var calor by remember { mutableStateOf(Calor.TIBIO) }
    var permiso by remember { mutableStateOf(false) }

    if (!abierto) {
        OutlinedButton(onClick = { abierto = true }, modifier = Modifier.fillMaxWidth()) { Text("+ Nuevo prospecto") }
        return
    }
    Tarjeta {
        Text("Alta rápida", fontWeight = FontWeight.SemiBold)
        Campo("Nombre", nombre, { nombre = it }, Modifier.fillMaxWidth(), decimal = false)
        Campo("WhatsApp (10 dígitos)", whatsapp, { whatsapp = it }, Modifier.fillMaxWidth(), decimal = false)
        Campo("En qué se interesó", producto, { producto = it }, Modifier.fillMaxWidth(), decimal = false)
        Campo("Detalle (opcional)", detalle, { detalle = it }, Modifier.fillMaxWidth(), decimal = false)
        Campo("Presupuesto $ (opcional)", presupuesto, { presupuesto = it }, Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            Etapas.abiertas.forEach { e -> FilterChip(selected = e == etapa, onClick = { etapa = e }, label = { Text(e) }) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Calor.orden.forEach { c -> FilterChip(selected = c == calor, onClick = { calor = c }, label = { Text(Calor.emoji(c) + " " + c) }) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = permiso, onCheckedChange = { permiso = it })
            Text("Me dio permiso de darle seguimiento", modifier = Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                enabled = nombre.isNotBlank() && whatsapp.count { it.isDigit() } >= 10,
                onClick = {
                    val ahora = System.currentTimeMillis()
                    vm.agregarProspecto(Prospecto(
                        nombre = nombre.trim(), whatsapp = whatsapp.trim(), producto = producto.trim(), detalle = detalle.trim(),
                        presupuestoCents = Math.round(presupuesto.num() * 100), etapa = etapa, calor = calor,
                        permiso = permiso, permisoFecha = if (permiso) ahora else null,
                    ))
                    nombre = ""; whatsapp = ""; producto = ""; detalle = ""; presupuesto = ""; permiso = false
                    abierto = false
                },
            ) { Text("Guardar") }
            TextButton(onClick = { abierto = false }) { Text("Cancelar") }
        }
    }
}

@Composable
private fun ProspectoTarjeta(
    p: Prospecto, abierto: Boolean, alternar: () -> Unit,
    vm: TallerViewModel, avisar: (String, () -> Unit) -> Unit,
) {
    val ahora = System.currentTimeMillis()
    val vencido = p.proximo != null && p.proximo <= ahora
    var posponiendo by remember { mutableStateOf(false) }
    val sub = listOfNotNull(p.producto.ifBlank { null }, if (p.presupuestoCents > 0) p.presupuestoCents.money() else null).joinToString(" · ")

    Tarjeta {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = alternar),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(Calor.emoji(p.calor) + "  " + p.nombre, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Etiqueta(p.etapa)
        }
        if (sub.isNotBlank()) Text(sub, color = MaterialTheme.colorScheme.onSurfaceVariant)
        when {
            p.noContactar -> Text("No contactar", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
            p.etapa == Etapas.PERDIDO -> Text("Perdido" + if (p.motivoPerdida.isNotBlank()) ": ${p.motivoPerdida}" else "",
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            p.proximo == null -> Text("Sin siguiente toque (cadencia terminada)", color = MaterialTheme.colorScheme.onSurfaceVariant)
            else -> Text("Toca: ${p.proximo.fechaHora()}", fontWeight = FontWeight.SemiBold,
                color = if (vencido) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
        }
        if (p.etapa != Etapas.GANADO && p.sinRespuesta > 0) {
            Text("Sin respuesta: ${p.sinRespuesta} de ${Cadencia.MAX_SIN_RESPUESTA}", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        if (!p.noContactar && p.etapa != Etapas.PERDIDO) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                Button(onClick = { vm.hecho(p); avisar("Toque registrado") { vm.guardar(p) } }) { Text("Hecho") }
                FilledTonalButton(onClick = { vm.respondio(p); avisar("Respondió: contador en 0") { vm.guardar(p) } }) { Text("Respondió") }
                OutlinedButton(onClick = { posponiendo = !posponiendo }) { Text("Posponer") }
            }
            if (posponiendo) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    Cadencia.opcionesPosponer.forEach { o ->
                        AssistChip(onClick = {
                            vm.posponer(p, o); posponiendo = false
                            avisar("Pospuesto: ${o.lowercase()}") { vm.guardar(p) }
                        }, label = { Text(o) })
                    }
                }
            }
        }
        TextButton(onClick = alternar) { Text(if (abierto) "Ocultar" else "Mensaje y detalles") }
        if (abierto) Detalle(p, vm, avisar)
    }
}

@Composable
private fun Detalle(p: Prospecto, vm: TallerViewModel, avisar: (String, () -> Unit) -> Unit) {
    val ctx = LocalContext.current
    val portapapeles = LocalClipboardManager.current
    val ahora = System.currentTimeMillis()
    val zona = ZoneId.systemDefault()

    // ----- mensaje -----
    var elegida by remember(p.id, p.etapa, p.toques) { mutableStateOf(Plantillas.sugerida(p.etapa, p.toques).id) }
    var extra by remember { mutableStateOf("") }
    val texto = Plantillas.llenar(Plantillas.porId(elegida).texto, p.nombre, p.producto, extra)

    Text("Mensaje sugerido", fontWeight = FontWeight.SemiBold)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
        Plantillas.todas.forEach { t -> FilterChip(selected = t.id == elegida, onClick = { elegida = t.id }, label = { Text(t.titulo) }) }
    }
    if (elegida == "dia3") Campo("Novedad (ej. tengo entrega esta semana)", extra, { extra = it }, Modifier.fillMaxWidth(), decimal = false)
    if (elegida == "pienso") Campo("Día para volver a escribir (ej. viernes)", extra, { extra = it }, Modifier.fillMaxWidth(), decimal = false)
    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)) {
        Text(texto, modifier = Modifier.padding(12.dp), fontSize = 14.sp)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = { abrirWhatsApp(ctx, p.whatsapp, texto) }) { Text("Abrir chat") }
        FilledTonalButton(onClick = { portapapeles.setText(AnnotatedString(texto)); avisar("Mensaje copiado") {} }) { Text("Copiar") }
    }
    if (!Cadencia.dentroDeHorario(ahora, zona)) {
        Text("Fuera de horario (${Cadencia.HORA_INICIO}:00 a ${Cadencia.HORA_FIN}:00): mejor escríbele mañana.",
            color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
    }
    if (!p.permiso) {
        Text("Aún no tienes su permiso para darle seguimiento. Pídelo natural: «¿Te parece si te escribo en unos días para ver cómo vas?»",
            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
    }

    // ----- etapa y calor -----
    var pidiendoMotivo by remember { mutableStateOf(false) }
    var motivo by remember { mutableStateOf("") }
    Text("Etapa", fontWeight = FontWeight.SemiBold)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
        Etapas.orden.forEach { e ->
            FilterChip(selected = e == p.etapa, onClick = {
                if (e == Etapas.PERDIDO) pidiendoMotivo = true
                else if (e != p.etapa) { vm.cambiarEtapa(p, e); avisar("Pasó a «$e»") { vm.guardar(p) } }
            }, label = { Text(e) })
        }
    }
    Text("Calor", fontWeight = FontWeight.SemiBold)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Calor.orden.forEach { c -> FilterChip(selected = c == p.calor, onClick = { vm.guardar(p.copy(calor = c)) }, label = { Text(Calor.emoji(c) + " " + c) }) }
    }
    if (pidiendoMotivo) {
        AlertDialog(
            onDismissRequest = { pidiendoMotivo = false },
            title = { Text("¿Por qué no compró?") },
            text = { Campo("Motivo (precio, tiempo, otro proveedor…)", motivo, { motivo = it }, Modifier.fillMaxWidth(), decimal = false) },
            confirmButton = {
                TextButton(onClick = {
                    vm.cambiarEtapa(p, Etapas.PERDIDO, motivo.trim()); pidiendoMotivo = false; motivo = ""
                    avisar("Marcado como perdido") { vm.guardar(p) }
                }) { Text("Guardar") }
            },
            dismissButton = { TextButton(onClick = { pidiendoMotivo = false }) { Text("Cancelar") } },
        )
    }

    // ----- datos editables -----
    var whatsapp by remember(p.id) { mutableStateOf(p.whatsapp) }
    var producto by remember(p.id) { mutableStateOf(p.producto) }
    var presupuesto by remember(p.id) { mutableStateOf(if (p.presupuestoCents > 0) (p.presupuestoCents / 100.0).limpio() else "") }
    var detalle by remember(p.id) { mutableStateOf(p.detalle) }
    var notas by remember(p.id) { mutableStateOf(p.notas) }
    val cambio = whatsapp != p.whatsapp || producto != p.producto || detalle != p.detalle || notas != p.notas ||
        Math.round(presupuesto.num() * 100) != p.presupuestoCents
    Text("Datos", fontWeight = FontWeight.SemiBold)
    Campo("WhatsApp", whatsapp, { whatsapp = it }, Modifier.fillMaxWidth(), decimal = false)
    Campo("Producto de interés", producto, { producto = it }, Modifier.fillMaxWidth(), decimal = false)
    Campo("Presupuesto $", presupuesto, { presupuesto = it }, Modifier.fillMaxWidth())
    Campo("Detalle", detalle, { detalle = it }, Modifier.fillMaxWidth(), decimal = false)
    Campo("Notas", notas, { notas = it }, Modifier.fillMaxWidth(), decimal = false)
    if (cambio) FilledTonalButton(onClick = {
        vm.guardar(p.copy(whatsapp = whatsapp.trim(), producto = producto.trim(), detalle = detalle.trim(), notas = notas.trim(),
            presupuestoCents = Math.round(presupuesto.num() * 100)))
    }) { Text("Guardar cambios") }

    // ----- permiso, no contactar, quitar -----
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = p.permiso, onCheckedChange = { vm.guardar(p.copy(permiso = it, permisoFecha = if (it) ahora else null)) })
        Text("Me dio permiso de seguimiento" + (p.permisoFecha?.let { " (${it.fechaCorta()})" } ?: ""), modifier = Modifier.weight(1f))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = {
            if (p.noContactar) {
                vm.guardar(p.copy(noContactar = false, cicloInicio = ahora, toques = 0, sinRespuesta = 0,
                    proximo = Cadencia.proximo(p.etapa, ahora, 0, 0, ahora, zona)))
            } else {
                vm.guardar(p.copy(noContactar = true, proximo = null))
                avisar("No se le escribirá más") { vm.guardar(p) }
            }
        }) { Text(if (p.noContactar) "Volver a contactar" else "No contactar") }
        TextButton(onClick = { vm.borrar(p); avisar("Prospecto quitado") { vm.guardar(p) } }) { Text("Quitar") }
    }
}

@Composable
private fun Tablero(prospectos: List<Prospecto>, vm: TallerViewModel, avisar: (String, () -> Unit) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
        Etapas.orden.forEach { etapa ->
            val col = prospectos.filter { it.etapa == etapa }
            val siguiente = when (etapa) {
                Etapas.NUEVO -> Etapas.INTERESADO
                Etapas.INTERESADO -> Etapas.COTIZADO
                Etapas.COTIZADO -> Etapas.SEGUIMIENTO
                Etapas.SEGUIMIENTO -> Etapas.GANADO
                else -> null
            }
            Column(Modifier.width(230.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("$etapa (${col.size})", fontWeight = FontWeight.Bold)
                col.forEach { p ->
                    Tarjeta {
                        Text(Calor.emoji(p.calor) + " " + p.nombre, fontWeight = FontWeight.SemiBold)
                        if (p.producto.isNotBlank()) Text(p.producto, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        p.proximo?.let { Text("Toca ${it.fechaHora()}", fontSize = 13.sp) }
                        if (siguiente != null) FilledTonalButton(onClick = {
                            vm.cambiarEtapa(p, siguiente); avisar("Pasó a «$siguiente»") { vm.guardar(p) }
                        }) { Text("→ $siguiente") }
                    }
                }
                if (col.isEmpty()) Text("—", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
