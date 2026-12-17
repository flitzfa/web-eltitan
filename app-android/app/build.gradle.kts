plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.roborazzi)
  alias(libs.plugins.secrets)
}

/** Lee un .env (pares CLAVE=valor, se ignoran comentarios y comillas) sin depender de librerías. */
fun readEnvFile(file: File): Map<String, String> {
  if (!file.isFile) return emptyMap()
  return file.readLines()
    .map { it.trim() }
    .filter { it.isNotEmpty() && !it.startsWith("#") && it.contains("=") }
    .associate { line ->
      val key = line.substringBefore("=").trim()
      val value = line.substringAfter("=").trim().trim('"', '\'')
      key to value
    }
}

android {
  namespace = "com.eltitan.admin"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = "com.eltitan.admin"
    minSdk = 24
    targetSdk = 36
    versionCode = 2
    versionName = "1.1"

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

    // ---------------------------------------------------------------------------------
    // Config de El Titán: mismas claves que la web (.env / .env.example).
    // Prioridad: variable de entorno > .env > .env.example (placeholders) > "".
    // El plugin `secrets` ya genera FIREBASE_* desde .env; acá se declaran una sola vez
    // con nombres estables (sin el prefijo VITE_) y se agregan el resto de las claves.
    // ---------------------------------------------------------------------------------
    val envFile = readEnvFile(rootProject.file(".env"))
    val exampleFile = readEnvFile(rootProject.file(".env.example"))
    fun setting(name: String): String =
      (System.getenv(name) ?: envFile[name] ?: exampleFile[name] ?: "").trim()

    buildConfigField("String", "FIREBASE_API_KEY", "\"${setting("VITE_FIREBASE_API_KEY")}\"")
    buildConfigField("String", "FIREBASE_AUTH_DOMAIN", "\"${setting("VITE_FIREBASE_AUTH_DOMAIN")}\"")
    buildConfigField("String", "FIREBASE_PROJECT_ID", "\"${setting("VITE_FIREBASE_PROJECT_ID")}\"")
    buildConfigField("String", "FIREBASE_STORAGE_BUCKET", "\"${setting("VITE_FIREBASE_STORAGE_BUCKET")}\"")
    buildConfigField("String", "FIREBASE_GCM_SENDER_ID", "\"${setting("VITE_FIREBASE_MESSAGING_SENDER_ID")}\"")
    buildConfigField("String", "FIREBASE_APP_ID", "\"${setting("VITE_FIREBASE_APP_ID")}\"")

    buildConfigField("String", "ADMIN_EMAIL", "\"${setting("ELTITAN_ADMIN_EMAIL")}\"")
    buildConfigField("String", "ADMIN_PASSWORD", "\"${setting("ELTITAN_ADMIN_PASSWORD")}\"")

    buildConfigField("String", "GITHUB_IMAGES_REPO", "\"${setting("GITHUB_IMAGES_REPO").ifBlank { setting("VITE_GITHUB_IMAGES_REPO") }}\"")
    buildConfigField("String", "GITHUB_IMAGES_BRANCH", "\"${setting("GITHUB_IMAGES_BRANCH").ifBlank { setting("VITE_GITHUB_IMAGES_BRANCH") }}\"")

    buildConfigField("String", "APP_UPDATE_REPO", "\"${setting("APP_UPDATE_REPO").ifBlank { setting("ELTITAN_UPDATES_REPO") }}\"")
  }

  signingConfigs {
    create("release") {
      val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
      storeFile = file(keystorePath)
      storePassword = System.getenv("STORE_PASSWORD")
      keyAlias = "upload"
      keyPassword = System.getenv("KEY_PASSWORD")
    }
    create("debugConfig") {
      val userHomeKeystore = file(System.getProperty("user.home") + "/.android/debug.keystore")
      val projectKeystore = file("${rootDir}/debug.keystore")
      storeFile = if (userHomeKeystore.exists()) userHomeKeystore else projectKeystore
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    release {
      isCrunchPngs = true // Optimiza la compresión de recursos visuales
      isMinifyEnabled = true // <--- HABILITA R8 para optimizar el rendimiento y la fluidez del código
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      signingConfig = signingConfigs.getByName("debugConfig") // <--- Usa la firma de depuración para probar de forma rápida en tu PC
    }
    debug {
      signingConfig = signingConfigs.getByName("debugConfig")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  testOptions { unitTests { isIncludeAndroidResources = true } }
}

// ---------------------------------------------------------------------------------------------
// Arreglo del ClassNotFoundException de `testDebugUnitTest` (diagnosticado en la Etapa 5).
//
// Causa: la ruta del proyecto lleva "Páginas" (con tilde). Gradle le escribe al proceso de los
// tests el classpath en un @argfile y ahí la tilde queda mal codificada ("PÃ¡ginas"), así que el
// runner busca las clases en una carpeta que no existe. Es una limitación de Gradle en Windows.
//
// Solución: el script `scripts\test-unitarios.ps1` copia el proyecto a una ruta 100% ASCII
// (%USERPROFILE%\.eltitan-admin\workdir) y corre ahí `testDebugUnitTest`. La ruta original del
// proyecto (sincronizada por OneDrive) no se toca y no queda nada dentro del repo.
// ---------------------------------------------------------------------------------------------


// Configure the Secrets Gradle Plugin to use .env and .env.example files
// to match the convention used in Web projects.
secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
}

// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
dependencies {
  implementation(platform(libs.androidx.compose.bom))
  implementation(platform(libs.firebase.bom))
  implementation(libs.firebase.firestore)
  implementation("com.google.firebase:firebase-auth")
  // implementation(libs.firebase.storage)
  // implementation(libs.accompanist.permissions)
  implementation(libs.androidx.activity.compose)
  // implementation(libs.androidx.camera.camera2)
  // implementation(libs.androidx.camera.core)
  // implementation(libs.androidx.camera.lifecycle)
  // implementation(libs.androidx.camera.view)
  implementation(libs.androidx.compose.material.icons.core)
  // implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  // implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.navigation.compose)
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.runtime)
  implementation(libs.coil.compose)
  implementation(libs.converter.moshi)
  // implementation(libs.firebase.ai)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.logging.interceptor)
  implementation(libs.moshi.kotlin)
  implementation(libs.okhttp)
  // implementation(libs.play.services.location)
  implementation(libs.retrofit)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  testImplementation(libs.roborazzi)
  testImplementation(libs.roborazzi.compose)
  testImplementation(libs.roborazzi.junit.rule)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
  "ksp"(libs.androidx.room.compiler)
  "ksp"(libs.moshi.kotlin.codegen)
}
