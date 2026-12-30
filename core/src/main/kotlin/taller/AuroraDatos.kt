package taller

import java.math.BigDecimal
import java.time.LocalDate

/** Lo que Aurora mandó con la orden. Todo puede venir como texto, número o sí/no; lo que no se entiende se pregunta. */
class Datos(private val m: Map<String, Any?>, private val hoy: LocalDate) {
    /** El texto tal cual, sin espacios de sobra; "" si no vino. 12.0 se lee «12». */
    operator fun get(k: String): String = when (val v = m[k]) {
        null -> ""
        is Boolean -> if (v) "sí" else "no"
        is Double, is Float -> (v as Number).toDouble().let { if (it.isFinite()) BigDecimal.valueOf(it).stripTrailingZeros().toPlainString() else "" }
        else -> v.toString().trim().take(MAXIMO)
    }
    fun hay(k: String): Boolean = this[k].isNotEmpty()

    fun texto(k: String): String? = this[k].ifEmpty { null }

    /** Para dejar un dato en blanco: «ninguno», «sin fecha», «quitar». */
    fun vaciar(k: String): Boolean = Texto.simple(this[k]).let { it in setOf("ninguno", "ninguna", "nada", "quitar", "quitalo", "quitala", "vacio", "borrar") || it.startsWith("sin ") }

    fun pesos(k: String, cero: Boolean = false): Long? = if (!hay(k)) null else Monto.centavos(this[k], cero) ?: pide("No entendí el monto «${this[k]}». ¿Cuántos pesos son?")

    fun numero(k: String, que: String, desde: Double = 0.0): Double? =
        if (!hay(k)) null else Monto.numero(this[k])?.takeIf { it >= desde } ?: pide("No entendí «${this[k]}». ¿$que?")

    fun entero(k: String, que: String, desde: Int = 1): Long? = numero(k, que, desde.toDouble())?.let { if (it % 1.0 == 0.0) it.toLong() else pide("Tiene que ser un número entero. ¿$que?") }

    /** Una cantidad en la unidad del material: «200», «200 g», «1.5 kilos», «medio» no. */
    fun cantidad(k: String, unidad: String): Double? {
        if (!hay(k)) return null
        val dicho = this[k].lowercase().replace("²", "2").replace(Regex("""\bcm2\b|cent[ií]metros? cuadrados?"""), "cm²")
        val n = Monto.numero(dicho)?.takeIf { it >= 0 } ?: pide("No entendí la cantidad «${this[k]}». ¿Cuánto es, en $unidad?")
        val dicha = Regex("""[a-zé²]+""").find(dicho.replace(Regex("""[\d.,\s-]+"""), " ").trim())?.value ?: return n
        val suya = Texto.simple(unidad.replace("²", "2"))
        val u = unidades[dicha] ?: if (Texto.simple(dicha.replace("²", "2")) == suya) return n else pide("Ese material se lleva en $unidad. ¿Cuánto es, en $unidad?")
        return when (suya) { u.first -> n * u.second; else -> unidades[unidad.lowercase()]?.takeIf { it.first == u.first }?.let { n * u.second / it.second } } ?: pide("Ese material se lleva en $unidad. ¿Cuánto es, en $unidad?")
    }

    /** [atras]: algo que ya pasó. Un día futuro no puede ser y se pregunta. */
    fun dia(k: String, atras: Boolean = false): LocalDate? {
        if (!hay(k)) return null
        val d = Cuando.dia(this[k], hoy, atras) ?: pide("No entendí el día «${this[k]}». ¿Es hoy, mañana, el viernes o qué fecha?")
        if (atras && d > hoy) pide("${Decir.dia(d, hoy).replaceFirstChar { it.uppercase() }} todavía no llega. ¿Qué día fue?")
        return d
    }

    fun siNo(k: String): Boolean? = when (Texto.simple(this[k])) {
        "" -> null
        "si", "true", "1", "claro", "ya" -> true
        "no", "false", "0", "todavia no" -> false
        else -> pide("No entendí «${this[k]}». ¿Sí o no?")
    }

    /** Uno de una lista cerrada, dicho como sea («láser», «corte laser»). Lo que no esté se pregunta con las opciones. */
    fun opcion(k: String, lista: List<String>, que: String, otros: Map<String, String> = emptyMap()): String? {
        val t = Texto.simple(this[k])
        if (t.isEmpty()) return null
        otros.entries.firstOrNull { Texto.simple(it.key) == t }?.let { return it.value }
        lista.firstOrNull { Texto.simple(it) == t }?.let { return it }
        val hay = lista.filter { val s = Texto.simple(it); s.startsWith(t) || Regex("\\b" + Regex.escape(s) + "\\b").containsMatchIn(t) }
        return hay.singleOrNull() ?: otros.entries.filter { Regex("\\b" + Regex.escape(Texto.simple(it.key)) + "\\b").containsMatchIn(t) }.map { it.value }.distinct().singleOrNull()
            ?: pide("No tengo «${this[k]}». ¿$que: ${o(lista)}?")
    }

    fun maquina(k: String = "maquina"): String? = opcion(k, Maquinas.nombres, "En qué máquina", Maquinas.tambien)

    /** Un WhatsApp de 10 dígitos o con lada; se guarda como se dijo. */
    fun telefono(k: String): String? {
        if (!hay(k)) return null
        if (vaciar(k)) return ""
        if (this[k].count { it.isDigit() } !in 10..13) pide("Ese número no parece completo. ¿Me lo repites con sus 10 dígitos?")
        return this[k]
    }

    companion object {
        const val MAXIMO = 500
        private val unidades = buildMap {
            listOf("g", "gr", "grs", "gramo", "gramos").forEach { put(it, "g" to 1.0) }
            listOf("kg", "kgs", "kilo", "kilos", "kilogramo", "kilogramos").forEach { put(it, "g" to 1000.0) }
            listOf("ml", "mililitro", "mililitros").forEach { put(it, "ml" to 1.0) }
            listOf("l", "lt", "lts", "litro", "litros").forEach { put(it, "ml" to 1000.0) }
        }
        /** «a, b o c». */
        fun o(l: List<String>): String = if (l.size < 2) l.joinToString() else l.dropLast(1).joinToString(", ") + (if (Texto.simple(l.last()).startsWith("o")) " u " else " o ") + l.last()
        fun y(l: List<String>): String = if (l.size < 2) l.joinToString() else l.dropLast(1).joinToString(", ") + (if (Texto.simple(l.last()).let { it.startsWith("i") && !it.startsWith("ia") }) " e " else " y ") + l.last()
    }
}

/** Las cuatro máquinas del taller: cómo se llaman, en qué se mide su material y los pasos con que nace un pedido (los mismos de datos.js). */
class Maquina(val proceso: Proceso, val unidad: String, val pasos: List<String>)

object Maquinas {
    val todas = listOf(
        Maquina(Proceso.LASER, "cm²", listOf("Diseño aprobado", "Corte y grabado", "Acabado", "Empaque")),
        Maquina(Proceso.RESINA, "ml", listOf("Archivo y soportes", "Impresión", "Lavado", "Curado", "Quitar soportes", "Empaque")),
        Maquina(Proceso.FILAMENTO, "g", listOf("Archivo", "Impresión", "Quitar soportes", "Acabado", "Empaque")),
        Maquina(Proceso.PLOTTER, "cm²", listOf("Diseño aprobado", "Corte", "Depilado", "Transfer", "Empaque")),
    )
    val nombres = todas.map { it.proceso.etiqueta }
    val tambien = mapOf("corte láser" to "Láser", "grabado" to "Láser", "fdm" to "Filamento", "pla" to "Filamento", "petg" to "Filamento", "sla" to "Resina", "vinil" to "Plotter", "vinilo" to "Plotter")
    fun de(proceso: String): Maquina = todas.firstOrNull { it.proceso.etiqueta == proceso } ?: todas[0]
}

/** Tarifas editables (en pesos). key, etiqueta, valor inicial. */
data class Tarifa(val key: String, val etiqueta: String, val inicial: Double)

object Tarifas {
    val lista = listOf(
        Tarifa("margen", "Margen por defecto (%)", 40.0),
        Tarifa("meta_mes", "Meta de ventas del mes ($)", 10000.0),
        Tarifa("trabajo_min", "Mano de obra ($/min)", 1.5),
        Tarifa("laser_min", "Láser ($/min)", 2.0),
        Tarifa("laser_material_cm2", "Material láser ($/cm²)", 0.05),
        Tarifa("laser_merma", "Merma láser (%)", 15.0),
        Tarifa("resina_ml", "Resina ($/ml)", 1.2),
        Tarifa("resina_fallas", "Fallas resina (%)", 10.0),
        Tarifa("resina_hora", "Impresora de resina ($/hora)", 15.0),
        Tarifa("resina_consumibles", "Alcohol y guantes ($/pieza)", 5.0),
        Tarifa("filamento_gr", "Filamento ($/gramo)", 0.5),
        Tarifa("filamento_fallas", "Fallas filamento (%)", 8.0),
        Tarifa("filamento_hora", "Impresora de filamento ($/hora)", 8.0),
        Tarifa("vinilo_cm2", "Vinil ($/cm²)", 0.03),
        Tarifa("transfer_cm2", "Transfer ($/cm²)", 0.01),
        Tarifa("plotter_merma", "Merma vinil (%)", 10.0),
    )
    val porDefecto: Map<String, Double> = lista.associate { it.key to it.inicial }
}

/** Las etapas de un pedido, con el nombre que llevan en la base. */
object Estados {
    const val NUEVO = "Nuevo"
    const val PRODUCCION = "En producción"
    const val LISTO = "Listo"
    const val ENTREGADO = "Entregado"
    val orden = listOf(NUEVO, PRODUCCION, LISTO, ENTREGADO)
    fun siguiente(e: String): String? = orden.getOrNull(orden.indexOf(e) + 1)
    /** Para después de «pasó a» o «está en». */
    fun decir(e: String): String = if (e == PRODUCCION) "producción" else e.lowercase()
    fun anterior(e: String): String? = orden.getOrNull(orden.indexOf(e) - 1)
}

/** Por dónde pasa una publicación en redes. */
object Contenido {
    const val IDEA = "Idea"
    const val PUBLICADO = "Publicado"
    val orden = listOf(IDEA, "Grabar", "Editar", "Programado", PUBLICADO)
    fun siguiente(e: String): String? = orden.getOrNull(orden.indexOf(e) + 1)
}
