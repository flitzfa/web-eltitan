package com.eltitan.admin.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WhatsAppOrderParserTest {

    private val catalog = listOf(
        Product(id = "p1", name = "Set de Globos Metalizados", sku = "ET-001", price = 5000.0, costPrice = 2800.0, variants = listOf("Variante 01", "Variante 02")),
        Product(id = "p2", name = "Guante exfoliante", sku = "ET-009", price = 1600.0, costPrice = 900.0)
    )

    @Test
    fun parsesStandardWebWhatsAppMessage() {
        val message = """
            ¡Hola! Me gustaría realizar un pedido:

            - *Set de Globos Metalizados* (Ref: ET-001) (Variante 01) x2: $ 10.000
            - *Guante exfoliante* (Único) x1: $ 1.600

            *Total estimado:* $ 11.600

            *Método de entrega:* Retiro en persona
            *Método de pago:* Transferencia
            _En breve te adjunto el comprobante de transferencia por aquí._
        """.trimIndent()

        val parsed = WhatsAppOrderParser.parse(message, catalog)
        assertEquals(2, parsed.items.size)
        assertEquals("p1", parsed.items[0].productId)
        assertEquals("Set de Globos Metalizados", parsed.items[0].productName)
        assertEquals("Variante 01", parsed.items[0].variant)
        assertEquals(2, parsed.items[0].quantity)
        assertEquals(5000.0, parsed.items[0].unitPrice, 0.01)
        assertEquals(2800.0, parsed.items[0].unitCost, 0.01)

        assertEquals("p2", parsed.items[1].productId)
        assertEquals("", parsed.items[1].variant)
        assertEquals(1, parsed.items[1].quantity)
        assertEquals(1600.0, parsed.items[1].unitPrice, 0.01)

        assertEquals("Transferencia", parsed.paymentMethod)
        assertEquals("Retiro en persona", parsed.deliveryMethod)
    }

    @Test
    fun parsesFlattenedSingleLineWhatsAppMessage() {
        val flattened = "¡Hola! Me gustaría realizar un pedido: - *Gorro de Saten Antifrizz Mely* (Ref: KSNBW W) (Dorado) x1: $ 5.500 - *Velas Bengala x6* (Ref: KDKNWWN) (Único) x1: $ 6.000 - *Guirnalda Feliz Cumpleaños* (Ref: OAKNQHW) (Variante 02) x1: $ 3.500 *Total estimado:* $ 15.000 *Método de entrega:* Retiro en persona *Método de pago:* Transferencia _En breve te adjunto el comprobante_"

        val parsed = WhatsAppOrderParser.parse(flattened, catalog)
        assertEquals(3, parsed.items.size)
        assertEquals("Gorro de Saten Antifrizz Mely", parsed.items[0].productName)
        assertEquals("Dorado", parsed.items[0].variant)
        assertEquals(5500.0, parsed.items[0].unitPrice, 0.01)

        assertEquals("Velas Bengala x6", parsed.items[1].productName)
        assertEquals("", parsed.items[1].variant)
        assertEquals(6000.0, parsed.items[1].unitPrice, 0.01)

        assertEquals("Guirnalda Feliz Cumpleaños", parsed.items[2].productName)
        assertEquals("Variante 02", parsed.items[2].variant)
        assertEquals(3500.0, parsed.items[2].unitPrice, 0.01)

        assertEquals("Transferencia", parsed.paymentMethod)
        assertEquals("Retiro en persona", parsed.deliveryMethod)
    }

    @Test
    fun calculatesDepositAndRemainingCorrectly() {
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

        val paidSale = sale.copy(status = SaleStatus.PAID)
        assertEquals(0.0, paidSale.remainingAmount, 0.01)
        assertFalse(paidSale.isDepositOnly)
    }
}
