package mx.taller.app

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Date
import java.util.Locale

/*
 * Lo que comparten los avisos, la cotización en PDF, la conexión con Aurora y el puente con la interfaz: fechas, dinero y
 * las cuentas del taller que antes vivían repartidas en cada pantalla. No dibuja nada.
 */

const val DIA = 86_400_000L

val categorias = listOf("Material", "Luz", "Renta", "Refacciones", "Otros")

data class PedidoUi(val pedido: Pedido, val pagadoCents: Long) {
    val saldo: Long get() = (pedido.precioCents - pagadoCents).coerceAtLeast(0)
}

fun Long.money(): String = "$" + String.format(Locale.US, "%,.2f", this / 100.0)

fun inicioDeMes(): Long =
    LocalDate.now().withDayOfMonth(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

fun inicioDeDia(t: Long = System.currentTimeMillis()): Long =
    Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()).toLocalDate()
        .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

fun Long.fechaCorta(): String = SimpleDateFormat("EEE d MMM", Locale("es", "MX")).format(Date(this))

/** Horas de uso desde el último servicio, sumando los pedidos listos o entregados de esa máquina. */
fun horasDeUso(m: Mantenimiento, pedidos: List<PedidoUi>): Double =
    pedidos.filter { it.pedido.proceso == m.proceso && it.pedido.creado >= m.desde &&
        (it.pedido.estado == Estados.LISTO || it.pedido.estado == Estados.ENTREGADO) }
        .sumOf { it.pedido.horasMaquina ?: 0.0 }

/** Días que faltan para la próxima vez que cae la temporada (0 = hoy). */
fun diasParaTemporada(p: Promocion): Long {
    val hoy = LocalDate.now()
    // Un 29 de febrero guardado cae el 28 en los años que no lo tienen.
    fun en(anio: Int) = LocalDate.of(anio, p.mes, 1).let { it.withDayOfMonth(p.dia.coerceIn(1, it.lengthOfMonth())) }
    val este = en(hoy.year)
    return ChronoUnit.DAYS.between(hoy, if (este.isBefore(hoy)) en(hoy.year + 1) else este)
}

/** Abre el chat con el mensaje escrito; tú lo envías. Sin número, eliges a quién. Devuelve false si no hay con qué abrirlo. */
fun abrirWhatsApp(ctx: Context, telefono: String, texto: String): Boolean {
    val d = telefono.filter { it.isDigit() }
    val intent = if (d.isBlank()) {
        Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, texto), null)
    } else {
        Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/${taller.numeroWhatsApp(telefono)}?text=${Uri.encode(texto)}"))
    }
    return try { ctx.startActivity(intent); true } catch (e: ActivityNotFoundException) { false }
}
