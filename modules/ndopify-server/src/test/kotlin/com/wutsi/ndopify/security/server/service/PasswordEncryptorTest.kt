package com.wutsi.ndopify.security.server.service

import org.apache.commons.codec.digest.DigestUtils
import org.junit.jupiter.api.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class PasswordEncryptorTest {
    private val encryptor = PasswordEncryptor()

    @Test
    fun `new hash is bcrypt`() {
        assertTrue(encryptor.encrypt("secret", null).startsWith("\$2"))
    }

    @Test
    fun `new hash differs every time`() {
        assertNotEquals(
            encryptor.encrypt("secret", null),
            encryptor.encrypt("secret", null),
        )
    }

    @Test
    fun `new hash verifies`() {
        val hashed = encryptor.encrypt("secret", null)

        assertTrue(encryptor.matches("secret", hashed, null))
        assertTrue(encryptor.matches("secret", hashed, "any-salt")) // the salt is the hash's own
    }

    @Test
    fun `new hash rejects another clear`() {
        val hashed = encryptor.encrypt("secret", null)

        assertFalse(encryptor.matches("wrong", hashed, null))
    }

    @Test
    fun `legacy hash verifies once`() {
        assertTrue(encryptor.matches("secret", DigestUtils.md5Hex("secret-legacy"), "legacy"))
    }

    @Test
    fun `legacy hash needs its salt`() {
        assertFalse(encryptor.matches("secret", DigestUtils.md5Hex("secret-legacy"), "wrong-salt"))
    }

    @Test
    fun `legacy hash without a salt`() {
        assertTrue(encryptor.matches("secret", DigestUtils.md5Hex("secret"), null))
    }

    @Test
    fun `isLegacy tells the legacy hash from a bcrypt one`() {
        assertTrue(encryptor.isLegacy(DigestUtils.md5Hex("secret-legacy")))
        assertFalse(encryptor.isLegacy(encryptor.encrypt("secret", null)))
    }
}
