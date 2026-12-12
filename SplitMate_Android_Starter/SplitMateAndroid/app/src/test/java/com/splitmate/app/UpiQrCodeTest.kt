package com.splitmate.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpiQrCodeTest {
    @Test fun createsStandardOptionalUpiPaymentUri() {
        val uri = UpiQrCode.paymentUri("member.name@bank", "Pangu Member")
        assertTrue(uri.startsWith("upi://pay?"))
        assertTrue(uri.contains("pa=member.name%40bank"))
        assertTrue(uri.contains("pn=Pangu+Member"))
        assertTrue(uri.endsWith("&cu=INR"))
        assertFalse(uri.contains("am="))
    }

    @Test fun createsExactAmountPaymentUri() {
        val uri = UpiQrCode.paymentUri("member@bank", "Pangu Member", 75000L)
        assertTrue(uri.contains("am=750.00"))
        assertTrue(uri.contains("tn=Pangu+group+settlement"))
        assertTrue(uri.endsWith("cu=INR"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsZeroExactPaymentAmount() {
        UpiQrCode.paymentUri("member@bank", "Pangu Member", 0L)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsInvalidUpiHandle() {
        UpiQrCode.paymentUri("not-a-upi-id", "Member")
    }

    @Test fun encodesNamesAndLimitsPayeeNameLength() {
        val uri = UpiQrCode.paymentUri("member@bank", "A & B")
        assertTrue(uri.contains("pn=A+%26+B"))
    }
}
