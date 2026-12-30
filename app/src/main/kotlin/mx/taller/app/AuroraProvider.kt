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
import org.json.JSONObject
import taller.CatalogoAurora
import taller.FirmaAurora

/**
 * La puerta por la que Aurora usa el Taller (contrato en docs/aurora.md y, del lado de Aurora, docs/apps-conectadas.md).
 * Aurora llama con ContentResolver.call(«mx.taller.app.aurora», método, id de la orden, {"json": …}):
 * - «tools»: el catálogo (CatalogoAurora);
 * - «run»: correr una herramienta (AuroraTaller).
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
                method == "tools" -> CatalogoAurora.json()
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

    /** Si la misma orden llega dos veces (Aurora reintenta si no recibió el acuse), se responde lo mismo sin repetir el cambio. */
    private fun correr(ctx: Context, id: String, json: String?): String {
        val pedido = runCatching { JSONObject(json.orEmpty()) }.getOrNull() ?: return error("Pedido mal formado.")
        AuroraConexion.marcarUltima(ctx)
        return AuroraTaller.correr(ctx, id, pedido.optString("tool"), pedido.optJSONObject("args") ?: JSONObject())
    }

    private fun error(texto: String) = JSONObject().put("ok", false).put("error", texto).toString()
    private fun respuesta(json: String) = Bundle().apply { putString("result", json) }

    // Un ContentProvider exige estos; el Taller no comparte tablas.
    override fun query(uri: Uri, p: Array<out String>?, s: String?, a: Array<out String>?, o: String?): Cursor? = null
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, s: String?, a: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, s: String?, a: Array<out String>?): Int = 0
}
