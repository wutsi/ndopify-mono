package com.wutsi.ndopify.sandbox.world

import com.wutsi.ndopify.contract.dto.ContractPartyRole
import com.wutsi.ndopify.contract.dto.ContractStatus
import com.wutsi.ndopify.contract.dto.ContractType
import com.wutsi.ndopify.contract.dto.LeaseChargeBearer
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.AssignmentStatus
import com.wutsi.ndopify.mandate.dto.CoBrokerage
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import org.springframework.core.io.ClassPathResource
import java.security.MessageDigest
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.util.Date
import java.util.HexFormat
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SandboxMandatesTest {
    private val clock = Clock.fixed(Instant.parse("2026-03-10T09:00:00Z"), ZoneOffset.UTC)
    private val world = SandboxWorld(clock)
    private val mandates = SandboxMandates(world, Personas(world))

    @Test
    fun `AC8 - the busy agent's dates are relative to the start`() {
        val start = world.startedAt
        val offer = mandates.assignments.single { it.id == SandboxMandates.PENDING_ASSIGNMENT }
        assertTrue(offer.expiresAt.toInstant().isAfter(start))
        assertTrue(offer.expiresAt.toInstant().isBefore(start.plus(Duration.ofHours(24))))

        mandates.contracts.filter { it.status == ContractStatus.SIGNED }.forEach { contract ->
            assertTrue(contract.signedAt!!.toInstant().isBefore(start), contract.id)
            assertTrue(contract.validUntil!!.toInstant().isAfter(start), contract.id)
        }
    }

    @Test
    fun `AC8 - the busy agent's world is synthetic`() {
        mandates.customers.forEach { customer ->
            assertTrue(customer.party.lastName.endsWith("(démo)"), customer.party.lastName)
            assertTrue(customer.party.email.endsWith("@demo.invalid"), customer.party.email)
            assertTrue(Regex("^\\+23769900000[0-9]$").matches(customer.whatsappNumber!!), customer.whatsappNumber)
        }
        mandates.contracts.flatMap { it.parties }.forEach { party ->
            assertTrue(party.legalName.endsWith("(démo)"), party.legalName)
            assertTrue(party.legalEmail.endsWith("@demo.invalid"), party.legalEmail)
        }
    }

    @Test
    fun `AC8 - every mandate's city and neighbourhoods are sandbox locations`() {
        val ids = SandboxLocations.all.map { it.id }.toSet()
        mandates.mandates.forEach { mandate ->
            assertTrue(mandate.cityId in ids, "${mandate.id}")
            assertTrue(ids.containsAll(mandate.neighborhoodIds), "${mandate.id}")
        }
    }

    @Test
    fun `AC8 - each approved mandate has a signed contract and an accepted assignment`() {
        val approved = mandates.mandates.filter { it.status == MandateStatus.APPROVED && it.agentId == Personas.BUSY_AGENT_ID }
        assertEquals(
            listOf(SandboxMandates.APPROVED_SALE, SandboxMandates.APPROVED_RENTAL, SandboxMandates.APPROVED_LETTING) +
                SandboxMandates.OWN_LISTING_SEARCHES + listOf(SandboxMandates.RENEWABLE_SEARCH, SandboxMandates.RENEWED_SEARCH),
            approved.map { it.id },
        )

        approved.forEach { mandate ->
            assertEquals(Personas.BUSY_AGENT_ID, mandate.agentId)
            val contract = mandates.contracts.single { it.id == mandate.contractId }
            assertEquals(ContractStatus.SIGNED, contract.status)
            assertEquals(if (mandate.id == SandboxMandates.RENEWED_SEARCH) 1 else 6, contract.durationMonths)
            assertTrue(contract.commissionRate!! in 1.0..20.0)
            assertEquals(
                setOf(ContractPartyRole.MANDATOR, ContractPartyRole.AGENT),
                contract.parties.map { it.role }.toSet(),
            )
            assertTrue(contract.parties.all { it.signed })
            assertEquals(
                mandate.customerId,
                contract.parties.single { it.role == ContractPartyRole.MANDATOR }.partyId,
            )
            assertEquals(
                Personas.BUSY_AGENT_ID,
                contract.parties.single { it.role == ContractPartyRole.AGENT }.partyId,
            )

            val accepted = mandates.assignments.single { it.mandateId == mandate.id }
            assertEquals(AssignmentStatus.ACCEPTED, accepted.status)
            assertTrue(accepted.createdAt.before(mandate.approvedAt))
        }
    }

    @Test
    fun `AC8 - the mandate waiting for an agent has no agent and one pending assignment to the busy agent`() {
        val offered = mandates.mandates.single { it.id == SandboxMandates.OFFERED }
        assertEquals(MandateStatus.PENDING_ASSIGNMENT, offered.status)
        assertNull(offered.agentId)
        assertNull(offered.contractId)
        assertNull(offered.nationality)

        val offers = mandates.assignments.filter { it.mandateId == offered.id }
        assertEquals(listOf(SandboxMandates.PENDING_ASSIGNMENT), offers.map { it.id })
        assertEquals(AssignmentStatus.PENDING, offers.single().status)
        assertEquals(Personas.BUSY_AGENT_ID, offers.single().agentId)
    }

    @Test
    fun `AC6 - the sale's owner check is verified and its co-brokerage share follows the server's formula`() {
        assertEquals("VERIFIED", mandates.ownership(SandboxMandates.APPROVED_SALE)!!.status.name)
        assertNull(mandates.ownership(SandboxMandates.APPROVED_RENTAL))

        val share = mandates.coBrokerage(SandboxMandates.APPROVED_SALE)!!
        val sale = mandates.mandates.single { it.id == SandboxMandates.APPROVED_SALE }
        val rate = mandates.contracts.single { it.id == sale.contractId }.commissionRate!!
        assertEquals(50, share.rate)
        assertEquals(sale.price.amount, share.base!!.amount)
        assertEquals(SandboxCommissions.coBrokerage(rate, sale.price.amount, share.rate), share.amount!!.amount)
        assertNull(mandates.coBrokerage(SandboxMandates.APPROVED_RENTAL))
    }

    @Test
    fun `AC8 - the new rental is signed and nothing of #768 changed`() {
        val letting = mandates.mandates.single { it.id == SandboxMandates.APPROVED_LETTING }
        assertEquals(MandateStatus.APPROVED, letting.status)
        assertEquals(MandateType.LISTING, letting.mandateType)
        assertEquals(ListingType.RENTAL, letting.listingType)
        assertEquals(listOf(SandboxLocations.BONANJO), letting.neighborhoodIds)
        assertEquals(SandboxMandates.LANDLORD_CUSTOMER, letting.customerId)
        assertEquals(ContractStatus.SIGNED, mandates.contracts.single { it.id == SandboxMandates.LETTING_CONTRACT }.status)
        assertEquals(
            AssignmentStatus.ACCEPTED,
            mandates.assignments.single { it.id == SandboxMandates.LETTING_ASSIGNMENT }.status,
        )

        // #768's entities, as its tests pinned them
        assertEquals(listOf(2001L, 2002L, 2003L), mandates.customers.take(3).map { it.id })
        assertEquals(listOf(3001L, 3002L, 3003L), mandates.mandates.take(3).map { it.id })
        assertEquals(listOf(4001L, 4002L, 4003L), mandates.assignments.take(3).map { it.id })
        assertEquals(listOf("ctr-3002", "ctr-3003"), mandates.contracts.take(2).map { it.id })
        val sale = mandates.mandates[1]
        assertEquals(SandboxMandates.OWNER_CUSTOMER, sale.customerId)
        assertEquals(world.daysAgo(12), sale.approvedAt)
        val rental = mandates.mandates[2]
        assertEquals(250_000L, rental.price.amount)
        assertEquals(world.daysAgo(8), rental.approvedAt)
    }

    @Test
    fun `AC8 - the other agent's mandates have no customer nor contract`() {
        val others = mandates.mandates.filter { it.id in SandboxMandates.OTHER_MANDATES }
        assertEquals(SandboxMandates.OTHER_MANDATES, others.map { it.id })
        others.forEach { mandate ->
            assertEquals(SandboxListings.OTHER_AGENT_ID, mandate.agentId)
            assertEquals(MandateStatus.APPROVED, mandate.status)
            assertNull(mandate.contractId)
            assertTrue(mandates.customers.none { it.id == mandate.customerId }, "${mandate.id}")
        }
    }

    @Test
    fun `the summaries copy their full DTO's fields`() {
        val sale = mandates.mandates.single { it.id == SandboxMandates.APPROVED_SALE }
        val summary = mandates.summary(sale)
        assertEquals(sale.id, summary.id)
        assertEquals(sale.contractId, summary.contractId)
        assertEquals(sale.price, summary.price)
        assertEquals(sale.neighborhoodIds, summary.neighborhoodIds)

        val offer = mandates.assignments.first()
        assertEquals(offer.expiresAt, mandates.summary(offer).expiresAt)
        assertEquals(offer.status, mandates.summary(offer).status)
    }

    @Test
    fun `AC9 - the purchase search awaits Marc's signature`() {
        val start = world.startedAt
        val mandate = mandates.mandates.single { it.id == SandboxMandates.PURCHASE_SEARCH }
        assertEquals(SandboxMandates.TENANT_CUSTOMER, mandate.customerId)
        assertEquals(Personas.BUSY_AGENT_ID, mandate.agentId)
        assertEquals(MandateStatus.PENDING_APPROVAL, mandate.status)
        assertEquals(MandateType.SEARCH, mandate.mandateType)
        assertEquals(ListingType.SALE, mandate.listingType)
        assertEquals(listOf(SandboxLocations.AKWA), mandate.neighborhoodIds)
        assertEquals(SandboxLocations.DOUALA, mandate.cityId)
        assertEquals("3", mandate.rooms)
        assertEquals(Money(60_000_000, "XAF", PeriodicityType.NONE), mandate.price)
        assertEquals(Money(0, "XAF"), mandate.visitFee)
        assertEquals("ctr-3005", mandate.contractId)
        assertEquals(world.daysAgo(3), mandate.createdAt)
        assertEquals(world.daysAgo(1), mandate.modifiedAt)
        assertNull(mandate.approvedAt)

        val assignment = mandates.assignments.single { it.id == SandboxMandates.PURCHASE_ASSIGNMENT }
        assertEquals(AssignmentStatus.ACCEPTED, assignment.status)
        assertEquals(SandboxMandates.PURCHASE_SEARCH, assignment.mandateId)
        assertEquals(world.daysAgo(3), assignment.createdAt)

        val contract = mandates.contracts.single { it.id == SandboxMandates.PURCHASE_CONTRACT }
        assertEquals(ContractType.SALE_SEARCH, contract.type)
        assertEquals(ContractStatus.PENDING_SIGNATURE, contract.status)
        assertTrue(Regex("^MNDT-\\d{4}-000005$").matches(contract.number), contract.number)
        assertEquals(6, contract.durationMonths)
        assertEquals(5.0, contract.commissionRate)
        assertEquals("http://127.0.0.1:8090/sandbox/contracts/ctr-3005.html", contract.contentUrl)
        assertTrue(contract.signatureRequestedAt!!.toInstant().isBefore(start))
        assertTrue(contract.signatureDeadline!!.toInstant().isAfter(start))
        assertNull(contract.validFrom)
        assertNull(contract.validUntil)
        assertNull(contract.signedAt)

        val mandator = contract.parties.single { it.role == ContractPartyRole.MANDATOR }
        assertEquals("ctr-3005-mandator", mandator.id)
        assertEquals(2003L, mandator.partyId)
        assertEquals("Marc Locataire (démo)", mandator.legalName)
        assertTrue(mandator.signatureRequired)
        assertFalse(mandator.signed)
        val agent = contract.parties.single { it.role == ContractPartyRole.AGENT }
        assertEquals("ctr-3005-agent", agent.id)
        assertEquals(Personas.BUSY_AGENT_ID, agent.partyId)
        assertFalse(agent.signatureRequired)
        assertFalse(agent.signed)
    }

    @Test
    fun `AC9 - the purchase contract's content is synthetic and its hash is of its bytes`() {
        val bytes = ClassPathResource("static/sandbox/contracts/ctr-3005.html").contentAsByteArray
        assertEquals(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)), mandates.contractContentHash)

        val html = String(bytes, Charsets.UTF_8)
        assertFalse(html.contains("<script", ignoreCase = true))
        assertTrue(html.contains("Mandat de recherche"))
        assertTrue(html.contains("Marc Locataire (démo)"))
        assertTrue(html.contains("Brigitte Occupée (démo)"))
    }

    @Test
    fun `AC9 - #768's contracts are unchanged`() {
        listOf("ctr-3002", "ctr-3003", "ctr-3004").forEach { id ->
            val contract = mandates.contracts.single { it.id == id }
            assertEquals(ContractStatus.SIGNED, contract.status, id)
            assertTrue(contract.parties.all { it.signed && it.signatureRequired }, id)
            assertNull(contract.contentUrl, id)
            assertNull(mandates.contentHash(contract), id)
        }
    }

    @Test
    fun `AC8 - the two lease mandates are under offer with a draft Lease agreement on the second`() {
        val empty = mandates.mandates.single { it.id == SandboxMandates.LEASE_EMPTY_MANDATE }
        val draft = mandates.mandates.single { it.id == SandboxMandates.LEASE_DRAFT_MANDATE }
        listOf(empty, draft).forEach { mandate ->
            assertEquals(MandateStatus.UNDER_OFFER, mandate.status)
            assertEquals(MandateType.LISTING, mandate.mandateType)
            assertEquals(ListingType.RENTAL, mandate.listingType)
            assertEquals(SandboxMandates.LANDLORD_CUSTOMER, mandate.customerId)
            assertEquals(Personas.BUSY_AGENT_ID, mandate.agentId)
            assertEquals(12, mandate.leaseTerm)
            assertEquals(Money(SandboxMandates.LEASE_RENT, "XAF", PeriodicityType.MONTHLY), mandate.price)
            assertTrue(mandate.createdAt.after(mandates.customers.single { it.id == SandboxMandates.LANDLORD_CUSTOMER }.createdAt))
        }
        assertEquals(SandboxMandates.LEASE_EMPTY_CONTRACT, empty.contractId)
        assertEquals(SandboxMandates.LEASE_DRAFT_CONTRACT, draft.contractId)
        listOf(SandboxMandates.LEASE_EMPTY_CONTRACT, SandboxMandates.LEASE_DRAFT_CONTRACT).forEach { id ->
            val contract = mandates.contracts.single { it.id == id }
            assertEquals(ContractType.LISTING, contract.type)
            assertEquals(ContractStatus.SIGNED, contract.status)
            assertNotNull(contract.signedAt)
        }
        val lease = mandates.contracts.single { it.id == SandboxMandates.LEASE_CONTRACT }
        assertEquals(ContractType.LEASE_AGREEMENT, lease.type)
        assertEquals(ContractStatus.DRAFT, lease.status)
        assertTrue(Regex("^BAIL-\\d{4}-000001$").matches(lease.number), lease.number)
        assertEquals(SandboxMandates.LEASE_DRAFT_MANDATE, lease.mandateId)
        assertEquals(SandboxVisitsAndOffers.LEASE_DRAFT_OFFER, lease.offerId)
        assertEquals(12, lease.durationMonths)
        assertFalse(lease.autoRenewal)
        assertNull(lease.commissionRate)
        assertEquals(
            setOf(ContractPartyRole.OWNER, ContractPartyRole.RENTER, ContractPartyRole.AGENT),
            lease.parties.map { it.role }.toSet(),
        )
        assertTrue(lease.parties.single { it.role == ContractPartyRole.OWNER }.signatureRequired)
        assertTrue(lease.parties.single { it.role == ContractPartyRole.RENTER }.signatureRequired)
        assertFalse(lease.parties.single { it.role == ContractPartyRole.AGENT }.signatureRequired)
        val agreement = lease.leaseAgreement!!
        assertEquals(
            world.startedAt.atZone(java.time.ZoneId.of("Africa/Douala")).toLocalDate().plusDays(SandboxMandates.LEASE_START_DAYS),
            agreement.leaseStartDate,
        )
        assertEquals("FICTIF-000001", agreement.ownerIdNumber)
        assertEquals("FICTIF-000002", agreement.renterIdNumber)
        assertTrue(agreement.restrictions!!.contains("activité professionnelle"))
        assertEquals(1003L, lease.parties.single { it.role == ContractPartyRole.AGENT }.partyId)
    }

    @Test
    fun `AC4 - the two new searches are signed and older than the busy agent's other mandates`() {
        val searches = mandates.mandates.filter { it.id in SandboxMandates.OWN_LISTING_SEARCHES }
        assertEquals(SandboxMandates.OWN_LISTING_SEARCHES, searches.map { it.id })
        assertEquals(listOf(SandboxMandates.VISITING_CUSTOMER, SandboxMandates.REQUESTING_CUSTOMER), searches.map { it.customerId })
        // Mes mandats shows the newest first: these two are the last of the folded ones
        val others = mandates.mandates.filter { it.agentId == Personas.BUSY_AGENT_ID } - searches.toSet()
        searches.forEach { search ->
            assertEquals(MandateStatus.APPROVED, search.status)
            assertEquals(MandateType.SEARCH, search.mandateType)
            assertEquals(ListingType.RENTAL, search.listingType)
            assertTrue(others.all { it.createdAt.after(search.createdAt) }, "${search.id}")
        }
    }

    @Test
    fun `AC6 - every person of the world has a phone number of their own`() {
        val personas = Personas(world)
        val numbers = mandates.customers.map { it.whatsappNumber } +
            personas.all().mapNotNull { it.agent?.whatsappNumber } +
            SandboxListings(world, mandates).otherAgent.whatsappNumber
        assertEquals(numbers.size, numbers.distinct().size, "$numbers")
    }

    @Test
    fun `AC1 - one search waits for its first send and another for its signature with auto-renewal on`() {
        val unsent = mandates.mandates.single { it.id == SandboxMandates.UNSENT_SEARCH }
        assertEquals(MandateStatus.ASSIGNED, unsent.status)
        assertNull(unsent.contractId)
        assertNull(unsent.approvedAt)

        val pending = mandates.mandates.single { it.id == SandboxMandates.RENEWAL_PENDING_SEARCH }
        assertEquals(MandateStatus.PENDING_APPROVAL, pending.status)
        assertEquals(SandboxMandates.RENEWAL_PENDING_CONTRACT, pending.contractId)
        val contract = mandates.contracts.single { it.id == SandboxMandates.RENEWAL_PENDING_CONTRACT }
        assertEquals(ContractStatus.PENDING_SIGNATURE, contract.status)
        assertTrue(contract.autoRenewal)
        assertEquals(pending.modifiedAt, contract.signatureRequestedAt)

        assertFalse(mandates.contracts.single { it.id == SandboxMandates.PURCHASE_CONTRACT }.autoRenewal)
    }

    @Test
    fun `AC2 - the contracts show every renewal state`() {
        fun assertRenewal(
            id: String,
            durationMonths: Int,
            autoRenewal: Boolean,
            renewals: Int,
            ended: Boolean,
            status: ContractStatus = ContractStatus.SIGNED,
        ) {
            val contract = mandates.contracts.single { it.id == id }
            assertEquals(status, contract.status, id)
            assertNotNull(contract.signedAt, id)
            assertEquals(durationMonths, contract.durationMonths, id)
            assertEquals(autoRenewal, contract.autoRenewal, id)
            assertEquals(renewals, contract.renewalHistory.size, id)
            assertEquals(ended, contract.renewalEnded, id)
        }

        assertRenewal(SandboxMandates.RENEWABLE_CONTRACT, durationMonths = 6, autoRenewal = true, renewals = 0, ended = false)
        assertRenewal(
            SandboxMandates.CANCELLED_CONTRACT,
            durationMonths = 6,
            autoRenewal = true,
            renewals = 0,
            ended = true,
            status = ContractStatus.CANCELLED,
        )
        assertRenewal(SandboxMandates.RENEWED_CONTRACT, durationMonths = 1, autoRenewal = true, renewals = 1, ended = false)
        assertRenewal(SandboxMandates.RENTAL_CONTRACT, durationMonths = 6, autoRenewal = false, renewals = 0, ended = false)
    }

    @Test
    fun `AC5 - the busy agent's closed mandates record their Earned commission`() {
        val closed = mandates.mandates.filter { it.status == MandateStatus.CLOSED && it.agentId == Personas.BUSY_AGENT_ID }
        assertEquals(
            listOf(
                SandboxMandates.CLOSED_SALE,
                SandboxMandates.CLOSED_SAME_AGENT_LISTING,
                SandboxMandates.CLOSED_CO_BROKERED_LISTING,
                SandboxMandates.CLOSED_NO_RATE_LISTING,
                SandboxMandates.CLOSED_RENTAL,
            ),
            closed.map { it.id },
        )
        val start = world.startedAt
        closed.forEach { mandate ->
            assertNotNull(mandate.closedAt, "${mandate.id}")
            assertTrue(mandate.closedAt!!.toInstant().isBefore(start), "${mandate.id}")
            assertTrue(!mandate.closedAt!!.before(mandate.approvedAt), "${mandate.id}")
            assertTrue(!mandate.createdAt.before(mandates.customers.single { it.id == mandate.customerId }.createdAt), "${mandate.id}")
        }

        val sale = closed.first { it.id == SandboxMandates.CLOSED_SALE }
        assertEquals(Money(12_000_000, "XAF"), sale.earnedCommission!!.commission)
        assertEquals(Money(240_000_000, "XAF"), sale.earnedCommission!!.base)
        assertNull(sale.earnedCommission!!.leaseTerm)

        // The recorded 245 000, not 8,33 % of the mandate's own 200 000 x 12 (199 920 -> 200 000)
        val rental = closed.first { it.id == SandboxMandates.CLOSED_RENTAL }
        assertEquals(200_000L, rental.price.amount)
        assertEquals(Money(245_000, "XAF"), rental.earnedCommission!!.commission)
        assertEquals(Money(2_940_000, "XAF"), rental.earnedCommission!!.base)
        assertEquals(12, rental.earnedCommission!!.leaseTerm)

        val coBrokered = closed.first { it.id == SandboxMandates.CLOSED_CO_BROKERED_LISTING }
        assertEquals(CoBrokerage(50, Money(150_000, "XAF"), Money(3_600_000, "XAF")), mandates.coBrokerage(coBrokered.id))
        assertEquals(Money(150_000, "XAF"), coBrokered.earnedCommission!!.coBrokerageShare)
        assertEquals(Money(150_000, "XAF"), coBrokered.earnedCommission!!.earned)
        listOf(SandboxMandates.CLOSED_SAME_AGENT_LISTING, SandboxMandates.CLOSED_NO_RATE_LISTING).forEach { id ->
            assertEquals(CoBrokerage(50), mandates.coBrokerage(id), "$id")
        }
        assertNull(closed.first { it.id == SandboxMandates.CLOSED_NO_RATE_LISTING }.contractId)
        assertNull(closed.first { it.id == SandboxMandates.CLOSED_NO_RATE_LISTING }.earnedCommission)
    }

    @Test
    fun `AC7 - the new mandates are states the server produces at any start`() {
        // None for ASSIGNED: no contract yet
        val contractStatuses = mapOf(
            MandateStatus.PENDING_APPROVAL to ContractStatus.PENDING_SIGNATURE,
            MandateStatus.APPROVED to ContractStatus.SIGNED,
            MandateStatus.UNDER_OFFER to ContractStatus.SIGNED,
            MandateStatus.CANCELLED to ContractStatus.CANCELLED,
            MandateStatus.CLOSED to ContractStatus.SIGNED,
        )
        listOf(
            "2026-03-10T09:00:00Z",
            "2026-03-31T23:30:00Z",
            "2026-01-31T00:10:00Z",
            "2028-03-01T12:00:00Z",
            "2026-12-25T22:00:00Z",
        ).forEach { start ->
            val world = SandboxWorld(Clock.fixed(Instant.parse(start), ZoneOffset.UTC))
            val mandates = SandboxMandates(world, Personas(world))

            mandates.mandates.filter { it.agentId == Personas.BUSY_AGENT_ID }.forEach { mandate ->
                val customer = mandates.customers.single { it.id == mandate.customerId }
                assertFalse(mandate.createdAt.before(customer.createdAt), "$start ${mandate.id}")
                val contract = mandates.contracts.singleOrNull { it.id == mandate.contractId }
                if (mandate.contractId == null) {
                    assertNull(contract, "$start ${mandate.id}")
                } else {
                    assertEquals(contractStatuses[mandate.status], contract?.status, "$start ${mandate.id}")
                    contract?.let {
                        assertEquals(
                            mandate.status in setOf(MandateStatus.CANCELLED, MandateStatus.CLOSED),
                            it.renewalEnded,
                            "$start ${it.id}",
                        )
                    }
                }
            }

            val renewed = mandates.contracts.single { it.id == SandboxMandates.RENEWED_CONTRACT }
            val renewal = renewed.renewalHistory.single()
            assertTrue(
                renewal.renewedAt.after(renewed.signedAt) && renewal.renewedAt.before(Date.from(world.startedAt)),
                start,
            )
            assertEquals(renewed.validUntil, renewal.validUntil, start)
            assertTrue(renewed.validUntil!!.after(Date.from(world.startedAt)), start)
        }
    }

    @Test
    fun `AC9 - the four lease states are under offer with their signed mandate contracts and lease agreements`() {
        val year = world.startedAt.atZone(java.time.ZoneId.of("Africa/Douala")).year
        val expected = listOf(
            Triple(SandboxMandates.LEASE_AWAITING_MANDATE, ContractStatus.PENDING_SIGNATURE, 2),
            Triple(SandboxMandates.LEASE_ONE_SIGNED_MANDATE, ContractStatus.PENDING_SIGNATURE, 3),
            Triple(SandboxMandates.LEASE_SIGNED_MANDATE, ContractStatus.SIGNED, 4),
            Triple(SandboxMandates.LEASE_EXPIRED_MANDATE, ContractStatus.EXPIRED, 5),
        )
        expected.forEachIndexed { index, (mandateId, status, sequence) ->
            val mandate = mandates.mandates.single { it.id == mandateId }
            assertEquals(MandateStatus.UNDER_OFFER, mandate.status)
            assertEquals(MandateType.LISTING, mandate.mandateType)
            assertEquals(ListingType.RENTAL, mandate.listingType)
            assertEquals(SandboxMandates.LANDLORD_CUSTOMER, mandate.customerId)
            assertEquals(Personas.BUSY_AGENT_ID, mandate.agentId)
            assertEquals("ctr-${3017 + index}", mandate.contractId)
            assertEquals(
                AssignmentStatus.ACCEPTED,
                mandates.assignments.single { it.id == 4017L + index }.status,
            )
            val mandateContract = mandates.contracts.single { it.id == "ctr-${3017 + index}" }
            assertEquals(ContractStatus.SIGNED, mandateContract.status)
            assertNotNull(mandateContract.signedAt)

            val contract = mandates.contracts.single { it.id == "ctr-lease-${3017 + index}" }
            assertEquals(ContractType.LEASE_AGREEMENT, contract.type)
            assertEquals(status, contract.status)
            assertEquals("BAIL-$year-00000$sequence", contract.number)
            assertEquals(mandateId, contract.mandateId)
            assertEquals(9005L + index, contract.offerId)
            assertEquals(12, contract.durationMonths)
            assertEquals(
                "http://127.0.0.1:8090/sandbox/contracts/ctr-lease-${3017 + index}.html",
                contract.contentUrl,
            )
            val parties = contract.parties.associateBy { it.role }
            assertEquals(setOf(ContractPartyRole.OWNER, ContractPartyRole.RENTER, ContractPartyRole.AGENT), parties.keys)
            assertEquals("ctr-lease-${3017 + index}-owner", parties.getValue(ContractPartyRole.OWNER).id)
            assertEquals(2004L, parties.getValue(ContractPartyRole.OWNER).partyId)
            assertTrue(parties.getValue(ContractPartyRole.OWNER).legalName.endsWith("(démo)"))
            assertEquals("ctr-lease-${3017 + index}-renter", parties.getValue(ContractPartyRole.RENTER).id)
            assertEquals(2003L, parties.getValue(ContractPartyRole.RENTER).partyId)
            assertEquals("ctr-lease-${3017 + index}-agent", parties.getValue(ContractPartyRole.AGENT).id)
            assertFalse(parties.getValue(ContractPartyRole.AGENT).signatureRequired)
            val agreement = contract.leaseAgreement!!
            assertEquals(
                world.startedAt.atZone(java.time.ZoneId.of("Africa/Douala")).toLocalDate().plusDays(SandboxMandates.LEASE_START_DAYS),
                agreement.leaseStartDate,
            )
            assertTrue(agreement.ownerIdNumber!!.startsWith("FICTIF-"))
            assertTrue(agreement.renterIdNumber!!.startsWith("FICTIF-"))
            assertEquals("Habitation principale", agreement.permittedUse)
            assertTrue(agreement.restrictions!!.contains("activité professionnelle"))
            assertEquals(LeaseChargeBearer.RENTER, agreement.taxesBearer)
            assertEquals(LeaseChargeBearer.OWNER, agreement.structureBearer)
            assertNotNull(agreement.specialConditions)
        }

        val awaiting = mandates.contracts.single { it.id == "ctr-lease-3017" }
        assertFalse(awaiting.autoRenewal)
        assertTrue(awaiting.parties.none { it.signed })
        assertTrue(awaiting.signatureDeadline!!.toInstant().isAfter(world.startedAt))

        val oneSigned = mandates.contracts.single { it.id == "ctr-lease-3018" }
        assertTrue(oneSigned.autoRenewal)
        assertTrue(oneSigned.parties.single { it.role == ContractPartyRole.OWNER }.signed)
        assertFalse(oneSigned.parties.single { it.role == ContractPartyRole.RENTER }.signed)
        assertTrue(oneSigned.parties.single { it.role == ContractPartyRole.RENTER }.signedAt == null)

        val signed = mandates.contracts.single { it.id == "ctr-lease-3019" }
        assertTrue(signed.autoRenewal)
        assertTrue(signed.parties.filter { it.signatureRequired }.all { it.signed })
        assertEquals(world.daysAgo(3), signed.signedAt)
        assertEquals(world.daysAgo(3), signed.validFrom)
        assertTrue(signed.validUntil!!.toInstant().isAfter(world.startedAt))
        assertEquals(
            "http://127.0.0.1:8090/sandbox/contracts/ctr-lease-3019-signed.pdf",
            signed.signedContentUrl,
        )

        val expired = mandates.contracts.single { it.id == "ctr-lease-3020" }
        assertFalse(expired.autoRenewal)
        assertTrue(expired.parties.none { it.signed })
        assertTrue(expired.signatureDeadline!!.toInstant().isBefore(world.startedAt))
    }

    @Test
    fun `AC7 - the cancelled Lease agreement fixture is synthetic and reads CANCELLED`() {
        val year = world.startedAt.atZone(java.time.ZoneId.of("Africa/Douala")).year
        val mandate = mandates.mandates.single { it.id == SandboxMandates.LEASE_CANCELLED_MANDATE }
        assertEquals(MandateStatus.UNDER_OFFER, mandate.status)
        assertEquals(MandateType.LISTING, mandate.mandateType)
        assertEquals(ListingType.RENTAL, mandate.listingType)
        assertEquals(Personas.BUSY_AGENT_ID, mandate.agentId)
        assertEquals(SandboxMandates.LANDLORD_CUSTOMER, mandate.customerId)
        assertEquals(SandboxMandates.LEASE_CANCELLED_MANDATE_CONTRACT, mandate.contractId)
        val mandateContract = mandates.contracts.single { it.id == SandboxMandates.LEASE_CANCELLED_MANDATE_CONTRACT }
        assertEquals(ContractStatus.SIGNED, mandateContract.status)
        assertNotNull(mandateContract.signedAt)
        assertEquals(
            AssignmentStatus.ACCEPTED,
            mandates.assignments.single { it.id == SandboxMandates.LEASE_CANCELLED_ASSIGNMENT }.status,
        )
        val search = mandates.mandates.single { it.id == SandboxMandates.LEASE_CANCELLED_SEARCH }
        assertEquals(MandateStatus.UNDER_OFFER, search.status)
        assertEquals(SandboxMandates.TENANT_CUSTOMER, search.customerId)
        assertEquals(SandboxListings.OTHER_AGENT_ID, search.agentId)
        assertEquals(SandboxMandates.LEASE_RENT, search.price.amount)

        val contract = mandates.contracts.single { it.id == SandboxMandates.LEASE_CANCELLED_CONTRACT }
        assertEquals(ContractType.LEASE_AGREEMENT, contract.type)
        assertEquals(ContractStatus.CANCELLED, contract.status)
        assertEquals("BAIL-$year-000006", contract.number)
        assertEquals(SandboxMandates.LEASE_CANCELLED_MANDATE, contract.mandateId)
        assertEquals(SandboxVisitsAndOffers.LEASE_CANCELLED_OFFER, contract.offerId)
        assertEquals(12, contract.durationMonths)
        assertFalse(contract.autoRenewal)
        assertNull(contract.contentUrl)
        val parties = contract.parties.associateBy { it.role }
        assertEquals(setOf(ContractPartyRole.OWNER, ContractPartyRole.RENTER, ContractPartyRole.AGENT), parties.keys)
        assertEquals("ctr-lease-3025-owner", parties.getValue(ContractPartyRole.OWNER).id)
        assertEquals("ctr-lease-3025-renter", parties.getValue(ContractPartyRole.RENTER).id)
        assertEquals("ctr-lease-3025-agent", parties.getValue(ContractPartyRole.AGENT).id)
        assertTrue(parties.getValue(ContractPartyRole.OWNER).signatureRequired)
        assertFalse(parties.getValue(ContractPartyRole.OWNER).signed)
        assertTrue(parties.getValue(ContractPartyRole.RENTER).signatureRequired)
        assertFalse(parties.getValue(ContractPartyRole.RENTER).signed)
        assertFalse(parties.getValue(ContractPartyRole.AGENT).signatureRequired)
        val agreement = contract.leaseAgreement!!
        assertEquals("FICTIF-000201", agreement.ownerIdNumber)
        assertEquals("FICTIF-000202", agreement.renterIdNumber)
        assertEquals("Habitation principale", agreement.permittedUse)
        assertTrue(agreement.restrictions!!.contains("activité professionnelle"))
        assertEquals(LeaseChargeBearer.RENTER, agreement.taxesBearer)
    }

    @Test
    fun `AC9 - the lease contract texts and signed copy are synthetic and hashed from their bytes`() {
        val files = mapOf(
            "ctr-lease-3017" to "ctr-lease-3017.html",
            "ctr-lease-3018" to "ctr-lease-3018.html",
            "ctr-lease-3020" to "ctr-lease-3020.html",
        )
        files.forEach { (contractId, name) ->
            val contract = mandates.contracts.single { it.id == contractId }
            val bytes = ClassPathResource("static/sandbox/contracts/$name").contentAsByteArray
            assertEquals(
                HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)),
                mandates.contentHash(contract),
                contractId,
            )
            val html = String(bytes, Charsets.UTF_8)
            assertFalse(html.contains("<script", ignoreCase = true), name)
            assertTrue(html.contains("Contrat de bail"), name)
            assertTrue(html.contains("Nadine Bailleur (démo)"), name)
            assertTrue(html.contains("Marc Locataire (démo)"), name)
            assertTrue(html.contains("FICTIF-"), name)
        }
        val signed = mandates.contracts.single { it.id == "ctr-lease-3019" }
        assertNull(mandates.contentHash(signed))
        val pdf = ClassPathResource("static/sandbox/contracts/ctr-lease-3019-signed.pdf").contentAsByteArray
        assertEquals("%PDF", String(pdf.copyOfRange(0, 4), Charsets.US_ASCII))
    }
}
