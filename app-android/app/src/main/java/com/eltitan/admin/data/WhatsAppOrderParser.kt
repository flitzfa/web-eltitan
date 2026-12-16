package com.eltitan.admin.data

import java.text.Normalizer

data class ParsedWhatsAppOrder(
    val items: List<SaleItem> = emptyList(),
    val paymentMethod: String? = null,
    val deliveryMethod: String? = null
)

/**
 * Parsea el mensaje de pedido que genera la web (cart.js), por ejemplo:
 * - *Set de Globos Metalizados* (Ref: ET-001) (Dorado) x2: $ 25.000
 * *Método de entrega:* Retiro en persona
 * *Método de pago:* Transferencia
 */
object WhatsAppOrderParser {

    private val itemLineRegex = Regex(
        """^\s*[-•*]\s*\*?(.+?)\*?\s+x(\d+)\s*:\s*\$?\s*([\d.,]+)\s*$""",
        RegexOption.IGNORE_CASE
    )
    private val refRegex = Regex("""\(Ref:\s*([^)]+)\)""", RegexOption.IGNORE_CASE)
    private val trailingParenRegex = Regex("""\(([^)]+)\)\s*$""")
    private val paymentLineRegex = Regex("""\*?M[eé]todo de pago:?\*?\s*(.+)$""", RegexOption.IGNORE_CASE)
    private val deliveryLineRegex = Regex("""\*?M[eé]todo de entrega:?\*?\s*(.+)$""", RegexOption.IGNORE_CASE)

    // Cuando Android/WhatsApp copia un mensaje en una sola línea sin saltos, reinsertamos los cortes antes de parsear.
    private val inlineItemBreakRegex = Regex("""(?<=[:\d])\s+(?=[-•]\s)""")
    private val inlineSectionBreakRegex = Regex(
        """\s+(?=\*?(?:Total estimado|M[eé]todo de entrega|M[eé]todo de pago)\s*:?\*?|_En breve)""",
        RegexOption.IGNORE_CASE
    )

    fun parse(rawText: String, catalog: List<Product>): ParsedWhatsAppOrder {
        val items = mutableListOf<SaleItem>()
        var paymentMethod: String? = null
        var deliveryMethod: String? = null

        val normalizedText = rawText
            .replace('\u00A0', ' ')
            .replace(inlineItemBreakRegex, "\n")
            .replace(inlineSectionBreakRegex, "\n")

        normalizedText.lines().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isBlank()) return@forEach

            paymentLineRegex.find(line)?.let { match ->
                paymentMethod = normalizePaymentMethod(match.groupValues[1].trim())
                return@forEach
            }

            deliveryLineRegex.find(line)?.let { match ->
                val value = match.groupValues[1].trim().removePrefix("*").removeSuffix("*").trim()
                if (value.isNotBlank()) deliveryMethod = value
                return@forEach
            }

            val itemMatch = itemLineRegex.find(line) ?: return@forEach
            val body = itemMatch.groupValues[1].trim()
            val quantity = itemMatch.groupValues[2].toIntOrNull()?.coerceAtLeast(1) ?: 1
            val subtotal = parseArgentineNumber(itemMatch.groupValues[3])
            val unitPrice = if (quantity > 0) subtotal / quantity else subtotal

            var working = body
            var parsedSku = ""
            refRegex.find(working)?.let { refMatch ->
                parsedSku = refMatch.groupValues[1].trim()
                working = working.removeRange(refMatch.range).trim()
            }

            var parsedVariant = ""
            trailingParenRegex.find(working)?.let { varMatch ->
                val candidate = varMatch.groupValues[1].trim()
                if (!candidate.equals("Único", ignoreCase = true) && !candidate.equals("Standard", ignoreCase = true)) {
                    parsedVariant = candidate
                }
                working = working.removeRange(varMatch.range).trim()
            }

            val cleanName = working.replace("*", "").replace(Regex("\\s+"), " ").trim()
            val matchedProduct = findMatchingProduct(cleanName, parsedSku, catalog)

            items.add(
                SaleItem(
                    productId = matchedProduct?.id ?: "",
                    productName = matchedProduct?.name ?: cleanName.ifBlank { "Producto" },
                    variant = parsedVariant,
                    quantity = quantity,
                    unitPrice = if (unitPrice > 0.0) unitPrice else (matchedProduct?.price ?: 0.0),
                    unitCost = matchedProduct?.costPrice ?: 0.0
                )
            )
        }

        return ParsedWhatsAppOrder(
            items = items,
            paymentMethod = paymentMethod,
            deliveryMethod = deliveryMethod
        )
    }

    private fun findMatchingProduct(name: String, sku: String, catalog: List<Product>): Product? {
        if (sku.isNotBlank()) {
            catalog.firstOrNull { it.sku.equals(sku, ignoreCase = true) }?.let { return it }
        }
        val normalizedName = name.normalizeForMatch()
        if (normalizedName.isBlank()) return null
        return catalog.firstOrNull { it.name.normalizeForMatch() == normalizedName }
            ?: catalog.firstOrNull { it.name.normalizeForMatch().contains(normalizedName) || normalizedName.contains(it.name.normalizeForMatch()) }
    }

    private fun normalizePaymentMethod(raw: String): String {
        val cleaned = raw.removePrefix("*").removeSuffix("*").trim().lowercase()
        return when {
            cleaned.contains("transfer") || cleaned.contains("mercado") || cleaned.contains("mp") -> "Transferencia"
            cleaned.contains("efectivo") -> "Efectivo"
            else -> "Otro"
        }
    }

    internal fun parseArgentineNumber(raw: String): Double {
        val cleaned = raw.replace(" ", "").trim()
        if (cleaned.isEmpty()) return 0.0
        return if (cleaned.contains(",")) {
            // Ej: 10.500,50 -> 10500.50
            cleaned.replace(".", "").replace(",", ".").toDoubleOrNull() ?: 0.0
        } else {
            // Ej: 10.500 -> 10500
            cleaned.replace(".", "").toDoubleOrNull() ?: 0.0
        }
    }

    private fun String.normalizeForMatch(): String {
        val normalized = Normalizer.normalize(this, Normalizer.Form.NFD)
        return normalized.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "").lowercase().trim()
    }
}
