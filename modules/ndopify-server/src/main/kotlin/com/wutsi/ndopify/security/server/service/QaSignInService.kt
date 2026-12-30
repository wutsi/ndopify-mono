package com.wutsi.ndopify.security.server.service

import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.Parameter
import com.wutsi.ndopify.error.dto.ParameterType
import com.wutsi.ndopify.error.server.exception.BadRequestException
import com.wutsi.ndopify.error.server.exception.ConflictException
import com.wutsi.ndopify.error.server.exception.UnauthorizedException
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import com.wutsi.ndopify.refdata.server.service.ApplicationService
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.stereotype.Service
import java.security.MessageDigest
import java.time.Duration

/**
 * The TEST-only QA persona sign-in (`POST /v1/qa/sign-in`): maps one of the fixed persona keys to its
 * `<persona>@<email-domain>` account and issues a token for the persona's application in the current tenant — a
 * Partner Central token for its Agent (`busy-agent`, `new-agent`, `rejected-agent`, `second-agent`) or an E-signature
 * token for its Customer (`contract-party`, `buyer`). No e-mail is sent, no code is stored, and nothing is written.
 *
 * Checks run in this order: the shared secret (401 [ErrorCode.AUTH_UNAUTHORIZED] when missing or wrong), the fixed
 * persona (400 [ErrorCode.HTTP_INVALID_PARAMETER], never echoing the submitted value), then the account, its
 * membership of the current tenant and its access to the persona's application (409 [ErrorCode.AUTH_ACCESS_DENIED]).
 * Every outcome logs through [QaSignInLog] before returning or throwing.
 *
 * The token is an application token — the persona's only application — with the persona's roles on that application
 * only (never an admin-console role), [SESSION_TTL] long and non-renewable, so `POST /v1/auth/refresh` refuses it and
 * the session cannot outlive its hour.
 */
@Service
@ConditionalOnProperty(name = ["ndopify.qa.sign-in.enabled"], havingValue = "true")
@EnableConfigurationProperties(QaSignInProperties::class)
class QaSignInService(
    private val properties: QaSignInProperties,
    private val userService: UserService,
    private val membershipService: MembershipService,
    private val applicationService: ApplicationService,
    private val userApplicationService: UserApplicationService,
    private val tokenService: AccessTokenService,
    private val log: QaSignInLog,
) {
    companion object {
        /** The fixed QA persona keys, each mapped to its only application. */
        val PERSONAS: Map<String, String> = mapOf(
            "busy-agent" to ApplicationCode.PARTNER_CENTRAL,
            "new-agent" to ApplicationCode.PARTNER_CENTRAL,
            "rejected-agent" to ApplicationCode.PARTNER_CENTRAL,
            "second-agent" to ApplicationCode.PARTNER_CENTRAL,
            "contract-party" to ApplicationCode.E_SIGNATURE,
            "buyer" to ApplicationCode.E_SIGNATURE,
        )

        /** The session's life: one hour, never renewed. */
        val SESSION_TTL: Duration = Duration.ofHours(1)
    }

    fun signIn(secret: String?, persona: String): String {
        val fixedPersona = persona.takeIf { it in PERSONAS }
        if (secret == null || !constantTimeEquals(secret, properties.secret)) {
            log.denied(QaSignInLog.REASON_INVALID_SECRET, fixedPersona)
            throw UnauthorizedException(Error(code = ErrorCode.AUTH_UNAUTHORIZED))
        }

        val applicationCode = PERSONAS[persona] ?: denyInvalidPersona()
        val user = userService.findByEmailOrNull("$persona@${properties.emailDomain}")
            ?: denyAccessDenied(persona, null)
        val membership = membershipService.findByUserOrNull(user)
            ?: denyAccessDenied(persona, user.id)
        val application = applicationService.findByCodeOrNull(applicationCode)
            ?: denyAccessDenied(persona, user.id)
        val userApplication = userApplicationService.findByMembershipAndApplicationOrNull(membership, application)
            ?: denyAccessDenied(persona, user.id)

        val token = tokenService.create(
            application = applicationCode,
            userId = user.id ?: -1,
            roles = userApplication.roles.map { it.code }.toTypedArray(),
            tenantId = membership.tenantId,
            partyId = membership.party?.id,
            ttlSeconds = SESSION_TTL.seconds.toInt(),
            nonRenewable = true,
        )
        log.success(persona, user.id ?: -1)
        return token
    }

    private fun constantTimeEquals(value: String, expected: String): Boolean =
        MessageDigest.isEqual(value.toByteArray(Charsets.UTF_8), expected.toByteArray(Charsets.UTF_8))

    private fun denyInvalidPersona(): Nothing {
        log.denied(QaSignInLog.REASON_UNKNOWN_PERSONA)
        throw BadRequestException(
            Error(
                code = ErrorCode.HTTP_INVALID_PARAMETER,
                parameter = Parameter(name = "persona", type = ParameterType.PARAMETER_TYPE_PAYLOAD),
            ),
        )
    }

    private fun denyAccessDenied(persona: String, userId: Long?): Nothing {
        log.denied(QaSignInLog.REASON_ACCESS_DENIED, persona, userId)
        throw ConflictException(Error(code = ErrorCode.AUTH_ACCESS_DENIED))
    }
}
