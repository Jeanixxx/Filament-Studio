package taller

import java.time.ZoneId

/** Lo que se le contesta a Aurora. [texto] es para decirse en voz alta: lo que quedó, o la pregunta que falta. */
data class Respuesta(val ok: Boolean, val texto: String) {
    fun json(): String = Json.de(if (ok) mapOf("ok" to true, "message" to texto) else mapOf("ok" to false, "error" to texto))
}

/**
 * Corre las órdenes de Aurora sobre la base y guarda con qué deshacerlas. No sabe de Android: la app le da su [almacen] y
 * guarda [libreta], [recibos] y las anotaciones de Hoy después de cada orden.
 */
class TallerAurora(
    private val almacen: Almacen, val libreta: Libreta, val recibos: Recibos,
    /** La tarjeta de Hoy: qué se anotó y qué se quitó. */
    private val anotar: (Anotacion) -> Unit = {}, private val quitar: (String) -> Unit = {},
    private val ahora: () -> Long = System::currentTimeMillis, private val zona: ZoneId = ZoneId.systemDefault(),
) {
    /** Un `run` completo. Devuelve el JSON del contrato; el mismo [id] dos veces responde lo mismo sin repetir el cambio. */
    fun correr(id: String, nombre: String, args: Map<String, Any?>): String {
        val h = CatalogoAurora.buscar(nombre) ?: return Respuesta(false, "El Taller no tiene «$nombre».").json()
        if (!h.escribe) return hacer(id, h, args).json()
        if (id.isNotBlank()) recibos.previo(id)?.let { return it }
        return hacer(id, h, args).json().also { if (id.isNotBlank()) recibos.anotar(id, it) }
    }

    private fun hacer(id: String, h: Herramienta, args: Map<String, Any?>): Respuesta = try {
        val t = ahora(); val obra = Obra(almacen, t, zona); val datos = Datos(args, obra.hoy)
        if (h.nombre == CatalogoAurora.DESHACER) deshacer(datos["orden"], id)
        else {
            val dicho = limpio(h.hace(obra, datos)); val cambios = obra.cambios
            if (h.escribe && cambios.isNotEmpty()) {
                almacen.aplicar(cambios)
                guardar(Orden(id.ifBlank { "aqui-$t" }, t, limpio(obra.nota).ifEmpty { dicho }, cambios))
            }
            Respuesta(true, dicho)
        }
    } catch (p: Pregunta) { Respuesta(false, limpio(p.message.orEmpty())) }

    /** «Diego P.» al final de una frase no lleva dos puntos seguidos. */
    private fun limpio(s: String) = s.replace(Regex("""(?<!\.)\.\.(?!\.)"""), ".")

    private fun guardar(o: Orden) { libreta.anotar(o); anotar(Anotacion(o.cuando, o.texto, "orden:${o.id}")) }

    /**
     * Echa para atrás una orden de Aurora y solo esa: [orden] vacío = lo último que hizo. Si lo suyo cambió después, no lo
     * toca. [id] es la orden que pide deshacer; deshacer esa vuelve a poner lo que quitó.
     */
    fun deshacer(orden: String, id: String = ""): Respuesta {
        val o = (if (orden.isBlank()) libreta.ultima() else libreta.buscar(orden.trim()))
            ?: return Respuesta(false, if (orden.isBlank()) "Aurora no ha anotado nada en el Taller que se pueda deshacer." else "Ya no tengo esa orden; solo guardo las últimas que hizo Aurora.")
        if (o.deshecha) return Respuesta(false, "Eso ya estaba deshecho: ${o.texto.corto(120)}")
        val t = ahora(); val obra = Obra(almacen, t, zona)
        try { o.cambios.asReversed().forEach { regresa(obra, it, o) } } catch (p: Pregunta) { return Respuesta(false, p.message.orEmpty()) }
        almacen.aplicar(obra.cambios)
        libreta.marcar(o.id, deshecha = true)
        if (o.deshace.isEmpty()) {
            libreta.anotar(Orden(id.ifBlank { "deshacer-$t" }, t, o.texto, obra.cambios, deshace = o.id)); quitar(o.id)
            return Respuesta(true, "Deshice esto: ${o.texto.corto(160)}")
        }
        libreta.buscar(o.deshace)?.let { libreta.marcar(it.id, deshecha = false); anotar(Anotacion(it.cuando, it.texto, "orden:${it.id}")) }
        return Respuesta(true, "Volví a ponerlo: ${o.texto.corto(160)}")
    }

    private fun regresa(obra: Obra, c: Cambio, o: Orden) {
        val hay = obra.uno(c.tabla, c.id)
        fun no(): Nothing = pide("No lo deshice porque cambió después, y no quiero pisar lo que hiciste: ${o.texto.corto(120)}")
        val antes = c.antes; val despues = c.despues
        when {
            despues == null -> if (hay != null) no() else obra.pon(c.tabla, antes!!)
            hay == null -> pide("Eso ya no está en el Taller, así que no hay qué deshacer: ${o.texto.corto(120)}")
            antes == null -> { if (!iguales(hay, despues) || usado(obra, c, hay, o)) no(); obra.borra(c.tabla, c.id) }
            else -> {
                val pares = c.campos.map { k ->
                    k to when {
                        igual(hay[k], despues[k]) -> antes[k]
                        k in c.suma -> redondo(hay.num(k) + antes.num(k) - despues.num(k))
                        else -> no()
                    }
                }
                obra.cambia(c.tabla, c.id, *pares.toTypedArray(), suma = c.suma)
            }
        }
    }

    /** ¿Algo que no es de esta orden ya depende de lo que creó? Un pedido con un abono nuevo no se puede quitar sin llevárselo. */
    private fun usado(obra: Obra, c: Cambio, r: Renglon, o: Orden): Boolean {
        fun ajenos(tabla: String, suyo: (Renglon) -> Boolean) = obra.todo(tabla).any { x -> suyo(x) && o.cambios.none { it.tabla == tabla && it.id == x.id && it.antes == null } }
        return when (c.tabla) {
            "pedidos" -> ajenos("pagos") { it.ent("pedidoId") == r.ent("id") } || ajenos("tareas") { it.ent("pedidoId") == r.ent("id") }
            "clientes" -> ajenos("pedidos") { mismo(it.txt("cliente"), r.txt("nombre")) }
            "materiales" -> ajenos("pedidos") { it.ent("materialId") == r.ent("id") }
            "perfiles" -> ajenos("capas") { it.ent("perfilId") == r.ent("id") } || ajenos("ajustes") { it.ent("perfilId") == r.ent("id") }
            else -> false
        }
    }
}

/** Escribe JSON. Basta para el catálogo y las respuestas; leerlo le toca a la app, que ya trae con qué. */
internal object Json {
    fun de(v: Any?): String = when (v) {
        null -> "null"
        is Map<*, *> -> v.entries.joinToString(",", "{", "}") { texto(it.key.toString()) + ":" + de(it.value) }
        is Iterable<*> -> v.joinToString(",", "[", "]") { de(it) }
        is Boolean, is Number -> v.toString()
        else -> texto(v.toString())
    }

    private fun texto(s: String) = buildString {
        append('"')
        s.forEach { c -> when { c == '"' -> append("\\\""); c == '\\' -> append("\\\\"); c == '\n' -> append("\\n"); c < ' ' || c == '\u2028' || c == '\u2029' -> append("\\u%04x".format(c.code)); else -> append(c) } }
        append('"')
    }
}
