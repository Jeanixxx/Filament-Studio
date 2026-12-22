package mx.taller.app

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.os.Binder
import android.os.Build
import android.os.Bundle
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import taller.CatalogoAurora
import taller.FirmaAurora

/**
 * La puerta por la que Aurora usa el Taller (contrato en docs/aurora.md y, del lado de Aurora, docs/apps-conectadas.md).
 * Aurora llama con ContentResolver.call(«mx.taller.app.aurora», método, id de la orden, {"json": …}):
 * - «tools»: el catálogo (CatalogoAurora);
 * - «run»: correr una herramienta. Si la misma orden llega dos veces, se responde lo mismo sin repetir el cambio.
 * Solo contesta a com.aurora con la firma que se compiló aquí (BuildConfig.AURORA_SHA256) y si la conexión está encendida.
 */
class AuroraProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
        val ctx = context ?: return respuesta(error("El Taller no está listo."))
        val r = try {
            when {
                !AuroraConexion.activa(ctx) -> error("La conexión con Aurora está apagada en el Taller (Ajustes > Aurora).")
                !esAurora(ctx) -> error("Solo Aurora puede usar el Taller.")
                method == "tools" -> catalogo()
                method == "run" -> correr(ctx, arg.orEmpty(), extras?.getString("json"))
                else -> error("El Taller no entiende «$method».")
            }
        } catch (e: Exception) {
            error("El Taller tuvo un problema (${e.javaClass.simpleName}).")
        }
        return respuesta(r)
    }

    private fun esAurora(ctx: Context): Boolean {
        val uid = Binder.getCallingUid()
        val paquetes = ctx.packageManager.getPackagesForUid(uid)?.toList().orEmpty()
        val paquete = callingPackage?.takeIf { it in paquetes } ?: paquetes.singleOrNull()
        return FirmaAurora.permitido(paquete, huellas(ctx, paquete), BuildConfig.AURORA_SHA256)
    }

    /** Huellas del firmante actual del paquete; con rotación de llave, la más nueva. Varios firmantes = no se confía. */
    @Suppress("DEPRECATION")
    private fun huellas(ctx: Context, paquete: String?): List<String> = runCatching {
        if (paquete == null) return emptyList()
        val pm = ctx.packageManager
        val certs = if (Build.VERSION.SDK_INT >= 28) {
            val info = pm.getPackageInfo(paquete, PackageManager.GET_SIGNING_CERTIFICATES).signingInfo
            if (info == null || info.hasMultipleSigners()) emptyList() else info.apkContentsSigners.orEmpty().toList()
        } else pm.getPackageInfo(paquete, PackageManager.GET_SIGNATURES).signatures.orEmpty().toList()
        certs.map { FirmaAurora.sha256(it.toByteArray()) }
    }.getOrDefault(emptyList())

    private fun catalogo(): JSONObject = JSONObject().put("ok", true).put("tools", JSONArray().apply {
        CatalogoAurora.herramientas.forEach { h ->
            put(JSONObject()
                .put("name", h.nombre)
                .put("description", h.descripcion)
                .put("effect", if (h.escribe) "write" else "read")
                .put("params", JSONObject(h.datos as Map<*, *>))
                .apply { if (h.confirmar.isNotBlank()) put("confirm", h.confirmar) })
        }
    })

    private fun correr(ctx: Context, id: String, json: String?): JSONObject {
        val pedido = runCatching { JSONObject(json.orEmpty()) }.getOrNull() ?: return error("Pedido mal formado.")
        val nombre = pedido.optString("tool")
        val h = CatalogoAurora.buscar(nombre) ?: return error("El Taller no tiene «$nombre».")
        val datos = pedido.optJSONObject("args") ?: JSONObject()
        synchronized(candado) {
            AuroraConexion.marcarUltima(ctx)
            // Mismo id, misma respuesta: Aurora reintenta si no recibió el acuse.
            val recibos = if (h.escribe && id.isNotBlank()) AuroraConexion.recibos(ctx) else null
            recibos?.previo(id)?.let { previo -> runCatching { return JSONObject(previo) } }
            val r = runBlocking { AuroraTaller(ctx).correr(nombre, datos) }
            val out = if (r.ok) JSONObject().put("ok", true).put("message", r.texto) else error(r.texto)
            if (recibos != null) {
                recibos.anotar(id, out.toString())
                AuroraConexion.guardarRecibos(ctx, recibos)
            }
            return out
        }
    }

    private fun error(texto: String) = JSONObject().put("ok", false).put("error", texto)
    private fun respuesta(j: JSONObject) = Bundle().apply { putString("result", j.toString()) }

    // Un ContentProvider exige estos; el Taller no comparte tablas.
    override fun query(uri: Uri, p: Array<out String>?, s: String?, a: Array<out String>?, o: String?): Cursor? = null
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, s: String?, a: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, s: String?, a: Array<out String>?): Int = 0

    private companion object { val candado = Any() }
}
