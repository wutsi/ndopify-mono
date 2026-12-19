package com.wutsi.ndopify.demo.endpoint

import com.wutsi.ndopify.customer.dto.GetCustomerResponse
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

/**
 * A mandate's customer, read by Partner Central's mandate page: for the agent of one of its mandates only
 * ([MandateAccess]). The agent a mandate is only offered to may not read its customer, as on the server. The
 * customer search stays in [HomeSearchEndpoints], empty.
 */
@RestController
@RequestMapping("/v1/customers")
class CustomerEndpoints(private val access: MandateAccess) {
    @GetMapping("/{id}")
    fun get(@PathVariable id: Long): GetCustomerResponse = GetCustomerResponse(access.readCustomer(id))
}
