package com.wutsi.ndopify.platform.mail.verification

import java.math.BigInteger
import java.security.MessageDigest

/**
 * How the platform compares, stores and shows an e-mail address: normalized before every comparison, hashed for every
 * store (the verification cache, the confirmed-address store), and masked for every screen. The plaintext address never
 * reaches a log.
 */
object EmailAddress {
    /** The comparable form: no surrounding whitespace, lowercase. */
    fun normalize(email: String): String = email.trim().lowercase()

    /** The SHA-256 hex of [normalize]'s result: the only form stored, so a store holds no plaintext address. */
    fun hash(email: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(normalize(email).toByteArray(Charsets.UTF_8))
        return BigInteger(1, digest).toString(16).padStart(64, '0')
    }

    /**
     * The display form of an address: at most two leading local characters, then `•••` and the domain, as in
     * `ra•••@gmail.com`. A two-character local part keeps one so the mask never reveals it whole.
     */
    fun mask(email: String): String {
        val normalized = normalize(email)
        val at = normalized.lastIndexOf('@')
        if (at < 0) {
            return "•••"
        }
        val local = normalized.substring(0, at)
        val domain = normalized.substring(at)
        val visible = local.take((local.length / 2).coerceAtMost(2))
        return "$visible•••$domain"
    }
}
