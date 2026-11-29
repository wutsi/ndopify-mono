package com.wutsi.ndopify.security.server.service

import org.apache.commons.codec.digest.DigestUtils
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.stereotype.Service

/**
 * Hashes the secrets of the `security` domain: the passwords, and the one-time codes of `POST /v1/otp`.
 *
 * A new hash is BCrypt, which embeds its own salt, so [encrypt] ignores the `salt` parameter. [matches] still accepts
 * the salted MD5 value written before #359, so that an existing row verifies once: only a `PASSWORD` sign-in
 * re-hashes it (`PasswordAuthenticator`), and a one-time code is replaced by the next request.
 */
@Service
class PasswordEncryptor {
    companion object {
        private const val STRENGTH = 10
    }

    private val encoder = BCryptPasswordEncoder(STRENGTH)

    fun encrypt(clear: String, salt: String?): String {
        return checkNotNull(encoder.encode(clear)) { "BCrypt returned no hash" }
    }

    fun matches(clear: String, hashed: String, salt: String?): Boolean {
        return if (isLegacy(hashed)) {
            hashed == legacyHash(clear, salt)
        } else {
            encoder.matches(clear, hashed)
        }
    }

    /** Whether this stored value predates #359: a BCrypt hash starts with `$2`, an MD5 one never does. */
    fun isLegacy(hashed: String): Boolean {
        return !hashed.startsWith("\$2")
    }

    private fun legacyHash(clear: String, salt: String?): String {
        return salt?.let { DigestUtils.md5Hex("$clear-$it") } ?: DigestUtils.md5Hex(clear)
    }
}
