package com.wutsi.ndopify.sandbox.endpoint

import com.wutsi.ndopify.contract.dto.GetContractResponse
import com.wutsi.ndopify.contract.dto.SearchContractRequest
import com.wutsi.ndopify.contract.dto.SearchContractResponse
import com.wutsi.ndopify.contract.dto.SignContractRequest
import com.wutsi.ndopify.sandbox.world.SandboxMandates
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.ModelAttribute
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

/**
 * The contracts of Partner Central's mandate page and of the e-signature portal's sign page, as the server's
 * `ContractEndpoints` answers them, for the signed-in persona ([ContractAccess]). A signature that passes every check
 * answers an empty `200` and changes nothing: the contract stays to sign, and a restart brings back the same world.
 * A renewal stop (`/{id}/stop-renewal`) answers the same way: the contract keeps its auto-renewal.
 * The public signature check (`/{id}/signatures/{hash}`) is not served.
 */
@RestController
@RequestMapping("/v1/contracts")
class ContractEndpoints(
    private val access: ContractAccess,
    private val world: SandboxMandates,
) {
    @GetMapping
    fun search(@ModelAttribute request: SearchContractRequest): SearchContractResponse =
        SearchContractResponse(contracts = access.search(access.restrict(request)).map { world.summary(it) })

    @GetMapping("/{id}")
    fun get(@PathVariable id: String): GetContractResponse = GetContractResponse(access.read(id))

    @PostMapping("/{id}/sign")
    fun sign(@PathVariable id: String, @RequestBody request: SignContractRequest) {
        access.sign(id, request)
    }

    @PostMapping("/{id}/stop-renewal")
    fun stopRenewal(@PathVariable id: String) {
        access.stopRenewal(id)
    }
}
