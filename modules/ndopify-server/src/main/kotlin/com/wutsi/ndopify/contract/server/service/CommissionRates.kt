package com.wutsi.ndopify.contract.server.service

import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.Parameter
import com.wutsi.ndopify.error.dto.ParameterType
import com.wutsi.ndopify.error.server.exception.BadRequestException
import java.math.BigDecimal

/**
 * The success commission every mandate contract states: 1..20 % of the contract's base with two decimals at most, as
 * stored in T_CONTRACT (DECIMAL(5,2)). The mandate service hands over the type default when a request omits it; a
 * LEASE_AGREEMENT has none.
 */
object CommissionRates {
    val MIN: BigDecimal = BigDecimal("1")
    val MAX: BigDecimal = BigDecimal("20")
    const val MAX_SCALE = 2

    /** The rate as stored, or null; 400 HTTP_INVALID_PARAMETER on `commissionRate` when out of range or too precise. */
    fun of(rate: Double?): BigDecimal? = rate?.let { value ->
        val decimal = BigDecimal.valueOf(value)
        if (decimal < MIN || decimal > MAX || decimal.scale() > MAX_SCALE) throw invalid(value)
        decimal
    }

    private fun invalid(value: Double) = BadRequestException(
        Error(
            code = ErrorCode.HTTP_INVALID_PARAMETER,
            parameter = Parameter(name = "commissionRate", type = ParameterType.PARAMETER_TYPE_PAYLOAD),
        ),
    )
}
