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

// Número de versión: lo sube el script de publicar. La app lo compara con el del servidor para actualizarse.
val numeroVersion = Properties().apply { file("version.properties").inputStream().use { load(it) } }
    .getProperty("versionCode").toInt()

android {
    namespace = "com.empenos.app"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.empenos.app"
        // Android 10 como mínimo, según el diseño.
        minSdk = 29
        targetSdk = 37
        versionCode = numeroVersion
        // 9 es "1.9", 10 es "2.0", 11 es "2.1"... El mismo cálculo está en publicar-version.ps1.
        versionName = "${1 + numeroVersion / 10}.${numeroVersion % 10}"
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
            // Comprimida para que quepa en Supabase (máximo 50 MB por archivo).
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Misma llave que las versiones que ya están instaladas: así se instala encima sin desinstalar.
            // Esa llave es ~/.android/debug.keystore de este computador. Si se pierde, toca desinstalar una vez.
            signingConfig = signingConfigs.getByName("debug")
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
    // Aviso diario de empeños vencidos y por vencer.
    implementation(libs.androidx.work.runtime.ktx)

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
