package mx.taller.app

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Cotización en PDF para el cliente: no incluye costos ni ganancia. */
fun compartirCotizacionPdf(ctx: Context, ui: PedidoUi) {
    val p = ui.pedido
    val doc = PdfDocument()
    val page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
    val c = page.canvas
    val texto = Paint().apply { color = Color.rgb(23, 33, 47); textSize = 14f; isAntiAlias = true }
    val gris = Paint(texto).apply { color = Color.rgb(85, 96, 111); textSize = 12f }
    val titulo = Paint(texto).apply { textSize = 28f; typeface = Typeface.DEFAULT_BOLD }
    val negrita = Paint(texto).apply { typeface = Typeface.DEFAULT_BOLD }
    val grande = Paint(texto).apply { textSize = 30f; typeface = Typeface.DEFAULT_BOLD; color = Color.rgb(30, 74, 122) }
    val linea = Paint().apply { color = Color.rgb(213, 218, 225); strokeWidth = 1f }

    val hoy = Date()
    val fecha = SimpleDateFormat("d 'de' MMMM 'de' yyyy", Locale("es", "MX")).format(hoy)
    val validez = SimpleDateFormat("d 'de' MMMM", Locale("es", "MX")).format(Date(hoy.time + 15 * DIA))

    var y = 70f
    c.drawText("Cotización", 50f, y, titulo); y += 24f
    c.drawText(fecha, 50f, y, gris); y += 40f
    c.drawText("Cliente", 50f, y, gris); y += 18f
    c.drawText(p.cliente.ifBlank { "—" }, 50f, y, negrita); y += 34f
    c.drawLine(50f, y, 545f, y, linea); y += 28f

    c.drawText("Trabajo", 50f, y, gris); c.drawText("Piezas", 330f, y, gris); c.drawText("Precio c/u", 400f, y, gris)
    c.drawText("Importe", 480f, y, gris); y += 24f
    val desc = (p.proceso + if (p.descripcion.isBlank()) "" else " – " + p.descripcion)
    c.drawText(if (desc.length > 40) desc.take(38) + "…" else desc, 50f, y, texto)
    c.drawText("${p.piezas}", 340f, y, texto)
    c.drawText((p.precioCents / p.piezas.coerceAtLeast(1)).money(), 400f, y, texto)
    c.drawText(p.precioCents.money(), 480f, y, texto); y += 24f
    c.drawLine(50f, y, 545f, y, linea); y += 44f

    c.drawText("Total", 50f, y, gris); y += 34f
    c.drawText(p.precioCents.money(), 50f, y, grande); y += 40f
    c.drawText("Anticipo sugerido para apartar: ${(p.precioCents / 2).money()}", 50f, y, texto); y += 22f
    if (p.entrega != null) { c.drawText("Entrega estimada: ${p.entrega.fechaCorta()}", 50f, y, texto); y += 22f }
    c.drawText("Cotización válida hasta el $validez.", 50f, y, gris)
    doc.finishPage(page)

    val dir = File(ctx.cacheDir, "cotizaciones").apply { mkdirs() }
    val archivo = File(dir, "Cotizacion-${p.id}.pdf")
    archivo.outputStream().use { doc.writeTo(it) }
    doc.close()

    val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", archivo)
    val envio = Intent(Intent.ACTION_SEND).setType("application/pdf")
        .putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    ctx.startActivity(Intent.createChooser(envio, "Enviar cotización"))
}
