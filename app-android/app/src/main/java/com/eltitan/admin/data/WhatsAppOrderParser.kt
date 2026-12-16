package com.eltitan.admin.data

import java.text.Normalizer

data class ParsedWhatsAppOrder(
    val items: List<SaleItem> = emptyList(),
    val paymentMethod: String? = null,
    val deliveryMethod: String? = null
) {
    /** true cuando el mensaje tiene al menos un renglón de producto reconocible. */
    val hasItems: Boolean get() = items.isNotEmpty()
}

/**
 * Parsea los mensajes de pedido que genera el carrito de la web de El Titán (`src/js/cart.js`).
 *
 * Formato (un renglón numerado por producto):
 * ```
 * ¡Hola *El Titán*! 🎈 Quiero hacer el siguiente pedido:
 *
 * 1. 2 × *Set de Globos Metalizados* (Ref: ET-001) (Dorado): $ 25.000
 * 2. 1 × *Banderín Triángulos*: $ 12.500
 *
 * *Total estimado: $ 37.500*
 *
 * *Entrega:* Retiro en el local
 * *Pago:* Transferencia
 * Adjunto el comprobante de la transferencia en este chat.
 * ```
 *
 * Se aceptan con y sin SKU, con y sin variante, con el precio en formato argentino
 * (`$ 12.500` / `$ 12.500,50` o `$1.500`), y también el formato viejo con `- *Producto* (Ref: X)
 * (Variante) x2: $ 10.000`.
 */
object WhatsAppOrderParser {

    // "1. 2 × *Set de Globos* (Ref: ET-001) (Dorado): $ 25.000"
    private val numberedItemRegex = Regex(
        """^\s*\d+[.)]\s*(\d+)\s*(?:×|x|X)\s*(.+?)\s*:\s*R?\$?\s*([\d.,]+)\s*$"""
    )

    // "- *Set de Globos* (Ref: ET-001) (Dorado) x2: $ 25.000" (formato anterior)
    // Ojo: el * es codicioso a propósito, si no `x1` de "ET-001" se lee como la cantidad.
    private val legacyItemRegex = Regex(
        """^\s*[-•*]\s*(.+)\s+(?:x|X|×)\s*(\d+)\s*:\s*R?\$?\s*([\d.,]+)\s*$"""
    )

    private val refRegex = Regex("""\(Ref:?\s*([^)]+)\)""", RegexOption.IGNORE_CASE)
    private val trailingParenRegex = Regex("""\(([^)]+)\)\s*$""")

    // "*Entrega:* Retiro en el local" / "*Método de entrega:* ..." (web vieja)
    private val deliveryLineRegex = Regex(
        """^[*_]*\s*(?:M[eé]todo\s+de\s+)?[*_]*\s*Entrega\s*:?\s*[*_]*\s*(.+?)\s*[*_]*$""",
        RegexOption.IGNORE_CASE
    )

    // "*Pago:* Transferencia" / "*Método de pago:* ..." (web vieja)
    private val paymentLineRegex = Regex(
        """^[*_]*\s*(?:M[eé]todo\s+de\s+)?[*_]*\s*Pago\s*:?\s*[*_]*\s*(.+?)\s*[*_]*$""",
        RegexOption.IGNORE_CASE
    )

    private val totalLineRegex = Regex("""Total estimado""", RegexOption.IGNORE_CASE)

    // WhatsApp/Android a veces pega todo en una sola línea: se reinsertan los cortes.
    private val inlineItemBreakRegex = Regex("""\s+(?=\d+[.)]\s*\d+\s*[×xX]\s)|\s+(?=[-•]\s*\*)""")
    private val inlineSectionBreakRegex = Regex(
        """\s+(?=\*?(?:Total estimado|[Ee]ntrega|Pago|M[eé]todo de (?:entrega|pago|env[ií]o)|_?Adjunto|_?En breve))"""
    )

    private val uniqueVariants = setOf("Único", "Unico", "Standard", "Única", "Unica")

    fun parse(rawText: String, catalog: List<Product>): ParsedWhatsAppOrder {
        val items = mutableListOf<SaleItem>()
        var paymentMethod: String? = null
        var deliveryMethod: String? = null

        val normalizedText = rawText
            .replace('\u00A0', ' ')
            .replace("\r\n", "\n")
            .replace(inlineItemBreakRegex, "\n")
            .replace(inlineSectionBreakRegex, "\n")

        normalizedText.lines().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isBlank()) return@forEach

            // El total se calcula solo: si aparece, no es un producto.
            if (totalLineRegex.containsMatchIn(line)) return@forEach

            paymentLineRegex.find(line)?.let { match ->
                normalizePaymentMethod(match.groupValues[1])?.let { paymentMethod = it }
                return@forEach
            }

            deliveryLineRegex.find(line)?.let { match ->
                clean(match.groupValues[1]).takeIf { it.isNotBlank() }?.let { deliveryMethod = it }
                return@forEach
            }

            numberedItemRegex.find(line)?.let { match ->
                val quantity = match.groupValues[1].toIntOrNull()?.coerceAtLeast(1) ?: 1
                val body = match.groupValues[2].trim()
                val subtotal = parseArgentineNumber(match.groupValues[3])
                items.add(buildItem(body, quantity, subtotal, catalog))
                return@forEach
            }

            legacyItemRegex.find(line)?.let { match ->
                val body = match.groupValues[1].trim()
                val quantity = match.groupValues[2].toIntOrNull()?.coerceAtLeast(1) ?: 1
                val subtotal = parseArgentineNumber(match.groupValues[3])
                items.add(buildItem(body, quantity, subtotal, catalog))
            }
        }

        return ParsedWhatsAppOrder(
            items = items,
            paymentMethod = paymentMethod,
            deliveryMethod = deliveryMethod
        )
    }

    private fun buildItem(body: String, quantity: Int, subtotal: Double, catalog: List<Product>): SaleItem {
        var working = body.replace("*", "").replace("_", "").trim()
        var sku = ""

        refRegex.find(working)?.let { refMatch ->
            sku = refMatch.groupValues[1].trim()
            working = working.removeRange(refMatch.range).trim()
        }

        // Lo que quede entre paréntesis al final es la variante (color / modelo).
        var variant = ""
        trailingParenRegex.find(working)?.let { varMatch ->
            val candidate = varMatch.groupValues[1].trim()
            if (uniqueVariants.none { it.equals(candidate, ignoreCase = true) }) variant = candidate
            working = working.removeRange(varMatch.range).trim()
        }

        val name = clean(working)
        val product = findMatchingProduct(name, sku, catalog)
        val unitPrice = if (quantity > 0 && subtotal > 0) subtotal / quantity else (product?.price ?: 0.0)

        return SaleItem(
            productId = product?.id ?: "",
            productName = product?.name ?: name.ifBlank { "Producto" },
            variant = variant,
            quantity = quantity,
            unitPrice = unitPrice,
            unitCost = product?.costPrice ?: 0.0
        )
    }

    private fun findMatchingProduct(name: String, sku: String, catalog: List<Product>): Product? {
        if (sku.isNotBlank()) {
            catalog.firstOrNull { it.sku.equals(sku, ignoreCase = true) }?.let { return it }
        }
        val normalizedName = name.normalizeForMatch()
        if (normalizedName.isBlank()) return null
        return catalog.firstOrNull { it.name.normalizeForMatch() == normalizedName }
            ?: catalog.firstOrNull {
                val candidate = it.name.normalizeForMatch()
                candidate.isNotBlank() && (candidate.contains(normalizedName) || normalizedName.contains(candidate))
            }
    }

    /** "Transferencia", "Efectivo" u "Otro"; null si el renglón no traía un valor usable. */
    private fun normalizePaymentMethod(raw: String): String? {
        val cleaned = clean(raw).lowercase()
        if (cleaned.isBlank()) return null
        return when {
            cleaned.contains("transfer") || cleaned.contains("mercado") || cleaned.contains("mp") -> "Transferencia"
            cleaned.contains("efectivo") -> "Efectivo"
            else -> "Otro"
        }
    }

    /** Saca *, _, comillas y espacios repetidos. */
    private fun clean(raw: String): String =
        raw.replace(Regex("[*_]"), "").replace(Regex("\\s+"), " ").trim().trim('"', '\'').trim()

    /**
     * Precio en formato argentino: "12.500" = 12500; "12.500,50" = 12500.5; "1.500" = 1500;
     * "$ 25.000" = 25000. También acepta el formato con coma decimal ("12500,50").
     */
    internal fun parseArgentineNumber(raw: String): Double {
        val cleaned = raw.replace(" ", "").replace("$", "").replace("ARS", "").trim()
        if (cleaned.isEmpty()) return 0.0
        return if (cleaned.contains(",")) {
            // La coma marca los decimales y los puntos los miles.
            cleaned.replace(".", "").replace(",", ".").toDoubleOrNull() ?: 0.0
        } else {
            cleaned.replace(".", "").toDoubleOrNull() ?: 0.0
        }
    }

    private fun String.normalizeForMatch(): String {
        val normalized = Normalizer.normalize(this, Normalizer.Form.NFD)
        return normalized.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "").lowercase().trim()
    }
}
