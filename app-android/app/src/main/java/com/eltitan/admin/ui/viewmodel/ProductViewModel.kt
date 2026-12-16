package com.eltitan.admin.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.eltitan.admin.data.FirebaseConfigManager
import com.eltitan.admin.data.Product
import com.eltitan.admin.data.Category
import com.eltitan.admin.data.ProductRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import com.google.firebase.auth.FirebaseAuth

class ProductViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = ProductRepository(application)

    // Observa el flujo directo de productos desde Firestore
    val products: StateFlow<List<Product>> = repository.productsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Observa el flujo directo de categorías desde Firestore
    val categories: StateFlow<List<Category>> = repository.categoriesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Observa la salud de la sincronización en vivo
    val connectionFailed: StateFlow<Boolean> = repository.connectionFailed

    // Mantener flags de retrocompatibilidad simplificados (siempre activos)
    val isFirebaseActive: StateFlow<Boolean> = MutableStateFlow(true).asStateFlow()
    val hasFirebaseConfig: StateFlow<Boolean> = MutableStateFlow(true).asStateFlow()

    private val _isUploadingImage = MutableStateFlow(false)
    val isUploadingImage: StateFlow<Boolean> = _isUploadingImage.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _operationMessage = MutableStateFlow<String?>(null)
    val operationMessage: StateFlow<String?> = _operationMessage.asStateFlow()

    init {
        // Una vez por apertura: pasa a GitHub las fotos que sigan en ImgBB (necesita la sesión de admin)
        viewModelScope.launch {
            val list = repository.productsFlow.first { it.isNotEmpty() }
            while (FirebaseAuth.getInstance().currentUser == null) delay(1000)
            val moved = repository.migrateLegacyImages(list)
            if (moved > 0) _operationMessage.value = "Se pasaron $moved fotos al nuevo servidor"
        }
    }

    fun clearOperationMessage() {
        _operationMessage.value = null
    }

    // Método interactivo de reconexión de seguridad
    fun reconnect() {
        viewModelScope.launch {
            repository.startSync()
        }
    }

    // Gestiona la subida de una imagen al repo de fotos
    fun uploadImage(uri: Uri, onSuccess: (String) -> Unit) {
        viewModelScope.launch {
            _isUploadingImage.value = true
            val result = repository.uploadProductImage(uri)
            _isUploadingImage.value = false
            result.onSuccess { path ->
                onSuccess(path)
                _operationMessage.value = "¡Imagen procesada con éxito!"
            }.onFailure { e ->
                _operationMessage.value = "Alerta de conexión: ${e.message}"
            }
        }
    }

    // Permite la subida directa suspendida para variantes u otros flujos
    suspend fun uploadDirectly(uri: Uri): Result<String> {
        return repository.uploadProductImage(uri)
    }

    // Registra o actualiza un producto en Firestore
    fun saveProduct(product: Product, onComplete: () -> Unit) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.saveProduct(product)
            _isSaving.value = false
            result.onSuccess {
                _operationMessage.value = "¡Producto guardado exitosamente!"
                onComplete()
            }.onFailure { e ->
                _operationMessage.value = "Error al conectar o guardar el producto: ${e.message}"
            }
        }
    }

    // Borra un producto del catálogo en Firestore
    fun deleteProduct(product: Product) {
        viewModelScope.launch {
            val result = repository.deleteProduct(product)
            result.onSuccess {
                _operationMessage.value = "Producto eliminado permanentemente de la nube"
            }.onFailure { e ->
                _operationMessage.value = "Error de red al intentar eliminar: ${e.message}"
            }
        }
    }

    // Actualiza rápidamente solo el precio de un producto desde la lista
    fun updateProductPrice(product: Product, newPrice: Double, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.saveProduct(product.copy(price = newPrice))
            _isSaving.value = false
            result.onSuccess {
                _operationMessage.value = "Precio actualizado"
                onComplete()
            }.onFailure { e ->
                _operationMessage.value = "Error al actualizar precio: ${e.message}"
            }
        }
    }

    // Pausa o reactiva un producto en la web sin borrarlo
    fun toggleProductPaused(product: Product) {
        viewModelScope.launch {
            val nextPaused = !product.paused
            val result = repository.saveProduct(product.copy(paused = nextPaused))
            result.onSuccess {
                _operationMessage.value = if (nextPaused) {
                    "Producto pausado (oculto en la web)"
                } else {
                    "Producto reactivado en la web"
                }
            }.onFailure { e ->
                _operationMessage.value = "Error al cambiar estado: ${e.message}"
            }
        }
    }

    // Registra o actualiza una categoría en Firestore
    fun saveCategory(category: Category, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.saveCategory(category)
            _isSaving.value = false
            result.onSuccess {
                _operationMessage.value = "¡Categoría guardada exitosamente!"
                onComplete()
            }.onFailure { e ->
                _operationMessage.value = "Error de conexión al guardar categoría: ${e.message}"
            }
        }
    }

    // Borra una categoría en Firestore
    fun deleteCategory(category: Category) {
        viewModelScope.launch {
            val result = repository.deleteCategory(category)
            result.onSuccess {
                _operationMessage.value = "Categoría eliminada permanentemente"
            }.onFailure { e ->
                _operationMessage.value = "Error de red al eliminar categoría: ${e.message}"
            }
        }
    }
}
