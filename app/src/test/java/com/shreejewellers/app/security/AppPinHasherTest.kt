package com.shreejewellers.app.security

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppPinHasherTest {
    @Test
    fun pinCredentialVerifiesOnlyTheOriginalPin() {
        val credential = AppPinHasher.create("123456".toCharArray())

        assertTrue(AppPinHasher.verify("123456".toCharArray(), credential.salt, credential.hash))
        assertFalse(AppPinHasher.verify("123457".toCharArray(), credential.salt, credential.hash))
        assertFalse(AppPinHasher.verify("12345".toCharArray(), credential.salt, credential.hash))
    }

    @Test
    fun samePinUsesDifferentRandomSalts() {
        val first = AppPinHasher.create("123456".toCharArray())
        val second = AppPinHasher.create("123456".toCharArray())

        assertNotEquals(first.salt.toList(), second.salt.toList())
        assertNotEquals(first.hash.toList(), second.hash.toList())
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNonSixDigitPin() {
        AppPinHasher.create("12ab56".toCharArray())
    }
}
