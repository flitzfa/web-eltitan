package com.eltitan.admin.data

import android.util.Base64
import android.util.Log
import com.eltitan.admin.BuildConfig
import com.google.android.gms.tasks.Tasks
import com.google.firebase.firestore.FirebaseFirestore
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Guarda las fotos en el repo público flitzfa/eltitan-imagenes y las sirve con GitHub Pages,
 * la misma infraestructura que la web. Reemplaza a ImgBB, que se caía y devolvía un cartel en vez de la foto.
 * El token (solo permiso de escritura en ese repo) vive en Firestore config/github y solo lo leen los admins.
 */
object GitHubImageStore {
    private val REPO: String = BuildConfig.GITHUB_IMAGES_REPO.trim().ifBlank { "flitzfa/eltitan-imagenes" }
    private val BRANCH: String = BuildConfig.GITHUB_IMAGES_BRANCH.trim().ifBlank { "main" }
    val PAGES_BASE: String = run {
        val parts = REPO.split("/")
        if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) {
            "https://${parts[0]}.github.io/${parts[1]}/"
        } else {
            "https://flitzfa.github.io/eltitan-imagenes/"
        }
    }
    private val RAW_BASE: String = "https://raw.githubusercontent.com/$REPO/$BRANCH/"
    private const val LEGACY_HOST = "i.ibb.co"

    /**
     * Si la URL es de GitHub Pages y todavía no terminó de publicarse (404 recién subida),
     * devuelve la URL directa de raw.githubusercontent.com que está disponible al instante.
     */
    fun fallbackRawUrl(url: String): String? =
        if (url.startsWith(PAGES_BASE)) RAW_BASE + url.removePrefix(PAGES_BASE) else null

    private val client = OkHttpClient.Builder().readTimeout(60, TimeUnit.SECONDS).build()
    @Volatile private var cachedToken: String? = null

    private fun token(): String {
        cachedToken?.let { return it }
        val doc = Tasks.await(FirebaseFirestore.getInstance().collection("config").document("github").get())
        val token = doc.getString("token")
        if (token.isNullOrBlank()) error("Falta el token de GitHub en Firestore (config/github, campo \"token\")")
        return token.also { cachedToken = it }
    }

    /** Sube una foto nueva (ya convertida a JPEG) y devuelve su URL pública. */
    fun uploadNew(jpeg: ByteArray, id: String): String = put("p/$id.jpg", jpeg)

    private fun put(path: String, bytes: ByteArray): String {
        val body = JSONObject()
            .put("message", "Foto $path")
            .put("content", Base64.encodeToString(bytes, Base64.NO_WRAP))
            .put("branch", BRANCH)
            .toString()
            .toRequestBody("application/json".toMediaType())
        repeat(4) { attempt ->
            val request = Request.Builder()
                .url("https://api.github.com/repos/$REPO/contents/$path")
                .header("Authorization", "Bearer ${token()}")
                .header("Accept", "application/vnd.github+json")
                .put(body)
                .build()
            client.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                when {
                    response.isSuccessful -> return PAGES_BASE + path
                    // GitHub pide "sha" cuando el archivo ya existe: es la misma foto, se reutiliza
                    response.code == 422 && text.contains("sha") -> return PAGES_BASE + path
                    response.code == 401 -> { cachedToken = null; error("El token de GitHub es inválido o venció") }
                    // 409: otro commit entró al mismo tiempo; se reintenta
                    response.code == 409 || response.code >= 500 -> Thread.sleep(1500L * (attempt + 1))
                    else -> error("GitHub respondió ${response.code}")
                }
            }
        }
        error("No se pudo subir la foto a GitHub")
    }

    private fun exists(path: String): Boolean {
        val request = Request.Builder()
            .url("https://api.github.com/repos/$REPO/contents/$path")
            .header("Authorization", "Bearer ${token()}")
            .head()
            .build()
        return client.newCall(request).execute().use { it.isSuccessful }
    }

    /** Pasa a GitHub cada foto que todavía esté en ImgBB y actualiza el producto. Se puede repetir sin riesgo. */
    fun migrateLegacy(products: List<Product>): Int {
        val firestore = FirebaseFirestore.getInstance()
        var moved = 0
        for (product in products) {
            val urls = listOf(product.image) + product.variantImages.values
            if (urls.none { it.isLegacy() }) continue

            val replaced = mutableMapOf<String, String>()
            for (url in urls.filter { it.isLegacy() }.distinct()) {
                try {
                    replaced[url] = migrateOne(url)
                } catch (e: Exception) {
                    // ImgBB puede seguir caído para esta foto: queda como estaba y se reintenta la próxima vez
                    Log.w("GitHubImageStore", "No se pudo migrar $url: ${e.message}")
                }
            }
            if (replaced.isEmpty()) continue

            val update = mapOf(
                "image" to (replaced[product.image] ?: product.image),
                "variantImages" to product.variantImages.mapValues { (_, url) -> replaced[url] ?: url }
            )
            Tasks.await(firestore.collection("products").document(product.id).update(update))
            moved += replaced.size
        }
        return moved
    }

    private fun migrateOne(url: String): String {
        // Mismo nombre que usó la migración desde la PC: <id de imgbb>-<archivo original>
        val (id, file) = url.substringAfter("$LEGACY_HOST/").split("/", limit = 2)
        val path = "p/$id-$file"
        if (exists(path)) return PAGES_BASE + path

        val bytes = client.newCall(Request.Builder().url(url).build()).execute().use { response ->
            if (!response.isSuccessful) error("ImgBB respondió ${response.code}")
            response.body!!.bytes()
        }
        // ImgBB caído devuelve un PNG con un cartel; solo se acepta si es una imagen real
        if (extensionOf(bytes) == null) error("ImgBB no devolvió una imagen")
        return put(path, bytes)
    }

    private fun String.isLegacy() = contains("://$LEGACY_HOST/")

    private fun extensionOf(bytes: ByteArray): String? = when {
        bytes.size > 3 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() -> "jpg"
        bytes.size > 8 && bytes[0] == 0x89.toByte() && bytes[1] == 'P'.code.toByte() -> "png"
        bytes.size > 12 && String(bytes, 0, 4) == "RIFF" && String(bytes, 8, 4) == "WEBP" -> "webp"
        bytes.size > 4 && String(bytes, 0, 4) == "GIF8" -> "gif"
        else -> null
    }
}
