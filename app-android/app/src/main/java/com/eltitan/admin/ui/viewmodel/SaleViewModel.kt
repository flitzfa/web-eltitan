package com.eltitan.admin.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.eltitan.admin.data.Sale
import com.eltitan.admin.data.SaleRepository
import com.eltitan.admin.data.SaleStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SaleViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = SaleRepository(application)

    val sales: StateFlow<List<Sale>> = repository.salesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val permissionDenied: StateFlow<Boolean> = repository.permissionDenied

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _operationMessage = MutableStateFlow<String?>(null)
    val operationMessage: StateFlow<String?> = _operationMessage.asStateFlow()

    fun clearOperationMessage() {
        _operationMessage.value = null
    }

    fun reconnect() {
        repository.startSync()
    }

    fun saveSale(sale: Sale, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.saveSale(sale)
            _isSaving.value = false
            result.onSuccess {
                _operationMessage.value = "¡Venta guardada!"
                onComplete()
            }.onFailure { e ->
                _operationMessage.value = "Error al guardar venta: ${e.message}"
            }
        }
    }

    fun updateSaleStatus(sale: Sale, newStatus: SaleStatus) {
        viewModelScope.launch {
            val updated = sale.copy(
                status = newStatus,
                paidAmount = when (newStatus) {
                    SaleStatus.PENDING -> sale.paidAmount
                    SaleStatus.PAID, SaleStatus.DELIVERED -> sale.total
                }
            )
            val result = repository.saveSale(updated)
            result.onSuccess {
                _operationMessage.value = when (newStatus) {
                    SaleStatus.PENDING -> "Marcada como pendiente"
                    SaleStatus.PAID -> "Marcada como pagada"
                    SaleStatus.DELIVERED -> "¡Pedido entregado!"
                }
            }.onFailure { e ->
                _operationMessage.value = "Error al actualizar estado: ${e.message}"
            }
        }
    }

    fun deleteSale(sale: Sale) {
        viewModelScope.launch {
            val result = repository.deleteSale(sale)
            result.onSuccess {
                _operationMessage.value = "Venta eliminada"
            }.onFailure { e ->
                _operationMessage.value = "Error al eliminar venta: ${e.message}"
            }
        }
    }
}
