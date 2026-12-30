package taller

/** Lo que hace una herramienta con la base: agrega algo, cambia algo que ya estaba o borra. Las que solo leen no tienen clase. */
enum class Clase(val kind: String) { CREA("create"), CAMBIA("change"), BORRA("delete") }

/**
 * Herramienta que el Taller le ofrece a Aurora (docs/aurora.md). [hace] trabaja sobre la [Obra] y devuelve lo que Aurora
 * dirá; si algo falta o es ambiguo, lanza [Pregunta] y no se guarda nada. [confirmar] es la pregunta de Aurora antes de
 * hacerla: siempre en las que borran, y en todas si el hub es de antes de la v2. Los datos que no son obligatorios
 * empiezan con «(opcional)».
 */
class Herramienta(
    val nombre: String,
    val descripcion: String,
    val clase: Clase? = null,
    val datos: Map<String, String> = emptyMap(),
    val confirmar: String = "",
    val hace: Obra.(Datos) -> String,
) {
    val escribe: Boolean get() = clase != null
    /** Todo lo que escribe queda en la [Libreta] con su antes y su después, así que todo se deshace. */
    val deshace: Boolean get() = escribe
}

object CatalogoAurora {
    const val DESHACER = "deshacer_aurora"

    private const val PEDIDO = "número del pedido (#12) o nombre del cliente"
    private const val ANTES = "hoy, ayer, el viernes o AAAA-MM-DD; vacío = hoy"
    private fun op(s: String) = "(opcional) $s"
    private val DE_PEDIDO = arrayOf(
        "cantidad" to op("cuántas piezas; vacío = 1"), "precio" to op("pesos por TODO el pedido; vacío = el que salga de las medidas"), "precio_pieza" to op("pesos por cada pieza, si se dijo así"),
        "maquina" to op("láser, resina, filamento o plotter; vacío = la del material o las medidas"), "fecha_entrega" to op("hoy, el viernes, 25/12 o AAAA-MM-DD; vacío = sin fecha"), "anticipo" to op("pesos que ya dejó"),
        "material" to op("material del inventario que se descuenta al entregar"), "consumo" to op("cuánto material usa todo el pedido, en la unidad del material"), "costo" to op("pesos que te cuesta todo el pedido"), "origen" to op(Datos.o(ORIGENES)),
    ) + MEDIDAS.map { it.key to op(it.value) }

    // ----- Las cosas sencillas: su herramienta sale de los campos que declara cada una (AuroraCosas.kt) -----

    private fun ver(nombre: String, desc: String, c: Cosa, plural: String, lista: Obra.() -> List<Renglon> = { todo(c.tabla) }, resumen: String = "") =
        Herramienta(nombre, desc, null, mapOf(c.selector to op("solo ${c.el} que se diga"))) { d -> ver(c, d[c.selector], plural, lista(), resumen) }

    private fun crea(nombre: String, desc: String, c: Cosa) = c.campos.filter { it.pregunta.isNotEmpty() }.let { pide ->
        Herramienta(nombre, desc, Clase.CREA, c.campos.associate { it.dato to if (it.pregunta.isEmpty()) op(it.ayuda) else it.ayuda }, "¿Anoto ${c.el}: ${pide.joinToString(", ") { "{${it.dato}}" }}?") { crear(c, it) }
    }

    /**
     * La pregunta de una que cambia nombra todos sus datos: Aurora solo la usa si llegaron todos, y si no, hace la suya, que
     * dice exactamente lo que llegó.
     */
    private fun todos(que: String, datos: Map<String, String>) = "¿Cambio $que: ${datos.keys.joinToString(", ") { "{$it}" }}?"

    private fun cambia(nombre: String, desc: String, c: Cosa, entre: Obra.() -> List<Renglon> = { todo(c.tabla) }): Herramienta {
        val datos = mapOf(c.selector to "cuál, por su nombre") + c.campos.associate { it.dato to op(it.ayuda.replace(Regex("; vacío = .*"), "")) }
        return Herramienta(nombre, desc, Clase.CAMBIA, datos, todos(c.el, datos)) { cambiar(c, it, entre(this)) }
    }

    val herramientas: List<Herramienta> = listOf(
        // ----- Solo leen: Aurora responde al momento -----
        Herramienta("resumen_de_hoy", "Lo del taller hoy: entregas, cobros, recordatorios, clientes a quienes escribir, publicaciones, mantenimiento y material por acabarse") { resumenDeHoy() },
        Herramienta("pedidos_pendientes", "Pedidos sin entregar con su etapa, fecha de entrega y lo que deben", null, mapOf("cliente" to op("solo los de este cliente"))) { pedidosPendientes(it["cliente"]) },
        Herramienta("ver_pedido", "Todo de un pedido, también si ya se entregó: piezas, precio, pagos, fecha, pasos y material", null, mapOf("pedido" to PEDIDO)) { verPedido(it["pedido"]) },
        Herramienta("cobros_pendientes", "Pedidos con saldo por cobrar y el total") { cobrosPendientes() },
        Herramienta("ventas_del_mes", "Cobrado, gastado y ganancia del mes contra la meta", null, mapOf("mes" to op("diciembre o 2026-12; vacío = este mes"))) { ventasDelMes(it["mes"]) },
        Herramienta("cotizar", "Calcula cuánto cobrar por un trabajo con las tarifas guardadas; no guarda nada. Si aceptan, crear_pedido recibe las mismas medidas", null,
            mapOf("maquina" to op("láser, resina, filamento o plotter; vacío = la de las medidas o el material"), "material" to op("material del inventario"), "cantidad" to op("cuántas piezas; vacío = 1")) + MEDIDAS.mapValues { op(it.value) }) { cotizar(it) },
        Herramienta("ver_clientes", "Clientes y lo que deben; de uno, su WhatsApp y sus pedidos", null, mapOf("cliente" to op("solo este"))) { verClientes(it["cliente"]) },
        Herramienta("ver_prospectos", "Gente interesada que no ha comprado; de una persona, todo lo anotado", null, mapOf("prospecto" to op("solo esta persona"), "etapa" to op(Datos.o(Etapas.orden)))) { verProspectos(it) },
        Herramienta("seguimientos_de_hoy", "Clientes interesados a quienes toca escribir hoy por WhatsApp") { seguimientosDeHoy() },
        ver("ver_materiales", "Inventario: cuánto hay de cada material", Cosas.material, "materiales"),
        Herramienta("materiales_por_acabarse", "Material en o bajo su mínimo") {
            val bajos = todo("materiales").filter { it.num("stock") <= it.num("minimo") }
            if (bajos.isEmpty()) "Ningún material está en su mínimo." else "Material por acabarse: " + Decir.lista(bajos.map { "${it.txt("nombre")}, quedan ${Decir.numero(it.num("stock"))} ${it.txt("unidad")}" + it.txt("proveedor").let { p -> if (p.isBlank()) "" else " ($p)" } }) + "."
        },
        ver("ver_proveedores", "Proveedores, su WhatsApp y a cuánto venden", Cosas.proveedor, "proveedores"),
        ver("ver_mantenimientos", "Mantenimiento de las máquinas: horas que llevan y cada cuánto toca", Cosas.mantenimiento, "mantenimientos", { todo("mantenimientos").sortedByDescending { horasDeUso(it) / it.num("cadaHoras").coerceAtLeast(0.1) } }),
        Herramienta("ver_fallas", "Mermas y reposiciones de un mes y cuánto costaron", null, mapOf("mes" to op("vacío = este mes"))) { d -> val m = mes(d["mes"]); val l = delMes("fallas", m); ver(Cosas.falla, "", "fallas", l, " ${decirMes(m)} por ${Decir.pesos(l.sumOf { it.ent("costo") })}") },
        Herramienta("ver_gastos", "Gastos de un mes y su total", null, mapOf("mes" to op("vacío = este mes"))) { d -> val m = mes(d["mes"]); val l = delMes("gastos", m).sortedByDescending { it.ent("fecha") }; ver(Cosas.gasto, "", "gastos", l, " ${decirMes(m)} por ${Decir.pesos(l.sumOf { it.ent("monto") })}") },
        ver("ver_gastos_fijos", "Lo que se paga cada mes", Cosas.gastoFijo, "gastos fijos"),
        ver("ver_recordatorios", "Recordatorios del taller sin hacer", Cosas.recordatorio, "recordatorios", { todo("recordatorios").filter { !it.si("hecho") }.sortedBy { it.ent("fecha") } }),
        ver("ver_ferias", "Ferias: cuánto se vendió y se gastó", Cosas.feria, "ferias", { todo("ferias").sortedByDescending { it.ent("fecha") } }),
        ver("ver_ideas", "Ideas de producto y en qué van", Cosas.idea, "ideas"),
        ver("ver_disenos", "Archivos de diseño y si su licencia deja vender", Cosas.diseno, "diseños"),
        ver("ver_publicaciones", "Publicaciones de redes pendientes, su día y su etapa", Cosas.publicacion, "publicaciones", { todo("publicaciones").filter { it.txt("estado") != Contenido.PUBLICADO }.sortedBy { it.ent("fecha") } }),
        ver("ver_promociones", "Temporadas y promociones del año y cuántos días faltan", Cosas.promocion, "promociones", { todo("promociones").sortedBy { proxima(it) } }),
        ver("ver_textos", "Textos y hashtags guardados para copiar", Cosas.texto, "textos"),
        ver("ver_perfiles", "Parámetros de las máquinas por material: capas del láser y ajustes", Cosas.perfil, "perfiles"),
        Herramienta("ver_tarifas", "Tarifas con que se cotiza, la ganancia y la meta del mes", null, mapOf("tarifa" to op("solo esta"))) { d ->
            if (d.hay("tarifa")) tarifaDe(d["tarifa"]).let { "${it.etiqueta}: ${Decir.numero(tarifa(it.key))}." } else Tarifas.lista.joinToString("; ") { "${it.etiqueta} ${Decir.numero(tarifa(it.key))}" } + "."
        },

        // ----- Agregan -----
        Herramienta("crear_pedido", "Crea un pedido. Si el cliente no existe, lo da de alta en la misma orden. Pide precio o medidas; con medidas también guarda costo, material y horas", Clase.CREA,
            mapOf("cliente" to "nombre del cliente", "pieza" to "qué es lo que pidió", *DE_PEDIDO, "whatsapp" to op("del cliente, 10 dígitos"), "cliente_nuevo" to op("sí = darlo de alta aunque haya uno parecido")),
            "¿Creo el pedido de {cliente}: {cantidad} de {pieza} por {precio} pesos?") { crearPedido(it) },
        crea("crear_cliente", "Da de alta un cliente", Cosas.cliente),
        Herramienta("registrar_pago", "Anota un pago (abono o liquidación) de un pedido", Clase.CREA,
            mapOf("pedido" to PEDIDO, "monto" to "pesos, «todo» o «la mitad»", "dia" to op(ANTES)), "¿Anoto un pago de {monto} pesos al pedido {pedido}?") { registrarPago(it) },
        Herramienta("agregar_paso", "Agrega un paso a la lista de un pedido", Clase.CREA, mapOf("pedido" to PEDIDO, "paso" to "qué hay que hacer"), "¿Agrego el paso «{paso}» al pedido {pedido}?") { agregarPaso(it) },
        Herramienta("crear_prospecto", "Anota a alguien que preguntó y no ha comprado", Clase.CREA, mapOf("nombre" to "cómo se llama", "whatsapp" to op("10 dígitos"), "producto" to op("qué quiere"), "detalle" to op("medidas, colores…"), "presupuesto" to op("pesos"),
            "interes" to op("caliente, tibio o frío; vacío = tibio"), "etapa" to op(Datos.o(Etapas.orden) + "; vacío = Interesado"), "notas" to op("lo que sea"), "permiso" to op("sí, si dijo que se le puede escribir")), "¿Anoto a {nombre} como prospecto?") { crearProspecto(it) },
        crea("registrar_gasto", "Anota un gasto del taller", Cosas.gasto),
        crea("crear_gasto_fijo", "Agrega algo que se paga cada mes", Cosas.gastoFijo),
        Herramienta("registrar_gastos_fijos", "Anota como gasto de hoy los fijos que este mes todavía no se registran", Clase.CREA, mapOf("gasto_fijo" to op("solo este; vacío = todos los que faltan")), "¿Anoto los gastos fijos que faltan este mes?") { registrarFijos(it["gasto_fijo"]) },
        crea("nuevo_recordatorio", "Anota un recordatorio del taller", Cosas.recordatorio),
        crea("crear_material", "Agrega un material al inventario", Cosas.material),
        crea("crear_proveedor", "Agrega un proveedor", Cosas.proveedor),
        crea("crear_mantenimiento", "Agrega un mantenimiento que toca cada tantas horas de uso", Cosas.mantenimiento),
        crea("registrar_falla", "Anota una merma o una reposición por garantía", Cosas.falla),
        crea("crear_feria", "Anota una feria", Cosas.feria),
        crea("apuntar_idea", "Apunta una idea de producto", Cosas.idea),
        crea("guardar_diseno", "Guarda un archivo de diseño con su licencia", Cosas.diseno),
        crea("crear_publicacion", "Planea una publicación para redes; no publica nada", Cosas.publicacion),
        crea("crear_promocion", "Agrega una temporada o promoción de cada año", Cosas.promocion),
        crea("guardar_texto", "Guarda un texto o hashtags para copiar", Cosas.texto),
        crea("crear_perfil", "Agrega un perfil de parámetros de una máquina para un material", Cosas.perfil),

        // ----- Cambian -----
        Herramienta("avanzar_pedido", "Pasa un pedido a su siguiente etapa (Nuevo, En producción, Listo, Entregado)", Clase.CAMBIA, mapOf("pedido" to PEDIDO), "¿Paso el pedido {pedido} a su siguiente etapa?") { avanzarPedido(it["pedido"], entregar = false) },
        Herramienta("entregar_pedido", "Marca un pedido como entregado (descuenta su material)", Clase.CAMBIA, mapOf("pedido" to PEDIDO), "¿Marco como entregado el pedido {pedido}?") { avanzarPedido(it["pedido"], entregar = true) },
        Herramienta("regresar_pedido", "Regresa un pedido a una etapa anterior; si ya estaba entregado, su material vuelve", Clase.CAMBIA, mapOf("pedido" to PEDIDO, "etapa" to op("Nuevo, En producción o Listo; vacío = la anterior")), "¿Regreso el pedido {pedido} a su etapa anterior?") { regresarPedido(it) },
        mapOf("pedido" to PEDIDO, "pieza" to op("qué es"), "cantidad" to op("cuántas piezas"), "precio" to op("pesos por todo el pedido"), "fecha_entrega" to op("el viernes, 25/12, AAAA-MM-DD o «sin fecha»"), "etapa" to op(Datos.o(Estados.orden)),
            "cliente" to op("otro cliente"), "cliente_nuevo" to op("sí = darlo de alta si no existe"), "costo" to op("pesos que te cuesta"), "horas" to op("de máquina, de todo el pedido"), "material" to op("del inventario, o «ninguno»"), "consumo" to op("material que usa todo el pedido"), "origen" to op(Datos.o(ORIGENES))).let { datos ->
            Herramienta("cambiar_pedido", "Cambia un pedido: precio, fecha de entrega, cantidad, etapa, cliente o material", Clase.CAMBIA, datos, todos("el pedido", datos)) { cambiarPedido(it) }
        },
        Herramienta("completar_paso", "Marca hecho un paso de un pedido (y los de antes), o lo regresa", Clase.CAMBIA, mapOf("pedido" to PEDIDO, "paso" to op("cuál; vacío = el que sigue"), "hecho" to op("sí o no; vacío = sí")), "¿Marco hecho el siguiente paso del pedido {pedido}?") { completarPaso(it) },
        cambia("cambiar_cliente", "Corrige el nombre o el WhatsApp de un cliente, también en sus pedidos", Cosas.cliente),
        mapOf("prospecto" to "nombre", "nombre" to op("nombre corregido"), "whatsapp" to op("10 dígitos"), "producto" to op("qué quiere"), "detalle" to op("medidas, colores…"), "presupuesto" to op("pesos"), "interes" to op("caliente, tibio o frío"), "notas" to op("notas"),
            "etapa" to op(Datos.o(Etapas.orden)), "motivo" to op("por qué no compró, si pasa a Perdido"), "escribirle" to op("qué día toca: mañana, el lunes, AAAA-MM-DD"), "permiso" to op("sí o no: dijo que se le puede escribir"), "mensajes" to op("no = ya no escribirle; sí = otra vez")).let { datos ->
            Herramienta("cambiar_prospecto", "Cambia un prospecto: etapa, interés, notas, cuándo escribirle", Clase.CAMBIA, datos, todos("el prospecto", datos)) { cambiarProspecto(it) }
        },
        Herramienta("avanzar_prospecto", "Pasa un prospecto a su siguiente etapa (Nuevo, Interesado, Cotización enviada, Seguimiento, Ganado)", Clase.CAMBIA, mapOf("prospecto" to "nombre"), "¿Paso a {prospecto} a su siguiente etapa?") { avanzarProspecto(it["prospecto"]) },
        Herramienta("ya_le_escribi", "Anota que Jean ya le mandó el mensaje a un prospecto y calcula cuándo toca el que sigue; no manda nada", Clase.CAMBIA, mapOf("prospecto" to "nombre"), "¿Anoto que ya le escribiste a {prospecto}?") { yaLeEscribi(it["prospecto"]) },
        Herramienta("prospecto_respondio", "Anota que un prospecto contestó", Clase.CAMBIA, mapOf("prospecto" to "nombre", "escribirle" to op("qué día seguir la plática; vacío = mañana")), "¿Anoto que {prospecto} respondió?") { prospectoRespondio(it) },
        Herramienta("convertir_prospecto", "Un prospecto compró: queda ganado y pasa a cliente; con precio (o medidas) y máquina, también se crea su pedido", Clase.CAMBIA, mapOf("prospecto" to "nombre", "pieza" to op("qué compró; vacío = lo que quería"), *DE_PEDIDO), "¿Paso a {prospecto} a cliente?") { convertirProspecto(it) },
        Herramienta("reponer_material", "Suma material que llegó al inventario", Clase.CAMBIA, mapOf("material" to "cuál", "cantidad" to "cuánto llegó, en su unidad"), "¿Sumo {cantidad} a {material}?") { moverMaterial(it, 1) },
        Herramienta("descontar_material", "Resta material que se usó o se echó a perder", Clase.CAMBIA, mapOf("material" to "cuál", "cantidad" to "cuánto se gastó, en su unidad"), "¿Descuento {cantidad} de {material}?") { moverMaterial(it, -1) },
        cambia("cambiar_material", "Corrige un material: cuánto hay, su mínimo, su proveedor", Cosas.material),
        cambia("cambiar_proveedor", "Cambia los datos de un proveedor", Cosas.proveedor),
        Herramienta("mantenimiento_hecho", "Anota que ya se hizo un mantenimiento: sus horas empiezan de cero", Clase.CAMBIA, mapOf("mantenimiento" to "cuál, por su tarea o su máquina"), "¿Anoto que ya se hizo {mantenimiento}?") { d ->
            val m = busca(Cosas.mantenimiento, d["mantenimiento"]); val h = horasDeUso(m); cambia("mantenimientos", m.id, "desde" to ahora)
            "Anoté que ya se hizo «${m.txt("tarea")}» en ${m.txt("proceso").lowercase()}; llevaba ${Decir.numero(h)} horas y vuelve a tocar en ${Decir.numero(m.num("cadaHoras"))}."
        },
        cambia("cambiar_mantenimiento", "Cambia un mantenimiento", Cosas.mantenimiento),
        cambia("cambiar_falla", "Corrige una falla anotada", Cosas.falla),
        cambia("cambiar_gasto", "Corrige un gasto anotado", Cosas.gasto),
        cambia("cambiar_gasto_fijo", "Cambia un gasto de cada mes", Cosas.gastoFijo),
        Herramienta("completar_recordatorio", "Marca hecho un recordatorio; si se repite, pasa a la siguiente vez", Clase.CAMBIA, mapOf("recordatorio" to "cuál"), "¿Marco hecho el recordatorio {recordatorio}?") { completarRecordatorio(it["recordatorio"]) },
        cambia("cambiar_recordatorio", "Cambia un recordatorio de día, de texto o cada cuánto se repite", Cosas.recordatorio, { todo("recordatorios").filter { !it.si("hecho") } }),
        cambia("cambiar_feria", "Cambia una feria: cuánto se vendió, cuánto se gastó", Cosas.feria),
        cambia("cambiar_idea", "Cambia una idea o la etapa en que va", Cosas.idea),
        cambia("cambiar_diseno", "Cambia un diseño o su licencia", Cosas.diseno),
        cambia("cambiar_publicacion", "Cambia una publicación planeada; no publica nada", Cosas.publicacion),
        Herramienta("avanzar_publicacion", "Pasa una publicación a su siguiente etapa (Idea, Grabar, Editar, Programado, Publicado); no publica nada", Clase.CAMBIA, mapOf("publicacion" to "cuál"), "¿Paso la publicación {publicacion} a su siguiente etapa?") { d ->
            val p = busca(Cosas.publicacion, d["publicacion"], todo("publicaciones").filter { it.txt("estado") != Contenido.PUBLICADO }); val e = Contenido.siguiente(p.txt("estado")) ?: Contenido.PUBLICADO
            cambia("publicaciones", p.id, "estado" to e); "La publicación «${p.txt("titulo")}» pasó de ${p.txt("estado").lowercase()} a ${e.lowercase()}."
        },
        cambia("cambiar_promocion", "Cambia una promoción o temporada", Cosas.promocion),
        cambia("cambiar_texto", "Cambia un texto guardado", Cosas.texto),
        cambia("cambiar_perfil", "Cambia el nombre, las notas o la unidad de un perfil", Cosas.perfil),
        Herramienta("poner_ajuste", "Pone o cambia un ajuste de un perfil: temperatura, exposición, pasadas…", Clase.CAMBIA, mapOf("perfil" to "cuál", "ajuste" to "qué ajuste", "valor" to "su valor", "unidad" to op("°C, s, mm…")), "¿Pongo {ajuste} en {valor} en el perfil {perfil}?") { ponerAjuste(it) },
        Herramienta("poner_capa", "Pone o cambia una capa del láser en un perfil", Clase.CAMBIA, mapOf("perfil" to "cuál", "capa" to op("número: 00, 01…; vacío = una nueva"), "velocidad" to op("en la unidad del perfil"), "potencia" to op("por ciento, 0 a 100"), "modo" to op(Datos.o(MODOS)), "salida" to op("sí o no"), "aire" to op("sí o no")),
            "¿Cambio en el perfil {perfil} la capa {capa}: {velocidad}, {potencia}, {modo}, {salida}, {aire}?") { ponerCapa(it) },
        Herramienta("cambiar_tarifa", "Cambia una tarifa de cotizar, la ganancia o la meta del mes; los pedidos ya hechos no se mueven", Clase.CAMBIA, mapOf("tarifa" to "cuál, como «ganancia», «meta» o «filamento por gramo»", "valor" to "número, en pesos o por ciento"), "¿Pongo la tarifa {tarifa} en {valor}?") { cambiarTarifa(it) },
        Herramienta(DESHACER, "Deshace lo último que Aurora hizo en el Taller, o una orden en especial. No pisa lo que Jean cambió después", Clase.CAMBIA, mapOf("orden" to op("id de la orden; vacío = lo último que hizo Aurora")), "¿Deshago lo que Aurora hizo en la orden {orden}?") { error("la hace TallerAurora") },

        // ----- Borran: Aurora siempre pregunta antes -----
        Herramienta("cancelar_pedido", "Cancela un pedido: lo borra con sus pagos y sus pasos (el Taller no guarda pedidos cancelados)", Clase.BORRA, mapOf("pedido" to PEDIDO), "¿Borro el pedido {pedido}, con sus pagos y sus pasos?") { cancelarPedido(it["pedido"]) },
        Herramienta("borrar_pago", "Borra un pago anotado de un pedido", Clase.BORRA, mapOf("pedido" to PEDIDO, "monto" to op("pesos; hace falta si tiene varios")), "¿Borro un pago del pedido {pedido}?") { borrarPago(it) },
        Herramienta("borrar", "Borra algo del Taller por su nombre", Clase.BORRA, mapOf("que" to Datos.o(Cosas.borrables.map { it.que }), "cual" to "su nombre"), "¿Borro {que} «{cual}»?") { d ->
            val que = d.opcion("que", Cosas.borrables.map { it.que }, "Qué borro", mapOf("temporada" to "promoción", "archivo" to "diseño", "tarea" to "paso", "merma" to "falla")) ?: pide("¿Qué borro, y cómo se llama?")
            borrar(Cosas.borrables.first { it.que == que }, d["cual"])
        },
    )

    fun buscar(nombre: String): Herramienta? = herramientas.firstOrNull { it.nombre == nombre }

    /** El catálogo como lo pide el contrato (docs/aurora.md). `effect` y `confirm` son de la v1; `kind` y `undo`, de la v2. */
    fun json(): String = Json.de(mapOf("ok" to true, "tools" to herramientas.map { h ->
        buildMap {
            put("name", h.nombre); put("description", h.descripcion); put("effect", if (h.escribe) "write" else "read"); put("params", h.datos)
            h.clase?.let { put("kind", it.kind) }; if (h.deshace) put("undo", true); if (h.confirmar.isNotBlank()) put("confirm", h.confirmar)
        }
    }))
}

// ---------------------------------------------------------------- lo suelto

private val MODOS = listOf("Line", "Fill", "Fill+Line", "Offset Fill", "Image")

private fun Obra.moverMaterial(d: Datos, signo: Int): String {
    val m = busca(Cosas.material, d["material"]); val u = m.txt("unidad"); val era = m.num("stock")
    val n = d.cantidad("cantidad", u)?.takeIf { it > 0 } ?: pide("¿Cuánto ${if (signo > 0) "llegó" else "se gastó"} de ${m.txt("nombre")}, en $u?")
    if (signo < 0 && n > era) pide("De ${m.txt("nombre")} solo hay ${Decir.numero(era)} $u, y me dices ${Decir.numero(n)}. ¿Cuánto se gastó?")
    val q = redondo(era + signo * n); cambia("materiales", m.id, "stock" to q)
    return "${if (signo > 0) "Sumé" else "Desconté"} ${Decir.numero(n)} $u ${if (signo > 0) "a" else "de"} ${m.txt("nombre")}; quedan ${Decir.numero(q)} $u." + if (signo < 0 && q <= m.num("minimo")) " Ya está en su mínimo." else ""
}

private fun Obra.registrarFijos(dicho: String): String {
    val yaEsta = delMes("gastos", hoy.withDayOfMonth(1)).map { it.txt("concepto").trim().lowercase() }.toSet()
    fun falta(f: Renglon) = f.txt("concepto").trim().lowercase() !in yaEsta
    val van = if (dicho.isBlank()) todo("gastosFijos").filter { falta(it) } else listOf(busca(Cosas.gastoFijo, dicho).also { if (!falta(it)) pide("${it.txt("concepto")} ya está registrado este mes.") })
    if (van.isEmpty()) pide(if (todo("gastosFijos").isEmpty()) "No hay gastos fijos guardados. ¿Agrego uno?" else "Los gastos fijos de este mes ya están registrados.")
    van.forEach { crea("gastos", "concepto" to it.txt("concepto"), "categoria" to it.txt("categoria"), "monto" to it.ent("monto"), "fecha" to ahora) }
    return "Registré ${Decir.pesos(van.sumOf { it.ent("monto") })} de gastos fijos: " + Decir.lista(van.map { "${it.txt("concepto")}, ${Decir.pesos(it.ent("monto"))}" }) + "."
}

/** Los que se repiten se pasan solos a la siguiente vez, como en la pantalla: 7 días o 30. */
private fun Obra.completarRecordatorio(dicho: String): String {
    val r = busca(Cosas.recordatorio, dicho, todo("recordatorios").filter { !it.si("hecho") })
    if (r.txt("repite").isEmpty()) { cambia("recordatorios", r.id, "hecho" to true); return "Listo, «${r.txt("titulo")}» quedó hecho." }
    var f = dia(r.ent("fecha")); do f = f.plusDays(if (r.txt("repite") == "Semanal") 7 else 30) while (f <= hoy)
    cambia("recordatorios", r.id, "fecha" to ms(f))
    return "Listo, «${r.txt("titulo")}» quedó hecho; vuelve a tocar ${Decir.dia(f, hoy)}."
}

private fun Obra.ponerAjuste(d: Datos): String {
    val p = busca(Cosas.perfil, d["perfil"]); val que = d.texto("ajuste") ?: pide("¿Qué ajuste cambio en ${p.txt("nombre")}?"); val v = d.texto("valor") ?: pide("¿En cuánto pongo $que?")
    fun solo(n: String) = n.replace(Regex("""\s*\([^()]*\)\s*$"""), "")
    val suyos = todo("ajustes").filter { it.ent("perfilId") == p.ent("id") }
    val hay = when (val e = Elegir.de(que, suyos, { solo(it.txt("nombre")) })) { is Elegir.Fallo.Una -> e.es; is Elegir.Fallo.Varias -> pide("Hay ${e.son.size} ajustes que coinciden: ¿${Datos.o(e.son.map { it.txt("nombre") })}?"); else -> null }
    val u = d.texto("unidad")
    if (hay == null) {
        val n = if (u == null) que else "$que ($u)"; crea("ajustes", "perfilId" to p.ent("id"), "nombre" to n, "valor" to v)
        return "En el perfil «${p.txt("nombre")}» agregué $n: $v."
    }
    if (hay.txt("valor") == v) pide("${hay.txt("nombre")} ya estaba en $v; no cambié nada.")
    cambia("ajustes", hay.id, "valor" to v, "nombre" to if (u == null) hay.txt("nombre") else "${solo(hay.txt("nombre"))} ($u)")
    return "En el perfil «${p.txt("nombre")}», ${hay.txt("nombre")} quedó en $v (antes ${hay.txt("valor")})."
}

private fun Obra.ponerCapa(d: Datos): String {
    val p = busca(Cosas.perfil, d["perfil"], todo("perfiles").filter { it.txt("proceso") == "Láser" })
    val suyas = todo("capas").filter { it.ent("perfilId") == p.ent("id") }
    val n = d.entero("capa", "Qué número de capa", 0); val hay = n?.let { x -> suyas.firstOrNull { it.txt("capa").toLongOrNull() == x } }
    val v = d.numero("velocidad", "A qué velocidad", 0.1); val w = d.numero("potencia", "Con cuánta potencia, de 0 a 100")?.also { if (it > 100) pide("La potencia va de 0 a 100. ¿Cuánta le pongo?") }
    val modo = d.opcion("modo", MODOS, "En qué modo", mapOf("línea" to "Line", "corte" to "Line", "relleno" to "Fill", "imagen" to "Image"))
    val campos = listOfNotNull(v?.let { "velocidad" to it }, w?.let { "potencia" to it }, modo?.let { "modo" to it }, d.siNo("salida")?.let { "salida" to it }, d.siNo("aire")?.let { "aire" to it })
    fun como(c: Renglon) = "capa ${c.txt("capa")} ${c.txt("modo")} a ${Decir.numero(c.num("velocidad"))} ${p.txt("unidad")} y ${Decir.numero(c.num("potencia"))}%" + (if (c.si("salida")) "" else ", sin salida") + (if (c.si("aire")) "" else ", sin aire")
    if (hay != null) {
        if (campos.isEmpty()) pide("¿Qué le cambio a la capa ${hay.txt("capa")} de ${p.txt("nombre")}: velocidad, potencia, modo, salida o aire?")
        val c = cambia("capas", hay.id, *campos.toTypedArray()); if (iguales(c, hay)) pide("La ${como(c)} ya estaba así; no cambié nada.")
        return "En el perfil «${p.txt("nombre")}»: ${como(c)} (antes ${como(hay)})."
    }
    if (v == null || w == null) pide("Es una capa nueva en ${p.txt("nombre")}. ¿A qué velocidad y con cuánta potencia?")
    val i = n ?: suyas.maxOfOrNull { (it.txt("capa").toLongOrNull() ?: -1L) + 1 } ?: 0L
    val colores = listOf("#0000FF", "#00264D", "#FF0000", "#00C800", "#FF8800", "#9C27B0", "#00BCD4", "#FFD400")
    val c = crea("capas", "perfilId" to p.ent("id"), "etiqueta" to "C%02d".format(i + 1), "capa" to "%02d".format(i), "color" to colores[(i % 8).toInt()], *(mapOf<String, Any?>("modo" to "Line", "salida" to true, "aire" to true) + campos).toList().toTypedArray())
    return "En el perfil «${p.txt("nombre")}» agregué la ${como(c)}."
}

private fun tarifaDe(dicho: String): Tarifa {
    if (dicho.isBlank()) pide("¿Qué tarifa?")
    val otros = mapOf("margen" to "ganancia", "meta_mes" to "", "trabajo_min" to "trabajo", "filamento_gr" to "gramos material", "resina_ml" to "mililitro material", "resina_consumibles" to "consumibles", "vinilo_cm2" to "vinilo", "laser_min" to "minuto", "filamento_hora" to "maquina", "resina_hora" to "maquina")
    return when (val e = Elegir.de(dicho, Tarifas.lista, { it.etiqueta }, { otros[it.key].orEmpty() })) {
        is Elegir.Fallo.Una -> e.es
        is Elegir.Fallo.Varias -> pide("Hay ${e.son.size} tarifas que coinciden: ¿${Datos.o(e.son.map { it.etiqueta })}?")
        else -> pide("No encontré la tarifa «$dicho». Hay: ${Datos.y(Tarifas.lista.map { it.etiqueta.substringBefore(" (") })}. ¿Cuál es?")
    }
}

private fun Obra.cambiarTarifa(d: Datos): String {
    val t = tarifaDe(d["tarifa"]); val v = d.numero("valor", "En cuánto la pongo") ?: pide("¿En cuánto pongo ${t.etiqueta}?"); val era = tarifa(t.key)
    if ("%" in t.etiqueta && v > (if (t.key == "margen") 80.0 else 100.0)) pide("${t.etiqueta} llega hasta ${if (t.key == "margen") 80 else 100} por ciento. ¿En cuánto la pongo?")
    if (v == era) pide("${t.etiqueta} ya estaba en ${Decir.numero(era)}; no cambié nada.")
    pon("tarifas", mapOf("key" to t.key, "value" to v))
    return "${t.etiqueta} quedó en ${Decir.numero(v)} (antes ${Decir.numero(era)})."
}
