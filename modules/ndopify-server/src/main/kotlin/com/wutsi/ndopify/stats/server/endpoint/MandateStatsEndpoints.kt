package com.wutsi.ndopify.stats.server.endpoint

import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.Parameter
import com.wutsi.ndopify.error.dto.ParameterType
import com.wutsi.ndopify.error.server.exception.BadRequestException
import com.wutsi.ndopify.error.server.exception.NotFoundException
import com.wutsi.ndopify.mandate.dto.SearchMandateStatsRequest
import com.wutsi.ndopify.mandate.dto.SearchMandateStatsResponse
import com.wutsi.ndopify.mandate.server.service.MandateAccessService
import com.wutsi.ndopify.mandate.server.service.MandateService
import com.wutsi.ndopify.stats.server.service.MandateStatsService
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.ModelAttribute
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

/**
 * The mandate activity read model ([MandateStatsService]), downstream of the mandate domain because it counts
 * matches, visits and offers. Only the mandate's agent or an admin may read it ([MandateAccessService]). Errors, in
 * order: 400 [ErrorCode.HTTP_MISSING_PARAMETER] without an id, 404 [ErrorCode.MANDATE_NOT_FOUND] for an unknown or
 * another tenant's mandate, 403 [ErrorCode.MANDATE_ACCESS_DENIED] otherwise.
 */
@RestController
@RequestMapping("/v1/mandates")
class MandateStatsEndpoints(
    private val service: MandateService,
    private val access: MandateAccessService,
    private val statsService: MandateStatsService,
) {
    @GetMapping("/stats")
    fun stats(@ModelAttribute request: SearchMandateStatsRequest): SearchMandateStatsResponse {
        if (request.mandateIds.isEmpty()) {
            throw BadRequestException(
                error = Error(
                    code = ErrorCode.HTTP_MISSING_PARAMETER,
                    parameter = Parameter(name = "mandate-id", type = ParameterType.PARAMETER_TYPE_QUERY),
                )
            )
        }
        val ids = request.mandateIds.distinct()
        val mandates = service.findAllByIds(ids)
        if (mandates.size != ids.size) {
            throw NotFoundException(error = Error(code = ErrorCode.MANDATE_NOT_FOUND))
        }
        mandates.forEach { access.ensureCanRead(it) }
        return SearchMandateStatsResponse(stats = statsService.search(ids))
    }
}
