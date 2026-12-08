package com.example.attendance.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PasswordHasherTest {

    @Test
    fun correctPasswordVerifies() {
        val salt = PasswordHasher.newSalt()
        val hash = PasswordHasher.hash("secret123", salt)
        assertTrue(PasswordHasher.verify("secret123", salt, hash))
    }

    @Test
    fun wrongPasswordFails() {
        val salt = PasswordHasher.newSalt()
        val hash = PasswordHasher.hash("secret123", salt)
        assertFalse(PasswordHasher.verify("secret124", salt, hash))
    }

    @Test
    fun sameInputWithDifferentSaltProducesDifferentHash() {
        val a = PasswordHasher.hash("secret123", PasswordHasher.newSalt())
        val b = PasswordHasher.hash("secret123", PasswordHasher.newSalt())
        assertNotEquals(a, b)
    }

    @Test
    fun hashingIsDeterministicForSameSalt() {
        val salt = "00112233445566778899aabbccddeeff"
        assertEquals(PasswordHasher.hash("pw", salt), PasswordHasher.hash("pw", salt))
    }

    @Test
    fun hexRoundTrip() {
        val bytes = byteArrayOf(0, 1, 127, -128, -1)
        assertEquals(bytes.toList(), PasswordHasher.fromHex(PasswordHasher.toHex(bytes)).toList())
    }
}
