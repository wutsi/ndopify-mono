package com.wutsi.ndopify.mandate.server.service

import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.Parameter
import com.wutsi.ndopify.error.dto.ParameterType
import com.wutsi.ndopify.error.server.exception.BadRequestException
import com.wutsi.ndopify.refdata.dto.Money

/**
 * The mandate's per-visit fee validation, shared by its visit-fee action and its approval request (#835): an amount
 * >= 0 (0 = no fee) in the tenant's currency. A blank currency means the tenant's, no other is accepted. Throws
 * [BadRequestException] `HTTP_INVALID_PARAMETER` on `visitFee.amount` or `visitFee.currency`; returns the fee in the
 * tenant's currency.
 */
object VisitFees {
    fun normalize(fee: Money, tenantCurrency: String): Money {
        if (fee.amount < 0) throw invalid("visitFee.amount", fee.amount.toString())
        if (fee.currency.isNotBlank() && fee.currency != tenantCurrency) {
            throw invalid("visitFee.currency", fee.currency)
        }
        return Money(fee.amount, tenantCurrency)
    }

    private fun invalid(name: String, value: String) = BadRequestException(
        Error(
            code = ErrorCode.HTTP_INVALID_PARAMETER,
            parameter = Parameter(name = name, type = ParameterType.PARAMETER_TYPE_PAYLOAD, value = value),
        ),
    )
}
