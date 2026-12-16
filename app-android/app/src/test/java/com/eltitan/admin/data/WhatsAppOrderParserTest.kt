package com.eltitan.admin.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Estos mensajes son exactamente lo que genera `src/js/cart.js` (buildOrderMessage):
 *
 *   `${index + 1}. ${item.quantity} × *${item.name}*${reference}${variant}: ${currency.format(subtotal)}`
 *   `*Total estimado: ${currency.format(total)}*`
 *   `*Entrega:* ${delivery}` / `*Pago:* ${payment}`
 *
 * con currency = Intl.NumberFormat('es-AR', { style: 'currency', currency: 'ARS' }) → "$ 12.500".
 */
class WhatsAppOrderParserTest {

    private val catalog = listOf(
        Product(
            id = "p1", name = "Set de Globos Metalizados", sku = "ET-001",
            price = 12500.0, costPrice = 7000.0, variants = listOf("Dorado", "Fucsia")
        ),
        Product(
            id = "p2", name = "Banderín Triángulos", sku = "ET-009",
            price = 3500.0, costPrice = 1800.0, variants = emptyList()
        ),
        Product(
            id = "p3", name = "Guirnalda Feliz Cumpleaños", sku = "",
            price = 4200.0, costPrice = 2100.0
        ),
        Product(
            id = "p4", name = "Velas Bengala x6", sku = "ET-050",
            price = 1999.5, costPrice = 900.0
        )
    )

    private fun webMessage(items: String, total: String, entrega: String, pago: String, extra: String = "") = """
        ¡Hola *El Titán*! 🎈 Quiero hacer el siguiente pedido:

        $items

        *Total estimado: $total*

        *Entrega:* $entrega
        *Pago:* $pago$extra
    """.trimIndent()

    @Test
    fun `parses the real web cart message with sku and variant`() {
        val message = webMessage(
            items = """
                1. 2 × *Set de Globos Metalizados* (Ref: ET-001) (Dorado): $ 25.000
                2. 3 × *Banderín Triángulos* (Ref: ET-009): $ 10.500
            """.trimIndent(),
            total = "$ 35.500",
            entrega = "Retiro en el local",
            pago = "Transferencia",
            extra = "\nAdjunto el comprobante de la transferencia en este chat."
        )

        val parsed = WhatsAppOrderParser.parse(message, catalog)

        assertEquals(2, parsed.items.size)
        assertEquals("p1", parsed.items[0].productId)
        assertEquals("Set de Globos Metalizados", parsed.items[0].productName)
        assertEquals("Dorado", parsed.items[0].variant)
        assertEquals(2, parsed.items[0].quantity)
        assertEquals(12500.0, parsed.items[0].unitPrice, 0.01)
        assertEquals(7000.0, parsed.items[0].unitCost, 0.01)

        assertEquals("p2", parsed.items[1].productId)
        assertEquals("", parsed.items[1].variant)
        assertEquals(3, parsed.items[1].quantity)
        assertEquals(3500.0, parsed.items[1].unitPrice, 0.01)

        assertEquals("Transferencia", parsed.paymentMethod)
        assertEquals("Retiro en el local", parsed.deliveryMethod)
    }

    @Test
    fun `parses items without sku or variant and matches them by name`() {
        val message = webMessage(
            items = """
                1. 1 × *Guirnalda Feliz Cumpleaños*: $ 4.200
                2. 1 × *Producto que no está en el catálogo*: $ 1.000
            """.trimIndent(),
            total = "$ 5.200",
            entrega = "Envío a domicilio",
            pago = "Efectivo"
        )

        val parsed = WhatsAppOrderParser.parse(message, catalog)

        assertEquals(2, parsed.items.size)
        assertEquals("p3", parsed.items[0].productId)
        assertEquals("Guirnalda Feliz Cumpleaños", parsed.items[0].productName)
        assertEquals(4200.0, parsed.items[0].unitPrice, 0.01)
        assertEquals("", parsed.items[0].variant)

        // Sin coincidencia igual se registra el renglón, con el nombre tal cual vino.
        assertEquals("", parsed.items[1].productId)
        assertEquals("Producto que no está en el catálogo", parsed.items[1].productName)
        assertEquals(1000.0, parsed.items[1].unitPrice, 0.01)

        assertEquals("Efectivo", parsed.paymentMethod)
        assertEquals("Envío a domicilio", parsed.deliveryMethod)
    }

    @Test
    fun `parses argentine prices with thousands dots and decimals`() {
        val message = webMessage(
            items = """
                1. 2 × *Velas Bengala x6* (Ref: ET-050) (Matte): $ 3.999
                2. 7 × *Banderín Triángulos*: $ 1.000.500
            """.trimIndent(),
            total = "$ 1.004.499",
            entrega = "A coordinar",
            pago = "Transferencia"
        )

        val parsed = WhatsAppOrderParser.parse(message, catalog)

        assertEquals(2, parsed.items.size)
        assertEquals(1999.5, parsed.items[0].unitPrice, 0.01)
        assertEquals(142928.571, parsed.items[1].unitPrice, 0.5)
        assertEquals(7, parsed.items[1].quantity)
        assertEquals("", parsed.items[1].variant)
    }

    @Test
    fun `parses a message flattened into a single line`() {
        val flattened = "¡Hola *El Titán*! 🎈 Quiero hacer el siguiente pedido: " +
            "1. 1 × *Set de Globos Metalizados* (Ref: ET-001) (Fucsia): $ 12.500 " +
            "2. 2 × *Velas Bengala x6* (Ref: ET-050): $ 3.999 " +
            "*Total estimado: $ 16.499* *Entrega:* Retiro en el local *Pago:* Transferencia"

        val parsed = WhatsAppOrderParser.parse(flattened, catalog)

        assertEquals(2, parsed.items.size)
        assertEquals("Fucsia", parsed.items[0].variant)
        assertEquals("p1", parsed.items[0].productId)
        assertEquals("p4", parsed.items[1].productId)
        assertEquals(2, parsed.items[1].quantity)
        assertEquals("Retiro en el local", parsed.deliveryMethod)
        assertEquals("Transferencia", parsed.paymentMethod)
    }

    @Test
    fun `still understands the old dash format with quantity first`() {
        val legacy = """
            ¡Hola! Quiero hacer el siguiente pedido:

            - *Set de Globos Metalizados* (Ref: ET-001) (Dorado) x2: $ 25.000
            - *Banderín Triángulos* x1: $ 3.500

            *Método de entrega:* Retiro en persona
            *Método de pago:* Mercado Pago
        """.trimIndent()

        val parsed = WhatsAppOrderParser.parse(legacy, catalog)

        assertEquals(2, parsed.items.size)
        assertEquals(2, parsed.items[0].quantity)
        assertEquals("Dorado", parsed.items[0].variant)
        assertEquals(12500.0, parsed.items[0].unitPrice, 0.01)
        assertEquals("Transferencia", parsed.paymentMethod)
        assertEquals("Retiro en persona", parsed.deliveryMethod)
    }

    @Test
    fun `ignores the total line and keeps working without delivery or payment`() {
        val message = """
            ¡Hola *El Titán*! 🎈 Quiero hacer el siguiente pedido:

            1. 1 × *Banderín Triángulos* (Ref: ET-009): $ 3.500

            *Total estimado: $ 3.500*
        """.trimIndent()

        val parsed = WhatsAppOrderParser.parse(message, catalog)

        assertEquals(1, parsed.items.size)
        assertEquals("p2", parsed.items[0].productId)
        assertNull(parsed.paymentMethod)
        assertNull(parsed.deliveryMethod)
    }

    @Test
    fun `does not invent items from an unrelated chat`() {
        val parsed = WhatsAppOrderParser.parse("Hola, ¿tenés globos dorados para el sábado?", catalog)

        assertTrue(parsed.items.isEmpty())
        assertNull(parsed.paymentMethod)
        assertNull(parsed.deliveryMethod)
    }

    @Test
    fun `handles quantity one and the unico variant marker`() {
        val message = """
            1. 1 × *Banderín Triángulos* (Ref: ET-009) (Único): $ 3.500
        """.trimIndent()

        val parsed = WhatsAppOrderParser.parse(message, catalog)

        assertEquals(1, parsed.items.size)
        assertEquals("", parsed.items[0].variant)
        assertEquals(1, parsed.items[0].quantity)
        assertNull(parsed.paymentMethod)
    }

    @Test
    fun `handles accented and lowercase product names`() {
        val message = """
            1. 2 × *guirnalda feliz CUMPLEAÑOS*: $ 8.400
        """.trimIndent()

        val parsed = WhatsAppOrderParser.parse(message, catalog)

        assertEquals("p3", parsed.items[0].productId)
        assertEquals("Guirnalda Feliz Cumpleaños", parsed.items[0].productName)
        assertEquals(4200.0, parsed.items[0].unitPrice, 0.01)
    }

    @Test
    fun `parses the sale deposit math used in the panel`() {
        val sale = Sale(
            id = "s1",
            customerName = "Sofía",
            items = listOf(
                SaleItem(productId = "p1", productName = "Set de Globos Metalizados", quantity = 2, unitPrice = 5000.0, unitCost = 2800.0)
            ),
            discount = 500.0,
            shipping = 1500.0,
            paidAmount = 3000.0,
            status = SaleStatus.PENDING
        )

        assertEquals(11000.0, sale.total, 0.01)
        assertEquals(5600.0, sale.totalCost, 0.01)
        assertEquals(3900.0, sale.estimatedProfit, 0.01)
        assertTrue(sale.hasCostData)
        assertEquals(8000.0, sale.remainingAmount, 0.01)
        assertTrue(sale.isDepositOnly)

        val roundtrip = Sale.fromMap("s1", sale.toMap())
        assertEquals(sale.customerName, roundtrip.customerName)
        assertEquals(1, roundtrip.items.size)
        assertEquals(11000.0, roundtrip.total, 0.01)
        assertEquals(5600.0, roundtrip.totalCost, 0.01)
        assertEquals(3900.0, roundtrip.estimatedProfit, 0.01)
        assertEquals(8000.0, roundtrip.remainingAmount, 0.01)
    }
}
