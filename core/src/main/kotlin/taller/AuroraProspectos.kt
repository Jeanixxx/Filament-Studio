package taller

/*
 * Prospectos: quien preguntó y no ha comprado. Los tiempos salen de Cadencia (Seguimiento.kt), los mismos de la pantalla
 * y los avisos. Aurora nunca le escribe a nadie: dice a quién toca, y anota lo que Jean ya mandó o le contestaron.
 */

private const val PROS = "prospectos"
private const val HORA = Cadencia.HORA_INICIO

/** A quién toca escribirle hoy o desde antes. */
fun Obra.porEscribir(): List<Renglon> = todo(PROS).filter { it["proximo"] != null && it.ent("proximo") < ms(hoy.plusDays(1)) && !it.si("noContactar") && it.txt("etapa") != Etapas.PERDIDO }.sortedBy { it.ent("proximo") }

private fun Obra.detalle(l: Renglon, todo: Boolean = false): String = buildList {
    if (l.txt("producto").isNotEmpty()) add(l.txt("producto")); add(l.txt("etapa").lowercase()); if (l.txt("calor") == Calor.CALIENTE || todo) add(l.txt("calor").lowercase())
    if (todo && l.ent("presupuesto") > 0) add("presupuesto ${Decir.pesos(l.ent("presupuesto"))}")
    if (todo) { if (l.txt("whatsapp").isNotEmpty()) add("WhatsApp ${l.txt("whatsapp")}"); if (l.txt("detalle").isNotEmpty()) add(l.txt("detalle")); if (l.txt("notas").isNotEmpty()) add(l.txt("notas")) }
    if (l.si("noContactar")) add("sin mensajes") else if (l["proximo"] != null) add("toca escribirle ${decirDia(l.ent("proximo"))}")
}.joinToString(", ")

private fun Obra.prospecto(dicho: String, entre: List<Renglon> = todo(PROS)) = escoge("el prospecto", dicho, entre, { it.txt("nombre") }, { listOf(it.txt("producto"), it.txt("etapa").lowercase()).filter { s -> s.isNotEmpty() }.joinToString(", ") })

fun Obra.seguimientosDeHoy(): String {
    val l = porEscribir()
    if (l.isEmpty()) return "Hoy no toca escribirle a nadie."
    return "Hoy toca escribir a ${l.size}: " + Decir.lista(l.map { p -> listOf(p.txt("nombre"), p.txt("producto"), p.txt("etapa").lowercase(), if (p.txt("calor") == Calor.CALIENTE) "caliente" else "").filter { it.isNotBlank() }.joinToString(", ") }) +
        ". Los mensajes los mandas tú desde Seguimiento."
}

fun Obra.verProspectos(d: Datos): String {
    if (d.hay("prospecto")) prospecto(d["prospecto"]).let { return "${it.txt("nombre")}: ${detalle(it, true)}." }
    val etapa = d.opcion("etapa", Etapas.orden, "De qué etapa", ETAPAS)
    val l = todo(PROS).filter { if (etapa == null) it.txt("etapa") in Etapas.abiertas else it.txt("etapa") == etapa }.sortedBy { if (it["proximo"] == null) Long.MAX_VALUE else it.ent("proximo") }
    if (l.isEmpty()) return if (etapa == null) "No hay prospectos abiertos." else "No hay prospectos en ${etapa.lowercase()}."
    return "${l.size} prospecto(s)${if (etapa == null) " abiertos" else " en ${etapa.lowercase()}"}: " + Decir.lista(l.map { "${it.txt("nombre")}, ${detalle(it)}" }) + "."
}

private val ETAPAS = mapOf("cotizado" to Etapas.COTIZADO, "cotización" to Etapas.COTIZADO, "compró" to Etapas.GANADO, "no compró" to Etapas.PERDIDO)

/** Entrar a una etapa empieza su ciclo de mensajes de cero. */
private fun Obra.etapa(l: Renglon, e: String, motivo: String = ""): Array<Pair<String, Any?>> = arrayOf("etapa" to e, "cicloInicio" to ahora, "toques" to 0L, "sinRespuesta" to 0L,
    "proximo" to Cadencia.proximo(e, ahora, 0, 0, ahora, zona), "calor" to when (e) { Etapas.GANADO -> Calor.CALIENTE; Etapas.PERDIDO -> Calor.FRIO; else -> l.txt("calor") }, "motivoPerdida" to if (e == Etapas.PERDIDO) motivo else "")

fun Obra.crearProspecto(d: Datos): String {
    val nombre = d.texto("nombre") ?: pide("¿Cómo se llama?")
    todo(PROS).firstOrNull { mismo(it.txt("nombre"), nombre) }?.let { pide("Ya tienes a ${it.txt("nombre")} como prospecto (${detalle(it)}). ¿Quieres cambiarle algo?") }
    val permiso = d.siNo("permiso") ?: false; val calor = d.opcion("interes", Calor.orden, "Qué tan interesado está") ?: Calor.TIBIO
    val e = d.opcion("etapa", Etapas.orden, "En qué etapa va", ETAPAS) ?: Etapas.INTERESADO
    val l = crea(PROS, "nombre" to nombre, "whatsapp" to d.telefono("whatsapp").orEmpty(), "producto" to d["producto"], "detalle" to d["detalle"], "presupuesto" to (d.pesos("presupuesto", cero = true) ?: 0L), "etapa" to e, "calor" to calor,
        "ultimoContacto" to null, "proximo" to null, "toques" to 0L, "sinRespuesta" to 0L, "notas" to d["notas"], "permiso" to permiso, "permisoFecha" to if (permiso) ahora else null, "noContactar" to false, "motivoPerdida" to "", "cicloInicio" to ahora, "creado" to ahora)
    val listo = cambia(PROS, l.id, *etapa(l, e)); if (e in Etapas.abiertas) cambia(PROS, l.id, "calor" to calor)
    nota = "Prospecto $nombre" + if (l.txt("producto").isEmpty()) "" else " (${l.txt("producto")})"
    return "Anoté a $nombre como prospecto: ${detalle(listo)}."
}

val CAMBIA_PROSPECTO = listOf("nombre", "whatsapp", "producto", "detalle", "presupuesto", "interes", "notas", "etapa", "escribirle", "permiso", "mensajes")

fun Obra.cambiarProspecto(d: Datos): String {
    val l = prospecto(d["prospecto"]); val dichos = ArrayList<String>()
    fun pon(k: String, v: Any?, como: String) { if (!igual(l[k], v)) { cambia(PROS, l.id, k to v); dichos += como } }
    d.texto("nombre")?.let { n -> todo(PROS).firstOrNull { it.id != l.id && mismo(it.txt("nombre"), n) }?.let { pide("Ya hay otro prospecto que se llama ${it.txt("nombre")}. ¿Qué nombre le pongo?") }; pon("nombre", n, "ahora se llama $n") }
    d.telefono("whatsapp")?.let { pon("whatsapp", it, if (it.isEmpty()) "sin WhatsApp" else "WhatsApp $it") }
    listOf("producto" to "quiere", "detalle" to "detalle:", "notas" to "notas:").forEach { (k, como) -> d.texto(k)?.let { val v = if (d.vaciar(k)) "" else it; pon(k, v, if (v.isEmpty()) "sin $k" else "$como $v") } }
    d.pesos("presupuesto", cero = true)?.let { pon("presupuesto", it, "presupuesto ${Decir.pesos(it)}") }
    d.opcion("etapa", Etapas.orden, "A qué etapa", ETAPAS)?.let { e -> if (e != l.txt("etapa")) { cambia(PROS, l.id, *etapa(l, e, d["motivo"])); dichos += "etapa ${e.lowercase()} (antes ${l.txt("etapa").lowercase()})" + if (e == Etapas.PERDIDO && d.hay("motivo")) ", porque ${d["motivo"]}" else "" } }
    d.opcion("interes", Calor.orden, "Qué tan interesado está")?.let { pon("calor", it, "interés ${it.lowercase()}") }
    d.dia("escribirle")?.let { if (it < hoy) pide("Ese día ya pasó. ¿Cuándo toca escribirle?"); pon("proximo", ms(it, HORA), "toca escribirle ${Decir.dia(it, hoy)}") }
    d.siNo("permiso")?.let { if (it != l.si("permiso")) { pon("permiso", it, if (it) "dijo que sí le escribas" else "ya no tiene permiso anotado"); cambia(PROS, l.id, "permisoFecha" to if (it) ahora else null) } }
    d.siNo("mensajes")?.let { pon("noContactar", !it, if (it) "otra vez con mensajes" else "sin mensajes") }
    if (dichos.isEmpty()) pide(if (CAMBIA_PROSPECTO.any { d.hay(it) }) "${l.txt("nombre")} ya estaba así; no cambié nada." else "¿Qué le cambio a ${l.txt("nombre")}: etapa, interés, producto, presupuesto, notas o cuándo escribirle?")
    return "Prospecto ${l.txt("nombre")}: ${dichos.joinToString("; ")}."
}

fun Obra.avanzarProspecto(dicho: String): String {
    val l = prospecto(dicho); val e = l.txt("etapa")
    if (e !in Etapas.abiertas) pide("${l.txt("nombre")} ya está en ${e.lowercase()}. ¿A qué etapa lo paso?")
    val sigue = Etapas.orden[Etapas.orden.indexOf(e) + 1]
    val q = cambia(PROS, l.id, *etapa(l, sigue))
    return "${l.txt("nombre")} pasó de ${e.lowercase()} a ${sigue.lowercase()}." + if (sigue == Etapas.GANADO) " Si quieres, dime el precio y le hago su pedido." else if (q["proximo"] != null) " Toca escribirle ${decirDia(q.ent("proximo"))}." else ""
}

/** Jean ya le mandó el mensaje: cuenta un toque y calcula cuándo va el que sigue. */
fun Obra.yaLeEscribi(dicho: String): String {
    val l = prospecto(dicho); val ganado = l.txt("etapa") == Etapas.GANADO
    val toques = l.ent("toques") + 1; val sin = l.ent("sinRespuesta") + if (ganado) 0 else 1
    val sigue = Cadencia.proximo(l.txt("etapa"), l.ent("cicloInicio"), toques.toInt(), sin.toInt(), ahora, zona)
    cambia(PROS, l.id, "toques" to toques, "sinRespuesta" to sin, "ultimoContacto" to ahora, "proximo" to sigue)
    if (sigue == null && l.txt("etapa") in Etapas.abiertas) cambia(PROS, l.id, "calor" to Calor.FRIO)
    return "Anoté que ya le escribiste a ${l.txt("nombre")}. " + if (sigue == null) "Ya no tocan más mensajes." else "El siguiente toca ${decirDia(sigue)}."
}

fun Obra.prospectoRespondio(d: Datos): String {
    val l = prospecto(d["prospecto"]); val sigue = d.dia("escribirle")?.also { if (it < hoy) pide("Ese día ya pasó. ¿Cuándo toca escribirle?") } ?: hoy.plusDays(1)
    cambia(PROS, l.id, "sinRespuesta" to 0L, "calor" to Calor.CALIENTE, "ultimoContacto" to ahora, "proximo" to ms(sigue, HORA))
    return "Anoté que ${l.txt("nombre")} respondió; quedó caliente y toca escribirle ${Decir.dia(sigue, hoy)}."
}

/** Compró: queda ganado y pasa a cliente. Con precio o medidas, además se crea su pedido. */
fun Obra.convertirProspecto(d: Datos): String {
    val l = prospecto(d["prospecto"]); val nombre = l.txt("nombre")
    val conPedido = d.hay("precio") || d.hay("precio_pieza") || d.hay("maquina") || d.hay("material") || MEDIDAS.keys.any { d.hay(it) }
    if (!conPedido && (d.hay("fecha_entrega") || d.hay("anticipo") || d.hay("cantidad") || d.hay("pieza"))) pide("¿En cuánto queda el pedido, y en qué máquina va?")
    if (l.txt("etapa") != Etapas.GANADO) cambia(PROS, l.id, *etapa(l, Etapas.GANADO)) else if (!conPedido) pide("$nombre ya estaba ganado. ¿Le hago un pedido? Dime el precio y la máquina.")
    val yaCliente = todo("clientes").firstOrNull { mismo(it.txt("nombre"), nombre) }
    if (yaCliente == null) crea("clientes", "nombre" to nombre, "telefono" to l.txt("whatsapp")) else if (yaCliente.txt("telefono").isEmpty() && l.txt("whatsapp").isNotEmpty()) cambia("clientes", yaCliente.id, "telefono" to l.txt("whatsapp"))
    if (!conPedido) return "$nombre quedó como ganado" + (if (yaCliente == null) " y ya es cliente." else "; ya era cliente.")
    val pedido = crearPedido(d, yaCliente?.txt("nombre") ?: nombre, d.texto("pieza") ?: l.txt("producto").ifEmpty { null })
    nota = "$nombre compró. $nota"
    return "$nombre quedó como ganado. $pedido"
}
