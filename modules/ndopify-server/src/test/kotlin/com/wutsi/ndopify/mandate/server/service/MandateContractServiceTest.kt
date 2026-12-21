package com.wutsi.ndopify.mandate.server.service

import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.contract.dto.ContractStatus
import com.wutsi.ndopify.contract.server.domain.ContractEntity
import com.wutsi.ndopify.contract.server.service.ContractService
import com.wutsi.ndopify.mandate.server.dao.MandateRepository
import com.wutsi.ndopify.refdata.server.service.TenantService
import kotlin.test.Test
import kotlin.test.assertEquals

/** The contract seams `MandateService` keeps its lock order through: locking and cancelling a mandate's contract. */
class MandateContractServiceTest {
    private val dao = mock<MandateRepository>()
    private val contractService = mock<ContractService>()
    private val service = MandateContractService(
        dao = dao,
        contractService = contractService,
        contractGenerator = mock(),
        customerService = mock(),
        agentService = mock(),
        storageProvider = mock(),
        access = mock(),
        tx = mock(),
        clock = mock(),
        tenantService = mock<TenantService>(),
        contractDurationMonths = 6,
        saleCommissionRate = 5.0,
        rentalCommissionRate = 8.33,
    )

    @Test
    fun `lock - locks the contract the caller read from the mandate`() {
        service.lock("c-1")

        verify(contractService).findByIdForUpdate("c-1")
    }

    @Test
    fun `cancel - cancels the contract`() {
        val contract = ContractEntity(id = "c-1", status = ContractStatus.PENDING_SIGNATURE)
        doReturn(contract).whenever(contractService).cancel("c-1")

        assertEquals(contract, service.cancel("c-1"))

        verify(contractService).cancel("c-1")
    }
}
