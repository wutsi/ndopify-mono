package com.wutsi.ndopify.contract.server.domain

import com.wutsi.ndopify.contract.dto.ContractStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class ContractEntityTest {
    @Test
    fun `equals and hashCode use the id only`() {
        val contract = ContractEntity(id = "c-1", number = "MNDT-2024-000001")
        assertEquals(contract, contract.copy(number = "MNDT-2024-000002"))
        assertEquals(contract.hashCode(), contract.copy(number = "MNDT-2024-000002").hashCode())
        assertNotEquals(contract, contract.copy(id = "c-2"))

        val party = ContractPartyEntity(id = "cp-1", legalName = "Ray Sponsible")
        assertEquals(party, party.copy(legalName = "John Smith"))
        assertEquals(party.hashCode(), party.copy(legalName = "John Smith").hashCode())
        assertNotEquals(party, party.copy(id = "cp-2"))
        assertNotEquals<Any>(party, contract)
    }

    @Test
    fun `copy keeps the id and the fields it did not change`() {
        val contract = ContractEntity(id = "c-1", number = "MNDT-2024-000001", durationMonths = 6)

        val copy = contract.copy(status = ContractStatus.SIGNED)

        assertEquals("c-1", copy.id)
        assertEquals("MNDT-2024-000001", copy.number)
        assertEquals(6, copy.durationMonths)
        assertEquals(ContractStatus.SIGNED, copy.status)
    }
}
