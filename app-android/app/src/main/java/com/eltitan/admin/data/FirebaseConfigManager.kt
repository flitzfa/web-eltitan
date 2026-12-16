package com.eltitan.admin.data

import android.content.Context
import android.util.Log
import com.eltitan.admin.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.firestore.FirebaseFirestore

/**
 * Credenciales del proyecto de El Titán.
 *
 * Todos los valores salen de `.env` (copiado de `.env.example`) y llegan acá por BuildConfig,
 * gracias al plugin `secrets` de Gradle: nunca quedan escritos en el código.
 *
 * Si faltan las claves de Firebase la app NO se cae: [isConfigured] da false y las pantallas
 * muestran el aviso de configuración en lugar del catálogo.
 */
object FirebaseConfigManager {

    // Mismas claves que usa la web en src/js/firebase-config.js
    const val API_KEY = BuildConfig.FIREBASE_API_KEY
    const val PROJECT_ID = BuildConfig.FIREBASE_PROJECT_ID
    const val APP_ID = BuildConfig.FIREBASE_APP_ID
    const val STORAGE_BUCKET = BuildConfig.FIREBASE_STORAGE_BUCKET
    const val GCM_SENDER_ID = BuildConfig.FIREBASE_GCM_SENDER_ID
    const val AUTH_DOMAIN = BuildConfig.FIREBASE_AUTH_DOMAIN

    const val ADMIN_EMAIL = BuildConfig.ADMIN_EMAIL
    const val ADMIN_PASSWORD = BuildConfig.ADMIN_PASSWORD

    const val GITHUB_IMAGES_REPO = BuildConfig.GITHUB_IMAGES_REPO
    const val GITHUB_IMAGES_BRANCH = BuildConfig.GITHUB_IMAGES_BRANCH
    const val APP_UPDATE_REPO = BuildConfig.APP_UPDATE_REPO

    private const val TAG = "FirebaseConfig"

    /** Claves que, si faltan, impiden hablar con Firestore (las mismas que exige la web). */
    private val requiredKeys = listOf(
        "FIREBASE_API_KEY" to API_KEY,
        "FIREBASE_PROJECT_ID" to PROJECT_ID,
        "FIREBASE_APP_ID" to APP_ID
    )

    /** true cuando `.env` trae las credenciales de Firebase. */
    val isConfigured: Boolean = requiredKeys.all { it.second.isNotBlank() }

    /** Nombres de las claves que faltan en `.env` (vacío si está todo configurado). */
    val missingKeys: List<String> = requiredKeys.filter { it.second.isBlank() }.map { it.first }

    /** Texto para mostrarle a quien use la app cuando falta configurar el proyecto. */
    val configurationHint: String
        get() = "Copiá app-android/.env.example a app-android/.env y completá " +
            (missingKeys.ifEmpty { listOf("las claves de Firebase") }).joinToString(", ") + "."

    @Volatile
    private var initialized = false

    /** Compatibilidad con el resto del código, que ya llamaba a este método. */
    @Suppress("UNUSED_PARAMETER")
    fun isFirebaseConfigured(context: Context): Boolean = isConfigured

    @Suppress("UNUSED_PARAMETER")
    fun shouldUseFirebase(context: Context): Boolean = isConfigured

    /**
     * Inicializa Firebase con las credenciales de `.env`.
     * Devuelve false (sin tirar excepciones) si falta configuración o si algo falla.
     */
    fun initializeFirebase(context: Context, forceManual: Boolean = false): Boolean {
        if (!isConfigured) {
            Log.w(
                TAG,
                "Firebase sin configurar: faltan ${missingKeys.joinToString(", ")} en .env. " +
                    "La app arranca igual y muestra el aviso de configuración."
            )
            return false
        }

        try {
            if (initialized && !forceManual && FirebaseApp.getApps(context).isNotEmpty()) return true

            if (forceManual) {
                runCatching { FirebaseApp.getInstance().delete() }
            }

            val options = FirebaseOptions.Builder()
                .setApiKey(API_KEY)
                .setApplicationId(APP_ID)
                .setProjectId(PROJECT_ID)
                .apply {
                    if (STORAGE_BUCKET.isNotBlank()) setStorageBucket(STORAGE_BUCKET)
                    if (GCM_SENDER_ID.isNotBlank()) setGcmSenderId(GCM_SENDER_ID)
                }
                .build()

            FirebaseApp.initializeApp(context, options)
            initialized = true
            Log.d(TAG, "Firebase inicializado con las credenciales de El Titán (.env).")
            return true
        } catch (e: Exception) {
            Log.e(TAG, "No se pudo inicializar Firebase: ${e.message}", e)
            return false
        }
    }

    /** Firestore listo para usar, o null si Firebase no está configurado o falló. */
    fun getFirestore(context: Context): FirebaseFirestore? {
        if (!initializeFirebase(context)) return null
        return try {
            FirebaseFirestore.getInstance()
        } catch (e: Exception) {
            Log.e(TAG, "Firestore no disponible: ${e.message}")
            null
        }
    }
}
