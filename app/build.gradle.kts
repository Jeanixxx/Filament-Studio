plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.devtools.ksp")
}

// En GitHub Actions el número de ejecución sube solo: cada build es una versión mayor
// y Android la instala ENCIMA de la anterior sin borrar los datos.
// NUMERO_VERSION solo lo usa la prueba en teléfono, para poder instalarse encima de una versión publicada.
val buildNumber = (System.getenv("NUMERO_VERSION") ?: System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()

android {
    namespace = "mx.taller.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "mx.taller.app"
        minSdk = 26
        targetSdk = 35
        versionCode = buildNumber
        versionName = "0.9.$buildNumber" // 0.9: interfaz nueva «Filament Studio · Jean Environment»
        buildConfigField("String", "GITHUB_REPO", "\"Jeanixxx/Filament-Studio\"")
        // Huella SHA-256 del certificado con que se publican las APK de Aurora (release «ultima» de Jeanixxx/Aurora).
        // Es un dato público del certificado. Solo esa Aurora puede usar el Taller; -PauroraSha256=… la cambia.
        val auroraPublicada = "5BA73497A8C3DEDDA94161042DFA5106A483332D98D7DD0B32BCEE63E3B1385C"
        val auroraSha256 = providers.gradleProperty("auroraSha256").orNull?.takeIf { it.isNotBlank() } ?: auroraPublicada
        buildConfigField("String", "AURORA_SHA256", "\"$auroraSha256\"")
    }

    signingConfigs {
        // Misma llave siempre = Android acepta la actualización. NO la cambies ni la pierdas.
        create("taller") {
            storeFile = rootProject.file("keystore/taller.jks")
            storePassword = System.getenv("KEYSTORE_PASSWORD") ?: "taller-local"
            keyAlias = "taller"
            keyPassword = System.getenv("KEY_PASSWORD") ?: "taller-local"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("taller")
        }
    }

    buildFeatures {
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation(project(":core"))

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-ktx:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.webkit:webkit:1.12.1") // la interfaz (assets/interfaz) se dibuja en un WebView

    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    implementation("androidx.work:work-runtime-ktx:2.10.0")
}
