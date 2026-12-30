package mx.taller.app

import android.content.Context
import androidx.room.withTransaction
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import taller.Almacen
import taller.Anotacion
import taller.Cambio
import taller.Estados
import taller.Renglon
import taller.TallerAurora

/**
 * Une las herramientas de Aurora (taller.CatalogoAurora, todas en core/ con sus pruebas) con la base del teléfono. Lee y
 * guarda por el mismo camino que la pantalla y el respaldo (Respaldo.datos y Respaldo.guardar), dentro de una transacción:
 * una orden queda completa o no queda. Los recibos, la libreta para deshacer y la tarjeta de Hoy se guardan al final.
 */
object AuroraTaller {
    /** Una orden de Aurora; devuelve la respuesta del contrato en JSON. */
    fun correr(ctx: Context, id: String, nombre: String, datos: JSONObject): String = con(ctx) { it.correr(id, nombre, mapa(datos)) }

    /** El botón «Deshacer» de Hoy. Devuelve false si ya no se podía. */
    fun deshacer(ctx: Context, a: Anotacion): Boolean {
        if (a.deshacer.startsWith("orden:")) return con(ctx) { it.deshacer(a.deshacer.removePrefix("orden:")).ok }
        return runBlocking { deshacerViejo(TallerDb.get(ctx).dao(), a) }
    }

    @Synchronized private fun <T> con(ctx: Context, f: (TallerAurora) -> T): T {
        val db = TallerDb.get(ctx)
        val libreta = AuroraConexion.libreta(ctx); val recibos = AuroraConexion.recibos(ctx)
        val nuevas = ArrayList<Anotacion>(); val quitadas = ArrayList<String>()
        var extra: JSONObject? = null
        val r = runBlocking {
            db.withTransaction {
                val base = AlmacenDeRoom(ctx, db, Respaldo.datos(db.dao()))
                val r = f(TallerAurora(base, libreta, recibos, { nuevas += it }, { quitadas += it }))
                base.cambios.forEach { base.guarda(it) }
                extra = base.extra.takeIf { base.cambios.any { it.tabla == SALIO } }
                r
            }
        }
        extra?.let { Puente.guardarExtra(ctx, it) }
        AuroraConexion.guardar(ctx, libreta, recibos)
        // Al final, porque al cambiar la tarjeta de Hoy la pantalla vuelve a leer la base.
        quitadas.forEach { AuroraConexion.quitar(ctx, "orden:$it") }
        nuevas.forEach { AuroraConexion.anotar(ctx, it) }
        return r
    }

    /** El día en que salió cada pedido: no está en la base sino en lo que recuerda la interfaz (Puente.extra). */
    private const val SALIO = "salio"

    private class AlmacenDeRoom(ctx: Context, private val db: TallerDb, private val datos: JSONObject) : Almacen {
        val extra: JSONObject = Puente.extra(ctx)
        val cambios = ArrayList<Cambio>()

        override fun leer(tabla: String): List<Renglon> {
            if (tabla == SALIO) return extra.optJSONObject(SALIO)?.let { s -> s.keys().asSequence().mapNotNull { k -> k.toLongOrNull()?.let { mapOf("id" to it, "dia" to s.optString(k)) } }.toList() }.orEmpty()
            val a = datos.optJSONArray(tabla) ?: JSONArray()
            return (0 until a.length()).map { mapa(a.getJSONObject(it)) }
        }
        override fun siguiente(tabla: String): Long = db.apartar(Respaldo.tablas.getValue(tabla))
        /** Se juntan aquí y se guardan en cuanto la herramienta termina, en la misma transacción. */
        override fun aplicar(cambios: List<Cambio>) { this.cambios += cambios }

        suspend fun guarda(c: Cambio) {
            val r = c.despues
            when {
                c.tabla == SALIO -> { val s = extra.optJSONObject(SALIO) ?: JSONObject().also { extra.put(SALIO, it) }; if (r == null) s.remove(c.id) else s.put(c.id, r["dia"]) }
                r != null -> Respaldo.guardar(db.dao(), c.tabla, JSONObject().also { o -> r.forEach { (k, v) -> o.put(k, v ?: JSONObject.NULL) } })
                c.tabla == "tarifas" -> db.openHelper.writableDatabase.execSQL("DELETE FROM Setting WHERE `key` = ?", arrayOf<Any>(c.id))
                else -> db.openHelper.writableDatabase.execSQL("DELETE FROM ${Respaldo.tablas.getValue(c.tabla)} WHERE id = ?", arrayOf<Any>(c.id.toLong()))
            }
        }
    }

    private fun mapa(o: JSONObject): Map<String, Any?> = o.keys().asSequence().associateWith { k ->
        when (val v = o.get(k)) { JSONObject.NULL -> null; is Int -> v.toLong(); else -> v }
    }

    /** Lo que anotaron las versiones 0.8 y 0.9, que aún no guardaban la orden completa. */
    private suspend fun deshacerViejo(dao: TallerDao, a: Anotacion): Boolean {
        val p = a.deshacer.split(":")
        val id = p.getOrNull(1)?.toLongOrNull() ?: return false
        when (p[0]) {
            "pago" -> dao.borrarPago(id)
            "gasto" -> dao.borrarGasto(id)
            "recordatorio" -> dao.borrarRecordatorio(id)
            "idea" -> dao.borrarIdea(id)
            "estado" -> dao.cambiarEstadoDe(id, p.getOrNull(2)?.takeIf { it in Estados.orden } ?: return false) ?: return false
            else -> return false
        }
        return true
    }
}
