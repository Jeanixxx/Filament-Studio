package mx.taller.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

class MainActivity : ComponentActivity() {
    private val pedirPermiso = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // El encabezado siempre es azul oscuro: íconos de la barra de estado claros.
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) pedirPermiso.launch(Manifest.permission.POST_NOTIFICATIONS)

        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "avisos", ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<AvisosWorker>(12, TimeUnit.HOURS).build(),
        )
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "seguimiento", ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<SeguimientoWorker>(3, TimeUnit.HOURS).build(),
        )
        setContent { TallerTheme { TallerApp() } }
    }
}
