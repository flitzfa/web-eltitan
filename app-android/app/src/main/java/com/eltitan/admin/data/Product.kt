package com.eltitan.admin.data

import java.util.UUID
import androidx.compose.runtime.Immutable

@Immutable
data class Product(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val category: String = "globos",
    val price: Double = 0.0,
    val costPrice: Double = 0.0,
    val image: String = "",
    val variants: List<String> = emptyList(),
    val variantImages: Map<String, String> = emptyMap(),
    val sku: String = "",
    val createdAt: Long = 0L,
    val paused: Boolean = false,
    val outOfStockVariants: List<String> = emptyList()
) {
    val unitProfit: Double
        get() = price - costPrice

    val hasCostPrice: Boolean
        get() = costPrice > 0.0

    // Convierte el objeto a un mapa compatible con Firestore
    fun toMap(): Map<String, Any> {
        return mapOf(
            "name" to name,
            "category" to category,
            "price" to price,
            "costPrice" to costPrice,
            "image" to image,
            "variants" to variants,
            "variantImages" to variantImages,
            "sku" to sku,
            "createdAt" to createdAt,
            "paused" to paused,
            "outOfStockVariants" to outOfStockVariants
        )
    }

    companion object {
        // Crea una instancia de Product a partir de datos recuperados de Firestore
        fun fromMap(docId: String, map: Map<String, Any>): Product {
            val name = map["name"] as? String ?: ""
            val category = map["category"] as? String ?: "globos"
            val price = when (val p = map["price"]) {
                is Number -> p.toDouble()
                is String -> p.toDoubleOrNull() ?: 0.0
                else -> 0.0
            }
            val costPrice = when (val c = map["costPrice"]) {
                is Number -> c.toDouble().coerceAtLeast(0.0)
                is String -> c.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                else -> 0.0
            }
            val image = map["image"] as? String ?: ""
            @Suppress("UNCHECKED_CAST")
            val variants = map["variants"] as? List<String> ?: emptyList()
            @Suppress("UNCHECKED_CAST")
            val variantImages = map["variantImages"] as? Map<String, String> ?: emptyMap()
            val sku = map["sku"] as? String ?: ""
            val createdAt = (map["createdAt"] as? Number)?.toLong() ?: 0L
            val paused = map["paused"] as? Boolean ?: false
            val outOfStockVariants = (map["outOfStockVariants"] as? List<*>)
                ?.mapNotNull { it as? String }
                ?: emptyList()
            return Product(
                id = docId,
                name = name,
                category = category,
                price = price,
                costPrice = costPrice,
                image = image,
                variants = variants,
                variantImages = variantImages,
                sku = sku,
                createdAt = createdAt,
                paused = paused,
                outOfStockVariants = outOfStockVariants
            )
        }
    }
}
