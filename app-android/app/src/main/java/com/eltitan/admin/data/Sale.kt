package com.eltitan.admin.data

import androidx.compose.runtime.Immutable
import java.util.UUID

@Immutable
data class SaleItem(
    val productId: String = "",
    val productName: String = "",
    val variant: String = "",
    val quantity: Int = 1,
    val unitPrice: Double = 0.0,
    val unitCost: Double = 0.0
) {
    val subtotal: Double
        get() = (unitPrice * quantity).coerceAtLeast(0.0)

    val totalCost: Double
        get() = (unitCost * quantity).coerceAtLeast(0.0)

    val profit: Double
        get() = subtotal - totalCost

    fun toMap(): Map<String, Any> = mapOf(
        "productId" to productId,
        "productName" to productName,
        "variant" to variant,
        "quantity" to quantity,
        "unitPrice" to unitPrice,
        "unitCost" to unitCost
    )

    companion object {
        fun fromMap(map: Map<*, *>): SaleItem {
            val productId = map["productId"] as? String ?: ""
            val productName = map["productName"] as? String ?: ""
            val variant = map["variant"] as? String ?: ""
            val quantity = when (val q = map["quantity"]) {
                is Number -> q.toInt().coerceAtLeast(1)
                is String -> q.toIntOrNull()?.coerceAtLeast(1) ?: 1
                else -> 1
            }
            val unitPrice = when (val p = map["unitPrice"]) {
                is Number -> p.toDouble().coerceAtLeast(0.0)
                is String -> p.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                else -> 0.0
            }
            val unitCost = when (val c = map["unitCost"]) {
                is Number -> c.toDouble().coerceAtLeast(0.0)
                is String -> c.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                else -> 0.0
            }
            return SaleItem(
                productId = productId,
                productName = productName,
                variant = variant,
                quantity = quantity,
                unitPrice = unitPrice,
                unitCost = unitCost
            )
        }
    }
}

enum class SaleStatus(val label: String) {
    PENDING("Pendiente"),
    PAID("Pagado"),
    DELIVERED("Entregado");

    companion object {
        fun fromValue(raw: String?): SaleStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

object PaymentMethods {
    val ALL = listOf("Transferencia", "Efectivo", "Otro")
}

@Immutable
data class Sale(
    val id: String = UUID.randomUUID().toString(),
    val customerName: String = "",
    val customerContact: String = "",
    val items: List<SaleItem> = emptyList(),
    val discount: Double = 0.0,
    val shipping: Double = 0.0,
    val paidAmount: Double = 0.0,
    val paymentMethod: String = "Transferencia",
    val deliveryMethod: String = "",
    val status: SaleStatus = SaleStatus.PENDING,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
) {
    val itemsSubtotal: Double
        get() = items.sumOf { it.subtotal }

    val totalCost: Double
        get() = items.sumOf { it.totalCost }

    val hasCostData: Boolean
        get() = items.any { it.unitCost > 0.0 }

    // Ganancia sobre la mercadería vendida (sin inflar con el costo del envío)
    val estimatedProfit: Double
        get() = itemsSubtotal - discount - totalCost

    val total: Double
        get() = (itemsSubtotal - discount + shipping).coerceAtLeast(0.0)

    val effectivePaidAmount: Double
        get() = when (status) {
            SaleStatus.PENDING -> paidAmount.coerceIn(0.0, total)
            SaleStatus.PAID, SaleStatus.DELIVERED -> total
        }

    val remainingAmount: Double
        get() = (total - effectivePaidAmount).coerceAtLeast(0.0)

    val isDepositOnly: Boolean
        get() = status == SaleStatus.PENDING && effectivePaidAmount > 0.0 && remainingAmount > 0.0

    fun toMap(): Map<String, Any> = mapOf(
        "customerName" to customerName,
        "customerContact" to customerContact,
        "items" to items.map { it.toMap() },
        "discount" to discount,
        "shipping" to shipping,
        "paidAmount" to effectivePaidAmount,
        "paymentMethod" to paymentMethod,
        "deliveryMethod" to deliveryMethod,
        "status" to status.name,
        "notes" to notes,
        "createdAt" to createdAt
    )

    companion object {
        fun fromMap(docId: String, map: Map<String, Any>): Sale {
            val itemsRaw = map["items"] as? List<*> ?: emptyList<Any>()
            val items = itemsRaw.mapNotNull { entry ->
                (entry as? Map<*, *>)?.let { SaleItem.fromMap(it) }
            }
            fun parseDouble(key: String): Double = when (val v = map[key]) {
                is Number -> v.toDouble()
                is String -> v.toDoubleOrNull() ?: 0.0
                else -> 0.0
            }
            val status = SaleStatus.fromValue(map["status"] as? String)
            val createdAt = (map["createdAt"] as? Number)?.toLong() ?: System.currentTimeMillis()
            return Sale(
                id = docId,
                customerName = map["customerName"] as? String ?: "",
                customerContact = map["customerContact"] as? String ?: "",
                items = items,
                discount = parseDouble("discount").coerceAtLeast(0.0),
                shipping = parseDouble("shipping").coerceAtLeast(0.0),
                paidAmount = parseDouble("paidAmount").coerceAtLeast(0.0),
                paymentMethod = (map["paymentMethod"] as? String)?.ifBlank { "Transferencia" } ?: "Transferencia",
                deliveryMethod = map["deliveryMethod"] as? String ?: "",
                status = status,
                notes = map["notes"] as? String ?: "",
                createdAt = createdAt
            )
        }
    }
}
