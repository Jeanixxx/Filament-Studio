package taller

/*
 * Las cosas sencillas del taller (materiales, proveedores, gastos fijos, ferias, ideas…): todas se ven, se crean, se
 * cambian y se borran igual, así que aquí solo se declara qué campos lleva cada una, como en formas.js de la pantalla.
 * De esa lista salen sus herramientas, sus preguntas y lo que Aurora dice.
 */

/** Un dato de una cosa. [dato] es como lo pide Aurora y [clave] como se guarda. Con [pregunta], es obligatorio al crear. */
class Campo(
    val dato: String,
    val clave: String,
    val ayuda: String,
    val pregunta: String = "",
    val inicial: Obra.() -> Any? = { "" },
    val dice: Obra.(Any?) -> String = { it.toString().ifEmpty { "nada" } },
    val lee: Obra.(Datos) -> Any?,
) {
    /** Como se dice en voz alta. */
    val dicho: String get() = mapOf("dia" to "día", "minimo" to "mínimo", "que_paso" to "qué pasó", "cada_horas" to "cada cuántas horas", "anticipo_dias" to "días de anticipo")[dato] ?: dato
}

private fun texto(dato: String, ayuda: String, pregunta: String = "", clave: String = dato) =
    Campo(dato, clave, ayuda, pregunta) { d -> if (pregunta.isEmpty() && d.vaciar(dato)) "" else d.texto(dato) }

private fun telefono(clave: String) = Campo("whatsapp", clave, "10 dígitos, o con lada") { it.telefono("whatsapp") }

private fun pesos(dato: String, clave: String, ayuda: String, pregunta: String = "") =
    Campo(dato, clave, ayuda, pregunta, { 0L }, { Decir.pesos((it as Number).toLong()) }) { it.pesos(dato, cero = pregunta.isEmpty()) }

private fun opcion(dato: String, clave: String, lista: List<String>, que: String, omision: String = lista[0], ayuda: String = "", otros: Map<String, String> = emptyMap()) =
    Campo(dato, clave, ayuda + Datos.o(lista), "", { omision }) { it.opcion(dato, lista, que, otros) }

private val MAQUINA = Campo("maquina", "proceso", "láser, resina, filamento o plotter", "¿Para qué máquina: láser, resina, filamento o plotter?") { it.maquina() }

private fun fecha(dato: String, ayuda: String, atras: Boolean = false, clave: String = "fecha", pregunta: String = "") = Campo(dato, clave, ayuda, pregunta,
    { if (atras) ahora else ms(hoy) }, { decirDia((it as Number).toLong()) }) { d -> d.dia(dato, atras)?.let { if (atras) msPasado(it) else ms(it) } }

private const val DIA_PASADO = "hoy, ayer, el viernes o AAAA-MM-DD; vacío = hoy"
private const val DIA_QUE_VIENE = "hoy, mañana, el viernes o AAAA-MM-DD; vacío = hoy"
val CATEGORIAS = listOf("Material", "Luz", "Renta", "Refacciones", "Otros")
val ORIGENES = listOf("Instagram", "Facebook", "WhatsApp", "Feria", "Otro")
val REPITE = mapOf("una vez" to "", "no" to "", "cada semana" to "Semanal", "cada mes" to "Mensual")

/** La categoría que no se reconozca va a «Otros», como siempre; la respuesta la dice. */
private val CATEGORIA = Campo("categoria", "categoria", Datos.o(CATEGORIAS) + "; vacío = Otros", "", { "Otros" }) { d -> d.texto("categoria")?.let { c -> CATEGORIAS.firstOrNull { Texto.simple(it) == Texto.simple(c) } ?: "Otros" } }

/**
 * [que] la nombra en la herramienta de borrar; [el], con su artículo. [mas] es el detalle que se dice y que ayuda a
 * reconocerla. [revisa] corre antes de guardar: valida, o arrastra lo que depende del cambio.
 */
class Cosa(
    val tabla: String,
    val que: String,
    val el: String,
    val campos: List<Campo>,
    val fijos: Obra.() -> Map<String, Any?> = { emptyMap() },
    val unica: Boolean = true,
    val nombre: Obra.(Renglon) -> String = { it.txt(campos[0].clave) },
    val revisa: Obra.(antes: Renglon?, despues: Renglon) -> Unit = { _, _ -> },
    val borra: Obra.(Renglon) -> Unit = {},
    val mas: Obra.(Renglon) -> String,
)

private fun junta(vararg partes: String) = partes.filter { it.isNotBlank() }.joinToString(", ")

object Cosas {
    val material = Cosa("materiales", "material", "el material", listOf(
        texto("nombre", "cómo se llama", "¿Cómo se llama el material?"), MAQUINA,
        Campo("hay", "stock", "cuánto hay, en su unidad", "", { 0.0 }, { Decir.numero((it as Number).toDouble()) }) { d -> d.cantidad("hay", d["unidad"].ifEmpty { unidadDe(d) }) },
        Campo("minimo", "minimo", "en cuánto avisar que se acaba", "", { 0.0 }, { Decir.numero((it as Number).toDouble()) }) { d -> d.cantidad("minimo", d["unidad"].ifEmpty { unidadDe(d) }) },
        texto("unidad", "g, ml, cm² o como se mida; vacío = la de su máquina"),
        texto("proveedor", "a quién se le compra"),
    ), revisa = { antes, m -> if (m.txt("unidad").isEmpty()) cambia("materiales", m.id, "unidad" to (antes?.txt("unidad")?.ifEmpty { null } ?: Maquinas.de(m.txt("proceso")).unidad)) }) { m ->
        junta(m.txt("proceso").lowercase(), "hay ${Decir.numero(m.num("stock"))} ${m.txt("unidad")}", if (m.num("stock") <= m.num("minimo")) "en su mínimo" else "", m.txt("proveedor"))
    }

    val proveedor = Cosa("proveedores", "proveedor", "el proveedor", listOf(
        texto("nombre", "cómo se llama", "¿Cómo se llama el proveedor?"), telefono("telefono"), texto("notas", "dónde comprar y a cuánto"),
    ), revisa = { antes, p -> // El material guarda el nombre de su proveedor: si cambia, se lo lleva.
        if (antes != null && antes.txt("nombre") != p.txt("nombre")) todo("materiales").filter { it.txt("proveedor").trim().equals(antes.txt("nombre").trim(), true) }
            .forEach { cambia("materiales", it.id, "proveedor" to p.txt("nombre")) }
    }) { junta(it.txt("telefono"), it.txt("notas")) }

    val cliente = Cosa("clientes", "cliente", "el cliente", listOf(
        texto("nombre", "nombre completo", "¿Cómo se llama el cliente?"), telefono("telefono"),
    ), revisa = { antes, c -> // El pedido guarda el nombre del cliente: si se corrige, se corrige en todos los suyos.
        if (antes != null && antes.txt("nombre") != c.txt("nombre")) todo("pedidos").filter { mismo(it.txt("cliente"), antes.txt("nombre")) }.forEach { cambia("pedidos", it.id, "cliente" to c.txt("nombre")) }
    }, borra = { c -> if (todo("pedidos").any { mismo(it.txt("cliente"), c.txt("nombre")) }) pide("${c.txt("nombre")} tiene pedidos guardados, así que no lo borro. ¿Quieres cambiarle algo?") }) { c -> junta(c.txt("telefono")) }

    val gasto = Cosa("gastos", "gasto", "el gasto", listOf(
        texto("concepto", "en qué se gastó", "¿En qué se gastó?"), pesos("monto", "monto", "pesos", "¿De cuánto fue el gasto?"), CATEGORIA, fecha("dia", DIA_PASADO, atras = true),
    ), unica = false) { junta(Decir.pesos(it.ent("monto")), it.txt("categoria"), decirDia(it.ent("fecha"))) }

    val gastoFijo = Cosa("gastosFijos", "gasto fijo", "el gasto fijo", listOf(
        texto("concepto", "qué se paga cada mes", "¿Qué se paga cada mes?"), pesos("monto", "monto", "pesos al mes", "¿Cuánto es al mes?"), CATEGORIA,
    )) { junta(Decir.pesos(it.ent("monto")) + " al mes", it.txt("categoria")) }

    val recordatorio = Cosa("recordatorios", "recordatorio", "el recordatorio", listOf(
        texto("titulo", "qué hay que hacer", "¿Qué hay que recordar?"), fecha("cuando", "hoy, mañana, en 3 días, el viernes, 25/12 o AAAA-MM-DD; vacío = hoy"),
        Campo("repite", "repite", "una vez, cada semana o cada mes; vacío = una vez", "", { "" }, { v -> REPITE.entries.first { it.value == v }.key }) { it.opcion("repite", listOf("Semanal", "Mensual"), "Se repite", REPITE) },
    ), fijos = { mapOf("hecho" to false) }, unica = false, revisa = { antes, r -> if (antes?.ent("fecha") != r.ent("fecha") && dia(r.ent("fecha")) < hoy) pide("Ese día ya pasó. ¿Para cuándo lo anoto?") }) {
        junta(decirDia(it.ent("fecha")), if (it.txt("repite").isEmpty()) "" else REPITE.entries.first { e -> e.value == it.txt("repite") }.key, if (it.si("hecho")) "hecho" else "")
    }

    val mantenimiento = Cosa("mantenimientos", "mantenimiento", "el mantenimiento", listOf(
        texto("tarea", "qué hay que hacerle", "¿Qué hay que hacerle a la máquina?"), MAQUINA,
        Campo("cada_horas", "cadaHoras", "cada cuántas horas de uso toca", "¿Cada cuántas horas de uso toca?", { 0.0 }, { Decir.numero((it as Number).toDouble()) }) { it.numero("cada_horas", "Cada cuántas horas de uso toca", 0.1) },
    ), fijos = { mapOf("desde" to ahora) }) { junta(it.txt("proceso").lowercase(), "lleva ${Decir.numero(horasDeUso(it))} de ${Decir.numero(it.num("cadaHoras"))} horas") }

    val falla = Cosa("fallas", "falla", "la falla", listOf(
        texto("que_paso", "qué salió mal", "¿Qué pasó?", "descripcion"), pesos("costo", "costo", "pesos que se perdieron", "¿Cuánto costó, en pesos?"), MAQUINA,
        opcion("tipo", "tipo", listOf("Merma", "Reposición"), "Fue", ayuda = "", otros = mapOf("garantía" to "Reposición")), fecha("dia", DIA_PASADO, atras = true),
    ), unica = false) { junta(Decir.pesos(it.ent("costo")), it.txt("tipo").lowercase(), it.txt("proceso").lowercase(), decirDia(it.ent("fecha"))) }

    val feria = Cosa("ferias", "feria", "la feria", listOf(
        texto("nombre", "cómo se llama", "¿Cómo se llama la feria?"), fecha("dia", "hoy, el sábado o AAAA-MM-DD; vacío = hoy"),
        pesos("ventas", "ventas", "pesos que se vendieron"), pesos("gasto", "gasto", "pesos que se gastaron"), texto("llevado", "qué se llevó"),
    ), unica = false) { junta(decirDia(it.ent("fecha")), "vendió ${Decir.pesos(it.ent("ventas"))}", "gastó ${Decir.pesos(it.ent("gasto"))}", if (it.txt("llevado").isEmpty()) "" else "llevó ${it.txt("llevado")}") }

    val idea = Cosa("ideas", "idea", "la idea", listOf(
        texto("titulo", "la idea", "¿Cuál es la idea?"), texto("nota", "detalle"), opcion("etapa", "estado", listOf("Idea", "Prueba", "A la venta"), "En qué va"),
    ), fijos = { mapOf("fecha" to ahora) }) { junta(if (it.txt("estado") == "Idea") "" else it.txt("estado").lowercase(), it.txt("nota")) }

    val diseno = Cosa("disenos", "diseño", "el diseño", listOf(
        texto("nombre", "cómo se llama el archivo", "¿Cómo se llama el diseño?"), texto("fuente", "de dónde es"),
        opcion("licencia", "licencia", listOf("Comercial", "Personal", "Sin revisar"), "Qué licencia tiene", "Sin revisar", "si se puede vender: "),
    )) { junta("licencia " + it.txt("licencia").lowercase(), it.txt("fuente")) }

    val publicacion = Cosa("publicaciones", "publicación", "la publicación", listOf(
        texto("titulo", "de qué es", "¿De qué es la publicación?"), opcion("red", "plataforma", listOf("Instagram", "Facebook", "TikTok", "WhatsApp"), "En qué red"),
        fecha("dia", "día en que toca publicar: $DIA_QUE_VIENE"), opcion("etapa", "estado", Contenido.orden, "En qué va"),
        texto("texto", "lo que dirá"), texto("fotos", "dónde están las fotos o videos", clave = "material"),
    ), unica = false) { junta(it.txt("plataforma"), decirDia(it.ent("fecha")), it.txt("estado").lowercase()) }

    val texto = Cosa("textos", "texto", "el texto", listOf(
        texto("titulo", "cómo se llama", "¿Cómo se llama el texto?"), texto("contenido", "el texto o los hashtags", "¿Qué dice?"), opcion("tipo", "tipo", listOf("Texto", "Hashtags"), "Qué es"),
    )) { it.txt("contenido") }

    val promocion = Cosa("promociones", "promoción", "la promoción", listOf(
        texto("nombre", "temporada o promoción", "¿Cómo se llama la promoción?"),
        Campo("dia", "", "día del año en que cae: 14/2 o AAAA-MM-DD", "¿Qué día cae?", { null }) { d -> d.dia("dia") },
        texto("notas", "el plan"),
        Campo("anticipo_dias", "anticipoDias", "con cuántos días empezar a preparar; vacío = 30", "", { 30L }, { it.toString() }) { it.entero("anticipo_dias", "Con cuántos días de anticipación aviso") },
    )) { p -> val f = proxima(p); junta(decirDia(ms(f)), "faltan ${f.toEpochDay() - hoy.toEpochDay()} días", "avisa ${p.ent("anticipoDias")} días antes", p.txt("notas")) }

    val perfil = Cosa("perfiles", "perfil", "el perfil", listOf(
        texto("nombre", "material o trabajo, como «MDF 3 mm»", "¿De qué material es el perfil?"), MAQUINA, texto("notas", "notas"),
        opcion("unidad", "unidad", listOf("mm/min", "mm/s"), "En qué va la velocidad del láser", ayuda = "velocidad del láser en "),
    ), borra = { p -> listOf("capas", "ajustes").forEach { t -> todo(t).filter { it.ent("perfilId") == p.ent("id") }.forEach { borra(t, it.id) } } }) { p ->
        junta(p.txt("proceso").lowercase(),
            todo("capas").filter { it.ent("perfilId") == p.ent("id") }.joinToString("; ") { "capa ${it.txt("capa")} ${it.txt("modo")} a ${Decir.numero(it.num("velocidad"))} ${p.txt("unidad")} y ${Decir.numero(it.num("potencia"))}%" },
            todo("ajustes").filter { it.ent("perfilId") == p.ent("id") }.joinToString("; ") { "${it.txt("nombre")} ${it.txt("valor")}" }, p.txt("notas"))
    }

    /** Lo que solo se borra por aquí; crear y cambiar tienen herramienta propia porque viven dentro de otra cosa. */
    private val capa = Cosa("capas", "capa", "la capa", emptyList(), nombre = { c -> "${uno("perfiles", c.ent("perfilId"))?.txt("nombre").orEmpty()}, capa ${c.txt("capa")}" }) { it.txt("modo") }
    private val ajuste = Cosa("ajustes", "ajuste", "el ajuste", emptyList(), nombre = { a -> "${uno("perfiles", a.ent("perfilId"))?.txt("nombre").orEmpty()}, ${a.txt("nombre")}" }) { it.txt("valor") }
    private val paso = Cosa("tareas", "paso", "el paso", emptyList(), nombre = { t -> t.txt("texto") }) { t -> uno("pedidos", t.ent("pedidoId"))?.let { "pedido #${it.id} de ${it.txt("cliente")}" }.orEmpty() }
    private val prospecto = Cosa("prospectos", "prospecto", "el prospecto", emptyList(), nombre = { it.txt("nombre") }) { junta(it.txt("producto"), it.txt("etapa").lowercase()) }

    /** Todo lo que se puede borrar por su nombre. Los pedidos y los pagos tienen su propia herramienta. */
    val borrables = listOf(cliente, prospecto, gasto, gastoFijo, recordatorio, material, proveedor, mantenimiento, falla, feria, idea, diseno, publicacion, texto, promocion, perfil, capa, ajuste, paso)
}

private fun unidadDe(d: Datos): String = runCatching { d.maquina() }.getOrNull()?.let { Maquinas.de(it).unidad }.orEmpty()

/** Mismo nombre, mismo cliente, como en la pantalla; aquí tampoco cuentan los acentos. */
internal fun mismo(a: String, b: String): Boolean = Texto.simple(a) == Texto.simple(b)

/** Horas de uso desde el último servicio: las de los pedidos listos o entregados de esa máquina. */
fun Obra.horasDeUso(m: Renglon): Double = todo("pedidos").filter { it.txt("proceso") == m.txt("proceso") && it.ent("creado") >= m.ent("desde") && it.txt("estado") in listOf(Estados.LISTO, Estados.ENTREGADO) }.sumOf { it.num("horasMaquina") }

/** La próxima vez que cae una temporada. Un 29 de febrero cae el 28 en los años que no lo tienen. */
fun Obra.proxima(p: Renglon): java.time.LocalDate {
    fun en(anio: Int) = java.time.LocalDate.of(anio, p.ent("mes").toInt().coerceIn(1, 12), 1).let { it.withDayOfMonth(p.ent("dia").toInt().coerceIn(1, it.lengthOfMonth())) }
    return en(hoy.year).let { if (it < hoy) en(hoy.year + 1) else it }
}

// ---------------------------------------------------------------- lo que se hace igual con todas

/** «el gasto «Luz» ($350, Luz, hoy)». */
fun Obra.di(c: Cosa, r: Renglon): String { val m = c.mas(this, r).corto(140); return "${c.el} «${c.nombre(this, r)}»" + if (m.isEmpty()) "" else " ($m)" }

/** Para oírse: lo largo se corta en una palabra. */
internal fun String.corto(max: Int) = if (length <= max) this else take(max).substringBeforeLast(' ') + "…"
internal fun String.mayuscula() = replaceFirstChar { it.uppercase() }

/** La única cosa que coincide con lo dicho; si hay varias o ninguna, lo pregunta. */
fun Obra.busca(c: Cosa, dicho: String, entre: List<Renglon> = todo(c.tabla)): Renglon = escoge(c.el, dicho, entre, { c.nombre(this, it) }, { c.mas(this, it) })

fun Obra.escoge(el: String, dicho: String, entre: List<Renglon>, nombre: (Renglon) -> String, mas: (Renglon) -> String): Renglon {
    val que = el.substringAfter(" ")
    if (entre.isEmpty()) pide("No hay nada guardado como $que. ¿Lo anoto primero?")
    if (dicho.isBlank()) pide("¿De qué $que hablas?")
    fun nombres(l: List<Renglon>): String { val n = l.take(4).map(nombre); return Datos.o(if (n.distinct().size == n.size) n else l.take(4).map { "${nombre(it)} (${mas(it)})" }) + if (l.size > 4) ", entre otros" else "" }
    return when (val e = Elegir.de(dicho, entre, nombre, mas)) {
        is Elegir.Fallo.Una -> e.es
        is Elegir.Fallo.Varias -> pide("Hay ${e.son.size} que coinciden con «$dicho»: ¿${nombres(e.son)}?")
        is Elegir.Fallo.Cerca -> pide("No encontré $el «$dicho». ¿Será ${nombres(e.son)}?")
        Elegir.Fallo.Nada -> pide("No encontré $el «$dicho»." + if (entre.size <= 4) " ¿Será ${nombres(entre)}?" else " ¿Me lo dices de otra forma?")
    }
}

private fun Obra.repetida(c: Cosa, r: Renglon) {
    if (c.unica) todo(c.tabla).firstOrNull { it.id != r.id && mismo(c.nombre(this, it), c.nombre(this, r)) }?.let { pide("Ya está ${di(c, it)}. ¿Quieres cambiarle algo a ese?") }
}

/** La promoción guarda mes y día por separado; lo demás se guarda tal cual. */
private fun guardable(campo: Campo, v: Any?): List<Pair<String, Any?>> = if (v is java.time.LocalDate) listOf("mes" to v.monthValue.toLong(), "dia" to v.dayOfMonth.toLong()) else listOf(campo.clave to v)

fun Obra.crear(c: Cosa, d: Datos): String {
    val v = c.campos.flatMap { k -> guardable(k, k.lee(this, d) ?: if (k.pregunta.isNotEmpty()) pide(k.pregunta) else k.inicial(this)) }
    val r = crea(c.tabla, *(v + c.fijos(this).toList()).toTypedArray())
    repetida(c, r); c.revisa(this, null, r)
    val dicho = di(c, uno(c.tabla, r.id)!!)
    nota = dicho.mayuscula()
    return "Anoté $dicho."
}

fun Obra.cambiar(c: Cosa, d: Datos, entre: List<Renglon> = todo(c.tabla)): String {
    val r = busca(c, d[c.selector], entre)
    val nuevos = c.campos.mapNotNull { k ->
        if (!d.hay(k.dato)) null else k to if (k.clave == "stock" || k.clave == "minimo") d.cantidad(k.dato, d["unidad"].ifEmpty { r.txt("unidad") }) else k.lee(this, d)
    }
    if (nuevos.isEmpty()) pide("¿Qué le cambio a ${c.el} «${c.nombre(this, r)}»: ${Datos.o(c.campos.map { it.dicho })}?")
    val listo = cambia(c.tabla, r.id, *nuevos.flatMap { (k, v) -> guardable(k, v) }.toTypedArray())
    if (iguales(r, listo)) pide("${c.el.mayuscula()} «${c.nombre(this, r)}» ya estaba así; no cambié nada.")
    repetida(c, listo); c.revisa(this, r, listo)
    val dichos = nuevos.filter { (k, _) -> k.clave.isEmpty() || !igual(r[k.clave], listo[k.clave]) }.map { (k, _) ->
        if (k.clave.isEmpty()) "cae ${decirDia(ms(proxima(listo)))}" else "${k.dicho} ${k.dice(this, listo[k.clave])} (antes ${k.dice(this, r[k.clave])})"
    }
    return "En ${c.el} «${c.nombre(this, r)}»: ${dichos.joinToString("; ")}."
}

fun Obra.ver(c: Cosa, dicho: String, plural: String, lista: List<Renglon> = todo(c.tabla), resumen: String = ""): String {
    val hay = if (dicho.isBlank()) lista else when (val e = Elegir.de(dicho, todo(c.tabla), { c.nombre(this, it) }, { c.mas(this, it) })) {
        is Elegir.Fallo.Una -> listOf(e.es)
        is Elegir.Fallo.Varias -> e.son
        else -> return "No encontré $plural que sean «$dicho»."
    }
    if (hay.isEmpty()) return "No hay $plural."
    return "${hay.size} ${if (hay.size == 1) c.que else plural}$resumen: " + Decir.lista(hay.map { r -> c.nombre(this, r) + c.mas(this, r).corto(if (hay.size == 1) 600 else 80).let { if (it.isEmpty()) "" else ", $it" } }) + "."
}

fun Obra.borrar(c: Cosa, dicho: String): String {
    val r = busca(c, dicho); val como = di(c, r)
    c.borra(this, r); borra(c.tabla, r.id)
    return "Borré $como."
}

/** El dato con que se dice cuál: «material», «gasto_fijo», «diseno». */
val Cosa.selector: String get() = Texto.simple(que).replace(' ', '_')
