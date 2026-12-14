package taller

import java.net.URLEncoder
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Etapas del tablón de prospectos. */
object Etapas {
    const val NUEVO = "Nuevo"
    const val INTERESADO = "Interesado"
    const val COTIZADO = "Cotización enviada"
    const val SEGUIMIENTO = "Seguimiento"
    const val GANADO = "Ganado"
    const val PERDIDO = "Perdido"
    val orden = listOf(NUEVO, INTERESADO, COTIZADO, SEGUIMIENTO, GANADO, PERDIDO)

    /** Etapas en las que todavía se está tratando de cerrar la venta. */
    val abiertas = listOf(NUEVO, INTERESADO, COTIZADO, SEGUIMIENTO)
}

object Calor {
    const val CALIENTE = "Caliente"
    const val TIBIO = "Tibio"
    const val FRIO = "Frío"
    val orden = listOf(CALIENTE, TIBIO, FRIO)
    fun emoji(c: String) = when (c) { CALIENTE -> "🔥"; TIBIO -> "🌤"; else -> "🧊" }
}

/** Cuándo toca escribir y cuándo NO. Reglas del documento "Asistente de seguimiento por WhatsApp". */
object Cadencia {
    const val MAX_SIN_RESPUESTA = 4
    const val HORA_INICIO = 9 // no escribir antes de las 9:00
    const val HORA_FIN = 20 // ni después de las 20:00
    private const val HORA_TOQUE = 10

    /** Días, contados desde que empezó la etapa, en los que toca cada toque. */
    fun dias(etapa: String): List<Int> = when (etapa) {
        Etapas.NUEVO, Etapas.INTERESADO -> listOf(1, 3, 7)
        Etapas.COTIZADO -> listOf(1, 3, 7, 14)
        Etapas.SEGUIMIENTO -> listOf(3, 7, 14)
        Etapas.GANADO -> listOf(7, 30, 90) // post-venta
        else -> emptyList()
    }

    fun dentroDeHorario(ahora: Long, zona: ZoneId): Boolean =
        Instant.ofEpochMilli(ahora).atZone(zona).hour in HORA_INICIO until HORA_FIN

    private fun alas(fecha: LocalDate, hora: Int, zona: ZoneId): Long =
        fecha.atTime(hora, 0).atZone(zona).toInstant().toEpochMilli()

    private fun dia(t: Long, zona: ZoneId): LocalDate = Instant.ofEpochMilli(t).atZone(zona).toLocalDate()

    /**
     * Cuándo toca el siguiente toque, dado cuántos ya se hicieron.
     * null = ya no hay más (se acabó la cadencia, o se llegó a 4 toques sin respuesta).
     * Si vas tarde, el siguiente nunca cae antes de mañana: no se juntan dos toques seguidos.
     */
    fun proximo(etapa: String, cicloInicio: Long, toquesHechos: Int, sinRespuesta: Int, ahora: Long, zona: ZoneId): Long? {
        val lista = dias(etapa)
        if (toquesHechos >= lista.size) return null
        if (etapa != Etapas.GANADO && sinRespuesta >= MAX_SIN_RESPUESTA) return null
        val hoy = dia(ahora, zona)
        var fecha = dia(cicloInicio, zona).plusDays(lista[toquesHechos].toLong())
        val minimo = if (toquesHechos > 0) hoy.plusDays(1) else hoy
        if (fecha.isBefore(minimo)) fecha = minimo
        return alas(fecha, HORA_TOQUE, zona)
    }

    val opcionesPosponer = listOf("1 hora", "Esta tarde", "Mañana", "Próxima semana")

    fun posponer(opcion: String, ahora: Long, zona: ZoneId): Long {
        val hoy = dia(ahora, zona)
        return when (opcion) {
            "1 hora" -> ahora + 3_600_000L
            "Esta tarde" -> {
                val tarde = alas(hoy, 17, zona)
                if (ahora < tarde) tarde else alas(hoy.plusDays(1), HORA_INICIO, zona)
            }
            "Mañana" -> alas(hoy.plusDays(1), HORA_INICIO, zona)
            else -> alas(hoy.plusDays(7), HORA_INICIO, zona)
        }
    }
}

data class Plantilla(val id: String, val titulo: String, val texto: String)

object Plantillas {
    val todas = listOf(
        Plantilla("int1", "Interesado · día 1",
            "Hola {nombre} 👋 Ayer me preguntaste por {producto}. Te dejo un par de fotos más para que lo veas con calma. ¿Lo buscas para algo en especial?"),
        Plantilla("cot1", "Cotización enviada · día 1",
            "Hola {nombre}, ¿qué tal? Te paso de nuevo la cotización de {producto} por si se te perdió entre los chats. Si quieres, te explico rápido lo de las formas de pago 🙂"),
        Plantilla("dia3", "Día 3 · con algo nuevo",
            "{nombre}, te cuento que {novedad}. Por si te ayuda a decidir 😉"),
        Plantilla("dia7", "Día 7 · pregunta fácil",
            "Hola {nombre}, ¿sigues interesad@ en {producto} o lo dejamos para más adelante? Con un \"sí\" o \"luego\" me basta 🙌"),
        Plantilla("cierre", "Cierre amable · día 14",
            "{nombre}, ya no te escribo más sobre {producto} para no saturarte 🙂 Si lo necesitas después, aquí sigo con gusto. ¡Excelente semana!"),
        Plantilla("pienso", "Dijo «lo pienso»",
            "¡Claro, {nombre}! Tómate tu tiempo. ¿Te parece si te escribo el {día} para ver cómo vas?"),
        Plantilla("pv7", "Post-venta · +7 días",
            "Hola {nombre}, ¿cómo te ha ido con tu {producto}? Cualquier detalle, aquí estoy 🙌"),
        Plantilla("pv30", "Post-venta · +30 días",
            "{nombre}, me dio gusto atenderte. Si conoces a alguien que busque algo parecido, te agradecería mucho la recomendación 🙏"),
    )

    fun porId(id: String): Plantilla = todas.first { it.id == id }

    /** La plantilla que corresponde al siguiente toque de esa etapa. */
    fun sugerida(etapa: String, toquesHechos: Int): Plantilla {
        val id = when (etapa) {
            Etapas.NUEVO, Etapas.INTERESADO -> listOf("int1", "dia3", "dia7").getOrElse(toquesHechos) { "dia7" }
            Etapas.COTIZADO -> listOf("cot1", "dia3", "dia7", "cierre").getOrElse(toquesHechos) { "cierre" }
            Etapas.SEGUIMIENTO -> listOf("pienso", "dia7", "cierre").getOrElse(toquesHechos) { "cierre" }
            Etapas.GANADO -> listOf("pv7", "pv30").getOrElse(toquesHechos) { "pv30" }
            else -> "int1"
        }
        return porId(id)
    }

    /** Rellena las variables. Si falta {novedad} o {día}, deja un aviso visible para que lo completes. */
    fun llenar(texto: String, nombre: String, producto: String, extra: String): String {
        val pila = nombre.trim().substringBefore(' ').ifBlank { "hola" }
        val prod = producto.trim().ifBlank { "lo que te interesó" }
        val ex = extra.trim()
        return texto.replace("{nombre}", pila).replace("{producto}", prod)
            .replace("{novedad}", ex.ifBlank { "[escribe la novedad]" })
            .replace("{día}", ex.ifBlank { "[día]" })
    }
}

/** Número para wa.me: 10 dígitos = México, se antepone 52. */
fun numeroWhatsApp(whatsapp: String): String {
    val d = whatsapp.filter { it.isDigit() }
    return if (d.length == 10) "52$d" else d
}

fun urlChat(whatsapp: String, texto: String): String =
    "https://wa.me/${numeroWhatsApp(whatsapp)}?text=" + URLEncoder.encode(texto, "UTF-8").replace("+", "%20")
