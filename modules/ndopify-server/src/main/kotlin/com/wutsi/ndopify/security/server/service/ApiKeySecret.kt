package com.wutsi.ndopify.security.server.service

import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/**
 * The key string and its hash. A key is `ndk_<tenantId>.<secret>`: the tenant id is not secret, and the secret is 256
 * random bits in unpadded base64url (43 characters).
 *
 * A fast SHA-256 is right here because the secret is random, not a password: there is no guessing surface to slow
 * down. Only the hash is stored; [format] is the only way to build the plaintext, and it is returned once, by the
 * mint. Never log, print or put the value in an error.
 */
object ApiKeySecret {
    const val PREFIX = "ndk_"
    private const val SECRET_BYTES = 32
    private val SECRET_PATTERN = Regex("[A-Za-z0-9_-]{43}")
    private val random = SecureRandom()

    data class Parsed(val tenantId: Long, val secret: String)

    fun generate(): String = Base64.getUrlEncoder().withoutPadding()
        .encodeToString(ByteArray(SECRET_BYTES).also { random.nextBytes(it) })

    fun hash(secret: String): String = MessageDigest.getInstance("SHA-256")
        .digest(secret.toByteArray(StandardCharsets.UTF_8))
        .joinToString("") { "%02x".format(it) }

    fun format(tenantId: Long, secret: String): String = "$PREFIX$tenantId.$secret"

    fun parse(value: String): Parsed? {
        if (!value.startsWith(PREFIX)) return null
        val body = value.removePrefix(PREFIX)
        val dot = body.indexOf('.')
        if (dot <= 0 || body.indexOf('.', dot + 1) >= 0) return null
        val tenantId = body.substring(0, dot).toLongOrNull()?.takeIf { it > 0 } ?: return null
        val secret = body.substring(dot + 1)
        if (!SECRET_PATTERN.matches(secret)) return null
        return Parsed(tenantId, secret)
    }
}
