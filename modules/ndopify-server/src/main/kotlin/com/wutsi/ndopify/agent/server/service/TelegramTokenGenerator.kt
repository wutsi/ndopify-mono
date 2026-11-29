package com.wutsi.ndopify.agent.server.service

import org.apache.commons.codec.digest.DigestUtils
import org.springframework.stereotype.Service
import java.security.SecureRandom
import java.util.Base64

/**
 * Generates the single-use Telegram connection token and hashes it.
 *
 * The token carries 256 bits of randomness as 32 bytes in base64url without padding (43 characters, which fits
 * Telegram's 64-byte start payload). Only its SHA-256 digest is stored: the clear value lives only in the e-mailed
 * deep link, never in the database, a log, a bot reply or a page.
 */
@Service
class TelegramTokenGenerator {
    companion object {
        private const val BYTES = 32
        private val TOKEN = Regex("^[A-Za-z0-9_-]{43}$")
    }

    private val random = SecureRandom()

    /** A new 43-character base64url token. */
    fun generate(): String = Base64.getUrlEncoder()
        .withoutPadding()
        .encodeToString(ByteArray(BYTES).also { random.nextBytes(it) })

    /** The token's SHA-256 digest, 64 lowercase hex characters: what [com.wutsi.ndopify.agent.server.domain.AgentTelegramEntity] stores. */
    fun hash(token: String): String = DigestUtils.sha256Hex(token)

    /** Whether a deep link's payload is a well-formed token: only such an attempt is counted. */
    fun isToken(value: String): Boolean = TOKEN.matches(value)
}
