package mx.taller.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.JavascriptInterface
import androidx.lifecycle.lifecycleScope
import androidx.room.withTransaction
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import taller.Cadencia
import taller.Etapas
import taller.Plantillas
import java.time.ZoneId
import java.util.concurrent.Callable

/**
 * El puente entre la interfaz (assets/interfaz, que se dibuja en un WebView) y el teléfono. La interfaz lo ve como
 * window.Nativo (puente.js). Aquí no hay pantallas ni decisiones: lee y guarda la base, y hace lo que solo Android puede
 * (vibrar, abrir WhatsApp, compartir el PDF, respaldar, avisar, buscar actualizaciones).
 *
 * El WebView solo abre los archivos que vienen dentro de la app (MainActivity), así que nadie más llega a este puente.
 * Los métodos con @JavascriptInterface corren en un hilo aparte: pueden esperar a la base, y lo que toca la pantalla pasa
 * por [ui].
 */
class Puente(private val act: MainActivity) {
    private val db = TallerDb.get(act)
    private val dao = db.dao()
    private var novedad: Novedad? = null

    /** Márgenes de las barras del sistema, en píxeles de la interfaz: arriba,abajo. */
    @Volatile var margenes = "24,0"
    /** A dónde ir al abrir (atajo del ícono); se usa una sola vez. */
    @Volatile var ir = ""

    private fun ui(f: () -> Unit) = act.runOnUiThread(f)

    // ----- Datos -----

    /** La interfaz ya cargó y puso el carrete donde está el ícono. */
    @JavascriptInterface fun listo() = ui { act.destapa() }

    @JavascriptInterface fun estado(): String = runBlocking {
        JSONObject().put("datos", Respaldo.datos(dao)).put("extra", extra(act))
            .put("aurora", JSONArray().also { a ->
                AuroraConexion.cargar(act)
                AuroraConexion.anotaciones.value.forEach { a.put(JSONObject().put("n", it.cuando).put("cuando", it.cuando).put("texto", it.texto)) }
            })
            .put("auroraActiva", AuroraConexion.activa(act)).put("auroraUltima", AuroraConexion.ultima(act))
            .put("version", BuildConfig.VERSION_NAME)
            .put("plantillas", JSONArray().also { a ->
                Plantillas.todas.forEach { a.put(JSONObject().put("id", it.id).put("titulo", it.titulo).put("texto", it.texto)) }
            })
            .put("sugeridas", JSONObject().also { o ->
                Etapas.orden.forEach { e -> o.put(e, JSONArray((0..3).map { Plantillas.sugerida(e, it).id })) }
            })
            .toString()
    }

    /** Guarda los renglones que cambiaron, todo o nada. Devuelve "" si quedó, o el porqué no. */
    @JavascriptInterface fun aplicar(cambios: String): String = try {
        val lista = JSONArray(cambios)
        var extra: JSONObject? = null
        runBlocking {
            db.withTransaction {
                for (i in 0 until lista.length()) {
                    val c = lista.getJSONObject(i)
                    val t = c.getString("t")
                    when {
                        t == "extra" -> extra = c.optJSONObject("g")
                        c.has("g") -> Respaldo.guardar(dao, t, c.getJSONObject("g"))
                        t == "tarifas" -> error("una tarifa no se borra")
                        else -> db.openHelper.writableDatabase.execSQL("DELETE FROM ${tabla(t)} WHERE id = ?", arrayOf<Any>(c.getLong("b")))
                    }
                }
            }
        }
        extra?.let { it.remove("id"); guardarExtra(act, it) }
        ""
    } catch (e: Exception) { e.message ?: e.javaClass.simpleName }

    /**
     * Aparta el siguiente número de una tabla, igual que lo haría la base al insertar. Así la interfaz conoce el id antes
     * de guardar y Aurora puede anotar al mismo tiempo sin que choquen.
     */
    @JavascriptInterface fun siguiente(nombre: String): Double {
        val t = tabla(nombre)
        return db.runInTransaction(Callable {
            val w = db.openHelper.writableDatabase
            w.execSQL("INSERT INTO sqlite_sequence(name, seq) SELECT ?, 0 WHERE NOT EXISTS (SELECT 1 FROM sqlite_sequence WHERE name = ?)", arrayOf<Any>(t, t))
            w.execSQL("UPDATE sqlite_sequence SET seq = MAX(seq, (SELECT COALESCE(MAX(id), 0) FROM $t)) + 1 WHERE name = ?", arrayOf<Any>(t))
            w.query("SELECT seq FROM sqlite_sequence WHERE name = ?", arrayOf<Any>(t)).use { it.moveToFirst(); it.getLong(0) }
        }).toDouble()
    }

    private fun tabla(nombre: String): String = Respaldo.tablas[nombre] ?: error("no existe la tabla «$nombre»")

    // ----- Seguimiento: las reglas viven en core/Seguimiento.kt -----

    /** Cuándo toca el siguiente mensaje a un prospecto; -1 si ya no hay más. */
    @JavascriptInterface fun proximo(etapa: String, ciclo: Double, toques: Int, sinRespuesta: Int): Double =
        (Cadencia.proximo(etapa, ciclo.toLong(), toques, sinRespuesta, System.currentTimeMillis(), ZoneId.systemDefault()) ?: -1L).toDouble()

    @JavascriptInterface fun posponer(opcion: String): Double =
        Cadencia.posponer(opcion, System.currentTimeMillis(), ZoneId.systemDefault()).toDouble()

    // ----- Aurora -----

    @JavascriptInterface fun aurora(si: Boolean) = AuroraConexion.activar(act, si)

    /** Deshace lo que Aurora anotó en ese momento. Devuelve si se pudo. */
    @JavascriptInterface fun deshacerAurora(cuando: Double): Boolean {
        val a = AuroraConexion.anotaciones.value.firstOrNull { it.cuando == cuando.toLong() } ?: return false
        val ok = runBlocking { AuroraTaller.deshacer(dao, a) }
        AuroraConexion.quitar(act, a)
        return ok
    }

    // ----- Teléfono -----

    @JavascriptInterface fun vibra(gesto: String) = ui { Vibra.tocar(act.web, gesto) }
    @JavascriptInterface fun bordes(): String = margenes
    @JavascriptInterface fun inicio(): String = ir.also { ir = "" }
    @JavascriptInterface fun tema(nombre: String) = ui { act.barras(claras = nombre == "dia") }

    @JavascriptInterface fun copiar(texto: String) = ui {
        act.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Filament Studio", texto))
    }

    @JavascriptInterface fun whatsapp(telefono: String, texto: String) = ui {
        if (!abrirWhatsApp(act, telefono, texto)) act.decir("aviso", "No encontré con qué abrir el chat")
    }

    @JavascriptInterface fun pdf(datos: String) = ui {
        try {
            val o = JSONObject(datos)
            compartirCotizacionPdf(act, PedidoUi(Pedido(
                id = o.getLong("id"), cliente = o.getString("cliente"), descripcion = o.getString("descripcion"),
                proceso = o.getString("proceso"), piezas = o.getInt("piezas"), costoCents = 0, precioCents = o.getLong("precio"),
                entrega = o.getLong("entrega").takeIf { it > 0 },
            ), 0))
        } catch (e: Exception) { act.decir("aviso", "No se pudo hacer el PDF") }
    }

    @JavascriptInterface fun respaldar() = ui { act.elegirDondeGuardar() }
    @JavascriptInterface fun restaurar() = ui { act.elegirRespaldo() }

    @JavascriptInterface fun probarAviso() {
        act.lifecycleScope.launch {
            if (textosDeAviso(act).isEmpty()) act.decir("aviso", "Hoy no hay nada por avisar")
            else {
                WorkManager.getInstance(act).enqueue(OneTimeWorkRequestBuilder<AvisosWorker>().build())
                act.decir("aviso", "Revisa tus notificaciones")
            }
        }
    }

    @JavascriptInterface fun buscarVersion() {
        act.lifecycleScope.launch {
            val n = buscarNovedad()
            novedad = n
            act.decir("version", JSONObject().put("hay", n?.hay == true).put("msg", when {
                n == null -> "No se pudo consultar. Revisa tu internet"
                n.hay -> n.nombre
                else -> "Ya tienes la última versión"
            }))
        }
    }

    /** Abre la descarga de la versión que encontró [buscarVersion]; Android la instala encima y los datos se quedan. */
    @JavascriptInterface fun instalar() = ui {
        val n = novedad ?: return@ui
        try { act.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(n.urlApk ?: n.urlPagina))) }
        catch (e: Exception) { act.decir("aviso", "No encontré con qué descargar") }
    }

    companion object {
        /**
         * Lo que la interfaz recuerda y la base no guarda: el orden de la cola de cada máquina, el tope de cada material y
         * el día en que salió cada pedido. Vive en SharedPreferences para no migrar la base; viaja en el respaldo.
         */
        private const val PREFS = "interfaz"
        fun extra(ctx: Context): JSONObject = try {
            JSONObject(ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("extra", null) ?: "{}")
        } catch (e: Exception) { JSONObject() }

        fun guardarExtra(ctx: Context, o: JSONObject) {
            ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("extra", o.toString()).apply()
        }
    }
}
