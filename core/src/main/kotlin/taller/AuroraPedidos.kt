package taller

/*
 * Pedidos, cobros y cotizaciones, con las mismas reglas de la pantalla (hojas.js, formas.js, gestos.js): entregar
 * descuenta el material y reabrir lo regresa, un pedido nace con los pasos de su máquina, borrar uno se lleva sus pagos.
 */

// ----- Leer -----

fun Obra.pagado(p: Renglon): Long = todo("pagos").filter { it.ent("pedidoId") == p.ent("id") }.sumOf { it.ent("monto") }
fun Obra.saldo(p: Renglon): Long = (p.ent("precio") - pagado(p)).coerceAtLeast(0)
fun Obra.pasos(p: Renglon): List<Renglon> = todo("tareas").filter { it.ent("pedidoId") == p.ent("id") }.sortedBy { it.ent("id") }
private fun Renglon.entregado() = txt("estado") == Estados.ENTREGADO
private fun Obra.abiertos() = todo("pedidos").filter { !it.entregado() }
/** Un pedido sin descripción se llama como en la pantalla. */
private fun Renglon.pieza() = txt("descripcion").trim().ifEmpty { "Pieza de " + txt("proceso").lowercase() }
private fun Renglon.quien() = "#$id" + txt("cliente").trim().let { if (it.isEmpty()) "" else " de $it" }

private fun Obra.linea(p: Renglon): String = buildList {
    add("#${p.id} ${p.txt("cliente")}"); add(p.pieza()); add(p.txt("estado").lowercase())
    if (p["entrega"] != null) add("entrega ${decirDia(p.ent("entrega"))}")
    if (saldo(p) > 0) add("debe ${Decir.pesos(saldo(p))}")
}.joinToString(", ")

fun Obra.resumenDeHoy(): String {
    val manana = ms(hoy.plusDays(1))
    val activos = abiertos()
    val entregas = activos.filter { it["entrega"] != null && it.ent("entrega") < manana }.sortedBy { it.ent("entrega") }
    val atrasadas = entregas.count { dia(it.ent("entrega")) < hoy }
    val porCobrar = activos.sumOf { saldo(it) }
    val recordatorios = todo("recordatorios").filter { !it.si("hecho") && it.ent("fecha") < manana }
    val escribir = porEscribir()
    val bajos = todo("materiales").filter { it.num("stock") <= it.num("minimo") }
    val publicar = todo("publicaciones").filter { it.txt("estado") != Contenido.PUBLICADO && it.ent("fecha") < manana }
    val tocan = todo("mantenimientos").filter { it.num("cadaHoras") > 0 && horasDeUso(it) >= it.num("cadaHoras") }
    fun nombres(l: List<Renglon>, k: String) = l.take(4).joinToString(", ") { it.txt(k) }
    val partes = buildList {
        if (entregas.isNotEmpty()) add("${entregas.size} entrega(s) para hoy" + (if (atrasadas > 0) ", $atrasadas atrasada(s)" else "") + ": " + entregas.take(4).joinToString(", ") { "${it.txt("cliente")} (${it.pieza()})" })
        if (porCobrar > 0) add("por cobrar ${Decir.pesos(porCobrar)}")
        if (recordatorios.isNotEmpty()) add("recordatorios: " + nombres(recordatorios, "titulo"))
        if (escribir.isNotEmpty()) add("escribir a ${escribir.size} cliente(s): " + nombres(escribir, "nombre"))
        if (publicar.isNotEmpty()) add("publicar: " + nombres(publicar, "titulo"))
        if (tocan.isNotEmpty()) add("mantenimiento: " + nombres(tocan, "tarea"))
        if (bajos.isNotEmpty()) add("material bajo: " + nombres(bajos, "nombre"))
    }
    return if (partes.isEmpty()) "Hoy en el taller no hay entregas ni pendientes." else "Hoy en el taller: " + partes.joinToString("; ") + "."
}

fun Obra.pedidosPendientes(cliente: String): String {
    val abiertos = abiertos().sortedBy { if (it["entrega"] == null) Long.MAX_VALUE else it.ent("entrega") }
    val lista = if (cliente.isBlank()) abiertos else when (val e = Elegir.de(cliente, abiertos, { it.txt("cliente") })) {
        is Elegir.Fallo.Una -> listOf(e.es)
        is Elegir.Fallo.Varias -> e.son
        else -> emptyList()
    }
    if (lista.isEmpty()) return "No hay pedidos sin entregar" + (if (cliente.isBlank()) "." else " de $cliente.")
    return "${lista.size} pedido(s) sin entregar: " + Decir.lista(lista.map { linea(it) }) + "."
}

fun Obra.cobrosPendientes(): String {
    val todos = todo("pedidos").filter { saldo(it) > 0 }.sortedWith(compareBy<Renglon> { it.entregado() }.thenByDescending { saldo(it) })
    if (todos.isEmpty()) return "No hay nada por cobrar."
    return "Por cobrar ${Decir.pesos(todos.sumOf { saldo(it) })} en ${todos.size} pedido(s): " +
        Decir.lista(todos.map { "#${it.id} ${it.txt("cliente")}, ${Decir.pesos(saldo(it))}" + if (it.entregado()) " (ya entregado)" else "" }) + "."
}

fun Obra.verPedido(dicho: String): String {
    val p = pedido(dicho, abiertos(), todo("pedidos"))
    val pasos = pasos(p); val mat = p["materialId"]?.let { uno("materiales", it) }
    return buildList {
        add("Pedido ${p.quien()}: ${p.ent("piezas")} de ${p.pieza()}, en ${p.txt("proceso").lowercase()}, ${p.txt("estado").lowercase()}")
        add(if (p["entrega"] == null) "sin fecha de entrega" else "entrega ${decirDia(p.ent("entrega"))}")
        add("cuesta ${Decir.pesos(p.ent("precio"))}" + if (saldo(p) > 0) ", ha pagado ${Decir.pesos(pagado(p))} y debe ${Decir.pesos(saldo(p))}" else " y está pagado")
        if (pasos.isNotEmpty()) add("va en ${pasos.count { it.si("hecha") }} de ${pasos.size} pasos" + (pasos.firstOrNull { !it.si("hecha") }?.let { ", sigue ${it.txt("texto").lowercase()}" } ?: ""))
        if (mat != null) add("usa ${Decir.numero(p.num("consumo"))} ${mat.txt("unidad")} de ${mat.txt("nombre")}")
        if (p.txt("origen").isNotEmpty()) add("llegó por ${p.txt("origen")}")
    }.joinToString("; ") + "."
}

/** Los clientes son los guardados y los que solo aparecen en un pedido, como en la pantalla. */
private fun Obra.nombresDeClientes(): List<String> = (todo("clientes").map { it.txt("nombre").trim() } + todo("pedidos").map { it.txt("cliente").trim() }).filter { it.isNotEmpty() }.distinctBy { Texto.simple(it) }

fun Obra.verClientes(dicho: String): String {
    val nombres = nombresDeClientes()
    fun suyos(n: String) = todo("pedidos").filter { mismo(it.txt("cliente"), n) }
    val lista = if (dicho.isBlank()) nombres else when (val e = Elegir.de(dicho, nombres, { it })) {
        is Elegir.Fallo.Una -> listOf(e.es); is Elegir.Fallo.Varias -> e.son; else -> return "No encontré ningún cliente que sea «$dicho»."
    }
    if (lista.isEmpty()) return "Todavía no hay clientes."
    if (lista.size == 1) {
        val n = lista[0]; val l = suyos(n); val tel = todo("clientes").firstOrNull { mismo(it.txt("nombre"), n) }?.txt("telefono").orEmpty(); val debe = l.sumOf { saldo(it) }
        return "$n: ${if (tel.isEmpty()) "sin WhatsApp guardado" else "WhatsApp $tel"}; ${l.size} pedido(s) por ${Decir.pesos(l.sumOf { it.ent("precio") })}; ${if (debe > 0) "debe ${Decir.pesos(debe)}" else "no debe nada"}." +
            l.filter { !it.entregado() }.let { a -> if (a.isEmpty()) "" else " Sin entregar: " + Decir.lista(a.map { "#${it.id} ${it.pieza()}" }) + "." }
    }
    return "${lista.size} clientes: " + Decir.lista(lista.map { n -> n to suyos(n).sumOf { saldo(it) } }.sortedByDescending { it.second }.map { (n, d) -> n + if (d > 0) ", debe ${Decir.pesos(d)}" else "" }) + "."
}

/** «2026-12», «diciembre» o vacío = este mes. Devuelve el primer día. */
fun Obra.mes(dicho: String): java.time.LocalDate {
    val t = Texto.simple(dicho); val este = hoy.withDayOfMonth(1)
    if (t.isEmpty() || t == "este" || t == "este mes") return este
    if ("pasado" in t || "anterior" in t) return este.minusMonths(1)
    Regex("""^(\d{4})-(\d{1,2})""").find(t)?.let { m -> return runCatching { java.time.LocalDate.of(m.groupValues[1].toInt(), m.groupValues[2].toInt(), 1) }.getOrNull() ?: pide("No entendí el mes «$dicho». ¿Cuál es?") }
    val n = listOf("enero", "febrero", "marzo", "abril", "mayo", "junio", "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre").indexOfFirst { it in t } + 1
    if (n == 0) pide("No entendí el mes «$dicho». ¿Cuál es?")
    val anio = Regex("""\d{4}""").find(t)?.value?.toInt()
    return java.time.LocalDate.of(anio ?: hoy.year, n, 1).let { if (anio == null && it > hoy) it.minusYears(1) else it }
}
fun Obra.delMes(tabla: String, desde: java.time.LocalDate) = todo(tabla).filter { it.ent("fecha") >= ms(desde) && it.ent("fecha") < ms(desde.plusMonths(1)) }
fun Obra.decirMes(m: java.time.LocalDate) = if (m == hoy.withDayOfMonth(1)) "este mes" else "en ${m.month.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale("es", "MX"))}" + if (m.year == hoy.year) "" else " de ${m.year}"

fun Obra.ventasDelMes(dicho: String): String {
    val m = mes(dicho)
    val cobrado = delMes("pagos", m).sumOf { it.ent("monto") }
    val gastado = delMes("gastos", m).sumOf { it.ent("monto") }
    val meta = Math.round(tarifa("meta_mes") * 100)
    val avance = if (meta > 0 && m == hoy.withDayOfMonth(1)) " Llevas ${cobrado * 100 / meta}% de la meta de ${Decir.pesos(meta)}." else ""
    return "${decirMes(m).mayuscula()}: cobrado ${Decir.pesos(cobrado)}, gastado ${Decir.pesos(gastado)}, ganancia ${Decir.pesos(cobrado - gastado).replace("$-", "-$")}.$avance"
}

// ----- Reconocer -----

/** El pedido del que se habla, por número o por cliente; si no queda claro cuál, lo pregunta. [luego] se busca solo si en [entre] no hay ninguno. */
fun Obra.pedido(dicho: String, entre: List<Renglon>, luego: List<Renglon> = emptyList()): Renglon {
    if (dicho.isBlank()) pide("¿Qué pedido? Dime el número o el cliente.")
    fun refs(l: List<Renglon>) = l.map { PedidoRef(it.ent("id"), it.txt("cliente"), it.pieza()) }
    fun opciones(l: List<PedidoRef>) = l.take(4).joinToString("; ") { "#${it.id} ${it.cliente}, ${it.descripcion}" }
    val primero = ElegirPedido.de(dicho, refs(entre))
    val e = if (luego.isNotEmpty() && (primero is Eleccion.Ninguno || primero is Eleccion.Parecidos)) ElegirPedido.de(dicho, refs(luego)).let { if (it is Eleccion.Ninguno) primero else it } else primero
    return when (e) {
        is Eleccion.Uno -> uno("pedidos", e.id)!!
        is Eleccion.Varios -> pide("Hay ${e.opciones.size} pedidos que coinciden: ${opciones(e.opciones)}. ¿Cuál número?")
        is Eleccion.Parecidos -> pide("No encontré el pedido «$dicho». Lo más parecido: ${opciones(e.opciones)}. ¿Cuál número?")
        Eleccion.Ninguno -> pide("No encontré un pedido que sea «$dicho». ¿Me dices su número?")
    }
}

// ----- Etapas y material -----

/** Entregar descuenta el material del pedido; reabrirlo, o borrarlo ya entregado, lo regresa. */
private fun Obra.mueveMaterial(p: Renglon, signo: Int) {
    val m = p["materialId"]?.let { uno("materiales", it) } ?: return
    if (p.num("consumo") != 0.0) cambia("materiales", m.id, "stock" to redondo(m.num("stock") + signo * p.num("consumo")), suma = setOf("stock"))
}
internal fun redondo(x: Double) = Math.round(x * 1000) / 1000.0

fun Obra.cambiaEtapa(p: Renglon, nueva: String) {
    val era = p.txt("estado"); if (era == nueva) return
    if (nueva == Estados.ENTREGADO) mueveMaterial(p, -1) else if (era == Estados.ENTREGADO) mueveMaterial(p, 1)
    cambia("pedidos", p.id, "estado" to nueva)
    if (nueva == Estados.LISTO || nueva == Estados.ENTREGADO) pasos(p).filter { !it.si("hecha") }.forEach { cambia("tareas", it.id, "hecha" to true) }
    // El día que salió: de ahí cuenta la pantalla cuánto lleva debiendo.
    if (nueva == Estados.ENTREGADO) pon("salio", mapOf("id" to p.ent("id"), "dia" to hoy.toString())) else borra("salio", p.id)
}

fun Obra.avanzarPedido(dicho: String, entregar: Boolean): String {
    val p = pedido(dicho, abiertos(), todo("pedidos"))
    if (p.entregado()) pide("El pedido ${p.quien()} ya está entregado.")
    val nueva = if (entregar) Estados.ENTREGADO else Estados.siguiente(p.txt("estado")) ?: Estados.PRODUCCION
    cambiaEtapa(p, nueva)
    return "El pedido ${p.quien()} pasó a ${Estados.decir(nueva)}." + if (nueva == Estados.ENTREGADO && saldo(p) > 0) " Todavía debe ${Decir.pesos(saldo(p))}." else ""
}

private val ETAPAS_DICHAS = mapOf("haciendo" to Estados.PRODUCCION, "producción" to Estados.PRODUCCION, "en proceso" to Estados.PRODUCCION, "terminado" to Estados.LISTO)

fun Obra.regresarPedido(d: Datos): String {
    val p = pedido(d["pedido"], todo("pedidos").filter { it.txt("estado") != Estados.NUEVO }, todo("pedidos"))
    val era = p.txt("estado")
    val nueva = d.opcion("etapa", Estados.orden, "A qué etapa", ETAPAS_DICHAS) ?: Estados.anterior(era) ?: pide("El pedido ${p.quien()} está en nuevo; no hay etapa anterior.")
    if (Estados.orden.indexOf(nueva) >= Estados.orden.indexOf(era)) pide("El pedido ${p.quien()} está en ${Estados.decir(era)}, y ${Estados.decir(nueva)} no va antes. ¿A qué etapa lo regreso?")
    cambiaEtapa(p, nueva)
    return "El pedido ${p.quien()} regresó de ${Estados.decir(era)} a ${Estados.decir(nueva)}."
}

// ----- Cotizar -----

fun Obra.tarifa(k: String): Double = todo("tarifas").firstOrNull { it.id == k }?.num("value") ?: Tarifas.porDefecto.getValue(k)

/** Lo que cuesta y lo que gasta un trabajo, con las tarifas de Ajustes: las mismas cuentas de Cotizar en la pantalla. */
class Cuenta(val maquina: Maquina, val cotizacion: Cotizacion, val ganancia: Double, val consumo: Double, val horas: Double, val medida: String, val conTrabajo: Boolean)

val MEDIDAS = mapOf(
    "gramos" to "de filamento por pieza", "mililitros" to "de resina por pieza", "horas" to "de impresora por pieza",
    "largo_cm" to "láser o plotter", "ancho_cm" to "láser o plotter", "minutos_laser" to "de láser por pieza",
    "minutos_trabajo" to "de trabajo a mano por pieza", "ganancia" to "por ciento; vacío = la de Ajustes",
)
private val DE_CUAL = mapOf("gramos" to "Filamento", "mililitros" to "Resina", "minutos_laser" to "Láser")

/** La máquina dicha, la del material o la que se deduce de las medidas. */
private fun Obra.maquinaDe(d: Datos, mat: Renglon?): Maquina {
    val dicha = d.maquina(); val suya = mat?.txt("proceso")
    if (dicha != null && suya != null && dicha != suya) pide("${mat.txt("nombre")} es de ${suya.lowercase()}, no de ${dicha.lowercase()}. ¿En qué máquina va?")
    return Maquinas.de(dicha ?: suya ?: DE_CUAL.entries.singleOrNull { d.hay(it.key) }?.value ?: pide("¿En qué máquina: láser, resina, filamento o plotter?"))
}

/** Si ya se dijo la máquina, primero se busca entre sus materiales: «PLA» en filamento no es el de otra. */
private fun Obra.materialDe(d: Datos): Renglon? {
    if (!d.hay("material") || d.vaciar("material")) return null
    val suyos = d.maquina()?.let { m -> todo("materiales").filter { it.txt("proceso") == m } }.orEmpty()
    return if (suyos.isNotEmpty() && Elegir.de(d["material"], suyos, { it.txt("nombre") }).let { it is Elegir.Fallo.Una || it is Elegir.Fallo.Varias }) busca(Cosas.material, d["material"], suyos) else busca(Cosas.material, d["material"])
}

fun Obra.cuenta(d: Datos): Cuenta {
    val m = maquinaDe(d, materialDe(d)); val n = d.entero("cantidad", "Cuántas piezas son") ?: 1L
    fun falta(k: String, que: String) = d.numero(k, que, 0.001) ?: pide("¿$que?")
    val trabajo = d.numero("minutos_trabajo", "Cuántos minutos de trabajo lleva cada pieza") ?: 0.0
    val pct = d.numero("ganancia", "Qué ganancia quieres, en por ciento") ?: tarifa("margen")
    if (pct > 80) pide("La ganancia llega hasta 80 por ciento. ¿Cuánta le pongo?")
    fun c(k: String) = tarifa(k) * 100
    val costo: Long; val gasta: Double; val horas: Double; val medida: String
    when (m.proceso) {
        Proceso.FILAMENTO -> {
            val g = falta("gramos", "Cuántos gramos lleva cada pieza"); horas = falta("horas", "Cuántas horas de impresora lleva cada pieza"); gasta = g * (1 + tarifa("filamento_fallas") / 100)
            costo = Pricing.filamento(FilamentoInput(g, c("filamento_gr"), tarifa("filamento_fallas"), horas, c("filamento_hora"), trabajo, c("trabajo_min"))); medida = "${Decir.numero(g)} g y ${Decir.numero(horas)} h de filamento"
        }
        Proceso.RESINA -> {
            val ml = falta("mililitros", "Cuántos mililitros de resina lleva cada pieza"); horas = falta("horas", "Cuántas horas de impresora lleva cada pieza"); gasta = ml * (1 + tarifa("resina_fallas") / 100)
            costo = Pricing.resina(ResinaInput(ml, c("resina_ml"), tarifa("resina_fallas"), horas, c("resina_hora"), c("resina_consumibles"), trabajo, c("trabajo_min"))); medida = "${Decir.numero(ml)} ml y ${Decir.numero(horas)} h de resina"
        }
        Proceso.LASER -> {
            val l = falta("largo_cm", "Cuánto mide de largo, en centímetros"); val a = falta("ancho_cm", "Cuánto mide de ancho, en centímetros"); val min = falta("minutos_laser", "Cuántos minutos de láser lleva cada pieza")
            horas = min / 60; gasta = l * a * (1 + tarifa("laser_merma") / 100)
            costo = Pricing.laser(LaserInput(l, a, c("laser_material_cm2"), tarifa("laser_merma"), min, c("laser_min"), trabajo, c("trabajo_min"))); medida = "${Decir.numero(l)} por ${Decir.numero(a)} cm y ${Decir.numero(min)} min de láser"
        }
        Proceso.PLOTTER -> {
            val l = falta("largo_cm", "Cuánto mide de largo, en centímetros"); val a = falta("ancho_cm", "Cuánto mide de ancho, en centímetros")
            horas = trabajo / 60; gasta = l * a * (1 + tarifa("plotter_merma") / 100)
            costo = Pricing.plotter(PlotterInput(l, a, tarifa("plotter_merma"), c("vinilo_cm2"), c("transfer_cm2"), trabajo, c("trabajo_min"))); medida = "${Decir.numero(l)} por ${Decir.numero(a)} cm en plotter"
        }
    }
    return Cuenta(m, Pricing.cotizar(costo, n.toInt(), pct), pct, redondo(n * gasta), redondo(n * horas), medida, trabajo > 0)
}

fun Obra.cotizar(d: Datos): String {
    val c = cuenta(d); val q = c.cotizacion
    return "${if (q.piezas == 1) "Una pieza" else "${q.piezas} piezas"} de ${c.medida}: " + (if (q.piezas == 1) "" else "${Decir.pesos(q.precioPieza)} cada una, ") + "${Decir.pesos(q.total)} en total. " +
        "Te cuesta ${Decir.pesos(q.costoTotal)} y ganas ${Decir.pesos(q.ganancia)} (${Decir.numero(c.ganancia)}%)." + (if (c.conTrabajo) "" else " No cuenta tu trabajo a mano.") + " Es solo la cuenta; no guardé nada."
}

// ----- Crear, cambiar y borrar -----

/** El nombre del cliente ya guardado que coincide, o el dicho si es nuevo. Dos que coinciden se preguntan. */
private fun Obra.clienteDe(d: Datos, nuevo: Boolean?): String {
    val dicho = d.texto("cliente") ?: pide("¿Para qué cliente es?")
    val hay = nombresDeClientes()
    hay.firstOrNull { mismo(it, dicho) }?.let { return it }
    if (nuevo == true) return dicho
    return when (val e = Elegir.de(dicho, hay, { it })) {
        is Elegir.Fallo.Una -> e.es
        is Elegir.Fallo.Varias -> pide("Hay ${e.son.size} que coinciden con «$dicho»: ¿${Datos.o(e.son.take(4))}? ¿O es cliente nuevo?")
        else -> if (nuevo == false) pide("No encontré al cliente «$dicho». ¿Lo doy de alta?") else dicho
    }
}

/** Da de alta al cliente si hace falta, o le completa el WhatsApp. Devuelve si es nuevo. */
private fun Obra.alta(nombre: String, whatsapp: String?): Boolean {
    val r = todo("clientes").firstOrNull { mismo(it.txt("nombre"), nombre) }; val nuevo = nombresDeClientes().none { mismo(it, nombre) }
    if (r == null) { if (nuevo || !whatsapp.isNullOrEmpty()) crea("clientes", "nombre" to nombre, "telefono" to whatsapp.orEmpty()) }
    else if (!whatsapp.isNullOrEmpty() && r.txt("telefono") != whatsapp) {
        if (r.txt("telefono").isNotEmpty()) pide("${r.txt("nombre")} ya tiene el WhatsApp ${r.txt("telefono")}. Si cambió, primero dime que se lo cambie.")
        cambia("clientes", r.id, "telefono" to whatsapp)
    }
    return nuevo
}

/** Un pedido nuevo con todo lo suyo: cliente, pasos de su máquina, anticipo y, si se dieron medidas, su costo y su consumo. */
fun Obra.crearPedido(d: Datos, cliente: String = clienteDe(d, d.siNo("cliente_nuevo")), pieza: String? = d.texto("pieza")): String {
    val que = pieza ?: pide("¿Qué es lo que pidió?")
    val mat = materialDe(d); val n = d.entero("cantidad", "Cuántas piezas son") ?: 1L
    val c = if (MEDIDAS.keys.any { it != "horas" && it != "ganancia" && it != "minutos_trabajo" && d.hay(it) }) cuenta(d) else null
    val maquina = c?.maquina ?: maquinaDe(d, mat)
    val total = d.pesos("precio"); val cada = d.pesos("precio_pieza")
    if (total != null && cada != null && total != cada * n) pide("$n por ${Decir.pesos(cada)} son ${Decir.pesos(cada * n)}, no ${Decir.pesos(total)}. ¿Cuál es el precio de todo el pedido?")
    val precio = total ?: cada?.times(n) ?: c?.cotizacion?.total ?: pide("¿En cuánto queda todo el pedido, en pesos?")
    val anticipo = d.pesos("anticipo", cero = true) ?: 0L
    if (anticipo > precio) pide("El anticipo de ${Decir.pesos(anticipo)} es más que el total de ${Decir.pesos(precio)}. ¿De cuánto fue?")
    val entrega = if (d.vaciar("fecha_entrega")) null else d.dia("fecha_entrega")?.also { if (it < hoy) pide("Ese día ya pasó. ¿Para cuándo es la entrega?") }
    val origen = d.opcion("origen", ORIGENES, "Por dónde llegó")
    val nuevo = alta(cliente, d.telefono("whatsapp"))
    val p = crea("pedidos", "cliente" to cliente, "descripcion" to que, "proceso" to maquina.proceso.etiqueta, "piezas" to n, "costo" to (d.pesos("costo", cero = true) ?: c?.cotizacion?.costoTotal ?: 0L), "precio" to precio,
        "estado" to Estados.NUEVO, "creado" to ahora, "entrega" to entrega?.let { ms(it) }, "origen" to origen, "materialId" to mat?.ent("id"),
        "consumo" to (if (mat != null && d.hay("consumo")) d.cantidad("consumo", mat.txt("unidad")) else c?.consumo), "horasMaquina" to (c?.horas ?: d.numero("horas", "Cuántas horas de impresora lleva cada pieza")?.let { redondo(it * n) }))
    maquina.pasos.forEach { crea("tareas", "pedidoId" to p.ent("id"), "texto" to it, "hecha" to false) }
    if (anticipo > 0) crea("pagos", "pedidoId" to p.ent("id"), "monto" to anticipo, "fecha" to ahora)
    nota = "Pedido #${p.id} de $cliente: $n de $que por ${Decir.pesos(precio)}"
    return "Creé el pedido #${p.id} de $cliente: $n de $que en ${maquina.proceso.etiqueta.lowercase()} por ${Decir.pesos(precio)}, " + (if (entrega == null) "sin fecha de entrega" else "para ${Decir.dia(entrega, hoy)}") + "." +
        (if (anticipo > 0) " Dejó ${Decir.pesos(anticipo)} y debe ${Decir.pesos(precio - anticipo)}." else "") + if (nuevo) " También di de alta a $cliente." else ""
}

fun Obra.cambiarPedido(d: Datos): String {
    val p = pedido(d["pedido"], abiertos(), todo("pedidos")); val id = p.id; val dichos = ArrayList<String>()
    fun pon(k: String, v: Any?, como: String) { if (!igual(p[k], v)) { cambia("pedidos", id, k to v); dichos += como } }
    val salio = p.entregado(); if (salio && (d.hay("material") || d.hay("consumo"))) mueveMaterial(p, 1) // se cambia lo que gastó: regresa lo de antes y descuenta lo nuevo
    d.texto("pieza")?.let { pon("descripcion", it, "ahora es $it (antes ${p.pieza()})") }
    d.entero("cantidad", "Cuántas piezas son")?.let { pon("piezas", it, "cantidad $it (antes ${p.ent("piezas")})") }
    d.pesos("precio")?.let { pon("precio", it, "precio ${Decir.pesos(it)} (antes ${Decir.pesos(p.ent("precio"))})") }
    if (d.hay("fecha_entrega")) {
        val era = if (p["entrega"] == null) "sin fecha" else decirDia(p.ent("entrega"))
        if (d.vaciar("fecha_entrega")) pon("entrega", null, "sin fecha de entrega (antes $era)")
        else d.dia("fecha_entrega")!!.let { f -> if (f < hoy) pide("Ese día ya pasó. ¿Para cuándo es la entrega?"); if (p["entrega"] == null || dia(p.ent("entrega")) != f) pon("entrega", ms(f), "entrega ${Decir.dia(f, hoy)} (antes $era)") }
    }
    if (d.hay("cliente")) clienteDe(d, d.siNo("cliente_nuevo") ?: false).let { n -> alta(n, null); pon("cliente", n, "cliente $n (antes ${p.txt("cliente")})") }
    d.pesos("costo", cero = true)?.let { pon("costo", it, "te cuesta ${Decir.pesos(it)} (antes ${Decir.pesos(p.ent("costo"))})") }
    d.numero("horas", "Cuántas horas de máquina lleva todo el pedido")?.let { pon("horasMaquina", it, "${Decir.numero(it)} horas de máquina") }
    d.opcion("origen", ORIGENES, "Por dónde llegó")?.let { pon("origen", it, "llegó por $it") }
    if (d.hay("material")) {
        if (d.vaciar("material")) pon("materialId", null, "sin material") else busca(Cosas.material, d["material"], todo("materiales").filter { it.txt("proceso") == p.txt("proceso") }.ifEmpty { todo("materiales") }).let { pon("materialId", it.ent("id"), "usa ${it.txt("nombre")}") }
    }
    if (d.hay("consumo")) {
        val m = uno("pedidos", id)!!["materialId"]?.let { uno("materiales", it) }; val u = m?.txt("unidad") ?: Maquinas.de(p.txt("proceso")).unidad
        d.cantidad("consumo", u)!!.let { pon("consumo", it, "gasta ${Decir.numero(it)} $u") }
    }
    if (salio && (d.hay("material") || d.hay("consumo"))) mueveMaterial(uno("pedidos", id)!!, -1)
    d.opcion("etapa", Estados.orden, "A qué etapa", ETAPAS_DICHAS)?.let { if (it != p.txt("estado")) { cambiaEtapa(uno("pedidos", id)!!, it); dichos += "etapa ${Estados.decir(it)} (antes ${Estados.decir(p.txt("estado"))})" } }
    if (dichos.isEmpty()) pide(if (cambios.isEmpty() && CAMBIA_PEDIDO.any { d.hay(it) }) "El pedido ${p.quien()} ya estaba así; no cambié nada." else "¿Qué le cambio al pedido ${p.quien()}: precio, fecha de entrega, cantidad, etapa u otra cosa?")
    val q = uno("pedidos", id)!!
    return "Pedido ${p.quien()}: ${dichos.joinToString("; ")}." + if (d.hay("precio") && pagado(q) > q.ent("precio")) " Ojo: ya pagó ${Decir.pesos(pagado(q))}." else ""
}
val CAMBIA_PEDIDO = listOf("pieza", "cantidad", "precio", "fecha_entrega", "etapa", "cliente", "costo", "horas", "material", "consumo", "origen")

/** El taller no tiene «cancelado»: un pedido que ya no va se borra, con sus pagos y sus pasos, igual que en la pantalla. */
fun Obra.cancelarPedido(dicho: String): String {
    val p = pedido(dicho, abiertos(), todo("pedidos")); val pago = pagado(p)
    if (p.entregado()) mueveMaterial(p, 1)
    listOf("pagos", "tareas").forEach { t -> todo(t).filter { it.ent("pedidoId") == p.ent("id") }.forEach { borra(t, it.id) } }
    borra("salio", p.id); borra("pedidos", p.id)
    return "Borré el pedido ${p.quien()}, ${p.pieza()}" + (if (pago > 0) ", con sus pagos por ${Decir.pesos(pago)}" else "") + "."
}

// ----- Pagos y pasos -----

fun Obra.registrarPago(d: Datos): String {
    val deben = todo("pedidos").filter { saldo(it) > 0 }
    if (deben.isEmpty()) pide("Ningún pedido tiene saldo por cobrar.")
    val p = pedido(d["pedido"], deben.filter { !it.entregado() }, deben); val debe = saldo(p)
    val cents = when (Texto.simple(d["monto"])) { "todo", "lo que debe", "el resto", "completo" -> debe; "la mitad", "mitad" -> Math.round(p.ent("precio") / 2.0); "" -> pide("¿De cuánto fue el pago?"); else -> d.pesos("monto")!! }
    if (cents > debe) pide("El pedido ${p.quien()} debe ${Decir.pesos(debe)}; no anoté ${Decir.pesos(cents)}. ¿De cuánto fue?")
    crea("pagos", "pedidoId" to p.ent("id"), "monto" to cents, "fecha" to msPasado(d.dia("dia", atras = true) ?: hoy))
    nota = "Pago de ${Decir.pesos(cents)} al pedido #${p.id} (${p.txt("cliente")})"
    return "Anoté ${Decir.pesos(cents)} al pedido ${p.quien()}. " + if (cents == debe) "Ya quedó pagado." else "Le quedan ${Decir.pesos(debe - cents)}."
}

fun Obra.borrarPago(d: Datos): String {
    val con = todo("pagos").map { it.ent("pedidoId") }.toSet(); val conPagos = todo("pedidos").filter { it.ent("id") in con }
    if (conPagos.isEmpty()) pide("No hay pagos anotados.")
    val p = pedido(d["pedido"], conPagos.filter { !it.entregado() }, conPagos)
    var suyos = todo("pagos").filter { it.ent("pedidoId") == p.ent("id") }.sortedByDescending { it.ent("fecha") }
    fun lista(l: List<Renglon>) = Datos.o(l.take(4).map { "${Decir.pesos(it.ent("monto"))} de ${decirDia(it.ent("fecha"))}" })
    d.pesos("monto")?.let { m -> suyos = suyos.filter { it.ent("monto") == m }.ifEmpty { pide("El pedido ${p.quien()} no tiene un pago de ${Decir.pesos(m)}. ¿Será ${lista(suyos)}?") } }
    if (suyos.size > 1 && !d.hay("monto")) pide("El pedido ${p.quien()} tiene ${suyos.size} pagos: ¿${lista(suyos)}?")
    val pago = suyos[0]; borra("pagos", pago.id)
    return "Borré el pago de ${Decir.pesos(pago.ent("monto"))} del pedido ${p.quien()}. Ahora debe ${Decir.pesos(saldo(p))}."
}

fun Obra.agregarPaso(d: Datos): String {
    val p = pedido(d["pedido"], abiertos(), todo("pedidos")); val t = d.texto("paso") ?: pide("¿Qué paso agrego?")
    if (pasos(p).any { mismo(it.txt("texto"), t) }) pide("El pedido ${p.quien()} ya tiene el paso «$t».")
    crea("tareas", "pedidoId" to p.ent("id"), "texto" to t, "hecha" to false)
    return "Agregué el paso «$t» al pedido ${p.quien()}."
}

/** Los pasos van en orden, como capas: marcar uno marca los de antes, y quitar uno quita los que siguen. */
fun Obra.completarPaso(d: Datos): String {
    val p = pedido(d["pedido"], abiertos()); val pasos = pasos(p); val hecho = d.siNo("hecho") ?: true
    if (pasos.isEmpty()) pide("El pedido ${p.quien()} no tiene pasos. ¿Le agrego uno?")
    val cual = if (d.hay("paso")) escoge("el paso", d["paso"], pasos, { it.txt("texto") }, { "" })
        else if (hecho) pasos.firstOrNull { !it.si("hecha") } ?: pide("El pedido ${p.quien()} ya tiene todos sus pasos hechos.") else pasos.lastOrNull { it.si("hecha") } ?: pide("El pedido ${p.quien()} no tiene pasos hechos.")
    val i = pasos.indexOf(cual)
    if (cual.si("hecha") == hecho) pide("El paso «${cual.txt("texto")}» ya estaba ${if (hecho) "hecho" else "pendiente"}.")
    pasos.forEachIndexed { k, t -> if (hecho && k <= i && !t.si("hecha") || !hecho && k >= i && t.si("hecha")) cambia("tareas", t.id, "hecha" to hecho) }
    val arranca = hecho && p.txt("estado") == Estados.NUEVO; if (arranca) cambiaEtapa(p, Estados.PRODUCCION)
    val van = pasos(p).count { it.si("hecha") }
    return "Pedido ${p.quien()}: ${if (hecho) "quedó hecho" else "regresé"} «${cual.txt("texto")}»; van $van de ${pasos.size} pasos." + if (arranca) " Pasó a producción." else if (van == pasos.size) " Ya puedes marcarlo como listo." else ""
}
