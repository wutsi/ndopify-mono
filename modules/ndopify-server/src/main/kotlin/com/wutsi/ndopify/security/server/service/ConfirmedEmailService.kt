package com.wutsi.ndopify.security.server.service

import com.wutsi.ndopify.platform.mail.verification.EmailAddress
import com.wutsi.ndopify.security.server.dao.ConfirmedEmailRepository
import org.springframework.stereotype.Service
import java.time.Clock
import java.util.Date

/**
 * The addresses this platform knows their owner confirmed: global (no tenant), hash-only and idempotent. A mandate
 * confirmation and a successful OTP sign-in both write it; a public form reads it to decide whether a confirmation
 * e-mail is needed. It never logs the address, and it never imports the mandate module.
 */
@Service
class ConfirmedEmailService(
    private val dao: ConfirmedEmailRepository,
    private val clock: Clock,
) {
    /** Records [email] as confirmed; a second call for the same normalized address changes nothing. */
    fun confirm(email: String) {
        dao.upsert(EmailAddress.hash(email), Date(clock.millis()))
    }

    /** True when [email] was confirmed by a mandate or a successful OTP sign-in, in any tenant. */
    fun isConfirmed(email: String): Boolean = dao.existsById(EmailAddress.hash(email))
}
