package mx.taller.app

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL

private data class Novedad(val version: Int, val nombre: String, val urlApk: String?, val urlPagina: String)

/** Pregunta a GitHub cuál es la última versión publicada. null = no se pudo consultar. */
private suspend fun buscarNovedad(): Novedad? = withContext(Dispatchers.IO) {
    try {
        val con = URL("https://api.github.com/repos/${BuildConfig.GITHUB_REPO}/releases?per_page=1")
            .openConnection() as HttpURLConnection
        con.connectTimeout = 8000; con.readTimeout = 8000
        con.setRequestProperty("Accept", "application/vnd.github+json")
        if (con.responseCode != 200) return@withContext null
        val r = JSONArray(con.inputStream.bufferedReader().readText()).optJSONObject(0) ?: return@withContext null
        val tag = r.getString("tag_name")
        val assets = r.optJSONArray("assets")
        var apk: String? = null
        if (assets != null) for (i in 0 until assets.length()) {
            val a = assets.getJSONObject(i)
            if (a.getString("name").endsWith(".apk")) apk = a.getString("browser_download_url")
        }
        Novedad(tag.substringAfterLast('.').toIntOrNull() ?: 0, tag, apk, r.getString("html_url"))
    } catch (e: Exception) { null }
}

@Composable
fun AjustesScreen(s: Map<String, Double>, vm: TallerViewModel, avisar: (String, () -> Unit) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var estado by remember { mutableStateOf("") }
    var novedad by remember { mutableStateOf<Novedad?>(null) }
    val textos = remember { mutableStateMapOf<String, String>() }

    val guardar = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.exportar(uri) { msg -> avisar(msg) {} }
    }
    val abrirArchivo = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importar(uri) { msg -> avisar(msg) {} }
    }
    var confirmarRestaurar by remember { mutableStateOf(false) }

    fun abrir(url: String) = ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))

    ConfirmarRestaurar(confirmarRestaurar, { confirmarRestaurar = false }) {
        confirmarRestaurar = false
        abrirArchivo.launch(arrayOf("application/json", "application/octet-stream", "text/plain"))
    }

    Pantalla("Ajustes") {
        item { Text("Tarifas y materiales", style = MaterialTheme.typography.titleMedium) }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Tarifas.lista.forEach { t ->
                    val actual = textos[t.key] ?: s.getValue(t.key).toString().removeSuffix(".0")
                    Campo(t.etiqueta, actual, { nuevo ->
                        textos[t.key] = nuevo
                        if (nuevo.isNotBlank()) vm.guardarTarifa(t.key, nuevo.num())
                    }, Modifier.fillMaxWidth())
                }
            }
        }
        item { Text("Aurora", style = MaterialTheme.typography.titleMedium) }
        item {
            var activa by remember { mutableStateOf(AuroraConexion.activa(ctx)) }
            val ultima = remember { AuroraConexion.ultima(ctx) }
            Tarjeta {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Aurora puede consultar y anotar en el Taller", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Switch(checked = activa, onCheckedChange = { activa = it; AuroraConexion.activar(ctx, it) })
                }
                Text("Tu asistente de voz te dice pedidos, cobros y pendientes, y anota pagos, entregas, recordatorios, gastos e " +
                    "ideas cuando tú le dices que sí. Solo responde a tu Aurora (se revisa su firma). Lo que anota aparece en Hoy con «Deshacer».",
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(if (ultima > 0) "Última vez que habló con el Taller: ${ultima.fechaCorta()} a las ${fmtHoraAjustes.format(java.util.Date(ultima))}"
                    else "Aurora todavía no ha hablado con el Taller.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item { Text("Respaldo", style = MaterialTheme.typography.titleMedium) }
        item {
            Tarjeta {
                Text("Guarda todos tus datos en un archivo. Elige Google Drive como destino y podrás restaurarlo en otro teléfono.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(onClick = { guardar.launch("taller-respaldo-${java.time.LocalDate.now()}.json") }) { Text("Guardar respaldo") }
                OutlinedButton(onClick = { confirmarRestaurar = true }) { Text("Restaurar respaldo") }
            }
        }
        item { Text("Avisos", style = MaterialTheme.typography.titleMedium) }
        item {
            Tarjeta {
                Text("La app revisa cada 12 h entregas de hoy, cobros pendientes y recordatorios, y te avisa con una notificación.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(onClick = {
                    WorkManager.getInstance(ctx).enqueue(OneTimeWorkRequestBuilder<AvisosWorker>().build())
                }) { Text("Probar aviso ahora") }
            }
        }
        item { Text("Actualizaciones", style = MaterialTheme.typography.titleMedium) }
        item {
            Tarjeta {
                Text("Versión instalada: ${BuildConfig.VERSION_NAME}")
                if (estado.isNotBlank()) Text(estado, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(onClick = {
                    estado = "Buscando…"
                    scope.launch {
                        val n = buscarNovedad()
                        novedad = n
                        estado = when {
                            n == null -> "No se pudo consultar (sin internet o repositorio privado)."
                            n.version > BuildConfig.VERSION_CODE -> "Hay una versión nueva: ${n.nombre}"
                            else -> "Ya tienes la última versión."
                        }
                    }
                }) { Text("Buscar actualización") }
                val n = novedad
                if (n != null && n.version > BuildConfig.VERSION_CODE) {
                    FilledTonalButton(onClick = { abrir(n.urlApk ?: n.urlPagina) }) { Text("Descargar e instalar") }
                    Text("Se instala encima de esta: tus pedidos y gastos se conservan.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

// (el diálogo de confirmación se añade dentro de TallerScreen vía este composable)
@Composable
fun ConfirmarRestaurar(visible: Boolean, alCancelar: () -> Unit, alConfirmar: () -> Unit) {
    if (!visible) return
    AlertDialog(
        onDismissRequest = alCancelar,
        title = { Text("¿Restaurar respaldo?") },
        text = { Text("Se reemplazan TODOS los datos actuales de esta app por los del archivo.") },
        confirmButton = { TextButton(onClick = alConfirmar) { Text("Elegir archivo y restaurar") } },
        dismissButton = { TextButton(onClick = alCancelar) { Text("Cancelar") } },
    )
}

private val fmtHoraAjustes = java.text.SimpleDateFormat("HH:mm", java.util.Locale("es", "MX"))
