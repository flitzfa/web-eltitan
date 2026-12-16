package com.eltitan.admin.data

import android.content.Context
import android.util.Log
import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

class SaleRepository(private val context: Context) {
    private var salesListener: ListenerRegistration? = null
    private var authStateListener: FirebaseAuth.AuthStateListener? = null

    private val _salesFlow = MutableStateFlow<List<Sale>>(emptyList())
    val salesFlow: StateFlow<List<Sale>> = _salesFlow.asStateFlow()

    private val _permissionDenied = MutableStateFlow(false)
    val permissionDenied: StateFlow<Boolean> = _permissionDenied.asStateFlow()

    init {
        attachAuthAwareSync()
    }

    private fun attachAuthAwareSync() {
        try {
            val auth = FirebaseAuth.getInstance()
            if (auth.currentUser != null) {
                startSync()
            }
            val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
                if (firebaseAuth.currentUser != null && salesListener == null) {
                    startSync()
                }
            }
            authStateListener = listener
            auth.addAuthStateListener(listener)
        } catch (e: Exception) {
            Log.e("SaleRepository", "Error al inicializar auth listener para ventas: ${e.message}")
        }
    }

    fun startSync() {
        stopSync()
        _permissionDenied.value = false

        val firestore = FirebaseConfigManager.getFirestore(context) ?: return

        salesListener = firestore.collection("sales")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e("SaleRepository", "Error en listener de ventas: ${error.message}")
                    if (error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                        _permissionDenied.value = true
                    }
                    return@addSnapshotListener
                }

                if (snapshot != null) {
                    _permissionDenied.value = false
                    val list = snapshot.documents.map { doc ->
                        Sale.fromMap(doc.id, doc.data ?: emptyMap())
                    }
                    _salesFlow.value = list
                }
            }
    }

    fun stopSync() {
        salesListener?.remove()
        salesListener = null
    }

    suspend fun saveSale(sale: Sale): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val firestore = FirebaseConfigManager.getFirestore(context)
                ?: throw Exception("Firestore no inicializado.")

            val collection = firestore.collection("sales")
            val docId = if (sale.id.isBlank()) collection.document().id else sale.id
            val finalSale = sale.copy(id = docId)

            Tasks.await(collection.document(docId).set(finalSale.toMap()))
            _permissionDenied.value = false
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("SaleRepository", "Error al guardar venta: ${e.message}", e)
            if (e.message?.contains("PERMISSION_DENIED", ignoreCase = true) == true) {
                _permissionDenied.value = true
            }
            Result.failure(e)
        }
    }

    suspend fun deleteSale(sale: Sale): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val firestore = FirebaseConfigManager.getFirestore(context)
                ?: throw Exception("Firestore no inicializado.")

            Tasks.await(firestore.collection("sales").document(sale.id).delete())
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("SaleRepository", "Error al eliminar venta: ${e.message}", e)
            Result.failure(e)
        }
    }
}
