package com.wutsi.ndopify.party.server.service.kyc

import com.wutsi.ndopify.party.dto.KycStatus
import com.wutsi.ndopify.party.dto.KycVerificationType
import com.wutsi.ndopify.party.dto.PaymentMethodStatus
import com.wutsi.ndopify.party.dto.PaymentMethodType
import com.wutsi.ndopify.party.server.dao.PaymentMethodRepository
import com.wutsi.ndopify.party.server.domain.KycCaseEntity
import com.wutsi.ndopify.party.server.domain.KycVerificationEntity
import com.wutsi.ndopify.party.server.domain.PaymentMethodEntity
import com.wutsi.ndopify.party.server.service.KycCaseVerifier.Companion.LOW_SCORE_THRESHOLD
import com.wutsi.ndopify.platform.logger.KVLogger
import com.wutsi.ndopify.platform.momo.MoMoGateway
import com.wutsi.ndopify.platform.momo.MoMoGatewayProvider
import com.wutsi.ndopify.platform.momo.model.MoMoKycMatchRequest
import com.wutsi.ndopify.refdata.dto.KycErrorCode
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import java.time.Clock
import java.util.Date
import java.util.UUID

@Service
class KycCaseVerifierMoMo(
    private val paymentMethodDao: PaymentMethodRepository,
    private val clock: Clock,
    private val gatewayProvider: MoMoGatewayProvider,
    logger: KVLogger,
) : AbstractKycCaseVerifier(logger) {
    companion object {
        private val LOGGER = LoggerFactory.getLogger(KycCaseVerifierMoMo::class.java)
    }

    override fun getVerificationType(): KycVerificationType = KycVerificationType.PAYMENT_METHOD

    override fun verify(case: KycCaseEntity): List<KycVerificationEntity> {
        // Read outside any transaction: the repository opens a short read-only one, released before the MoMo calls
        val paymentMethods = getPaymentMethods(case)
        if (paymentMethods.isEmpty()) {
            return emptyList()
        }

        var i = 0
        return paymentMethods.mapNotNull { paymentMethod ->
            i++

            val suffix = i.toString()
            addToLogger(paymentMethod, suffix)
            verify(paymentMethod, case, suffix).also { verification ->
                if (verification != null) {
                    addToLogger(verification, suffix)
                }
            }
        }
    }

    private fun addToLogger(paymentMethod: PaymentMethodEntity, suffix: String? = null) {
        addToLogger("type", paymentMethod.type.name, suffix)
        addToLogger("number", paymentMethod.number, suffix)
    }

    private fun getPaymentMethods(case: KycCaseEntity): List<PaymentMethodEntity> {
        return paymentMethodDao.findByParty(case.party)
            .filter { method -> method.status == PaymentMethodStatus.PENDING_VERIFICATION }
            .filter { method -> method.type == PaymentMethodType.MOBILE_MONEY }
    }

    private fun verify(paymentMethod: PaymentMethodEntity, case: KycCaseEntity, suffix: String): KycVerificationEntity? {
        LOGGER.info(">>> KycCase#${case.id} - verifying mobile money ${paymentMethod.number}")
        val gateway = gatewayProvider.getByPhoneNumber(paymentMethod.number)
        val now = Date(clock.millis())
        val verification = KycVerificationEntity(
            id = UUID.randomUUID().toString(),
            case = case,
            type = KycVerificationType.PAYMENT_METHOD,
            paymentMethod = paymentMethod,
            createdAt = now,
            modifiedAt = now
        )
        return match(paymentMethod, verification, gateway, suffix)
    }

    /**
     * A number no gateway serves is REJECTED, with no score and no error code: never left awaiting a manual review
     * (#356). A number served by a gateway whose operator has no KYC check ([MoMoGateway.supportsKycMatch] `false`)
     * yields **no verification**: nothing is recorded and the number stays `PENDING_VERIFICATION`.
     */
    private fun match(
        paymentMethod: PaymentMethodEntity,
        verification: KycVerificationEntity,
        gateway: MoMoGateway?,
        suffix: String,
    ): KycVerificationEntity? {
        if (gateway == null) {
            return verification.copy(
                status = KycStatus.REJECTED,
                modifiedAt = Date(clock.millis())
            )
        }

        if (!gateway.supportsKycMatch()) {
            return skippedNoKycCheck(verification, paymentMethod, suffix)
        }

        val match = gateway.kycMatch(
            MoMoKycMatchRequest(
                phoneNumber = paymentMethod.number,
                holderName = paymentMethod.party.fullName(),
                countryCode = ""
            )
        )

        val score = match.holderNameScore * 100.0
        var status = KycStatus.REJECTED
        var errorCode: String? = null
        if (!match.active) {
            errorCode = KycErrorCode.INACTIVE
        } else {
            if (score < LOW_SCORE_THRESHOLD) {
                errorCode = KycErrorCode.LOW_SCORE
            } else {
                status = KycStatus.VERIFIED
            }
        }

        return verification.copy(
            score = score.toInt(),
            status = status,
            errorCode = errorCode,
            modifiedAt = Date(clock.millis())
        )
    }

    /**
     * Operator has no KYC check ([MoMoGateway.supportsKycMatch] `false`): record no verification, leave the number
     * `PENDING_VERIFICATION`, never call `kycMatch`. Logs `kyc_payment_method_skipped_<suffix>` (`true`) and an INFO
     * line. Always returns `null`.
     */
    private fun skippedNoKycCheck(
        verification: KycVerificationEntity,
        paymentMethod: PaymentMethodEntity,
        suffix: String,
    ): KycVerificationEntity? {
        addToLogger("skipped", true, suffix)
        LOGGER.info(
            ">>> KycCase#${verification.case.id} - skipping mobile money ${paymentMethod.number}: " +
                "operator has no KYC check"
        )
        return null
    }
}
