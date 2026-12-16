package com.eltitan.admin.ui.screens

import com.eltitan.admin.data.Product
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProductListFilterSortTest {

    private val sampleProducts = listOf(
        Product(
            id = "1",
            name = "Set de Globos Metalizados",
            category = "labios",
            price = 5000.0,
            image = "https://example.com/1.jpg",
            variants = listOf("Variante 01", "Fucsia"),
            sku = "ET-001",
            createdAt = 100L,
            paused = false
        ),
        Product(
            id = "2",
            name = "Base Líquida",
            category = "rostro",
            price = 12000.0,
            image = "",
            variants = listOf("Claro", "Medio"),
            sku = "ET-009",
            createdAt = 300L,
            paused = true,
            outOfStockVariants = listOf("Medio")
        ),
        Product(
            id = "3",
            name = "Delineador Negro",
            category = "ojos",
            price = 3500.0,
            image = "https://example.com/3.jpg",
            variants = emptyList(),
            sku = "DL-05",
            createdAt = 200L,
            paused = false
        )
    )

    @Test
    fun searchMatchesSkuAndVariantAccentsIgnored() {
        val bySku = filterAndSortProducts(sampleProducts, "Todos", "art99", ProductSortOption.NEWEST)
        assertEquals(listOf("2"), bySku.map { it.id })

        val byVariant = filterAndSortProducts(sampleProducts, "Todos", "pasion", ProductSortOption.NEWEST)
        assertEquals(listOf("1"), byVariant.map { it.id })
    }

    @Test
    fun sortOptionsOrderProductsCorrectly() {
        assertEquals(
            listOf("2", "3", "1"),
            filterAndSortProducts(sampleProducts, "Todos", "", ProductSortOption.NEWEST).map { it.id }
        )
        assertEquals(
            listOf("2", "3", "1"),
            filterAndSortProducts(sampleProducts, "Todos", "", ProductSortOption.NAME_ASC).map { it.id }
        )
        assertEquals(
            listOf("3", "1", "2"),
            filterAndSortProducts(sampleProducts, "Todos", "", ProductSortOption.PRICE_ASC).map { it.id }
        )
        assertEquals(
            listOf("2", "1", "3"),
            filterAndSortProducts(sampleProducts, "Todos", "", ProductSortOption.PRICE_DESC).map { it.id }
        )
        assertEquals(
            "2",
            filterAndSortProducts(sampleProducts, "Todos", "", ProductSortOption.MISSING_IMAGE).first().id
        )
        assertEquals(
            "2",
            filterAndSortProducts(sampleProducts, "Todos", "", ProductSortOption.PAUSED_FIRST).first().id
        )
    }

    @Test
    fun productFromMapIsBackwardCompatibleAndPreservesStockFields() {
        val legacy = Product.fromMap("legacy", mapOf("name" to "Banderín Triángulos", "price" to 4000))
        assertFalse(legacy.paused)
        assertTrue(legacy.outOfStockVariants.isEmpty())

        val roundtrip = Product.fromMap("2", sampleProducts[1].toMap())
        assertTrue(roundtrip.paused)
        assertEquals(listOf("Medio"), roundtrip.outOfStockVariants)
    }
}
