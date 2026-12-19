package com.wutsi.ndopify.demo.endpoint

import com.wutsi.ndopify.contract.dto.GetContractResponse
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

/** A mandate's contract, read by Partner Central's mandate page: for one of its parties only ([MandateAccess]). */
@RestController
@RequestMapping("/v1/contracts")
class ContractEndpoints(private val access: MandateAccess) {
    @GetMapping("/{id}")
    fun get(@PathVariable id: String): GetContractResponse = GetContractResponse(access.readContract(id))
}
