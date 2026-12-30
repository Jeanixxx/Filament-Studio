package mx.taller.app

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.flow.first
import taller.Cadencia
import taller.Contenido
import taller.Estados
import taller.Etapas
import java.time.ZoneId

/** Lo que hay que avisar hoy: entregas, cobros, publicaciones, temporadas, material, mantenimiento y recordatorios. */
suspend fun textosDeAviso(ctx: Context): List<String> {
    val dao = TallerDb.get(ctx).dao()
    val pedidos = dao.pedidos().first()
    val pagado = dao.pagos().first().groupBy { it.pedidoId }.mapValues { e -> e.value.sumOf { it.montoCents } }
    val finDeHoy = inicioDeDia() + DIA

    val entregas = pedidos.count { it.estado != Estados.ENTREGADO && (it.entrega ?: Long.MAX_VALUE) < finDeHoy }
    val cobros = pedidos.count {
        (it.estado == Estados.LISTO || it.estado == Estados.ENTREGADO) && it.precioCents - (pagado[it.id] ?: 0L) > 0
    }
    val recordatorios = dao.recordatorios().first().filter { !it.hecho && it.fecha < finDeHoy }

    val bajos = dao.materiales().first().filter { it.stock <= it.minimo }
    val pedidosUi = pedidos.map { PedidoUi(it, pagado[it.id] ?: 0L) }
    val tocan = dao.mantenimientos().first().filter { horasDeUso(it, pedidosUi) >= it.cadaHoras }

    val publicar = dao.publicaciones().first().count { it.estado != Contenido.PUBLICADO && it.fecha < finDeHoy }
    val temporadas = dao.promociones().first().filter { diasParaTemporada(it) in 0..it.anticipoDias }

    return buildList {
        if (entregas > 0) add("$entregas entrega(s) para hoy o atrasadas")
        if (cobros > 0) add("$cobros cobro(s) pendiente(s)")
        if (publicar > 0) add("$publicar publicación(es) para hoy o atrasadas")
        temporadas.take(2).forEach { add("Prepara ${it.nombre}: faltan ${diasParaTemporada(it)} días") }
        if (bajos.isNotEmpty()) add("Poco material: ${bajos.take(3).joinToString { it.nombre }}")
        tocan.take(2).forEach { add("Mantenimiento: ${it.tarea} (${it.proceso})") }
        recordatorios.take(3).forEach { add(it.titulo) }
    }
}

/** Revisa cada 12 h lo pendiente y avisa con una notificación del teléfono. */
class AvisosWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val partes = textosDeAviso(applicationContext)
        if (partes.isEmpty()) return Result.success()

        val nm = applicationContext.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("avisos", "Avisos del taller", NotificationManager.IMPORTANCE_DEFAULT))
        val abrir = PendingIntent.getActivity(
            applicationContext, 0, Intent(applicationContext, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = android.app.Notification.Builder(applicationContext, "avisos")
            .setSmallIcon(R.drawable.ic_aviso)
            .setContentTitle("Filament Studio")
            .setContentText(partes.joinToString(" · "))
            .setStyle(android.app.Notification.BigTextStyle().bigText(partes.joinToString("\n")))
            .setContentIntent(abrir)
            .setAutoCancel(true)
            .build()
        nm.notify(1, n)
        return Result.success()
    }
}

/** Cada 3 h avisa a quién le toca escribir, solo entre las 9:00 y las 20:00. */
class SeguimientoWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val ahora = System.currentTimeMillis()
        if (!Cadencia.dentroDeHorario(ahora, ZoneId.systemDefault())) return Result.success()
        val toca = TallerDb.get(applicationContext).dao().prospectos().first()
            .filter { (it.proximo ?: Long.MAX_VALUE) <= ahora && !it.noContactar && it.etapa != Etapas.PERDIDO }
        if (toca.isEmpty()) return Result.success()

        val nm = applicationContext.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("seguimiento", "Seguimiento de clientes", NotificationManager.IMPORTANCE_DEFAULT))
        val abrir = PendingIntent.getActivity(
            applicationContext, 1, Intent(applicationContext, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val nombres = toca.take(4).joinToString(", ") { it.nombre.substringBefore(' ') } + if (toca.size > 4) "…" else ""
        nm.notify(2, android.app.Notification.Builder(applicationContext, "seguimiento")
            .setSmallIcon(R.drawable.ic_aviso)
            .setContentTitle("Te toca escribir a ${toca.size} cliente(s)")
            .setContentText(nombres)
            .setContentIntent(abrir).setAutoCancel(true).build())
        return Result.success()
    }
}
