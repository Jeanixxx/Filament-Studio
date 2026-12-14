plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

// En GitHub Actions el número de ejecución sube solo: cada build es una versión mayor
// y Android la instala ENCIMA de la anterior sin borrar los datos.
val buildNumber = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()

android {
    namespace = "mx.taller.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "mx.taller.app"
        minSdk = 26
        targetSdk = 35
        versionCode = buildNumber
        versionName = "0.7.$buildNumber"
        buildConfigField("String", "GITHUB_REPO", "\"Jeanixxx/Filament-Studio\"")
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
        compose = true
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

    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")

    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    implementation("androidx.work:work-runtime-ktx:2.10.0")
}
