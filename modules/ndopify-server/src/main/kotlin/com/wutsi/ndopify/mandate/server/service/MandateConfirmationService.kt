package com.wutsi.ndopify.mandate.server.service

import com.wutsi.ndopify.customer.server.service.CustomerService
import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.server.exception.ConflictException
import com.wutsi.ndopify.error.server.exception.NotFoundException
import com.wutsi.ndopify.mandate.dto.MandateCancellationCode
import com.wutsi.ndopify.mandate.dto.MandateConfirmation
import com.wutsi.ndopify.mandate.dto.MandateConfirmationState
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.server.dao.MandateRepository
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.mandate.server.event.MandateCreatedEvent
import com.wutsi.ndopify.platform.mail.verification.EmailAddress
import com.wutsi.ndopify.platform.tenant.TenantContext
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.server.service.LocationService
import com.wutsi.ndopify.security.server.service.ConfirmedEmailService
import jakarta.transaction.Transactional
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.ApplicationEventPublisher
import org.springframework.stereotype.Service
import java.math.BigInteger
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Clock
import java.util.Base64
import java.util.Date

/** The raw token and its SHA-256 hex, as [MandateConfirmationService.newToken] produces them. */
data class ConfirmationToken(val raw: String, val hash: String)

/**
 * The one-time link a public form's mandate waits for, and its transition to dispatch.
 *
 * The token is a credential: it is opaque (32 random bytes, URL-safe), stored only as its SHA-256 hex, never logged and
 * never returned by [lookup]. A link is single-use. The error codes are checked in this order: 404
 * [ErrorCode.MANDATE_CONFIRMATION_NOT_FOUND] (no mandate of this tenant has that token, or it is blank), 409
 * [ErrorCode.MANDATE_ALREADY_CONFIRMED] (the link was already used), 409 [ErrorCode.MANDATE_CONFIRMATION_EXPIRED]
 * (the window passed, or the mandate left PENDING_CONFIRMATION another way).
 *
 * Both confirmation paths take the mandate's row lock and re-check its state under it, so two concurrent confirmations
 * dispatch at most once (API-6, OPS-7).
 */
@Service
class MandateConfirmationService(
    private val dao: MandateRepository,
    private val confirmedEmailService: ConfirmedEmailService,
    private val customerService: CustomerService,
    private val locationService: LocationService,
    private val clock: Clock,
    private val eventPublisher: ApplicationEventPublisher,

    // The confirmation window the pages and e-mail receive, so no copy hard-codes 72
    @param:Value("\${ndopify.mandate.confirmation.ttl-hours}") private val ttlHoursValue: Long,
) {
    companion object {
        private const val HOUR_MILLIS = 3_600_000L
        private const val TOKEN_BYTES = 32
        private val RANDOM = SecureRandom()
    }

    /** The configured window, in hours (72 by default): the server sends it to the pages and the e-mail. */
    val ttlHours: Int get() = ttlHoursValue.toInt()

    /** A fresh opaque token and the SHA-256 hex the mandate stores. Two calls never return the same token. */
    fun newToken(): ConfirmationToken {
        val bytes = ByteArray(TOKEN_BYTES)
        RANDOM.nextBytes(bytes)
        val raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
        return ConfirmationToken(raw = raw, hash = sha256(raw))
    }

    /** The token's deadline: [now] plus the configured window. */
    fun expiresAt(now: Date): Date = Date(now.time + ttlHours * HOUR_MILLIS)

    /**
     * What the link resolves to, without consuming it: READY for an open request, ALREADY_CONFIRMED once used, EXPIRED
     * past its window (or after the mandate left PENDING_CONFIRMATION). 404 [ErrorCode.MANDATE_CONFIRMATION_NOT_FOUND]
     * for a blank or unknown token. The returned address is masked; the raw token and the plaintext address never are.
     */
    @Transactional
    fun lookup(token: String): MandateConfirmation {
        if (token.isBlank()) throw notFound()
        val mandate = dao.findByConfirmationTokenHash(sha256(token)) ?: throw notFound()
        val now = Date(clock.millis())
        val state = when {
            mandate.confirmationConfirmedAt != null -> MandateConfirmationState.ALREADY_CONFIRMED
            mandate.status != MandateStatus.PENDING_CONFIRMATION -> MandateConfirmationState.EXPIRED
            mandate.confirmationExpiresAt?.after(now) != true -> MandateConfirmationState.EXPIRED
            else -> MandateConfirmationState.READY
        }
        val customer = customerService.findById(mandate.customerId)
        return MandateConfirmation(
            mandateId = mandate.id ?: -1,
            state = state,
            mandateType = mandate.mandateType,
            listingType = mandate.listingType,
            cityName = locationService.findByIdOrNull(mandate.cityId)?.name,
            neighborhoodName = mandate.neighborhoodIds.firstOrNull()?.let { locationService.findByIdOrNull(it)?.name },
            price = Money(mandate.price, mandate.currencyCode, mandate.pricePeriodicityType),
            maskedEmail = EmailAddress.mask(customer.party.email),
            ttlHours = ttlHours,
        )
    }

    /**
     * Confirms the address behind [token]: the mandate becomes PENDING_ASSIGNMENT, the address is written to the shared
     * confirmed-address store, and a [MandateCreatedEvent] offers the mandate to an agent. The errors are those of
     * [lookup]'s order, checked under the row lock.
     */
    @Transactional
    fun confirm(token: String): MandateEntity {
        if (token.isBlank()) throw notFound()
        val mandate = dao.findByConfirmationTokenHashForUpdate(sha256(token)) ?: throw notFound()
        return confirmLocked(mandate, throwWhenNotPending = true)
    }

    /**
     * The same transition for a loaded PENDING_CONFIRMATION mandate (the existing-search branch of
     * [MandateService.create]): it re-loads the row under the same pessimistic lock before its state re-check, so a
     * link confirmation cannot race it into two dispatches. A mandate in any other status is returned untouched.
     */
    @Transactional
    fun confirm(mandate: MandateEntity): MandateEntity {
        val id = mandate.id ?: return mandate
        val locked = dao.findByIdForUpdate(id) ?: return mandate
        return confirmLocked(locked, throwWhenNotPending = false)
    }

    /** The ids of PENDING_CONFIRMATION mandates whose window passed, oldest rows included; the expiry job's input. */
    fun expired(): List<Long> =
        dao.findByStatusAndConfirmationExpiresAtBefore(MandateStatus.PENDING_CONFIRMATION, Date(clock.millis()))
            .mapNotNull { it.id }

    /**
     * Cancels an unconfirmed mandate past its window; any other status is left untouched. Runs in its own transaction
     * so one item's failure skips that item, never the job's run.
     */
    @Transactional
    fun expire(id: Long) {
        val mandate = dao.findByIdForUpdate(id) ?: return
        if (mandate.status != MandateStatus.PENDING_CONFIRMATION) return
        val now = Date(clock.millis())
        dao.save(
            mandate.copy(
                status = MandateStatus.CANCELLED,
                cancellationCode = MandateCancellationCode.EXPIRED,
                closedAt = now,
                modifiedAt = now,
            )
        )
    }

    private fun confirmLocked(mandate: MandateEntity, throwWhenNotPending: Boolean): MandateEntity {
        val now = Date(clock.millis())
        if (mandate.confirmationConfirmedAt != null) {
            if (!throwWhenNotPending) return mandate
            throw ConflictException(Error(ErrorCode.MANDATE_ALREADY_CONFIRMED))
        }
        val expired = mandate.status != MandateStatus.PENDING_CONFIRMATION ||
            mandate.confirmationExpiresAt?.after(now) != true
        if (expired) {
            if (!throwWhenNotPending) return mandate
            throw ConflictException(Error(ErrorCode.MANDATE_CONFIRMATION_EXPIRED))
        }

        val customer = customerService.findById(mandate.customerId)
        val confirmed = dao.save(
            mandate.copy(
                status = MandateStatus.PENDING_ASSIGNMENT,
                confirmationConfirmedAt = now,
                modifiedAt = now,
            )
        )
        confirmedEmailService.confirm(customer.party.email)
        eventPublisher.publishEvent(
            MandateCreatedEvent(
                mandateId = confirmed.id!!,
                tenantId = confirmed.tenantId ?: TenantContext.get()!!,
            )
        )
        return confirmed
    }

    private fun notFound() = NotFoundException(Error(ErrorCode.MANDATE_CONFIRMATION_NOT_FOUND))

    // A token hash and an address hash are different values: this one is local, never EmailAddress.hash
    private fun sha256(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return BigInteger(1, digest).toString(16).padStart(64, '0')
    }
}
