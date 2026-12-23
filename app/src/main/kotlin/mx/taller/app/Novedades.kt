package mx.taller.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL

/** Una versión publicada en GitHub. */
class Novedad(val version: Int, val nombre: String, val urlApk: String?, val urlPagina: String) {
    val hay: Boolean get() = version > BuildConfig.VERSION_CODE
}

/** Pregunta a GitHub cuál es la última versión publicada. null = no se pudo consultar. */
suspend fun buscarNovedad(): Novedad? = withContext(Dispatchers.IO) {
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
