package com.example

import com.example.data.model.NairaFormatter
import com.example.data.model.NetworkProvider
import com.example.data.model.NigerianValidators
import com.example.data.model.TransactionStatus
import com.example.data.model.VtuTransaction
import com.example.util.ReceiptExporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IbDataUnitTest {

    @Test
    fun `nigerian network prefix detection identifies MTN Airtel Glo and 9mobile`() {
        assertEquals(NetworkProvider.MTN, NetworkProvider.detectFromPhone("08031234567"))
        assertEquals(NetworkProvider.MTN, NetworkProvider.detectFromPhone("+2348061234567"))
        assertEquals(NetworkProvider.AIRTEL, NetworkProvider.detectFromPhone("08021234567"))
        assertEquals(NetworkProvider.GLO, NetworkProvider.detectFromPhone("08051234567"))
        assertEquals(NetworkProvider.NINE_MOBILE, NetworkProvider.detectFromPhone("08091234567"))
    }

    @Test
    fun `validators enforce nigerian phone meter smartcard and unique references`() {
        assertTrue(NigerianValidators.isValidNigerianPhone("+2348031234567"))
        assertTrue(NigerianValidators.isValidNigerianPhone("08031234567"))
        assertFalse(NigerianValidators.isValidNigerianPhone("12345"))
        assertTrue(NigerianValidators.isValidMeterNumber("45091234567"))
        assertFalse(NigerianValidators.isValidMeterNumber("123"))
        assertTrue(NigerianValidators.isValidSmartcard("7029123456"))
        val ref1 = NigerianValidators.generateIdempotencyReference("DATA")
        val ref2 = NigerianValidators.generateIdempotencyReference("DATA")
        assertTrue(ref1.startsWith("IBD_DATA_"))
        assertTrue(ref1 != ref2)
    }

    @Test
    fun `naira formatter and receipt exporter format currency receipts and csv reports accurately`() {
        assertEquals("₦1,500", NairaFormatter.formatKobo(150000L))
        assertEquals("₦1,500.50", NairaFormatter.formatKoboWithDecimals(150050L))
        val tx = VtuTransaction(
            userId = "u1",
            customerName = "Amina Ibrahim",
            customerEmail = "amina@example.com",
            reference = "IBD_DATA_123456",
            serviceType = "DATA",
            provider = "MTN",
            planOrPackageName = "MTN 2GB SME",
            recipientTarget = "08031234567",
            amountKobo = 56000L,
            paymentMethod = "WALLET",
            status = TransactionStatus.PENDING.name
        )
        val receipt = ReceiptExporter.buildTransactionReceiptText(tx)
        assertTrue(receipt.contains("IB DATA RECEIPT"))
        assertTrue(receipt.contains("IBD_DATA_123456"))
        assertTrue(receipt.contains("₦560.00"))

        val csv = ReceiptExporter.buildCsvFinancialReport(listOf(tx))
        assertTrue(csv.contains("Reference,Date,Customer"))
        assertTrue(csv.contains("IBD_DATA_123456"))
        assertTrue(csv.contains("560.00"))
    }
}
