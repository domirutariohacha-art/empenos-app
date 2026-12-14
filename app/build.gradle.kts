import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.ksp)
}

// Supabase y Google: se leen de local.properties (no se sube a git). Solo valores públicos; nunca la clave secreta.
val propiedadesLocales = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
fun propiedadLocal(nombre: String): String = propiedadesLocales.getProperty(nombre, "")

android {
    namespace = "com.empenos.app"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.empenos.app"
        // Android 10 como mínimo, según el diseño.
        minSdk = 29
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "SUPABASE_URL", "\"${propiedadLocal("supabase.url")}\"")
        buildConfigField("String", "SUPABASE_CLAVE", "\"${propiedadLocal("supabase.publishableKey")}\"")
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"${propiedadLocal("google.webClientId")}\"")
        // Servidor en internet: su dirección y la clave de la app van en local.properties (servidor.url, servidor.clave).
        buildConfigField("String", "SERVER_CLAVE", "\"${propiedadLocal("servidor.clave")}\"")
    }

    buildTypes {
        debug {
            // Sin servidor.url, usa el del computador por el cable ("adb reverse tcp:3000 tcp:3000").
            buildConfigField("String", "SERVER_BASE_URL", "\"${propiedadLocal("servidor.url").ifBlank { "http://127.0.0.1:3000/" }}\"")
        }
        release {
            isMinifyEnabled = false
            buildConfigField("String", "SERVER_BASE_URL", "\"${propiedadLocal("servidor.url").ifBlank { "https://servidor-pendiente.example/" }}\"")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    val composeBom = platform(libs.androidx.compose.bom)
    implementation(composeBom)
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)

    implementation(libs.androidx.room3.runtime)
    ksp(libs.androidx.room3.compiler)

    implementation(libs.kotlinx.coroutines.core)

    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.mlkit.barcode.scanning)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services)
    implementation(libs.googleid)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
}
