package com.eltitan.admin.data

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.firestore.FirebaseFirestore

// Credenciales del proyecto de El Titán. Se completan en la Etapa 6 desde .env
// (Firebase Console → Configuración del proyecto → tu app web).
object FirebaseConfigManager {

    private const val HARDCODED_PROJECT_ID = ""
    private const val HARDCODED_API_KEY = ""
    private const val HARDCODED_APP_ID = ""

    fun isFirebaseConfigured(context: Context): Boolean = true
    fun shouldUseFirebase(context: Context): Boolean = true

    fun initializeFirebase(context: Context, forceManual: Boolean = false): Boolean {
        try {
            val apps = FirebaseApp.getApps(context)
            if (apps.isNotEmpty() && !forceManual) {
                return true
            }

            try {
                val app = FirebaseApp.getInstance()
                app.delete()
            } catch (e: Exception) {}

            val builder = FirebaseOptions.Builder()
                .setProjectId(HARDCODED_PROJECT_ID)
                .setApiKey(HARDCODED_API_KEY)
                .setApplicationId(HARDCODED_APP_ID)

            FirebaseApp.initializeApp(context, builder.build())
            Log.d("FirebaseConfig", "Firebase inicializado con las credenciales de El Titán.")
            return true
        } catch (e: Exception) {
            Log.e("FirebaseConfig", "Error al inicializar Firebase con credenciales fijas: ${e.message}", e)
        }
        return false
    }

    fun getFirestore(context: Context): FirebaseFirestore? {
        return if (initializeFirebase(context)) {
            try {
                FirebaseFirestore.getInstance()
            } catch (e: Exception) {
                Log.e("FirebaseConfig", "Firestore no disponible: ${e.message}")
                null
            }
        } else null
    }
}
