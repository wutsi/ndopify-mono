package com.wutsi.ndopify.platform.mail.verification

import java.math.BigInteger
import java.security.MessageDigest
import kotlin.test.Test
import kotlin.test.assertEquals

class EmailAddressTest {
    @Test
    fun `normalize trims and lowercases the address`() {
        assertEquals("ray.sponsible@gmail.com", EmailAddress.normalize("  Ray.Sponsible@GMAIL.com "))
    }

    @Test
    fun `hash is the SHA-256 hex of the normalized address`() {
        assertEquals(
            "4f724245739354fd360c06e7a36db3cf79304cfb7ac6cf379e428e3c3b6f092a",
            EmailAddress.hash("ray.sponsible@gmail.com"),
        )
        assertEquals(EmailAddress.hash("ray.sponsible@gmail.com"), EmailAddress.hash("  Ray.Sponsible@GMAIL.com "))
    }

    @Test
    fun `mask keeps at most two leading characters and the domain`() {
        assertEquals("ra•••@gmail.com", EmailAddress.mask("ray.sponsible@gmail.com"))
        assertEquals("a•••@x.cm", EmailAddress.mask("ab@x.cm"))
        assertEquals("ra•••@gmail.com", EmailAddress.mask("  Ray.Sponsible@GMAIL.com "))
    }
}
