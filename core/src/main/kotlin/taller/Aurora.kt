package taller

import java.security.MessageDigest
import java.text.Normalizer
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Base64
import java.util.Locale

/*
 * Conexión con Aurora, el asistente de voz de Jean (docs/aurora.md). Aquí va solo la lógica pura, sin Android:
 * cómo se leen montos y fechas dichos en voz alta, cómo se elige un pedido por número o por cliente, los recibos que
 * evitan hacer dos veces lo mismo y quién puede llamar. Las herramientas están en AuroraCatalogo.kt (y lo que hace cada
 * una, en AuroraPedidos, AuroraProspectos y AuroraCosas); la base se ve por AuroraBase.kt. El proveedor de la app
 * (mx.taller.app.AuroraProvider) solo pega estas piezas con la base de datos.
 */

/**
 * Montos dichos o escritos: «350», «350.50», «$1,200», 350, 350.5. Devuelve centavos, o null si no es un monto positivo.
 * Lo que se presta a dos lecturas («1,5», «100 o 200», «1.200») no es un monto: mejor preguntar que anotar de más.
 */
object Monto {
    /** Un número escrito; las comas solo valen si separan miles. Entre las partes no puede quedar otro dígito pegado. */
    private val numero = Regex("""(?<![\d.,])-?(?:\d{1,3}(?:,\d{3})+|\d+)(?:\.\d+)?(?![\d,]*\d)""")
    private const val TOPE = 99_999_999.0

    /** El único número que trae lo dicho, o null si no hay, hay varios o no se entiende. */
    fun numero(valor: Any?): Double? {
        val n = when (valor) {
            is Number -> valor.toDouble()
            is String -> {
                val hay = numero.findAll(valor).map { it.value }.toList()
                if (hay.size != 1 || valor.count { it.isDigit() } != hay[0].count { it.isDigit() }) null
                else hay[0].replace(",", "").toDoubleOrNull()
            }
            else -> null
        } ?: return null
        return n.takeIf { it.isFinite() && Math.abs(it) <= TOPE }
    }

    /** Con [cero], también se acepta $0 (una feria sin gasto, una tarifa en cero). */
    fun centavos(valor: Any?, cero: Boolean = false): Long? {
        val pesos = numero(valor) ?: return null
        if (valor is String && Regex("""\.\d{3,}""").containsMatchIn(valor)) return null // «1.200» puede ser mil doscientos
        val c = Math.round(pesos * 100)
        return if (c > 0 || (cero && c == 0L)) c else null
    }
}

/** Días dichos en voz alta: hoy, mañana, pasado mañana, ayer, antier, en 3 días, el viernes, 25/12, 2026-12-25. */
object Cuando {
    private val dias = mapOf(
        "lunes" to DayOfWeek.MONDAY, "martes" to DayOfWeek.TUESDAY, "miercoles" to DayOfWeek.WEDNESDAY,
        "jueves" to DayOfWeek.THURSDAY, "viernes" to DayOfWeek.FRIDAY, "sabado" to DayOfWeek.SATURDAY, "domingo" to DayOfWeek.SUNDAY,
    )
    private val enDias = Regex("""en (\d+) dias?""")
    private val iso = Regex("""(\d{4})-(\d{1,2})-(\d{1,2})""")
    private val corta = Regex("""(\d{1,2})/(\d{1,2})(?:/(\d{2,4}))?""")

    /** [atras]: se habla de algo que ya pasó (un gasto, una falla), así que «el viernes» y «25/12» son los últimos, no los que siguen. */
    fun dia(texto: String?, hoy: LocalDate, atras: Boolean = false): LocalDate? {
        val t = Texto.simple(texto.orEmpty())
        if (t.isEmpty() || t == "hoy") return hoy
        if ("antier" in t || "anteayer" in t || "antes de ayer" in t) return hoy.minusDays(2)
        if ("ayer" in t) return hoy.minusDays(1)
        if ("pasado manana" in t) return hoy.plusDays(2)
        if ("manana" in t) return hoy.plusDays(1)
        enDias.find(t)?.let { return hoy.plusDays(it.groupValues[1].toLong()) }
        iso.find(t)?.let { m -> return runCatching { LocalDate.of(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt()) }.getOrNull() }
        corta.find(t)?.let { m ->
            val d = m.groupValues[1].toInt(); val mes = m.groupValues[2].toInt()
            val anio = m.groupValues[3].takeIf { it.isNotEmpty() }?.toInt()?.let { if (it < 100) 2000 + it else it }
            val f = runCatching { LocalDate.of(anio ?: hoy.year, mes, d) }.getOrNull() ?: return null
            return if (anio != null) f else if (atras && f > hoy) f.minusYears(1) else if (!atras && f < hoy) f.plusYears(1) else f
        }
        dias.entries.firstOrNull { it.key in t.split(" ") }?.let { (_, dow) ->
            val paso = if (atras) -1L else 1L
            var f = hoy.plusDays(paso)
            while (f.dayOfWeek != dow) f = f.plusDays(paso)
            return f
        }
        return null
    }
}

/** Cómo dice Aurora pesos y días: corto y para oírse. */
object Decir {
    private val es = Locale("es", "MX")

    fun pesos(centavos: Long): String =
        if (centavos % 100 == 0L) "$" + String.format(Locale.US, "%,d", centavos / 100)
        else "$" + String.format(Locale.US, "%,.2f", centavos / 100.0)

    fun dia(fecha: LocalDate, hoy: LocalDate): String = when (fecha) {
        hoy -> "hoy"
        hoy.plusDays(1) -> "mañana"
        hoy.minusDays(1) -> "ayer"
        else -> "el ${fecha.dayOfWeek.getDisplayName(TextStyle.FULL, es)} ${fecha.dayOfMonth} de ${fecha.month.getDisplayName(TextStyle.FULL, es)}" +
            // Lejos, el puro día se confunde con el de este año.
            if (fecha.year != hoy.year && Math.abs(fecha.toEpochDay() - hoy.toEpochDay()) > 180) " de ${fecha.year}" else ""
    }

    /** 12, 12.5, 0.05: sin ceros de más. */
    fun numero(x: Double): String = java.math.BigDecimal(x).setScale(3, java.math.RoundingMode.HALF_UP).stripTrailingZeros()
        .let { if (it.signum() == 0) "0" else if (it.scale() <= 0) String.format(Locale.US, "%,d", it.toLong()) else String.format(Locale.US, "%,." + it.scale() + "f", it) }

    /** Une hasta [max] partes con «; » y cuenta las que sobran («y 3 más»). */
    fun lista(partes: List<String>, max: Int = 6): String {
        val resto = partes.size - max
        return (partes.take(max) + if (resto > 0) listOf("y $resto más") else emptyList()).joinToString("; ")
    }
}

/** Lo mínimo de un pedido para reconocerlo de oídas. */
data class PedidoRef(val id: Long, val cliente: String, val descripcion: String)

sealed interface Eleccion {
    data class Uno(val id: Long) : Eleccion
    data class Varios(val opciones: List<PedidoRef>) : Eleccion
    /** Nada coincide con todo lo que se dijo; esto es lo más cercano. Sirve para preguntar, nunca para actuar. */
    data class Parecidos(val opciones: List<PedidoRef>) : Eleccion
    data object Ninguno : Eleccion
}

/** Reconoce de oídas cualquier cosa del taller por su nombre. Solo da una si TODO lo dicho coincide con esa y con ninguna otra. */
internal object Elegir {
    sealed interface Fallo<out T> { data class Una<T>(val es: T) : Fallo<T>; data class Varias<T>(val son: List<T>) : Fallo<T>; data class Cerca<T>(val son: List<T>) : Fallo<T>; data object Nada : Fallo<Nothing> }

    private val relleno = setOf("el", "la", "los", "las", "un", "una", "de", "del", "para", "por", "con", "que", "al", "y", "en", "mi", "su", "lo", "pedido", "cliente", "senor", "senora", "don", "dona")

    fun palabras(dicho: String): List<String> {
        val todas = Texto.simple(dicho).split(" ").filter { it.isNotEmpty() }
        return todas.filter { it !in relleno && (it.length >= 3 || it.all(Char::isDigit)) }.ifEmpty { todas }
    }

    /** ¿Esa palabra dicha es una de las suyas? «llavero», «llaveros» y «llave» sí son «Llaveros»; «3» solo es «3». */
    private fun esta(p: String, suyas: List<String>) = if (p.all(Char::isDigit)) p in suyas else suyas.any { it.startsWith(p) || (p.length > 4 && it.startsWith(p.removeSuffix("s"))) }

    /** [nombre] es como se llama; [mas], lo demás que ayuda a distinguirla (monto, día, cliente). */
    fun <T> de(dicho: String?, entre: List<T>, nombre: (T) -> String, mas: (T) -> String = { "" }): Fallo<T> {
        val t = Texto.simple(dicho.orEmpty())
        if (t.isEmpty() || entre.isEmpty()) return Fallo.Nada
        val iguales = entre.filter { Texto.simple(nombre(it)) == t }
        if (iguales.isNotEmpty()) return una(iguales, nombre, mas)
        val dichas = palabras(t)
        val puntos = entre.map { c -> val suyas = Texto.simple(nombre(c) + " " + mas(c)).split(" "); dichas.count { esta(it, suyas) } }
        val mejor = puntos.max()
        if (mejor == 0) return Fallo.Nada
        val ganan = entre.filterIndexed { i, _ -> puntos[i] == mejor }
        return if (mejor == dichas.size) una(ganan, nombre, mas) else Fallo.Cerca(ganan)
    }

    /** Si varias son idénticas hasta en el detalle, da lo mismo cuál: la primera. */
    private fun <T> una(l: List<T>, nombre: (T) -> String, mas: (T) -> String): Fallo<T> =
        if (l.size == 1 || (mas(l[0]).isNotEmpty() && l.all { nombre(it) == nombre(l[0]) && mas(it) == mas(l[0]) })) Fallo.Una(l[0]) else Fallo.Varias(l)
}

/** «12», «#12», «el 12», «pedido número 12» → ese número; si no, el cliente o la descripción que tengan todo lo dicho (sin acentos). */
object ElegirPedido {
    private val numero = Regex("""^(?:(?:el|pedido|numero|num) )*#?(\d+)$""")

    fun de(texto: String?, candidatos: List<PedidoRef>): Eleccion {
        val t = Texto.simple(texto.orEmpty())
        numero.find(t)?.let { m ->
            val id = m.groupValues[1].toLongOrNull()
            return if (id != null && candidatos.any { it.id == id }) Eleccion.Uno(id) else Eleccion.Ninguno
        }
        return when (val e = Elegir.de(t, candidatos, { it.cliente }, { it.descripcion })) {
            is Elegir.Fallo.Una -> if (candidatos.count { it.cliente == e.es.cliente && it.descripcion == e.es.descripcion } > 1)
                Eleccion.Varios(candidatos.filter { it.cliente == e.es.cliente && it.descripcion == e.es.descripcion }) else Eleccion.Uno(e.es.id)
            is Elegir.Fallo.Varias -> Eleccion.Varios(e.son)
            is Elegir.Fallo.Cerca -> Eleccion.Parecidos(e.son)
            Elegir.Fallo.Nada -> Eleccion.Ninguno
        }
    }
}

/**
 * Recibos de lo que ya se hizo, por id de la orden de Aurora: si la misma orden llega dos veces, se responde lo mismo
 * sin repetir el cambio. Se guardan los últimos [maximo]; [codificar] y [cargar] los pasan a texto para guardarlos.
 */
class Recibos(private val maximo: Int = 50) {
    private val mapa = LinkedHashMap<String, String>()

    fun previo(id: String): String? = mapa[id]

    fun anotar(id: String, respuesta: String) {
        mapa.remove(id)
        mapa[id] = respuesta
        while (mapa.size > maximo) mapa.remove(mapa.keys.first())
    }

    fun codificar(): String = mapa.entries.joinToString("\n") { "${b64(it.key)}\t${b64(it.value)}" }

    companion object {
        fun cargar(texto: String?, maximo: Int = 50): Recibos = Recibos(maximo).also { r ->
            texto.orEmpty().lines().forEach { linea ->
                val partes = linea.split("\t")
                if (partes.size == 2) {
                    val id = de64(partes[0]); val resp = de64(partes[1])
                    if (id != null && resp != null) r.anotar(id, resp)
                }
            }
        }
    }
}

/**
 * Lo que Aurora anotó en el Taller, para enseñarlo claro en Hoy y poder deshacerlo.
 * [deshacer]: «orden:<id>» (0.10, la orden guardada en [Libreta]). Lo que anotaron las versiones 0.8 y 0.9 dice
 * «pago:<id>», «gasto:<id>», «recordatorio:<id>», «idea:<id>» o «estado:<pedido>:<estado anterior>» y se sigue entendiendo.
 */
data class Anotacion(val cuando: Long, val texto: String, val deshacer: String) {
    fun codificar(): String = "$cuando\t${b64(texto)}\t${b64(deshacer)}"

    companion object {
        fun decodificar(linea: String): Anotacion? {
            val p = linea.split("\t")
            if (p.size != 3) return null
            val cuando = p[0].toLongOrNull() ?: return null
            return Anotacion(cuando, de64(p[1]) ?: return null, de64(p[2]) ?: return null)
        }
    }
}

/** Solo Aurora, con su firma, puede usar el Taller. */
object FirmaAurora {
    const val PAQUETE = "com.aurora"

    fun sha256(certificado: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(certificado).joinToString("") { "%02X".format(it) }

    /** [huellas] = huellas del firmante actual de quien llama; debe ser exactamente uno y coincidir. */
    fun permitido(paquete: String?, huellas: List<String>, esperada: String): Boolean =
        paquete == PAQUETE && esperada.isNotBlank() && huellas.size == 1 && huellas[0].equals(esperada.trim(), ignoreCase = true)
}

/** Texto sin acentos, en minúsculas y sin signos, para comparar lo que se dijo con lo guardado. */
internal object Texto {
    fun simple(s: String): String =
        Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}"), "")
            .replace(Regex("[^a-z0-9#/\\- ]"), " ").replace(Regex("\\s+"), " ").trim()
}

internal fun b64(s: String) = Base64.getEncoder().encodeToString(s.toByteArray())
internal fun de64(s: String) = runCatching { String(Base64.getDecoder().decode(s)) }.getOrNull()
