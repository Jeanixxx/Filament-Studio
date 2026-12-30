package taller

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/*
 * La base del taller como la ve Aurora: renglones con los mismos nombres de tabla y de campo que usan la pantalla y el
 * respaldo (Respaldo.kt, puente.js). Una herramienta trabaja en una [Obra]: lee, junta sus cambios y, si algo no quedó
 * claro, no se aplica ninguno. Lo aplicado se guarda como [Orden], con el antes y el después de cada renglón, para poder
 * deshacerlo exacto.
 */

/** Un renglón de una tabla. Sus valores son Long, Double, String, Boolean o null. */
typealias Renglon = Map<String, Any?>

/** Las tarifas se reconocen por su clave; todo lo demás, por su número. */
val Renglon.id: String get() = (this["id"] ?: this["key"]).toString()
fun Renglon.txt(k: String): String = this[k]?.toString().orEmpty()
fun Renglon.ent(k: String): Long = (this[k] as? Number)?.toLong() ?: 0L
fun Renglon.num(k: String): Double = (this[k] as? Number)?.toDouble() ?: 0.0
fun Renglon.si(k: String): Boolean = this[k] == true

/**
 * Un renglón antes y después: sin antes es nuevo, sin después se borró. [suma] son los campos que se movieron de rebote
 * (la existencia de un material al entregar un pedido): al deshacer se regresa la diferencia, porque otras entregas
 * pudieron moverlos también.
 */
data class Cambio(val tabla: String, val id: String, val antes: Renglon?, val despues: Renglon?, val suma: Set<String> = emptySet()) {
    /** Los campos que de verdad cambiaron. */
    val campos: Set<String> get() = (antes.orEmpty().keys + despues.orEmpty().keys).filterTo(LinkedHashSet()) { !igual(antes?.get(it), despues?.get(it)) }
}

/** Dónde vive la base: Room en el teléfono (AuroraTaller.kt), memoria en las pruebas. */
interface Almacen {
    fun leer(tabla: String): List<Renglon>
    /** Aparta el siguiente número de una tabla. */
    fun siguiente(tabla: String): Long
    /** Todo o nada. */
    fun aplicar(cambios: List<Cambio>)
}

/** Lo que falta o no quedó claro, dicho como pregunta corta. Al lanzarse, nada de la orden se guarda. */
class Pregunta(texto: String) : Exception(texto)

fun pide(texto: String): Nothing = throw Pregunta(texto)

/** Un trabajo de Aurora sobre la base: ve sus propios cambios, y nadie más los ve hasta que se aplican. */
class Obra(private val almacen: Almacen, val ahora: Long, val zona: ZoneId) {
    val hoy: LocalDate = dia(ahora)
    /** Cómo se lee en «Anotado por Aurora», si debe decir algo distinto a la respuesta. */
    var nota = ""
    private val tablas = HashMap<String, LinkedHashMap<String, Renglon>>()
    private val hechos = LinkedHashMap<Pair<String, String>, Cambio>()

    private fun tabla(t: String) = tablas.getOrPut(t) { almacen.leer(t).associateByTo(LinkedHashMap()) { it.id } }
    fun todo(t: String): List<Renglon> = tabla(t).values.toList()
    fun uno(t: String, id: Any): Renglon? = tabla(t)[id.toString()]

    fun crea(t: String, vararg campos: Pair<String, Any?>): Renglon = pon(t, mapOf<String, Any?>("id" to almacen.siguiente(t)) + campos)

    /** Pone el renglón entero, con el número que trae. */
    fun pon(t: String, r: Renglon): Renglon { anota(t, r.id, uno(t, r.id), r, emptySet()); return r }

    fun cambia(t: String, id: Any, vararg campos: Pair<String, Any?>, suma: Set<String> = emptySet()): Renglon {
        val r = uno(t, id) ?: error("no existe $t $id")
        return (r + campos).also { anota(t, r.id, r, it, suma) }
    }

    fun borra(t: String, id: Any) { uno(t, id)?.let { anota(t, it.id, it, null, emptySet()) } }

    private fun anota(t: String, id: String, antes: Renglon?, despues: Renglon?, suma: Set<String>) {
        val previo = hechos[t to id]
        val c = Cambio(t, id, if (previo != null) previo.antes else antes, despues, suma + previo?.suma.orEmpty())
        if (c.antes == null && c.despues == null || c.antes != null && c.despues != null && c.campos.isEmpty()) hechos.remove(t to id) else hechos[t to id] = c
        if (despues == null) tabla(t).remove(id) else tabla(t)[id] = despues
    }

    val cambios: List<Cambio> get() = hechos.values.toList()

    // ----- Días -----

    fun dia(t: Long): LocalDate = Instant.ofEpochMilli(t).atZone(zona).toLocalDate()
    /** La hora con que la pantalla guarda un día: las 0:00, o la que se pida. */
    fun ms(d: LocalDate, hora: Int = 0): Long = d.atTime(hora, 0).atZone(zona).toInstant().toEpochMilli()
    /** Algo que ya pasó: hoy se guarda con la hora de ahora; otro día, a mediodía. */
    fun msPasado(d: LocalDate): Long = if (d == hoy) ahora else ms(d, 12)
    fun decirDia(t: Long): String = Decir.dia(dia(t), hoy)
}

/** Dos valores guardados son el mismo aunque uno venga como 12 y el otro como 12.0. */
internal fun igual(a: Any?, b: Any?): Boolean = if (a is Number && b is Number) a.toDouble() == b.toDouble() else a == b
internal fun iguales(a: Renglon, b: Renglon): Boolean = (a.keys + b.keys).all { igual(a[it], b[it]) }

/**
 * Una orden de Aurora ya hecha. [id] es con el que llegó `run`. [deshace] es la orden que esta deshizo (vacío = es un
 * trabajo normal). [deshecha]: ya se echó para atrás.
 */
data class Orden(val id: String, val cuando: Long, val texto: String, val cambios: List<Cambio>, val deshace: String = "", val deshecha: Boolean = false)

/** Las últimas órdenes de Aurora, de la más vieja a la más nueva. Se guarda como texto junto a los recibos. */
class Libreta(private val maximo: Int = 40) {
    private val lista = ArrayList<Orden>()
    val ordenes: List<Orden> get() = lista

    fun anotar(o: Orden) {
        lista.removeAll { it.id == o.id }; lista += o
        // Los «deshacer» se cuentan aparte: no le quitan lugar a los trabajos.
        val iguales = lista.filter { it.deshace.isEmpty() == o.deshace.isEmpty() }
        if (iguales.size > maximo) lista -= iguales.take(iguales.size - maximo).toSet()
    }
    fun buscar(id: String): Orden? = lista.firstOrNull { it.id == id }
    /** Lo último que hizo, sin contar lo que solo fue deshacer. */
    fun ultima(): Orden? = lista.lastOrNull { it.deshace.isEmpty() }
    fun marcar(id: String, deshecha: Boolean) { val i = lista.indexOfFirst { it.id == id }; if (i >= 0) lista[i] = lista[i].copy(deshecha = deshecha) }

    fun codificar(): String = lista.joinToString("\n") { o ->
        listOf(b64(o.id), o.cuando.toString(), b64(o.texto), b64(o.deshace), if (o.deshecha) "1" else "0",
            o.cambios.joinToString(";") { c -> listOf(c.tabla, b64(c.id), renglon(c.antes), renglon(c.despues), c.suma.joinToString(",")).joinToString("|") }).joinToString("\t")
    }

    companion object {
        /** Un renglón que no se entienda se salta: perder un «deshacer» viejo es mejor que no abrir. */
        fun cargar(texto: String?, maximo: Int = 40): Libreta = Libreta(maximo).also { l ->
            texto.orEmpty().lines().filter { it.isNotEmpty() }.forEach { linea -> runCatching { leer(linea) }.getOrNull()?.let(l::anotar) }
        }

        private fun leer(linea: String): Orden {
            val p = linea.split("\t")
            val cambios = p[5].split(";").filter { it.isNotEmpty() }.map { c ->
                val q = c.split("|"); Cambio(q[0], de64(q[1])!!, deRenglon(q[2]), deRenglon(q[3]), q[4].split(",").filter { it.isNotEmpty() }.toSet())
            }
            return Orden(de64(p[0])!!, p[1].toLong(), de64(p[2])!!, cambios, de64(p[3])!!, p[4] == "1")
        }

        /** «~» = no había. Cada valor lleva su tipo por delante: L12, D1.5, B1, N, S(texto). */
        private fun renglon(r: Renglon?): String = r?.entries?.joinToString(",") { (k, v) ->
            "$k:" + when (v) { null -> "N"; is Long, is Int -> "L$v"; is Number -> "D${v.toDouble()}"; is Boolean -> if (v) "B1" else "B0"; else -> "S" + b64(v.toString()) }
        } ?: "~"

        private fun deRenglon(s: String): Renglon? = if (s == "~") null else s.split(",").filter { it.isNotEmpty() }.associate { par ->
            val i = par.indexOf(':'); val v = par.substring(i + 2)
            par.substring(0, i) to when (par[i + 1]) { 'N' -> null; 'L' -> v.toLong(); 'D' -> v.toDouble(); 'B' -> v == "1"; 'S' -> de64(v)!!; else -> error("valor raro") }
        }
    }
}
