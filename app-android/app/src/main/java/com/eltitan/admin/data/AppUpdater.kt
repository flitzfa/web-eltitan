package com.eltitan.admin.data

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInstaller
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import com.eltitan.admin.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File

/**
 * Actualizador interno: lee version.json del último Release de GitHub, descarga el APK
 * y lo instala encima de la versión actual con PackageInstaller (sin desinstalar).
 * Funciona mientras cada APK se firme con la misma clave y suba el versionCode.
 */
object AppUpdater {
    // "latest/download" siempre apunta al Release más nuevo del repo de El Titán.
    // (La publicación automática del APK se define en la Etapa 6.)
    private const val MANIFEST_URL =
        "https://github.com/flitzfa/web-eltitan/releases/latest/download/version.json"
    private const val ACTION_INSTALL_STATUS = "com.eltitan.admin.UPDATE_INSTALL_STATUS"

    private val client = OkHttpClient()

    data class Update(val versionCode: Int, val versionName: String, val notes: String, val apkUrl: String)

    /** La actualización disponible, o null si no hay una más nueva (o no hay internet). */
    suspend fun check(): Update? = withContext(Dispatchers.IO) {
        runCatching {
            client.newCall(Request.Builder().url(MANIFEST_URL).build()).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val json = JSONObject(response.body!!.string())
                Update(
                    versionCode = json.getInt("versionCode"),
                    versionName = json.getString("versionName"),
                    notes = json.optString("notes"),
                    apkUrl = json.getString("apkUrl")
                ).takeIf { it.versionCode > BuildConfig.VERSION_CODE }
            }
        }.getOrNull()
    }

    suspend fun download(context: Context, update: Update, onProgress: (Float) -> Unit): File =
        withContext(Dispatchers.IO) {
            val file = File(context.cacheDir, "update.apk")
            client.newCall(Request.Builder().url(update.apkUrl).build()).execute().use { response ->
                if (!response.isSuccessful) error("Error de descarga (HTTP ${response.code})")
                val body = response.body!!
                val total = body.contentLength()
                body.byteStream().use { input ->
                    file.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var read = 0L
                        while (true) {
                            val n = input.read(buffer)
                            if (n < 0) break
                            output.write(buffer, 0, n)
                            read += n
                            if (total > 0) onProgress(read.toFloat() / total)
                        }
                    }
                }
            }
            file
        }

    /** Entrega el APK al instalador del sistema; Android muestra el "¿Actualizar esta app?". */
    fun install(context: Context, apk: File, onError: (String) -> Unit) {
        val appContext = context.applicationContext
        val installer = appContext.packageManager.packageInstaller
        val sessionId = installer.createSession(
            PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        )

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
                    PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                        IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
                            ?.let { c.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    }
                    PackageInstaller.STATUS_SUCCESS -> appContext.unregisterReceiver(this)
                    else -> {
                        appContext.unregisterReceiver(this)
                        onError(intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "La instalación falló")
                    }
                }
            }
        }
        ContextCompat.registerReceiver(
            appContext, receiver, IntentFilter(ACTION_INSTALL_STATUS), ContextCompat.RECEIVER_NOT_EXPORTED
        )

        installer.openSession(sessionId).use { session ->
            session.openWrite("update.apk", 0, apk.length()).use { out ->
                apk.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            // El instalador necesita poder completar los extras del intent, por eso MUTABLE en Android 12+
            val mutable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
            val statusIntent = PendingIntent.getBroadcast(
                appContext,
                sessionId,
                Intent(ACTION_INSTALL_STATUS).setPackage(appContext.packageName),
                PendingIntent.FLAG_UPDATE_CURRENT or mutable
            )
            session.commit(statusIntent.intentSender)
        }
    }
}
