package mx.taller.app

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

/** Respaldo en un solo archivo JSON. Se guarda donde quieras (Drive, Descargas) y se restaura en cualquier teléfono. */
object Respaldo {
    private fun <T> List<T>.arr(f: (T) -> JSONObject) = JSONArray().also { a -> forEach { a.put(f(it)) } }
    private fun JSONObject.lista(k: String): List<JSONObject> =
        optJSONArray(k)?.let { a -> (0 until a.length()).map { a.getJSONObject(it) } } ?: emptyList()
    private fun JSONObject.largoOpc(k: String): Long? = if (has(k) && !isNull(k)) getLong(k) else null
    private fun JSONObject.textoOpc(k: String): String? = if (has(k) && !isNull(k)) getString(k) else null

    suspend fun exportar(ctx: Context, uri: Uri) {
        val d = TallerDb.get(ctx).dao()
        val o = JSONObject()
        o.put("app", "taller"); o.put("version", 3); o.put("fecha", System.currentTimeMillis())
        o.put("pedidos", d.pedidos().first().arr {
            JSONObject().put("id", it.id).put("cliente", it.cliente).put("descripcion", it.descripcion)
                .put("proceso", it.proceso).put("piezas", it.piezas).put("costo", it.costoCents).put("precio", it.precioCents)
                .put("estado", it.estado).put("creado", it.creado)
                .put("entrega", it.entrega ?: JSONObject.NULL).put("origen", it.origen ?: JSONObject.NULL)
        })
        o.put("pagos", d.pagos().first().arr {
            JSONObject().put("id", it.id).put("pedidoId", it.pedidoId).put("monto", it.montoCents).put("fecha", it.fecha)
        })
        o.put("gastos", d.gastos().first().arr {
            JSONObject().put("id", it.id).put("concepto", it.concepto).put("categoria", it.categoria)
                .put("monto", it.montoCents).put("fecha", it.fecha)
        })
        o.put("gastosFijos", d.gastosFijos().first().arr {
            JSONObject().put("id", it.id).put("concepto", it.concepto).put("categoria", it.categoria).put("monto", it.montoCents)
        })
        o.put("clientes", d.clientes().first().arr {
            JSONObject().put("id", it.id).put("nombre", it.nombre).put("telefono", it.telefono)
        })
        o.put("recordatorios", d.recordatorios().first().arr {
            JSONObject().put("id", it.id).put("titulo", it.titulo).put("fecha", it.fecha)
                .put("repite", it.repite).put("hecho", it.hecho)
        })
        o.put("tareas", d.tareas().first().arr {
            JSONObject().put("id", it.id).put("pedidoId", it.pedidoId).put("texto", it.texto).put("hecha", it.hecha)
        })
        o.put("tarifas", d.settings().first().arr { JSONObject().put("key", it.key).put("value", it.value) })

        val salida = ctx.contentResolver.openOutputStream(uri, "wt") ?: error("No se pudo abrir el archivo")
        salida.use { it.write(o.toString().toByteArray(Charsets.UTF_8)) }
    }

    suspend fun importar(ctx: Context, uri: Uri) {
        val texto = (ctx.contentResolver.openInputStream(uri) ?: error("No se pudo abrir el archivo"))
            .use { it.readBytes().toString(Charsets.UTF_8) }
        val o = JSONObject(texto)
        require(o.optString("app") == "taller") { "el archivo no es un respaldo del Taller" }

        val db = TallerDb.get(ctx)
        val d = db.dao()
        // Todo o nada: si algo falla, se queda lo que ya había.
        db.withTransaction {
            d.vaciarPedidos(); d.vaciarPagos(); d.vaciarGastos(); d.vaciarGastosFijos()
            d.vaciarClientes(); d.vaciarRecordatorios(); d.vaciarTareas(); d.vaciarSettings()
            o.lista("pedidos").forEach {
                d.insertarPedido(Pedido(it.getLong("id"), it.getString("cliente"), it.getString("descripcion"),
                    it.getString("proceso"), it.getInt("piezas"), it.getLong("costo"), it.getLong("precio"),
                    it.getString("estado"), it.getLong("creado"), it.largoOpc("entrega"), it.textoOpc("origen")))
            }
            o.lista("pagos").forEach { d.insertarPago(Pago(it.getLong("id"), it.getLong("pedidoId"), it.getLong("monto"), it.getLong("fecha"))) }
            o.lista("gastos").forEach {
                d.insertarGasto(Gasto(it.getLong("id"), it.getString("concepto"), it.getString("categoria"), it.getLong("monto"), it.getLong("fecha")))
            }
            o.lista("gastosFijos").forEach {
                d.guardarGastoFijo(GastoFijo(it.getLong("id"), it.getString("concepto"), it.getString("categoria"), it.getLong("monto")))
            }
            o.lista("clientes").forEach { d.guardarCliente(Cliente(it.getLong("id"), it.getString("nombre"), it.getString("telefono"))) }
            o.lista("recordatorios").forEach {
                d.guardarRecordatorio(Recordatorio(it.getLong("id"), it.getString("titulo"), it.getLong("fecha"), it.getString("repite"), it.getBoolean("hecho")))
            }
            o.lista("tareas").forEach { d.guardarTarea(Tarea(it.getLong("id"), it.getLong("pedidoId"), it.getString("texto"), it.getBoolean("hecha"))) }
            o.lista("tarifas").forEach { d.guardarSetting(Setting(it.getString("key"), it.getDouble("value"))) }
        }
    }
}
