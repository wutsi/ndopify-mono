package com.wutsi.ndopify.sandbox.endpoint

import com.wutsi.ndopify.customer.dto.Customer
import com.wutsi.ndopify.customer.dto.CustomerSummary
import com.wutsi.ndopify.customer.dto.GetCustomerResponse
import com.wutsi.ndopify.customer.dto.SearchCustomerRequest
import com.wutsi.ndopify.customer.dto.SearchCustomerResponse
import com.wutsi.ndopify.sandbox.world.SandboxMandates
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.ModelAttribute
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

/**
 * The customers of Partner Central's home (the *Mes mandats* cards' titles) and mandate page: for the agent of one of
 * their mandates only ([MandateAccess]). The agent a mandate is only offered to may not read its customer, as on the
 * server.
 *
 * The search does what the server's `CustomerAccessService.restrict` does for an agent: it starts from the customers
 * of the persona's own mandates (any status), keeps the `id`s asked among them (all of them when none is asked), then
 * applies `offset` and `limit`. A persona with none, or asking only for others' customers, gets an empty list, never
 * a `403`.
 */
@RestController
@RequestMapping("/v1/customers")
class CustomerEndpoints(
    private val access: MandateAccess,
    private val world: SandboxMandates,
) {
    @GetMapping
    fun search(@ModelAttribute request: SearchCustomerRequest): SearchCustomerResponse {
        val allowed = world.mandates.filter { access.isAgent(it) }.map { it.customerId }.toSet()
        val customers = world.customers
            .filter { it.id in allowed }
            .filter { request.ids.isEmpty() || it.id in request.ids }
            .drop(request.offset)
            .take(request.limit)
        return SearchCustomerResponse(customers = customers.map { summary(it) })
    }

    @GetMapping("/{id}")
    fun get(@PathVariable id: Long): GetCustomerResponse = GetCustomerResponse(access.readCustomer(id))

    private fun summary(customer: Customer) = CustomerSummary(
        id = customer.id,
        party = customer.party,
        whatsappNumber = customer.whatsappNumber,
        createdAt = customer.createdAt,
        modifiedAt = customer.modifiedAt,
    )
}
