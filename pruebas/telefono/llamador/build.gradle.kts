// Una Aurora de mentira para la prueba en teléfono (aurora.py): se llama com.aurora y le pasa al Taller lo que le digan por adb.
// Solo se compila en esa prueba (settings.gradle.kts), con un Taller que confía en esta llave (-PauroraSha256). Nunca se publica.
plugins { id("com.android.application") }

android {
    namespace = "com.aurora"
    compileSdk = 35
    defaultConfig { applicationId = "com.aurora"; minSdk = 29; targetSdk = 35; versionCode = 1; versionName = "prueba" }
    signingConfigs {
        create("taller") { storeFile = rootProject.file("keystore/taller.jks"); storePassword = System.getenv("KEYSTORE_PASSWORD") ?: "taller-local"; keyAlias = "taller"; keyPassword = System.getenv("KEY_PASSWORD") ?: "taller-local" }
    }
    buildTypes { release { isMinifyEnabled = false; signingConfig = signingConfigs.getByName("taller") } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
