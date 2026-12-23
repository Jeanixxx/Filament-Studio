package mx.taller.app

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import androidx.webkit.WebViewAssetLoader
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.LocalDate
import java.util.concurrent.TimeUnit

/**
 * La única pantalla de Android: un WebView que dibuja la interfaz que viene dentro de la app (assets/interfaz). No abre
 * nada de internet. Lo que la interfaz necesita del teléfono pasa por [Puente].
 */
class MainActivity : ComponentActivity() {
    lateinit var web: WebView
        private set
    private lateinit var raiz: FrameLayout
    private lateinit var puente: Puente
    private var icono: ImageView? = null

    private val pedirPermiso = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    private val guardarEn = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) lifecycleScope.launch {
            decir("aviso", try { withContext(Dispatchers.IO) { Respaldo.exportar(applicationContext, uri) }; "Respaldo guardado" }
            catch (e: Exception) { "No se pudo guardar el respaldo" })
        }
    }
    private val abrirRespaldo = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) { Respaldo.importar(applicationContext, uri) }
                decir("restaurado", "Respaldo restaurado")
            } catch (e: Exception) { decir("aviso", "Ese archivo no es un respaldo del taller") }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) pedirPermiso.launch(Manifest.permission.POST_NOTIFICATIONS)
        programarAvisos()

        raiz = FrameLayout(this).apply { setBackgroundColor(NOCHE) }
        setContentView(raiz)
        if (!webViewAlDia()) return
        puente = Puente(this).also { it.ir = destino(intent) }
        crearWeb()
        tapa()

        ViewCompat.setOnApplyWindowInsetsListener(raiz) { v, i ->
            val barras = i.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            val teclado = i.getInsets(WindowInsetsCompat.Type.ime()).bottom
            val d = resources.displayMetrics.density
            // Con el teclado abierto la interfaz se encoge y ya no toca la barra de gestos.
            v.setPadding(0, 0, 0, teclado)
            puente.margenes = "${(barras.top / d).toInt()},${if (teclado > 0) 0 else (barras.bottom / d).toInt()}"
            js("window.bordes && bordes(${puente.margenes})")
            WindowInsetsCompat.CONSUMED
        }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = web.evaluateJavascript("window.atras ? atras() : false") {
                if (it != "true") moveTaskToBack(true)
            }
        })
        // Aurora anotó algo con la app abierta: la pantalla se pone al día sola.
        AuroraConexion.cargar(this)
        lifecycleScope.launch { AuroraConexion.anotaciones.drop(1).collect { js("window.desdeApp && desdeApp('cambio')") } }
    }

    /** El mismo ícono con que arranca Android, encima del WebView mientras pinta su primer cuadro: así no se ve un hueco oscuro. */
    private fun tapa() {
        val lado = (288 * resources.displayMetrics.density).toInt()
        icono = ImageView(this).apply { setImageResource(R.drawable.entrada) }
        raiz.addView(icono, FrameLayout.LayoutParams(lado, lado, Gravity.CENTER))
        raiz.postDelayed({ destapa() }, 6000)   // si algo fallara, no se queda puesto
    }

    /** La interfaz ya puso el carrete en el mismo lugar: en cuanto está pintado, se quita el ícono y empieza la película. */
    fun destapa() {
        val v = icono ?: return
        icono = null
        if (isDestroyed) return   // Android rehízo o cerró la ventana a medio arranque: a un WebView destruido no se le puede pedir nada
        var hecho = false
        val quita = {
            if (!hecho) {
                hecho = true
                v.animate().alpha(0f).setDuration(140).withEndAction { raiz.removeView(v) }.start()
                js("window.empieza && empieza()")
            }
        }
        web.postVisualStateCallback(0, object : WebView.VisualStateCallback() { override fun onComplete(id: Long) = quita() })
        raiz.postDelayed(quita, 900)
    }

    @SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
    private fun crearWeb() {
        val archivos = WebViewAssetLoader.Builder().addPathHandler("/", WebViewAssetLoader.AssetsPathHandler(this)).build()
        web = WebView(this).apply {
            setBackgroundColor(NOCHE)
            overScrollMode = View.OVER_SCROLL_NEVER
            isVerticalScrollBarEnabled = false
            isHorizontalScrollBarEnabled = false
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                textZoom = 100
                allowFileAccess = false
                allowContentAccess = false
                setSupportZoom(false)
            }
            webViewClient = object : WebViewClient() {
                /** Solo lo que viene en la app; cualquier otra dirección recibe vacío y nunca sale a internet. */
                override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse =
                    archivos.shouldInterceptRequest(request.url) ?: WebResourceResponse("text/plain", "utf-8", 404, "No", null, null)

                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = request.url.toString() != INICIO

                /** Si el sistema cierra el motor del WebView para liberar memoria, se arma otro: los datos ya están en la base. */
                override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                    raiz.removeView(view); view.destroy(); crearWeb(); return true
                }
            }
            addJavascriptInterface(puente, "Nativo")
        }
        raiz.addView(web, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        web.loadUrl(INICIO)
    }

    /** La interfaz usa funciones de 2023 en adelante; un WebView más viejo se actualiza en Play Store. */
    private fun webViewAlDia(): Boolean {
        val version = WebView.getCurrentWebViewPackage()?.versionName?.substringBefore('.')?.toIntOrNull() ?: return true
        if (version >= WEBVIEW_MINIMO) return true
        val paquete = WebView.getCurrentWebViewPackage()?.packageName ?: "com.google.android.webview"
        raiz.addView(TextView(this).apply {
            text = "Toca aquí para actualizar «Android System WebView» en Play Store.\n\nFilament Studio lo necesita para dibujar su pantalla. Tus datos están a salvo."
            setTextColor(Color.WHITE); textSize = 18f; gravity = Gravity.CENTER; setPadding(80, 0, 80, 0)
            setOnClickListener {
                try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$paquete"))) } catch (e: Exception) { }
            }
        }, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        return false
    }

    private fun programarAvisos() {
        val w = WorkManager.getInstance(this)
        w.enqueueUniquePeriodicWork("avisos", ExistingPeriodicWorkPolicy.KEEP, PeriodicWorkRequestBuilder<AvisosWorker>(12, TimeUnit.HOURS).build())
        w.enqueueUniquePeriodicWork("seguimiento", ExistingPeriodicWorkPolicy.KEEP, PeriodicWorkRequestBuilder<SeguimientoWorker>(3, TimeUnit.HOURS).build())
    }

    // ----- Lo que usa el puente -----

    private fun js(codigo: String) { if (::web.isInitialized) web.evaluateJavascript(codigo, null) }

    /** Le cuenta algo a la interfaz (gestos.js, desdeApp). [dato] es un texto o un JSONObject. */
    fun decir(que: String, dato: Any) = runOnUiThread { js("desdeApp('$que', ${if (dato is JSONObject) dato.toString() else JSONObject.quote(dato.toString())})") }

    /** Íconos de las barras del sistema: oscuros en el tema de día, claros en el de noche. */
    fun barras(claras: Boolean) {
        raiz.setBackgroundColor(if (claras) DIA_FONDO else NOCHE)
        WindowCompat.getInsetsController(window, raiz).apply { isAppearanceLightStatusBars = claras; isAppearanceLightNavigationBars = claras }
    }

    fun elegirDondeGuardar() = guardarEn.launch("filament-studio-respaldo-${LocalDate.now()}.json")
    fun elegirRespaldo() = abrirRespaldo.launch(arrayOf("application/json", "application/octet-stream", "text/plain"))

    // ----- Entrar, salir y volver -----

    /** Los atajos del ícono (res/xml/shortcuts.xml) dicen a dónde ir; cualquier otra cosa se ignora. */
    private fun destino(i: Intent?): String = i?.getStringExtra("ir")?.takeIf { it in setOf("cotizar", "cobrar", "despachar") } ?: ""

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val ir = destino(intent)
        if (ir.isNotEmpty()) js("window.desdeApp ? desdeApp('ir', '$ir') : 0")
    }

    override fun onResume() { super.onResume(); if (::web.isInitialized) { web.onResume(); js("window.volver && volver()") } }
    override fun onPause() { js("window.guardarYa && guardarYa()"); if (::web.isInitialized) web.onPause(); super.onPause() }
    override fun onDestroy() { if (::web.isInitialized) { raiz.removeView(web); web.destroy() }; super.onDestroy() }

    private companion object {
        const val INICIO = "https://appassets.androidplatform.net/interfaz/index.html"
        const val WEBVIEW_MINIMO = 111
        val NOCHE = Color.rgb(14, 23, 28)
        val DIA_FONDO = Color.rgb(243, 247, 248)
    }
}
