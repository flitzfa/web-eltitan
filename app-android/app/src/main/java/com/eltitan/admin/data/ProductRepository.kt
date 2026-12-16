package com.eltitan.admin.data

import android.content.Context
import android.net.Uri
import android.util.Log
import com.google.android.gms.tasks.Tasks
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.os.Build
import java.io.ByteArrayOutputStream
import java.util.UUID

class ProductRepository(private val context: Context) {
    private var productsListener: ListenerRegistration? = null
    private var categoriesListener: ListenerRegistration? = null

    private val _productsFlow = MutableStateFlow<List<Product>>(emptyList())
    val productsFlow: StateFlow<List<Product>> = _productsFlow.asStateFlow()

    private val _categoriesFlow = MutableStateFlow<List<Category>>(emptyList())
    val categoriesFlow: StateFlow<List<Category>> = _categoriesFlow.asStateFlow()

    private val _connectionFailed = MutableStateFlow(false)
    val connectionFailed: StateFlow<Boolean> = _connectionFailed.asStateFlow()

    init {
        startSync()
    }

    // Inicia o reinicia la sincronización en tiempo real con Firestore
    fun startSync() {
        _connectionFailed.value = false
        stopSync()

        val firestore = FirebaseConfigManager.getFirestore(context)
        if (firestore == null) {
            Log.e("ProductRepository", "Error: Firestore no inicializado.")
            _connectionFailed.value = true
            return
        }

        Log.d("ProductRepository", "Iniciando escuchadores en tiempo real con Firestore...")

        // Escuchar productos en tiempo real
        productsListener = firestore.collection("products")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e("ProductRepository", "Error en listener de Firestore (productos): ${error.message}")
                    _connectionFailed.value = true
                    return@addSnapshotListener
                }

                if (snapshot != null) {
                    val list = snapshot.documents.map { doc ->
                        Product.fromMap(doc.id, doc.data ?: emptyMap())
                    }
                    _productsFlow.value = list
                    Log.d("ProductRepository", "Sincronizados ${list.size} productos en tiempo real.")
                }
            }

        // Escuchar categorías en tiempo real
        categoriesListener = firestore.collection("categories")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e("ProductRepository", "Error en listener de Firestore (categorías): ${error.message}")
                    _connectionFailed.value = true
                    return@addSnapshotListener
                }

                if (snapshot != null) {
                    val list = snapshot.documents.map { doc ->
                        Category.fromMap(doc.id, doc.data ?: emptyMap())
                    }
                    _categoriesFlow.value = list
                    Log.d("ProductRepository", "Sincronizadas ${list.size} categorías en tiempo real.")

                    // Poblamos con categorías por defecto si la colección en la nube está completamente vacía
                    if (list.isEmpty()) {
                        val defaults = listOf(
                            Category(id = "globos", name = "Globos", icon = "🎈"),
                            Category(id = "decoracion", name = "Decoración", icon = "🎉"),
                            Category(id = "velas", name = "Velas", icon = "🕯️"),
                            Category(id = "descartables", name = "Descartables", icon = "🥤"),
                            Category(id = "cotillon", name = "Cotillón", icon = "🎊")
                        )
                        for (cat in defaults) {
                            try {
                                firestore.collection("categories").document(cat.id).set(cat.toMap())
                            } catch (e: Exception) {
                                Log.e("ProductRepository", "Error al escribir categoría por defecto: ${e.message}")
                            }
                        }
                    }
                }
            }
    }

    // Detiene los escuchadores activos
    fun stopSync() {
        productsListener?.remove()
        productsListener = null
        categoriesListener?.remove()
        categoriesListener = null
    }

    // Guarda o actualiza un producto directamente en Firestore
    suspend fun saveProduct(product: Product): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val firestore = FirebaseConfigManager.getFirestore(context)
                ?: throw Exception("Firestore no inicializado.")

            val collection = firestore.collection("products")
            // Si no tiene id asignado, generamos uno nuevo
            val docId = if (product.id.isBlank()) {
                collection.document().id
            } else {
                product.id
            }

            // Normalización de la categoría elegida a minúsculas
            val finalCategory = product.category.lowercase().trim()
            val finalProduct = product.copy(id = docId, category = finalCategory)

            val task = collection.document(docId).set(finalProduct.toMap())
            Tasks.await(task)
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("ProductRepository", "Error al guardar el producto directamente en Firestore: ${e.message}", e)
            _connectionFailed.value = true
            Result.failure(e)
        }
    }

    // Elimina un producto directamente en Firestore
    suspend fun deleteProduct(product: Product): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val firestore = FirebaseConfigManager.getFirestore(context)
                ?: throw Exception("Firestore no inicializado.")

            val task = firestore.collection("products").document(product.id).delete()
            Tasks.await(task)
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("ProductRepository", "Error al eliminar producto de Firestore: ${e.message}", e)
            _connectionFailed.value = true
            Result.failure(e)
        }
    }

    // Guarda una categoría directamente en Firestore
    suspend fun saveCategory(category: Category): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val firestore = FirebaseConfigManager.getFirestore(context)
                ?: throw Exception("Firestore no inicializado.")

            val collection = firestore.collection("categories")
            // Si es un documento nuevo usar el nombre formalizado/formateado en minúsculas como ID
            val lowerId = category.name.lowercase().trim()
            val docId = if (category.id.isBlank()) {
                lowerId.ifBlank { collection.document().id }
            } else {
                category.id
            }

            val finalCategory = category.copy(id = docId, name = category.name.trim())
            val task = collection.document(docId).set(finalCategory.toMap())
            Tasks.await(task)
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("ProductRepository", "Error al guardar categoría en Firestore: ${e.message}", e)
            _connectionFailed.value = true
            Result.failure(e)
        }
    }

    // Elimina una categoría directamente en Firestore
    suspend fun deleteCategory(category: Category): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val firestore = FirebaseConfigManager.getFirestore(context)
                ?: throw Exception("Firestore no inicializado.")

            val task = firestore.collection("categories").document(category.id).delete()
            Tasks.await(task)
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("ProductRepository", "Error al eliminar categoría de Firestore: ${e.message}", e)
            _connectionFailed.value = true
            Result.failure(e)
        }
    }

    // Sube una imagen al repo de fotos en GitHub (antes ImgBB)
    suspend fun uploadProductImage(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        try {
            val url = GitHubImageStore.uploadNew(toWebJpeg(uri), "product-${UUID.randomUUID()}")
            Result.success(url)
        } catch (e: Exception) {
            Log.e("ProductRepository", "Error al subir la imagen: ${e.message}", e)
            Result.failure(e)
        }
    }

    // Pasa a GitHub las fotos que siguen en ImgBB; devuelve cuántas movió
    suspend fun migrateLegacyImages(products: List<Product>): Int = withContext(Dispatchers.IO) {
        try {
            GitHubImageStore.migrateLegacy(products)
        } catch (e: Exception) {
            Log.e("ProductRepository", "Migración de fotos pendiente: ${e.message}", e)
            0
        }
    }

    // Convierte cualquier foto del celu (HEIC, PNG, 12 MP...) a un JPEG liviano que todos los navegadores muestran
    private fun toWebJpeg(uri: Uri, maxSide: Int = 1600): ByteArray {
        val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            // ImageDecoder respeta la rotación EXIF de las fotos de cámara
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                val scale = maxSide.toFloat() / maxOf(info.size.width, info.size.height)
                if (scale < 1f) decoder.setTargetSize((info.size.width * scale).toInt(), (info.size.height * scale).toInt())
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            // shortcut: en Android 8 o anterior se ignora la rotación EXIF; agregar androidx.exifinterface si hiciera falta
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            } ?: throw Exception("No se pudo leer la imagen")
        }
        return ByteArrayOutputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
            out.toByteArray()
        }
    }
}
