package com.wutsi.ndopify.sandbox.world

import com.wutsi.ndopify.contract.dto.Contract
import com.wutsi.ndopify.contract.dto.ContractParty
import com.wutsi.ndopify.contract.dto.ContractPartyRole
import com.wutsi.ndopify.contract.dto.ContractRenewal
import com.wutsi.ndopify.contract.dto.ContractStatus
import com.wutsi.ndopify.contract.dto.ContractSummary
import com.wutsi.ndopify.contract.dto.ContractType
import com.wutsi.ndopify.contract.dto.LeaseAgreement
import com.wutsi.ndopify.contract.dto.LeaseChargeBearer
import com.wutsi.ndopify.contract.dto.ProofOfIdentityType
import com.wutsi.ndopify.customer.dto.Customer
import com.wutsi.ndopify.listing.dto.FurnitureType
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.MovingPeriod
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.mandate.dto.Assignment
import com.wutsi.ndopify.mandate.dto.AssignmentStatus
import com.wutsi.ndopify.mandate.dto.AssignmentSummary
import com.wutsi.ndopify.mandate.dto.CoBrokerage
import com.wutsi.ndopify.mandate.dto.EarnedCommission
import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.mandate.dto.MandateCancellationCode
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateSummary
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.mandate.dto.OwnershipLocation
import com.wutsi.ndopify.mandate.dto.OwnershipLocationStatus
import com.wutsi.ndopify.mandate.dto.OwnershipVerification
import com.wutsi.ndopify.mandate.dto.OwnershipVerificationStatus
import com.wutsi.ndopify.party.dto.KycStatus
import com.wutsi.ndopify.party.dto.Party
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import org.springframework.core.io.ClassPathResource
import org.springframework.stereotype.Component
import java.security.MessageDigest
import java.time.Duration
import java.time.ZoneId
import java.util.Date
import java.util.HexFormat

/**
 * The busy agent's book ([Personas.BUSY_AGENT]): its customers, its mandates, their assignments to agents,
 * their contracts, the sale's owner check and its co-brokerage share, all in states the server produces today.
 * - [OFFERED]: a house for sale in Bonapriso, waiting for an agent (`PENDING_ASSIGNMENT`), offered to the busy agent by
 *   the pending assignment [PENDING_ASSIGNMENT]. As the server shows it to an agent it is only offered to: no agent,
 *   no contract and no nationality.
 * - [APPROVED_SALE]: an apartment for sale in Akwa, the busy agent representing the seller, signed ([SALE_CONTRACT]).
 * - [APPROVED_RENTAL]: an apartment to rent in Bonanjo, the busy agent representing the tenant, signed
 *   ([RENTAL_CONTRACT]).
 * - [APPROVED_LETTING]: an apartment for rent in Bonanjo, the busy agent letting it for its owner
 *   ([LANDLORD_CUSTOMER]), signed ([LETTING_CONTRACT]); its published listing is in [SandboxListings].
 * - [PURCHASE_SEARCH]: Marc's ([TENANT_CUSTOMER]) purchase search of an apartment in Akwa, assigned to the busy agent
 *   ([PURCHASE_ASSIGNMENT]) and sent for approval (`PENDING_APPROVAL`): its contract [PURCHASE_CONTRACT] awaits his
 *   signature in the e-signature portal. As `MandateContractService` builds a mandate's contract, the mandator must sign
 *   and the agent party need not: the agent agreed by accepting the assignment. Its content is the committed
 *   [CONTRACT_CONTENT_FILE], whose hash ([contractContentHash]) is computed from the same bytes the mock serves.
 * - [VISITING_SEARCH] and [REQUESTING_SEARCH]: Sophie's ([VISITING_CUSTOMER]) and Alain's ([REQUESTING_CUSTOMER]) searches
 *   of an apartment to rent in Bonanjo, the busy agent representing each, signed ([VISITING_CONTRACT],
 *   [REQUESTING_CONTRACT]). Each customer visits the busy agent's own listing ([SandboxListings.LETTING_LISTING]) through an
 *   accepted match of their own, since a match has at most one open visit and Marc's on that listing stays proposed.
 * - [UNSENT_SEARCH]: Sophie's search for her sister, assigned and waiting for its contract's first send (`ASSIGNED`).
 * - [RENEWAL_PENDING_SEARCH]: Claire's search, its contract [RENEWAL_PENDING_CONTRACT] awaiting her signature with
 *   auto-renewal on, so its send page reopens ticked.
 * - [RENEWABLE_SEARCH]: Marc's search for his parents, signed with auto-renewal on ([RENEWABLE_CONTRACT]): the renewal
 *   that can be stopped.
 * - [CANCELLED_SEARCH]: Marc's search for a colleague: its contract [CANCELLED_CONTRACT] was signed, then cancelled
 *   with the mandate, so it will not renew.
 * - [RENEWED_SEARCH]: Alain's search for his brother, whose one-month contract [RENEWED_CONTRACT] has renewed once.
 * - [OTHER_MANDATES]: the approved rental listing mandates of another agent ([SandboxListings.OTHER_AGENT_ID]), held as
 *   data for his co-brokerage listings. They have no customer and no contract in the world: no persona may read them.
 * - [PUBLIC_SITE_MANDATES]: four more listing mandates of the other agent, for the public site's states only (a sale
 *   published, a sale under offer, a sale sold and a rental let), in their own list so that no busy-agent read that
 *   iterates [OTHER_MANDATES] meets them. They are the other agent's because the public site shows listings to
 *   visitors, never to a persona, and the busy agent's pages must not change. As on the server, under offer is an
 *   `UNDER_OFFER` mandate whose listing stays PUBLISHED, and a sold or let listing's mandate is `CLOSED` at the
 *   listing's `closedAt` (`ListingService.onMandateClosed`). No customer, no contract, no match.
 *
 * - [CLOSED_SALE], [CLOSED_SAME_AGENT_LISTING], [CLOSED_CO_BROKERED_LISTING], [CLOSED_NO_RATE_LISTING] and
 *   [CLOSED_RENTAL]: the busy agent's five CLOSED mandates of #942, each with its recorded Earned commission and its
 *   closing Deal; [CLOSED_CO_BROKERED_SEARCH], [CLOSED_NO_RATE_SEARCH] and [CLOSED_RENTAL_LISTING] are the other
 *   agent's three counterpart CLOSED mandates, held as data like [OTHER_MANDATES].
 *
 * Every date is relative to the start ([SandboxWorld]); no request changes this book, so an accept or a decline leaves the
 * assignment pending. Who may read what is decided by the endpoints, as the server does.
 */
@Component
class SandboxMandates(private val world: SandboxWorld, personas: Personas) {
    companion object {
        const val SELLER_CUSTOMER = 2001L
        const val OWNER_CUSTOMER = 2002L
        const val TENANT_CUSTOMER = 2003L
        const val LANDLORD_CUSTOMER = 2004L
        const val VISITING_CUSTOMER = 2005L
        const val REQUESTING_CUSTOMER = 2006L

        const val OFFERED = 3001L
        const val APPROVED_SALE = 3002L
        const val APPROVED_RENTAL = 3003L
        const val APPROVED_LETTING = 3004L
        const val PURCHASE_SEARCH = 3005L
        const val VISITING_SEARCH = 3006L
        const val REQUESTING_SEARCH = 3007L
        const val UNSENT_SEARCH = 3008L
        const val RENEWAL_PENDING_SEARCH = 3009L
        const val RENEWABLE_SEARCH = 3010L
        const val CANCELLED_SEARCH = 3011L
        const val RENEWED_SEARCH = 3012L

        /** The two rental listing mandates under offer that create a Lease agreement: 3013 empty, 3014 with a draft. */
        const val LEASE_EMPTY_MANDATE = 3013L
        const val LEASE_DRAFT_MANDATE = 3014L

        /** The Renter's search mandates of the two accepted Offers (agent [SandboxListings.OTHER_AGENT_ID]). */
        const val LEASE_EMPTY_SEARCH = 3015L
        const val LEASE_DRAFT_SEARCH = 3016L

        const val LEASE_EMPTY_ASSIGNMENT = 4013L
        const val LEASE_DRAFT_ASSIGNMENT = 4014L

        const val LEASE_EMPTY_CONTRACT = "ctr-3013"
        const val LEASE_DRAFT_CONTRACT = "ctr-3014"

        /** The draft Lease agreement Contract of [LEASE_DRAFT_MANDATE]'s accepted Offer. */
        const val LEASE_CONTRACT = "ctr-lease-3014"

        /** The four rental listing mandates under offer that show the awaiting, one-signed, signed and expired states. */
        const val LEASE_AWAITING_MANDATE = 3017L
        const val LEASE_ONE_SIGNED_MANDATE = 3018L
        const val LEASE_SIGNED_MANDATE = 3019L
        const val LEASE_EXPIRED_MANDATE = 3020L
        val LEASE_SIGNING_MANDATES = listOf(
            LEASE_AWAITING_MANDATE,
            LEASE_ONE_SIGNED_MANDATE,
            LEASE_SIGNED_MANDATE,
            LEASE_EXPIRED_MANDATE,
        )

        /** The Renter's search mandates of their accepted Offers (agent [SandboxListings.OTHER_AGENT_ID]). */
        const val LEASE_AWAITING_SEARCH = 3021L
        const val LEASE_ONE_SIGNED_SEARCH = 3022L
        const val LEASE_SIGNED_SEARCH = 3023L
        const val LEASE_EXPIRED_SEARCH = 3024L

        const val LEASE_AWAITING_ASSIGNMENT = 4017L
        const val LEASE_ONE_SIGNED_ASSIGNMENT = 4018L
        const val LEASE_SIGNED_ASSIGNMENT = 4019L
        const val LEASE_EXPIRED_ASSIGNMENT = 4020L

        const val LEASE_AWAITING_MANDATE_CONTRACT = "ctr-3017"
        const val LEASE_ONE_SIGNED_MANDATE_CONTRACT = "ctr-3018"
        const val LEASE_SIGNED_MANDATE_CONTRACT = "ctr-3019"
        const val LEASE_EXPIRED_MANDATE_CONTRACT = "ctr-3020"

        const val LEASE_AWAITING_CONTRACT = "ctr-lease-3017"
        const val LEASE_ONE_SIGNED_CONTRACT = "ctr-lease-3018"
        const val LEASE_SIGNED_CONTRACT = "ctr-lease-3019"
        const val LEASE_EXPIRED_CONTRACT = "ctr-lease-3020"

        /** The rental listing mandate under offer that shows the cancelled Lease agreement state. */
        const val LEASE_CANCELLED_MANDATE = 3025L

        /** The Renter's search mandate of [LEASE_CANCELLED_MANDATE]'s accepted Offer (agent [SandboxListings.OTHER_AGENT_ID]). */
        const val LEASE_CANCELLED_SEARCH = 3026L

        const val LEASE_CANCELLED_ASSIGNMENT = 4025L

        const val LEASE_CANCELLED_MANDATE_CONTRACT = "ctr-3025"

        /** The cancelled Lease agreement Contract of [LEASE_CANCELLED_MANDATE]'s accepted Offer. */
        const val LEASE_CANCELLED_CONTRACT = "ctr-lease-3025"

        /** The busy Agent's five CLOSED mandates of #942: the closed sale, same-Agent listing, co-brokered listing, no-rate listing and closed rental. */
        const val CLOSED_SALE = 3027L
        const val CLOSED_SAME_AGENT_LISTING = 3028L
        const val CLOSED_CO_BROKERED_LISTING = 3029L
        const val CLOSED_NO_RATE_LISTING = 3031L
        const val CLOSED_RENTAL = 3033L

        /** The other Agent's three counterpart CLOSED mandates of those Deals (data only, never readable by the busy Agent). */
        const val CLOSED_CO_BROKERED_SEARCH = 3030L
        const val CLOSED_NO_RATE_SEARCH = 3032L
        const val CLOSED_RENTAL_LISTING = 3034L

        const val CLOSED_SALE_ASSIGNMENT = 4027L
        const val CLOSED_SAME_AGENT_ASSIGNMENT = 4028L
        const val CLOSED_CO_BROKERED_ASSIGNMENT = 4029L
        const val CLOSED_RENTAL_ASSIGNMENT = 4033L

        const val CLOSED_SALE_CONTRACT = "ctr-3027"
        const val CLOSED_SAME_AGENT_CONTRACT = "ctr-3028"
        const val CLOSED_CO_BROKERED_CONTRACT = "ctr-3029"
        const val CLOSED_RENTAL_CONTRACT = "ctr-3033"

        /** The static contract files served under `/sandbox/contracts/` (the new lease agreements and the signed copy). */
        const val LEASE_AWAITING_CONTENT_FILE = "ctr-lease-3017.html"
        const val LEASE_ONE_SIGNED_CONTENT_FILE = "ctr-lease-3018.html"
        const val LEASE_SIGNED_CONTENT_FILE = "ctr-lease-3019.html"
        const val LEASE_EXPIRED_CONTENT_FILE = "ctr-lease-3020.html"
        const val LEASE_SIGNED_COPY_FILE = "ctr-lease-3019-signed.pdf"
        val LEASE_CONTENT_FILES = listOf(
            LEASE_AWAITING_CONTENT_FILE,
            LEASE_ONE_SIGNED_CONTENT_FILE,
            LEASE_SIGNED_CONTENT_FILE,
            LEASE_EXPIRED_CONTENT_FILE,
            LEASE_SIGNED_COPY_FILE,
        )
        private const val LEASE_CONTENT_DIR = "static/sandbox/contracts"

        /** The searches of the customers who visit the busy agent's own listing. */
        val OWN_LISTING_SEARCHES = listOf(VISITING_SEARCH, REQUESTING_SEARCH)
        val OTHER_MANDATES = listOf(3101L, 3102L, 3103L, 3104L, 3105L, 3106L, 3111L, 3112L)

        /** The neighbourhood of each of [OTHER_MANDATES], that of its listing. */
        private val OTHER_NEIGHBORHOODS = listOf(
            SandboxLocations.BONANJO,
            SandboxLocations.BONANJO,
            SandboxLocations.AKWA,
            SandboxLocations.BONAPRISO,
            SandboxLocations.AKWA,
            SandboxLocations.BONANJO,
            SandboxLocations.BONAPRISO,
            SandboxLocations.AKWA,
        )

        const val PUBLISHED_SALE_MANDATE = 3107L
        const val UNDER_OFFER_MANDATE = 3108L
        const val SOLD_MANDATE = 3109L
        const val RENTED_MANDATE = 3110L
        val PUBLIC_SITE_MANDATES = listOf(PUBLISHED_SALE_MANDATE, UNDER_OFFER_MANDATE, SOLD_MANDATE, RENTED_MANDATE)

        /** When each of [PUBLIC_SITE_MANDATES] was closed, in days before the start; its listing closed with it. */
        const val SOLD_DAYS_AGO = 10L
        const val RENTED_DAYS_AGO = 6L

        const val PENDING_ASSIGNMENT = 4001L
        const val SALE_ASSIGNMENT = 4002L
        const val RENTAL_ASSIGNMENT = 4003L
        const val LETTING_ASSIGNMENT = 4004L
        const val PURCHASE_ASSIGNMENT = 4005L
        const val VISITING_ASSIGNMENT = 4006L
        const val REQUESTING_ASSIGNMENT = 4007L
        const val UNSENT_ASSIGNMENT = 4008L
        const val RENEWAL_PENDING_ASSIGNMENT = 4009L
        const val RENEWABLE_ASSIGNMENT = 4010L
        const val CANCELLED_ASSIGNMENT = 4011L
        const val RENEWED_ASSIGNMENT = 4012L

        const val SALE_CONTRACT = "ctr-3002"
        const val RENTAL_CONTRACT = "ctr-3003"
        const val LETTING_CONTRACT = "ctr-3004"
        const val PURCHASE_CONTRACT = "ctr-3005"
        const val VISITING_CONTRACT = "ctr-3006"
        const val REQUESTING_CONTRACT = "ctr-3007"
        const val RENEWAL_PENDING_CONTRACT = "ctr-3009"
        const val RENEWABLE_CONTRACT = "ctr-3010"
        const val CANCELLED_CONTRACT = "ctr-3011"
        const val RENEWED_CONTRACT = "ctr-3012"
        const val PURCHASE_MANDATOR = "$PURCHASE_CONTRACT-mandator"
        const val PURCHASE_AGENT_PARTY = "$PURCHASE_CONTRACT-agent"

        /** The purchase contract's content: committed under `static/`, served by the mock without a token. */
        const val CONTRACT_CONTENT_FILE = "$PURCHASE_CONTRACT.html"
        const val CONTRACT_CONTENT_PATH = "static/sandbox/contracts/$CONTRACT_CONTENT_FILE"
        const val CONTRACT_CONTENT_URL = "http://127.0.0.1:${SandboxListings.PORT}/sandbox/contracts/$CONTRACT_CONTENT_FILE"

        /** The purchase contract's sequence in its number (`MNDT-<year>-000005`). */
        private const val PURCHASE_SEQUENCE = 5L

        /** The purchase search's budget, in [CURRENCY]. */
        const val PURCHASE_BUDGET = 60_000_000L

        /** From a contract's signature request to its deadline, in days. */
        private const val SIGNATURE_DAYS = 7L

        /** The purchase contract's deadline, in days after the start: it was sent the day before. */
        const val PURCHASE_DEADLINE_DAYS = SIGNATURE_DAYS - 1

        /**
         * When each of [OWN_LISTING_SEARCHES] was approved, in days before the start. Both are older than every other
         * mandate of the busy agent. Partner Central's *Mes mandats* shows the five newest ([UNSENT_SEARCH],
         * [RENEWAL_PENDING_SEARCH], [PURCHASE_SEARCH], [RENEWABLE_SEARCH], [APPROVED_RENTAL]) and folds the other five
         * ([APPROVED_SALE], [APPROVED_LETTING], [RENEWED_SEARCH], then these two).
         */
        const val VISITING_APPROVED_DAYS_AGO = 35L
        const val REQUESTING_APPROVED_DAYS_AGO = 40L

        /** When [UNSENT_SEARCH] and [RENEWAL_PENDING_SEARCH] were created, in days before the start. */
        private const val UNAPPROVED_CREATED_DAYS_AGO = 2L

        /** When [RENEWAL_PENDING_CONTRACT] was sent for signature, in hours before the start. */
        private const val RENEWAL_PENDING_SENT_HOURS_AGO = 3L

        /**
         * When [RENEWABLE_SEARCH] and [CANCELLED_SEARCH] were approved, in days before the start: they were created
         * [SEARCH_APPROVAL_DAYS] earlier, after Marc became a customer ([Personas.CONTRACT_PARTY_CREATED_DAYS_AGO]).
         */
        private const val RENEWABLE_APPROVED_DAYS_AGO = 7L
        private const val CANCELLED_DAYS_AGO = 1L

        /**
         * When [RENEWED_SEARCH] was approved, in days before the start: longer than any month and shorter than any two,
         * so its contract of [RENEWED_DURATION_MONTHS] has renewed exactly once whatever the start.
         */
        private const val RENEWED_APPROVED_DAYS_AGO = 34L
        private const val RENEWED_DURATION_MONTHS = 1

        /** From a search's creation, and its assignment's offer, to its approval, in days. */
        private const val SEARCH_APPROVAL_DAYS = 2L
        private const val SEARCH_COMMISSION_RATE = 10.0

        /** The assignment's life: it expires within a day of the start, so Partner Central shows it as still open. */
        const val OFFER_EXPIRES_IN_HOURS = 20L

        private const val CURRENCY = "XAF"
        private const val DURATION_MONTHS = 6
        const val SALE_PRICE = 85_000_000L

        /** The new rental's monthly rent, over [LETTING_LEASE_TERM] months. */
        const val LETTING_RENT = 240_000L
        private const val LETTING_LEASE_TERM = 12

        /** The monthly rent of the two lease mandates and their accepted Offers. */
        const val LEASE_RENT = 295_000L

        /** The draft Lease agreement's start date: this many days after the start. */
        const val LEASE_START_DAYS = 30L
        private const val LETTING_COMMISSION_RATE = 10.0
        private const val SALE_COMMISSION_RATE = 5.0
        private const val CO_BROKERAGE_RATE = 50

        /**
         * The sale's co-brokerage estimate, as the server's `CoBrokerageEstimates.of` gives it for [SALE_PRICE],
         * [SALE_COMMISSION_RATE] and [CO_BROKERAGE_RATE]: 5 % × 50 % × 85 000 000.
         */
        private const val CO_BROKERAGE_AMOUNT = 2_125_000L

        /**
         * The new rental's co-brokerage estimate, as `CoBrokerageEstimates.of` gives it on a rental's rent × lease term:
         * 10 % × 50 % × 240 000 × 12.
         */
        private const val LETTING_CO_BROKERAGE_AMOUNT = 144_000L
        private val TIME_ZONE: ZoneId = ZoneId.of("Africa/Douala")
    }

    private val agentParty: Party = personas.byKey(Personas.BUSY_AGENT)!!.party

    val customers: List<Customer> = listOf(
        customer(SELLER_CUSTOMER, "Paul", "Vendeur (démo)", "paul.vendeur@demo.invalid", "+237699000004", 1),
        customer(OWNER_CUSTOMER, "Claire", "Propriétaire (démo)", "claire.proprietaire@demo.invalid", "+237699000005", 14),
        // The contract-party persona's own party, so that the persona is this customer for every server check
        customer(personas.contractParty, "+237699000006", Personas.CONTRACT_PARTY_CREATED_DAYS_AGO),
        customer(LANDLORD_CUSTOMER, "Nadine", "Bailleur (démo)", "nadine.bailleur@demo.invalid", "+237699000007", 30),
        customer(
            VISITING_CUSTOMER,
            "Sophie",
            "Locataire (démo)",
            "sophie.locataire@demo.invalid",
            "+237699000009",
            VISITING_APPROVED_DAYS_AGO + SEARCH_APPROVAL_DAYS,
        ),
        customer(
            REQUESTING_CUSTOMER,
            "Alain",
            "Locataire (démo)",
            "alain.locataire@demo.invalid",
            "+237699000000",
            REQUESTING_APPROVED_DAYS_AGO + SEARCH_APPROVAL_DAYS,
        ),
    )

    val mandates: List<Mandate> = listOf(
        Mandate(
            id = OFFERED,
            customerId = SELLER_CUSTOMER,
            agentId = null,
            status = MandateStatus.PENDING_ASSIGNMENT,
            mandateType = MandateType.LISTING,
            listingType = ListingType.SALE,
            propertyCategory = PropertyCategory.RESIDENTIAL,
            propertyType = PropertyType.HOUSE,
            cityId = SandboxLocations.DOUALA,
            neighborhoodIds = listOf(SandboxLocations.BONAPRISO),
            rooms = "4",
            parkings = "2",
            area = 220,
            waterMeter = true,
            electricityMeter = true,
            securedFenced = true,
            price = Money(120_000_000L, CURRENCY, PeriodicityType.NONE),
            movingPeriod = MovingPeriod.WITHIN_3_MONTHS,
            comments = "Maison familiale avec jardin, proche des écoles.",
            createdAt = world.daysAgo(1),
            modifiedAt = world.hoursAgo(2),
        ),
        Mandate(
            id = APPROVED_SALE,
            customerId = OWNER_CUSTOMER,
            agentId = Personas.BUSY_AGENT_ID,
            contractId = SALE_CONTRACT,
            visitFee = Money(0, CURRENCY),
            status = MandateStatus.APPROVED,
            mandateType = MandateType.LISTING,
            listingType = ListingType.SALE,
            propertyCategory = PropertyCategory.RESIDENTIAL,
            propertyType = PropertyType.APARTMENT,
            furnitureType = FurnitureType.UNFURNISHED,
            cityId = SandboxLocations.DOUALA,
            neighborhoodIds = listOf(SandboxLocations.AKWA),
            rooms = "3",
            parkings = "1",
            area = 110,
            waterMeter = true,
            dedicatedWaterMeter = true,
            electricityMeter = true,
            dedicatedElectricityMeter = true,
            securityGuard = true,
            price = Money(SALE_PRICE, CURRENCY, PeriodicityType.NONE),
            movingPeriod = MovingPeriod.WITHIN_3_MONTHS,
            nationality = "CM",
            comments = "Appartement au 3e étage avec ascenseur.",
            createdAt = world.daysAgo(14),
            modifiedAt = world.daysAgo(12),
            approvedAt = world.daysAgo(12),
        ),
        Mandate(
            id = APPROVED_RENTAL,
            customerId = TENANT_CUSTOMER,
            agentId = Personas.BUSY_AGENT_ID,
            contractId = RENTAL_CONTRACT,
            visitFee = Money(5_000L, CURRENCY),
            status = MandateStatus.APPROVED,
            mandateType = MandateType.SEARCH,
            listingType = ListingType.RENTAL,
            propertyCategory = PropertyCategory.RESIDENTIAL,
            propertyType = PropertyType.APARTMENT,
            furnitureType = FurnitureType.FULLY_FURNISHED,
            cityId = SandboxLocations.DOUALA,
            neighborhoodIds = listOf(SandboxLocations.BONANJO),
            rooms = "2",
            parkings = "1",
            waterMeter = true,
            electricityMeter = true,
            generatorSet = true,
            price = Money(250_000L, CURRENCY, PeriodicityType.MONTHLY),
            leaseTerm = 12,
            movingPeriod = MovingPeriod.WITHIN_1_MONTH,
            nationality = "CM",
            comments = "Proche du centre des affaires, pour un couple.",
            createdAt = world.daysAgo(10),
            modifiedAt = world.daysAgo(8),
            approvedAt = world.daysAgo(8),
        ),
        Mandate(
            id = APPROVED_LETTING,
            customerId = LANDLORD_CUSTOMER,
            agentId = Personas.BUSY_AGENT_ID,
            contractId = LETTING_CONTRACT,
            visitFee = Money(5_000L, CURRENCY),
            status = MandateStatus.APPROVED,
            mandateType = MandateType.LISTING,
            listingType = ListingType.RENTAL,
            propertyCategory = PropertyCategory.RESIDENTIAL,
            propertyType = PropertyType.APARTMENT,
            furnitureType = FurnitureType.FULLY_FURNISHED,
            cityId = SandboxLocations.DOUALA,
            neighborhoodIds = listOf(SandboxLocations.BONANJO),
            rooms = "2",
            parkings = "1",
            area = 95,
            waterMeter = true,
            dedicatedWaterMeter = true,
            electricityMeter = true,
            dedicatedElectricityMeter = true,
            generatorSet = true,
            securityGuard = true,
            price = Money(LETTING_RENT, CURRENCY, PeriodicityType.MONTHLY),
            leaseTerm = LETTING_LEASE_TERM,
            movingPeriod = MovingPeriod.WITHIN_1_MONTH,
            nationality = "CM",
            comments = "Appartement meublé, propriétaire résidant à l'étranger.",
            createdAt = world.daysAgo(30),
            modifiedAt = world.daysAgo(28),
            approvedAt = world.daysAgo(28),
        ),
        Mandate(
            id = PURCHASE_SEARCH,
            customerId = TENANT_CUSTOMER,
            agentId = Personas.BUSY_AGENT_ID,
            contractId = PURCHASE_CONTRACT,
            visitFee = Money(0, CURRENCY),
            status = MandateStatus.PENDING_APPROVAL,
            mandateType = MandateType.SEARCH,
            listingType = ListingType.SALE,
            propertyCategory = PropertyCategory.RESIDENTIAL,
            propertyType = PropertyType.APARTMENT,
            cityId = SandboxLocations.DOUALA,
            neighborhoodIds = listOf(SandboxLocations.AKWA),
            rooms = "3",
            price = Money(PURCHASE_BUDGET, CURRENCY, PeriodicityType.NONE),
            movingPeriod = MovingPeriod.WITHIN_3_MONTHS,
            nationality = "CM",
            comments = "Achat d'un appartement familial de 3 chambres, proche des écoles d'Akwa.",
            createdAt = world.daysAgo(3),
            modifiedAt = world.daysAgo(1),
        ),
        rentalSearch(
            id = VISITING_SEARCH,
            customerId = VISITING_CUSTOMER,
            contractId = VISITING_CONTRACT,
            budget = 260_000L,
            comments = "Pour une personne seule, proche du quartier des affaires.",
            approvedDaysAgo = VISITING_APPROVED_DAYS_AGO,
        ),
        rentalSearch(
            id = REQUESTING_SEARCH,
            customerId = REQUESTING_CUSTOMER,
            contractId = REQUESTING_CONTRACT,
            budget = 250_000L,
            comments = "Pour un couple avec un enfant, dans un immeuble calme.",
            approvedDaysAgo = REQUESTING_APPROVED_DAYS_AGO,
        ),
        rentalSearch(
            id = UNSENT_SEARCH,
            customerId = VISITING_CUSTOMER,
            contractId = null,
            budget = 200_000L,
            comments = "Pour sa sœur, étudiante, dans une résidence sécurisée.",
            approvedDaysAgo = null,
            createdDaysAgo = UNAPPROVED_CREATED_DAYS_AGO,
            status = MandateStatus.ASSIGNED,
        ),
        rentalSearch(
            id = RENEWAL_PENDING_SEARCH,
            customerId = OWNER_CUSTOMER,
            contractId = RENEWAL_PENDING_CONTRACT,
            budget = 300_000L,
            comments = "Pour se loger après la vente de son appartement.",
            approvedDaysAgo = null,
            createdDaysAgo = UNAPPROVED_CREATED_DAYS_AGO,
            status = MandateStatus.PENDING_APPROVAL,
        ).copy(modifiedAt = world.hoursAgo(RENEWAL_PENDING_SENT_HOURS_AGO)),
        rentalSearch(
            id = RENEWABLE_SEARCH,
            customerId = TENANT_CUSTOMER,
            contractId = RENEWABLE_CONTRACT,
            budget = 220_000L,
            comments = "Pour ses parents, au rez-de-chaussée ou avec ascenseur.",
            approvedDaysAgo = RENEWABLE_APPROVED_DAYS_AGO,
        ),
        rentalSearch(
            id = CANCELLED_SEARCH,
            customerId = TENANT_CUSTOMER,
            contractId = CANCELLED_CONTRACT,
            budget = 180_000L,
            comments = "Pour un collègue en mission à Douala.",
            approvedDaysAgo = RENEWABLE_APPROVED_DAYS_AGO,
            status = MandateStatus.CANCELLED,
        ).copy(
            cancellationCode = MandateCancellationCode.CHANGE_OF_PLANS,
            closedAt = world.daysAgo(CANCELLED_DAYS_AGO),
            modifiedAt = world.daysAgo(CANCELLED_DAYS_AGO),
        ),
        rentalSearch(
            id = RENEWED_SEARCH,
            customerId = REQUESTING_CUSTOMER,
            contractId = RENEWED_CONTRACT,
            budget = 230_000L,
            comments = "Pour son frère, proche de son futur bureau.",
            approvedDaysAgo = RENEWED_APPROVED_DAYS_AGO,
        ),
    ) + OTHER_MANDATES.zip(OTHER_NEIGHBORHOODS).mapIndexed { index, (id, neighborhoodId) ->
        otherMandate(id, neighborhoodId, approvedDaysAgo = 60L + index * 5)
    } + listOf(
        otherMandate(
            PUBLISHED_SALE_MANDATE,
            SandboxLocations.BONAPRISO,
            approvedDaysAgo = 25,
            listingType = ListingType.SALE,
            propertyType = PropertyType.HOUSE,
        ),
        otherMandate(
            UNDER_OFFER_MANDATE,
            SandboxLocations.AKWA,
            approvedDaysAgo = 50,
            listingType = ListingType.SALE,
            status = MandateStatus.UNDER_OFFER,
            modifiedDaysAgo = 4,
        ),
        otherMandate(
            SOLD_MANDATE,
            SandboxLocations.BONAPRISO,
            approvedDaysAgo = 90,
            listingType = ListingType.SALE,
            propertyType = PropertyType.HOUSE,
            status = MandateStatus.CLOSED,
            closedDaysAgo = SOLD_DAYS_AGO,
        ),
        otherMandate(
            RENTED_MANDATE,
            SandboxLocations.BONANJO,
            approvedDaysAgo = 80,
            status = MandateStatus.CLOSED,
            closedDaysAgo = RENTED_DAYS_AGO,
        ),
    ) + listOf(
        leaseMandate(
            id = LEASE_EMPTY_MANDATE,
            contractId = LEASE_EMPTY_CONTRACT,
            createdDaysAgo = 8,
            approvedDaysAgo = 6,
            modifiedDaysAgo = 2,
        ),
        leaseMandate(
            id = LEASE_DRAFT_MANDATE,
            contractId = LEASE_DRAFT_CONTRACT,
            createdDaysAgo = 7,
            approvedDaysAgo = 5,
            modifiedDaysAgo = 1,
        ),
        leaseSearch(
            id = LEASE_EMPTY_SEARCH,
            createdDaysAgo = 7,
            approvedDaysAgo = 5,
            modifiedDaysAgo = 2,
        ),
        leaseSearch(
            id = LEASE_DRAFT_SEARCH,
            createdDaysAgo = 6,
            approvedDaysAgo = 4,
            modifiedDaysAgo = 1,
        ),
        leaseMandate(
            id = LEASE_AWAITING_MANDATE,
            contractId = LEASE_AWAITING_MANDATE_CONTRACT,
            createdDaysAgo = 9,
            approvedDaysAgo = 7,
            modifiedDaysAgo = 1,
        ),
        leaseMandate(
            id = LEASE_ONE_SIGNED_MANDATE,
            contractId = LEASE_ONE_SIGNED_MANDATE_CONTRACT,
            createdDaysAgo = 8,
            approvedDaysAgo = 6,
            modifiedDaysAgo = 1,
        ),
        leaseMandate(
            id = LEASE_SIGNED_MANDATE,
            contractId = LEASE_SIGNED_MANDATE_CONTRACT,
            createdDaysAgo = 7,
            approvedDaysAgo = 5,
            modifiedDaysAgo = 1,
        ),
        leaseMandate(
            id = LEASE_EXPIRED_MANDATE,
            contractId = LEASE_EXPIRED_MANDATE_CONTRACT,
            createdDaysAgo = 10,
            approvedDaysAgo = 8,
            modifiedDaysAgo = 2,
        ),
        leaseSearch(
            id = LEASE_AWAITING_SEARCH,
            createdDaysAgo = 8,
            approvedDaysAgo = 6,
            modifiedDaysAgo = 2,
        ),
        leaseSearch(
            id = LEASE_ONE_SIGNED_SEARCH,
            createdDaysAgo = 7,
            approvedDaysAgo = 5,
            modifiedDaysAgo = 1,
        ),
        leaseSearch(
            id = LEASE_SIGNED_SEARCH,
            createdDaysAgo = 6,
            approvedDaysAgo = 4,
            modifiedDaysAgo = 1,
        ),
        leaseSearch(
            id = LEASE_EXPIRED_SEARCH,
            createdDaysAgo = 9,
            approvedDaysAgo = 7,
            modifiedDaysAgo = 2,
        ),
        leaseMandate(
            id = LEASE_CANCELLED_MANDATE,
            contractId = LEASE_CANCELLED_MANDATE_CONTRACT,
            createdDaysAgo = 12,
            approvedDaysAgo = 10,
            modifiedDaysAgo = 1,
        ),
        leaseSearch(
            id = LEASE_CANCELLED_SEARCH,
            createdDaysAgo = 11,
            approvedDaysAgo = 9,
            modifiedDaysAgo = 1,
        ),
        closedMandate(
            id = CLOSED_SALE,
            customerId = VISITING_CUSTOMER,
            contractId = CLOSED_SALE_CONTRACT,
            mandateType = MandateType.SEARCH,
            listingType = ListingType.SALE,
            price = 250_000_000L,
            neighborhoodId = SandboxLocations.BONAPRISO,
            createdDaysAgo = 12,
            approvedDaysAgo = 10,
            closedDaysAgo = 2,
            finalPrice = 240_000_000L,
            dealOfferId = SandboxVisitsAndOffers.CLOSED_SALE_OFFER,
            earnedCommission = EarnedCommission(
                rate = 5.0,
                commission = Money(12_000_000L, CURRENCY),
                base = Money(240_000_000L, CURRENCY),
                earned = Money(12_000_000L, CURRENCY),
            ),
        ),
        closedMandate(
            id = CLOSED_SAME_AGENT_LISTING,
            customerId = OWNER_CUSTOMER,
            contractId = CLOSED_SAME_AGENT_CONTRACT,
            mandateType = MandateType.LISTING,
            listingType = ListingType.SALE,
            price = 250_000_000L,
            neighborhoodId = SandboxLocations.BONAPRISO,
            createdDaysAgo = 12,
            approvedDaysAgo = 10,
            closedDaysAgo = 2,
            finalPrice = 240_000_000L,
            dealOfferId = SandboxVisitsAndOffers.CLOSED_SALE_OFFER,
            earnedCommission = EarnedCommission(
                rate = 5.0,
                commission = Money(12_000_000L, CURRENCY),
                base = Money(240_000_000L, CURRENCY),
                earned = Money(12_000_000L, CURRENCY),
            ),
        ),
        closedMandate(
            id = CLOSED_CO_BROKERED_LISTING,
            customerId = LANDLORD_CUSTOMER,
            contractId = CLOSED_CO_BROKERED_CONTRACT,
            mandateType = MandateType.LISTING,
            listingType = ListingType.RENTAL,
            price = 300_000L,
            leaseTerm = 12,
            neighborhoodId = SandboxLocations.BONANJO,
            createdDaysAgo = 25,
            approvedDaysAgo = 20,
            closedDaysAgo = 3,
            finalPrice = 300_000L,
            dealOfferId = SandboxVisitsAndOffers.CLOSED_CO_BROKERED_OFFER,
            earnedCommission = EarnedCommission(
                rate = 8.33,
                commission = Money(300_000L, CURRENCY),
                base = Money(3_600_000L, CURRENCY),
                leaseTerm = 12,
                coBrokerageRate = CO_BROKERAGE_RATE,
                coBrokerageShare = Money(150_000L, CURRENCY),
                earned = Money(150_000L, CURRENCY),
            ),
        ),
        closedMandate(
            id = CLOSED_CO_BROKERED_SEARCH,
            customerId = TENANT_CUSTOMER,
            contractId = null,
            mandateType = MandateType.SEARCH,
            listingType = ListingType.RENTAL,
            price = 300_000L,
            leaseTerm = 12,
            neighborhoodId = SandboxLocations.BONANJO,
            agentId = SandboxListings.OTHER_AGENT_ID,
            createdDaysAgo = 9,
            approvedDaysAgo = 8,
            closedDaysAgo = 3,
            finalPrice = 300_000L,
            dealOfferId = SandboxVisitsAndOffers.CLOSED_CO_BROKERED_OFFER,
            earnedCommission = EarnedCommission(
                rate = 8.33,
                commission = Money(300_000L, CURRENCY),
                base = Money(3_600_000L, CURRENCY),
                leaseTerm = 12,
                coBrokerageRate = CO_BROKERAGE_RATE,
                coBrokerageShare = Money(150_000L, CURRENCY),
                earned = Money(450_000L, CURRENCY),
            ),
        ),
        closedMandate(
            id = CLOSED_NO_RATE_LISTING,
            customerId = LANDLORD_CUSTOMER,
            contractId = null,
            mandateType = MandateType.LISTING,
            listingType = ListingType.RENTAL,
            price = 180_000L,
            leaseTerm = 12,
            neighborhoodId = SandboxLocations.AKWA,
            createdDaysAgo = 26,
            approvedDaysAgo = 24,
            closedDaysAgo = 4,
            finalPrice = 180_000L,
            dealOfferId = SandboxVisitsAndOffers.CLOSED_NO_RATE_OFFER,
            earnedCommission = null,
        ),
        closedMandate(
            id = CLOSED_NO_RATE_SEARCH,
            customerId = TENANT_CUSTOMER,
            contractId = null,
            mandateType = MandateType.SEARCH,
            listingType = ListingType.RENTAL,
            price = 180_000L,
            leaseTerm = 12,
            neighborhoodId = SandboxLocations.AKWA,
            agentId = SandboxListings.OTHER_AGENT_ID,
            createdDaysAgo = 8,
            approvedDaysAgo = 7,
            closedDaysAgo = 4,
            finalPrice = 180_000L,
            dealOfferId = SandboxVisitsAndOffers.CLOSED_NO_RATE_OFFER,
            earnedCommission = EarnedCommission(
                rate = 8.33,
                commission = Money(180_000L, CURRENCY),
                base = Money(2_160_000L, CURRENCY),
                leaseTerm = 12,
                coBrokerageRate = CO_BROKERAGE_RATE,
                earned = Money(180_000L, CURRENCY),
            ),
        ),
        closedMandate(
            id = CLOSED_RENTAL,
            customerId = VISITING_CUSTOMER,
            contractId = CLOSED_RENTAL_CONTRACT,
            mandateType = MandateType.SEARCH,
            listingType = ListingType.RENTAL,
            price = 200_000L,
            leaseTerm = 12,
            neighborhoodId = SandboxLocations.BONANJO,
            createdDaysAgo = 30,
            approvedDaysAgo = 25,
            closedDaysAgo = 5,
            finalPrice = 245_000L,
            dealOfferId = SandboxVisitsAndOffers.CLOSED_RENTAL_OFFER,
            earnedCommission = EarnedCommission(
                rate = 8.33,
                commission = Money(245_000L, CURRENCY),
                base = Money(2_940_000L, CURRENCY),
                leaseTerm = 12,
                coBrokerageRate = CO_BROKERAGE_RATE,
                coBrokerageShare = Money(147_000L, CURRENCY),
                earned = Money(392_000L, CURRENCY),
            ),
        ),
        closedMandate(
            id = CLOSED_RENTAL_LISTING,
            customerId = REQUESTING_CUSTOMER,
            contractId = null,
            mandateType = MandateType.LISTING,
            listingType = ListingType.RENTAL,
            price = 245_000L,
            leaseTerm = 12,
            neighborhoodId = SandboxLocations.BONANJO,
            agentId = SandboxListings.OTHER_AGENT_ID,
            createdDaysAgo = 32,
            approvedDaysAgo = 28,
            closedDaysAgo = 5,
            finalPrice = 245_000L,
            dealOfferId = SandboxVisitsAndOffers.CLOSED_RENTAL_OFFER,
            earnedCommission = EarnedCommission(
                rate = 10.0,
                commission = Money(294_000L, CURRENCY),
                base = Money(2_940_000L, CURRENCY),
                leaseTerm = 12,
                coBrokerageRate = CO_BROKERAGE_RATE,
                coBrokerageShare = Money(147_000L, CURRENCY),
                earned = Money(147_000L, CURRENCY),
            ),
        ),
    )

    val assignments: List<Assignment> = listOf(
        Assignment(
            id = PENDING_ASSIGNMENT,
            mandateId = OFFERED,
            agentId = Personas.BUSY_AGENT_ID,
            status = AssignmentStatus.PENDING,
            score = 0.92,
            createdAt = world.hoursAgo(2),
            modifiedAt = world.hoursAgo(2),
            expiresAt = world.hoursFromNow(OFFER_EXPIRES_IN_HOURS),
        ),
        accepted(SALE_ASSIGNMENT, APPROVED_SALE, offeredDaysAgo = 14),
        accepted(RENTAL_ASSIGNMENT, APPROVED_RENTAL, offeredDaysAgo = 10),
        accepted(LETTING_ASSIGNMENT, APPROVED_LETTING, offeredDaysAgo = 30),
        accepted(PURCHASE_ASSIGNMENT, PURCHASE_SEARCH, offeredDaysAgo = 3),
        accepted(VISITING_ASSIGNMENT, VISITING_SEARCH, offeredDaysAgo = VISITING_APPROVED_DAYS_AGO + SEARCH_APPROVAL_DAYS),
        accepted(REQUESTING_ASSIGNMENT, REQUESTING_SEARCH, offeredDaysAgo = REQUESTING_APPROVED_DAYS_AGO + SEARCH_APPROVAL_DAYS),
        accepted(UNSENT_ASSIGNMENT, UNSENT_SEARCH, offeredDaysAgo = UNAPPROVED_CREATED_DAYS_AGO),
        accepted(RENEWAL_PENDING_ASSIGNMENT, RENEWAL_PENDING_SEARCH, offeredDaysAgo = UNAPPROVED_CREATED_DAYS_AGO),
        accepted(RENEWABLE_ASSIGNMENT, RENEWABLE_SEARCH, offeredDaysAgo = RENEWABLE_APPROVED_DAYS_AGO + SEARCH_APPROVAL_DAYS),
        accepted(CANCELLED_ASSIGNMENT, CANCELLED_SEARCH, offeredDaysAgo = RENEWABLE_APPROVED_DAYS_AGO + SEARCH_APPROVAL_DAYS),
        accepted(RENEWED_ASSIGNMENT, RENEWED_SEARCH, offeredDaysAgo = RENEWED_APPROVED_DAYS_AGO + SEARCH_APPROVAL_DAYS),
        accepted(LEASE_EMPTY_ASSIGNMENT, LEASE_EMPTY_MANDATE, offeredDaysAgo = 8),
        accepted(LEASE_DRAFT_ASSIGNMENT, LEASE_DRAFT_MANDATE, offeredDaysAgo = 7),
        accepted(LEASE_AWAITING_ASSIGNMENT, LEASE_AWAITING_MANDATE, offeredDaysAgo = 9),
        accepted(LEASE_ONE_SIGNED_ASSIGNMENT, LEASE_ONE_SIGNED_MANDATE, offeredDaysAgo = 8),
        accepted(LEASE_SIGNED_ASSIGNMENT, LEASE_SIGNED_MANDATE, offeredDaysAgo = 7),
        accepted(LEASE_EXPIRED_ASSIGNMENT, LEASE_EXPIRED_MANDATE, offeredDaysAgo = 10),
        accepted(LEASE_CANCELLED_ASSIGNMENT, LEASE_CANCELLED_MANDATE, offeredDaysAgo = 12),
        accepted(CLOSED_SALE_ASSIGNMENT, CLOSED_SALE, offeredDaysAgo = 12),
        accepted(CLOSED_SAME_AGENT_ASSIGNMENT, CLOSED_SAME_AGENT_LISTING, offeredDaysAgo = 12),
        accepted(CLOSED_CO_BROKERED_ASSIGNMENT, CLOSED_CO_BROKERED_LISTING, offeredDaysAgo = 25),
        accepted(CLOSED_RENTAL_ASSIGNMENT, CLOSED_RENTAL, offeredDaysAgo = 30),
    )

    /** The SHA-256 (lowercase hex) of [CONTRACT_CONTENT_PATH]'s bytes, as the e-signature portal hashes what it shows. */
    val contractContentHash: String = HexFormat.of().formatHex(
        MessageDigest.getInstance("SHA-256").digest(ClassPathResource(CONTRACT_CONTENT_PATH).contentAsByteArray),
    )

    /** The hashes of the served contract files by contract id. */
    private val contentHashes: Map<String, String> = mapOf(
        PURCHASE_CONTRACT to contractContentHash,
        LEASE_AWAITING_CONTRACT to hashResource("$LEASE_CONTENT_DIR/$LEASE_AWAITING_CONTENT_FILE"),
        LEASE_ONE_SIGNED_CONTRACT to hashResource("$LEASE_CONTENT_DIR/$LEASE_ONE_SIGNED_CONTENT_FILE"),
        LEASE_EXPIRED_CONTRACT to hashResource("$LEASE_CONTENT_DIR/$LEASE_EXPIRED_CONTENT_FILE"),
    )

    val contracts: List<Contract> = listOf(
        contract(
            id = SALE_CONTRACT,
            sequence = APPROVED_SALE,
            type = ContractType.SALE_LISTING,
            customerId = OWNER_CUSTOMER,
            commissionRate = SALE_COMMISSION_RATE,
            signedDaysAgo = 12,
        ),
        contract(
            id = RENTAL_CONTRACT,
            sequence = APPROVED_RENTAL,
            type = ContractType.SEARCH,
            customerId = TENANT_CUSTOMER,
            commissionRate = SEARCH_COMMISSION_RATE,
            signedDaysAgo = 8,
        ),
        contract(
            id = LETTING_CONTRACT,
            sequence = APPROVED_LETTING,
            type = ContractType.LISTING,
            customerId = LANDLORD_CUSTOMER,
            commissionRate = LETTING_COMMISSION_RATE,
            signedDaysAgo = 28,
        ),
        pendingContract(
            id = PURCHASE_CONTRACT,
            sequence = PURCHASE_SEQUENCE,
            type = ContractType.SALE_SEARCH,
            customerId = TENANT_CUSTOMER,
            commissionRate = SALE_COMMISSION_RATE,
            requestedAt = world.daysAgo(1),
            contentUrl = CONTRACT_CONTENT_URL,
        ),
        contract(
            id = VISITING_CONTRACT,
            sequence = VISITING_SEARCH,
            type = ContractType.SEARCH,
            customerId = VISITING_CUSTOMER,
            commissionRate = SEARCH_COMMISSION_RATE,
            signedDaysAgo = VISITING_APPROVED_DAYS_AGO,
        ),
        contract(
            id = REQUESTING_CONTRACT,
            sequence = REQUESTING_SEARCH,
            type = ContractType.SEARCH,
            customerId = REQUESTING_CUSTOMER,
            commissionRate = SEARCH_COMMISSION_RATE,
            signedDaysAgo = REQUESTING_APPROVED_DAYS_AGO,
        ),
        pendingContract(
            id = RENEWAL_PENDING_CONTRACT,
            sequence = RENEWAL_PENDING_SEARCH,
            type = ContractType.SEARCH,
            customerId = OWNER_CUSTOMER,
            commissionRate = SEARCH_COMMISSION_RATE,
            requestedAt = world.hoursAgo(RENEWAL_PENDING_SENT_HOURS_AGO),
            autoRenewal = true,
        ),
        contract(
            id = RENEWABLE_CONTRACT,
            sequence = RENEWABLE_SEARCH,
            type = ContractType.SEARCH,
            customerId = TENANT_CUSTOMER,
            commissionRate = SEARCH_COMMISSION_RATE,
            signedDaysAgo = RENEWABLE_APPROVED_DAYS_AGO,
            autoRenewal = true,
        ),
        contract(
            id = CANCELLED_CONTRACT,
            sequence = CANCELLED_SEARCH,
            type = ContractType.SEARCH,
            customerId = TENANT_CUSTOMER,
            commissionRate = SEARCH_COMMISSION_RATE,
            signedDaysAgo = RENEWABLE_APPROVED_DAYS_AGO,
            autoRenewal = true,
        ).copy(status = ContractStatus.CANCELLED, renewalEnded = true),
        contract(
            id = RENEWED_CONTRACT,
            sequence = RENEWED_SEARCH,
            type = ContractType.SEARCH,
            customerId = REQUESTING_CUSTOMER,
            commissionRate = SEARCH_COMMISSION_RATE,
            signedDaysAgo = RENEWED_APPROVED_DAYS_AGO,
            durationMonths = RENEWED_DURATION_MONTHS,
            autoRenewal = true,
            renewals = 1,
        ),
        contract(
            id = LEASE_EMPTY_CONTRACT,
            sequence = LEASE_EMPTY_MANDATE,
            type = ContractType.LISTING,
            customerId = LANDLORD_CUSTOMER,
            commissionRate = LETTING_COMMISSION_RATE,
            signedDaysAgo = 6,
        ),
        contract(
            id = LEASE_DRAFT_CONTRACT,
            sequence = LEASE_DRAFT_MANDATE,
            type = ContractType.LISTING,
            customerId = LANDLORD_CUSTOMER,
            commissionRate = LETTING_COMMISSION_RATE,
            signedDaysAgo = 5,
        ),
        leaseContract(),
        contract(
            id = LEASE_AWAITING_MANDATE_CONTRACT,
            sequence = LEASE_AWAITING_MANDATE,
            type = ContractType.LISTING,
            customerId = LANDLORD_CUSTOMER,
            commissionRate = LETTING_COMMISSION_RATE,
            signedDaysAgo = 7,
        ),
        contract(
            id = LEASE_ONE_SIGNED_MANDATE_CONTRACT,
            sequence = LEASE_ONE_SIGNED_MANDATE,
            type = ContractType.LISTING,
            customerId = LANDLORD_CUSTOMER,
            commissionRate = LETTING_COMMISSION_RATE,
            signedDaysAgo = 6,
        ),
        contract(
            id = LEASE_SIGNED_MANDATE_CONTRACT,
            sequence = LEASE_SIGNED_MANDATE,
            type = ContractType.LISTING,
            customerId = LANDLORD_CUSTOMER,
            commissionRate = LETTING_COMMISSION_RATE,
            signedDaysAgo = 5,
        ),
        contract(
            id = LEASE_EXPIRED_MANDATE_CONTRACT,
            sequence = LEASE_EXPIRED_MANDATE,
            type = ContractType.LISTING,
            customerId = LANDLORD_CUSTOMER,
            commissionRate = LETTING_COMMISSION_RATE,
            signedDaysAgo = 8,
        ),
        contract(
            id = LEASE_CANCELLED_MANDATE_CONTRACT,
            sequence = LEASE_CANCELLED_MANDATE,
            type = ContractType.LISTING,
            customerId = LANDLORD_CUSTOMER,
            commissionRate = LETTING_COMMISSION_RATE,
            signedDaysAgo = 10,
        ),
        signingLeaseContract(
            id = LEASE_AWAITING_CONTRACT,
            sequence = 2,
            status = ContractStatus.PENDING_SIGNATURE,
            mandateId = LEASE_AWAITING_MANDATE,
            offerId = SandboxVisitsAndOffers.LEASE_AWAITING_OFFER,
            contentFile = LEASE_AWAITING_CONTENT_FILE,
            createdAt = world.daysAgo(1),
            requestedAt = world.daysAgo(1),
            deadline = world.daysFromNow(6),
            ownerIdNumber = "FICTIF-000101",
            renterIdNumber = "FICTIF-000102",
        ),
        signingLeaseContract(
            id = LEASE_ONE_SIGNED_CONTRACT,
            sequence = 3,
            status = ContractStatus.PENDING_SIGNATURE,
            mandateId = LEASE_ONE_SIGNED_MANDATE,
            offerId = SandboxVisitsAndOffers.LEASE_ONE_SIGNED_OFFER,
            contentFile = LEASE_ONE_SIGNED_CONTENT_FILE,
            autoRenewal = true,
            createdAt = world.daysAgo(1),
            requestedAt = world.daysAgo(1),
            deadline = world.daysFromNow(6),
            ownerSignedAt = world.daysAgo(1),
            ownerIdNumber = "FICTIF-000103",
            renterIdNumber = "FICTIF-000104",
        ),
        signingLeaseContract(
            id = LEASE_SIGNED_CONTRACT,
            sequence = 4,
            status = ContractStatus.SIGNED,
            mandateId = LEASE_SIGNED_MANDATE,
            offerId = SandboxVisitsAndOffers.LEASE_SIGNED_OFFER,
            contentFile = LEASE_SIGNED_CONTENT_FILE,
            signedCopyFile = LEASE_SIGNED_COPY_FILE,
            autoRenewal = true,
            createdAt = world.daysAgo(5),
            requestedAt = world.daysAgo(5),
            deadline = world.daysAgo(2),
            ownerSignedAt = world.daysAgo(4),
            renterSignedAt = world.daysAgo(3),
            signedAt = world.daysAgo(3),
            validFrom = world.daysAgo(3),
            validUntil = plusMonths(world.daysAgo(3), LETTING_LEASE_TERM),
            ownerIdNumber = "FICTIF-000105",
            renterIdNumber = "FICTIF-000106",
        ),
        signingLeaseContract(
            id = LEASE_EXPIRED_CONTRACT,
            sequence = 5,
            status = ContractStatus.EXPIRED,
            mandateId = LEASE_EXPIRED_MANDATE,
            offerId = SandboxVisitsAndOffers.LEASE_EXPIRED_OFFER,
            contentFile = LEASE_EXPIRED_CONTENT_FILE,
            createdAt = world.daysAgo(8),
            requestedAt = world.daysAgo(8),
            deadline = world.daysAgo(1),
            ownerIdNumber = "FICTIF-000107",
            renterIdNumber = "FICTIF-000108",
        ),
        cancelledLeaseContract(),
        contract(
            id = CLOSED_SALE_CONTRACT,
            sequence = CLOSED_SALE,
            type = ContractType.SALE_SEARCH,
            customerId = VISITING_CUSTOMER,
            commissionRate = SALE_COMMISSION_RATE,
            signedDaysAgo = 10,
        ).copy(renewalEnded = true),
        contract(
            id = CLOSED_SAME_AGENT_CONTRACT,
            sequence = CLOSED_SAME_AGENT_LISTING,
            type = ContractType.SALE_LISTING,
            customerId = OWNER_CUSTOMER,
            commissionRate = SALE_COMMISSION_RATE,
            signedDaysAgo = 10,
        ).copy(renewalEnded = true),
        contract(
            id = CLOSED_CO_BROKERED_CONTRACT,
            sequence = CLOSED_CO_BROKERED_LISTING,
            type = ContractType.LISTING,
            customerId = LANDLORD_CUSTOMER,
            commissionRate = 8.33,
            signedDaysAgo = 20,
            durationMonths = 12,
        ).copy(renewalEnded = true),
        contract(
            id = CLOSED_RENTAL_CONTRACT,
            sequence = CLOSED_RENTAL,
            type = ContractType.SEARCH,
            customerId = VISITING_CUSTOMER,
            commissionRate = 8.33,
            signedDaysAgo = 30,
            durationMonths = 12,
        ).copy(renewalEnded = true),
    )

    private val ownerships: Map<Long, OwnershipVerification> = listOf(APPROVED_SALE, APPROVED_LETTING).associateWith {
        OwnershipVerification(
            status = OwnershipVerificationStatus.VERIFIED,
            location = OwnershipLocation(
                mandateCity = "Douala",
                documentLocality = "Douala",
                status = OwnershipLocationStatus.MATCH,
            ),
        )
    }

    private val coBrokerages: Map<Long, CoBrokerage> = mapOf(
        APPROVED_SALE to CoBrokerage(
            rate = CO_BROKERAGE_RATE,
            amount = Money(CO_BROKERAGE_AMOUNT, CURRENCY),
            base = Money(SALE_PRICE, CURRENCY),
        ),
        APPROVED_LETTING to CoBrokerage(
            rate = CO_BROKERAGE_RATE,
            amount = Money(LETTING_CO_BROKERAGE_AMOUNT, CURRENCY),
            base = Money(LETTING_RENT * LETTING_LEASE_TERM, CURRENCY),
        ),
        CLOSED_SAME_AGENT_LISTING to CoBrokerage(rate = CO_BROKERAGE_RATE),
        CLOSED_CO_BROKERED_LISTING to CoBrokerage(
            rate = CO_BROKERAGE_RATE,
            amount = Money(150_000L, CURRENCY),
            base = Money(3_600_000L, CURRENCY),
        ),
        CLOSED_NO_RATE_LISTING to CoBrokerage(rate = CO_BROKERAGE_RATE),
    )

    /** The owner check of a LISTING mandate; null for any other. */
    fun ownership(mandateId: Long): OwnershipVerification? = ownerships[mandateId]

    /** The co-brokerage share of a LISTING mandate; null for any other. */
    fun coBrokerage(mandateId: Long): CoBrokerage? = coBrokerages[mandateId]

    fun summary(mandate: Mandate): MandateSummary = MandateSummary(
        id = mandate.id,
        customerId = mandate.customerId,
        agentId = mandate.agentId,
        status = mandate.status,
        mandateType = mandate.mandateType,
        listingType = mandate.listingType,
        propertyCategory = mandate.propertyCategory,
        propertyType = mandate.propertyType,
        cityId = mandate.cityId,
        neighborhoodIds = mandate.neighborhoodIds,
        furnitureType = mandate.furnitureType,
        rooms = mandate.rooms,
        parkings = mandate.parkings,
        area = mandate.area,
        waterMeter = mandate.waterMeter,
        dedicatedWaterMeter = mandate.dedicatedWaterMeter,
        waterTank = mandate.waterTank,
        waterWell = mandate.waterWell,
        electricityMeter = mandate.electricityMeter,
        dedicatedElectricityMeter = mandate.dedicatedElectricityMeter,
        generatorSet = mandate.generatorSet,
        solarPanel = mandate.solarPanel,
        roadPaved = mandate.roadPaved,
        trackAccessibleByCar = mandate.trackAccessibleByCar,
        trackInaccessibleByCar = mandate.trackInaccessibleByCar,
        securedFenced = mandate.securedFenced,
        securityGuard = mandate.securityGuard,
        videoSurveillance = mandate.videoSurveillance,
        price = mandate.price,
        movingPeriod = mandate.movingPeriod,
        availableFrom = mandate.availableFrom,
        expat = mandate.expat,
        contractId = mandate.contractId,
        closedAt = mandate.closedAt,
        createdAt = mandate.createdAt,
        modifiedAt = mandate.modifiedAt,
    )

    /** The SHA-256 of [contract]'s content, or null for a contract the world serves no content of. */
    fun contentHash(contract: Contract): String? = contentHashes[contract.id]

    fun summary(contract: Contract): ContractSummary = ContractSummary(
        id = contract.id,
        number = contract.number,
        type = contract.type,
        status = contract.status,
        createdAt = contract.createdAt,
        durationMonths = contract.durationMonths,
        signatureRequestedAt = contract.signatureRequestedAt,
        signatureDeadline = contract.signatureDeadline,
        validFrom = contract.validFrom,
        validUntil = contract.validUntil,
        signedAt = contract.signedAt,
    )

    fun summary(assignment: Assignment): AssignmentSummary = AssignmentSummary(
        id = assignment.id,
        mandateId = assignment.mandateId,
        agentId = assignment.agentId,
        status = assignment.status,
        score = assignment.score,
        createdAt = assignment.createdAt,
        modifiedAt = assignment.modifiedAt,
        expiresAt = assignment.expiresAt,
    )

    /** A rental listing mandate under offer of the busy agent (owner [LANDLORD_CUSTOMER]), signed. */
    private fun leaseMandate(
        id: Long,
        contractId: String,
        createdDaysAgo: Long,
        approvedDaysAgo: Long,
        modifiedDaysAgo: Long,
    ) = Mandate(
        id = id,
        customerId = LANDLORD_CUSTOMER,
        agentId = Personas.BUSY_AGENT_ID,
        contractId = contractId,
        visitFee = Money(5_000L, CURRENCY),
        status = MandateStatus.UNDER_OFFER,
        mandateType = MandateType.LISTING,
        listingType = ListingType.RENTAL,
        propertyCategory = PropertyCategory.RESIDENTIAL,
        propertyType = PropertyType.APARTMENT,
        furnitureType = FurnitureType.FULLY_FURNISHED,
        cityId = SandboxLocations.DOUALA,
        neighborhoodIds = listOf(SandboxLocations.BONANJO),
        rooms = "3",
        parkings = "1",
        area = 115,
        waterMeter = true,
        dedicatedWaterMeter = true,
        electricityMeter = true,
        dedicatedElectricityMeter = true,
        generatorSet = true,
        securityGuard = true,
        price = Money(LEASE_RENT, CURRENCY, PeriodicityType.MONTHLY),
        leaseTerm = LETTING_LEASE_TERM,
        securityDeposit = 3,
        advanceRent = 2,
        movingPeriod = MovingPeriod.WITHIN_1_MONTH,
        nationality = "CM",
        comments = "Appartement meublé, propriétaire résidant à l'étranger.",
        createdAt = world.daysAgo(createdDaysAgo),
        modifiedAt = world.daysAgo(modifiedDaysAgo),
        approvedAt = world.daysAgo(approvedDaysAgo),
    )

    /** The Renter's ([TENANT_CUSTOMER]) rental search parked under offer: the accepted Offer's search mandate. */
    private fun leaseSearch(
        id: Long,
        createdDaysAgo: Long,
        approvedDaysAgo: Long,
        modifiedDaysAgo: Long,
    ) = Mandate(
        id = id,
        customerId = TENANT_CUSTOMER,
        agentId = SandboxListings.OTHER_AGENT_ID,
        visitFee = Money(5_000L, CURRENCY),
        status = MandateStatus.UNDER_OFFER,
        mandateType = MandateType.SEARCH,
        listingType = ListingType.RENTAL,
        propertyCategory = PropertyCategory.RESIDENTIAL,
        propertyType = PropertyType.APARTMENT,
        furnitureType = FurnitureType.FULLY_FURNISHED,
        cityId = SandboxLocations.DOUALA,
        neighborhoodIds = listOf(SandboxLocations.BONANJO),
        rooms = "3",
        parkings = "1",
        waterMeter = true,
        electricityMeter = true,
        generatorSet = true,
        price = Money(LEASE_RENT, CURRENCY, PeriodicityType.MONTHLY),
        leaseTerm = LETTING_LEASE_TERM,
        movingPeriod = MovingPeriod.WITHIN_1_MONTH,
        nationality = "CM",
        comments = "Pour un appartement meublé de 3 chambres à Bonanjo.",
        createdAt = world.daysAgo(createdDaysAgo),
        modifiedAt = world.daysAgo(modifiedDaysAgo),
        approvedAt = world.daysAgo(approvedDaysAgo),
    )

    /** The draft Lease agreement of [LEASE_DRAFT_MANDATE]'s accepted Offer (9004): Owner, Renter and Agent parties. */
    private fun leaseContract(): Contract {
        val year = world.startedAt.atZone(TIME_ZONE).year
        val owner = customers.single { it.id == LANDLORD_CUSTOMER }.party
        val renter = customers.single { it.id == TENANT_CUSTOMER }.party
        val startDate = world.startedAt.atZone(TIME_ZONE).toLocalDate().plusDays(LEASE_START_DAYS)
        return Contract(
            id = LEASE_CONTRACT,
            number = "BAIL-%d-%06d".format(year, 1),
            type = ContractType.LEASE_AGREEMENT,
            status = ContractStatus.DRAFT,
            parties = listOf(
                ContractParty(
                    id = "$LEASE_CONTRACT-owner",
                    role = ContractPartyRole.OWNER,
                    partyId = owner.id,
                    legalName = "${owner.firstName} ${owner.lastName}",
                    legalEmail = owner.email,
                    signatureRequired = true,
                    signed = false,
                ),
                ContractParty(
                    id = "$LEASE_CONTRACT-renter",
                    role = ContractPartyRole.RENTER,
                    partyId = renter.id,
                    legalName = "${renter.firstName} ${renter.lastName}",
                    legalEmail = renter.email,
                    signatureRequired = true,
                    signed = false,
                ),
                ContractParty(
                    id = "$LEASE_CONTRACT-agent",
                    role = ContractPartyRole.AGENT,
                    partyId = agentParty.id,
                    legalName = "${agentParty.firstName} ${agentParty.lastName}",
                    legalEmail = agentParty.email,
                    signatureRequired = false,
                    signed = false,
                ),
            ),
            createdAt = world.daysAgo(1),
            durationMonths = LETTING_LEASE_TERM,
            autoRenewal = false,
            mandateId = LEASE_DRAFT_MANDATE,
            offerId = SandboxVisitsAndOffers.LEASE_DRAFT_OFFER,
            leaseAgreement = LeaseAgreement(
                leaseStartDate = startDate,
                ownerIdType = ProofOfIdentityType.NATIONAL_ID,
                ownerIdNumber = "FICTIF-000001",
                renterIdType = ProofOfIdentityType.PASSPORT,
                renterIdNumber = "FICTIF-000002",
                permittedUse = "Habitation principale",
                restrictions = "Aucun commerce ni activité professionnelle dans le bien.",
                taxesBearer = LeaseChargeBearer.RENTER,
                upkeepBearer = LeaseChargeBearer.RENTER,
                structureBearer = LeaseChargeBearer.OWNER,
                alterationsBearer = LeaseChargeBearer.RENTER,
                utilitiesBearer = LeaseChargeBearer.RENTER,
                specialConditions = "Entretien du jardin à la charge du locataire (démo).",
            ),
        )
    }

    private fun customer(
        id: Long,
        firstName: String,
        lastName: String,
        email: String,
        whatsapp: String,
        createdDaysAgo: Long,
    ) = customer(
        Party(
            id = id,
            firstName = firstName,
            lastName = lastName,
            email = email,
            kycStatus = KycStatus.UNKNOWN,
            createdAt = world.daysAgo(createdDaysAgo),
            modifiedAt = world.daysAgo(createdDaysAgo),
        ),
        whatsapp,
        createdDaysAgo,
    )

    private fun customer(party: Party, whatsapp: String, createdDaysAgo: Long) = Customer(
        id = party.id,
        party = party,
        whatsappNumber = whatsapp,
        createdAt = world.daysAgo(createdDaysAgo),
        modifiedAt = world.daysAgo(createdDaysAgo),
    )

    /**
     * A customer's search of a furnished two-bedroom apartment to rent in Bonanjo, by the busy agent: signed
     * [approvedDaysAgo], or not approved yet when it is null, its last change then its assignment's acceptance.
     */
    private fun rentalSearch(
        id: Long,
        customerId: Long,
        contractId: String?,
        budget: Long,
        comments: String,
        approvedDaysAgo: Long?,
        createdDaysAgo: Long = approvedDaysAgo!! + SEARCH_APPROVAL_DAYS,
        status: MandateStatus = MandateStatus.APPROVED,
    ) = Mandate(
        id = id,
        customerId = customerId,
        agentId = Personas.BUSY_AGENT_ID,
        contractId = contractId,
        visitFee = Money(5_000L, CURRENCY),
        status = status,
        mandateType = MandateType.SEARCH,
        listingType = ListingType.RENTAL,
        propertyCategory = PropertyCategory.RESIDENTIAL,
        propertyType = PropertyType.APARTMENT,
        furnitureType = FurnitureType.FULLY_FURNISHED,
        cityId = SandboxLocations.DOUALA,
        neighborhoodIds = listOf(SandboxLocations.BONANJO),
        rooms = "2",
        parkings = "1",
        waterMeter = true,
        electricityMeter = true,
        generatorSet = true,
        price = Money(budget, CURRENCY, PeriodicityType.MONTHLY),
        leaseTerm = 12,
        movingPeriod = MovingPeriod.WITHIN_3_MONTHS,
        nationality = "CM",
        comments = comments,
        createdAt = world.daysAgo(createdDaysAgo),
        modifiedAt = world.daysAgo(approvedDaysAgo ?: (createdDaysAgo - 1)),
        approvedAt = approvedDaysAgo?.let { world.daysAgo(it) },
    )

    /**
     * One of the other agent's listing mandates in Douala, approved [approvedDaysAgo], an apartment to rent unless
     * given: no customer, no contract in the world. A closed one was closed [closedDaysAgo], its last change.
     */
    private fun otherMandate(
        id: Long,
        neighborhoodId: Long,
        approvedDaysAgo: Long,
        listingType: ListingType = ListingType.RENTAL,
        propertyType: PropertyType = PropertyType.APARTMENT,
        status: MandateStatus = MandateStatus.APPROVED,
        modifiedDaysAgo: Long = approvedDaysAgo,
        closedDaysAgo: Long? = null,
    ) = Mandate(
        id = id,
        agentId = SandboxListings.OTHER_AGENT_ID,
        status = status,
        mandateType = MandateType.LISTING,
        listingType = listingType,
        propertyCategory = PropertyCategory.RESIDENTIAL,
        propertyType = propertyType,
        cityId = SandboxLocations.DOUALA,
        neighborhoodIds = listOf(neighborhoodId),
        createdAt = world.daysAgo(approvedDaysAgo + 2),
        modifiedAt = world.daysAgo(closedDaysAgo ?: modifiedDaysAgo),
        approvedAt = world.daysAgo(approvedDaysAgo),
        closedAt = closedDaysAgo?.let { world.daysAgo(it) },
    )

    /**
     * A CLOSED mandate of #942 with its recorded Earned commission, the busy agent's or [SandboxListings.OTHER_AGENT_ID]'s.
     */
    private fun closedMandate(
        id: Long,
        customerId: Long,
        contractId: String?,
        mandateType: MandateType,
        listingType: ListingType,
        price: Long,
        leaseTerm: Int? = null,
        neighborhoodId: Long,
        createdDaysAgo: Long,
        approvedDaysAgo: Long,
        closedDaysAgo: Long,
        finalPrice: Long,
        dealOfferId: Long,
        earnedCommission: EarnedCommission?,
        agentId: Long = Personas.BUSY_AGENT_ID,
    ) = Mandate(
        id = id,
        customerId = customerId,
        agentId = agentId,
        contractId = contractId,
        status = MandateStatus.CLOSED,
        mandateType = mandateType,
        listingType = listingType,
        propertyCategory = PropertyCategory.RESIDENTIAL,
        propertyType = PropertyType.APARTMENT,
        cityId = SandboxLocations.DOUALA,
        neighborhoodIds = listOf(neighborhoodId),
        price = Money(price, CURRENCY, if (listingType == ListingType.SALE) PeriodicityType.NONE else PeriodicityType.MONTHLY),
        leaseTerm = leaseTerm,
        movingPeriod = MovingPeriod.WITHIN_3_MONTHS,
        finalPrice = finalPrice,
        dealOfferId = dealOfferId,
        age = (approvedDaysAgo - closedDaysAgo).toInt(),
        createdAt = world.daysAgo(createdDaysAgo),
        approvedAt = world.daysAgo(approvedDaysAgo),
        closedAt = world.daysAgo(closedDaysAgo),
        modifiedAt = world.daysAgo(closedDaysAgo),
        earnedCommission = earnedCommission,
    )

    /**
     * A Lease agreement Contract in the awaiting, one-signed, signed or expired state of [LEASE_SIGNING_MANDATES]: its
     * Owner, Renter and Agent parties, its stored contract text URL (and signed copy when any), its deadline and its
     * dates relative to the start.
     */
    private fun signingLeaseContract(
        id: String,
        sequence: Int,
        status: ContractStatus,
        mandateId: Long,
        offerId: Long,
        contentFile: String,
        createdAt: Date,
        ownerIdNumber: String,
        renterIdNumber: String,
        signedCopyFile: String? = null,
        autoRenewal: Boolean = false,
        requestedAt: Date? = null,
        deadline: Date? = null,
        ownerSignedAt: Date? = null,
        renterSignedAt: Date? = null,
        signedAt: Date? = null,
        validFrom: Date? = null,
        validUntil: Date? = null,
    ): Contract {
        val year = world.startedAt.atZone(TIME_ZONE).year
        val owner = customers.single { it.id == LANDLORD_CUSTOMER }.party
        val renter = customers.single { it.id == TENANT_CUSTOMER }.party
        val contentBase = "http://127.0.0.1:${SandboxListings.PORT}/sandbox/contracts"
        val startDate = world.startedAt.atZone(TIME_ZONE).toLocalDate().plusDays(LEASE_START_DAYS)
        return Contract(
            id = id,
            number = "BAIL-%d-%06d".format(year, sequence),
            type = ContractType.LEASE_AGREEMENT,
            status = status,
            contentUrl = "$contentBase/$contentFile",
            signedContentUrl = signedCopyFile?.let { "$contentBase/$it" },
            parties = listOf(
                ContractParty(
                    id = "$id-owner",
                    role = ContractPartyRole.OWNER,
                    partyId = owner.id,
                    legalName = "${owner.firstName} ${owner.lastName}",
                    legalEmail = owner.email,
                    signatureRequired = true,
                    signed = ownerSignedAt != null,
                    signedAt = ownerSignedAt,
                ),
                ContractParty(
                    id = "$id-renter",
                    role = ContractPartyRole.RENTER,
                    partyId = renter.id,
                    legalName = "${renter.firstName} ${renter.lastName}",
                    legalEmail = renter.email,
                    signatureRequired = true,
                    signed = renterSignedAt != null,
                    signedAt = renterSignedAt,
                ),
                ContractParty(
                    id = "$id-agent",
                    role = ContractPartyRole.AGENT,
                    partyId = agentParty.id,
                    legalName = "${agentParty.firstName} ${agentParty.lastName}",
                    legalEmail = agentParty.email,
                    signatureRequired = false,
                    signed = false,
                ),
            ),
            createdAt = createdAt,
            durationMonths = LETTING_LEASE_TERM,
            autoRenewal = autoRenewal,
            signatureRequestedAt = requestedAt,
            signatureDeadline = deadline,
            validFrom = validFrom,
            validUntil = validUntil,
            signedAt = signedAt,
            mandateId = mandateId,
            offerId = offerId,
            leaseAgreement = LeaseAgreement(
                leaseStartDate = startDate,
                ownerIdType = ProofOfIdentityType.NATIONAL_ID,
                ownerIdNumber = ownerIdNumber,
                renterIdType = ProofOfIdentityType.PASSPORT,
                renterIdNumber = renterIdNumber,
                permittedUse = "Habitation principale",
                restrictions = "Aucun commerce ni activité professionnelle dans le bien.",
                taxesBearer = LeaseChargeBearer.RENTER,
                upkeepBearer = LeaseChargeBearer.RENTER,
                structureBearer = LeaseChargeBearer.OWNER,
                alterationsBearer = LeaseChargeBearer.RENTER,
                utilitiesBearer = LeaseChargeBearer.RENTER,
                specialConditions = "Entretien du jardin à la charge du locataire (démo).",
            ),
        )
    }

    /** The cancelled Lease agreement of [LEASE_CANCELLED_MANDATE]'s accepted Offer (9009): unsigned, no stored text. */
    private fun cancelledLeaseContract(): Contract {
        val year = world.startedAt.atZone(TIME_ZONE).year
        val owner = customers.single { it.id == LANDLORD_CUSTOMER }.party
        val renter = customers.single { it.id == TENANT_CUSTOMER }.party
        val startDate = world.startedAt.atZone(TIME_ZONE).toLocalDate().plusDays(LEASE_START_DAYS)
        return Contract(
            id = LEASE_CANCELLED_CONTRACT,
            number = "BAIL-%d-%06d".format(year, 6),
            type = ContractType.LEASE_AGREEMENT,
            status = ContractStatus.CANCELLED,
            parties = listOf(
                ContractParty(
                    id = "$LEASE_CANCELLED_CONTRACT-owner",
                    role = ContractPartyRole.OWNER,
                    partyId = owner.id,
                    legalName = "${owner.firstName} ${owner.lastName}",
                    legalEmail = owner.email,
                    signatureRequired = true,
                    signed = false,
                ),
                ContractParty(
                    id = "$LEASE_CANCELLED_CONTRACT-renter",
                    role = ContractPartyRole.RENTER,
                    partyId = renter.id,
                    legalName = "${renter.firstName} ${renter.lastName}",
                    legalEmail = renter.email,
                    signatureRequired = true,
                    signed = false,
                ),
                ContractParty(
                    id = "$LEASE_CANCELLED_CONTRACT-agent",
                    role = ContractPartyRole.AGENT,
                    partyId = agentParty.id,
                    legalName = "${agentParty.firstName} ${agentParty.lastName}",
                    legalEmail = agentParty.email,
                    signatureRequired = false,
                    signed = false,
                ),
            ),
            createdAt = world.daysAgo(1),
            durationMonths = LETTING_LEASE_TERM,
            autoRenewal = false,
            mandateId = LEASE_CANCELLED_MANDATE,
            offerId = SandboxVisitsAndOffers.LEASE_CANCELLED_OFFER,
            leaseAgreement = LeaseAgreement(
                leaseStartDate = startDate,
                ownerIdType = ProofOfIdentityType.NATIONAL_ID,
                ownerIdNumber = "FICTIF-000201",
                renterIdType = ProofOfIdentityType.PASSPORT,
                renterIdNumber = "FICTIF-000202",
                permittedUse = "Habitation principale",
                restrictions = "Aucun commerce ni activité professionnelle dans le bien.",
                taxesBearer = LeaseChargeBearer.RENTER,
                upkeepBearer = LeaseChargeBearer.RENTER,
                structureBearer = LeaseChargeBearer.OWNER,
                alterationsBearer = LeaseChargeBearer.RENTER,
                utilitiesBearer = LeaseChargeBearer.RENTER,
                specialConditions = "Entretien du jardin à la charge du locataire (démo).",
            ),
        )
    }

    private fun hashResource(path: String): String = HexFormat.of().formatHex(
        MessageDigest.getInstance("SHA-256").digest(ClassPathResource(path).contentAsByteArray),
    )

    /** The assignment the mandate was assigned through, accepted the day after it was made. */
    private fun accepted(id: Long, mandateId: Long, offeredDaysAgo: Long) = Assignment(
        id = id,
        mandateId = mandateId,
        agentId = Personas.BUSY_AGENT_ID,
        status = AssignmentStatus.ACCEPTED,
        score = 0.88,
        createdAt = world.daysAgo(offeredDaysAgo),
        modifiedAt = world.daysAgo(offeredDaysAgo - 1),
        expiresAt = world.daysAgo(offeredDaysAgo - 1),
    )

    /**
     * A mandate's signed contract: the customer (the mandator) and the busy agent signed it [signedDaysAgo]. It renewed
     * [renewals] times, each for [durationMonths] from the previous end date, as the server anchors a renewal.
     */
    private fun contract(
        id: String,
        sequence: Long,
        type: ContractType,
        customerId: Long,
        commissionRate: Double,
        signedDaysAgo: Long,
        durationMonths: Int = DURATION_MONTHS,
        autoRenewal: Boolean = false,
        renewals: Int = 0,
    ): Contract {
        val customer = customers.first { it.id == customerId }.party
        val signedAt = world.daysAgo(signedDaysAgo)
        val year = signedAt.toInstant().atZone(TIME_ZONE).year
        val endDates = generateSequence(plusMonths(signedAt, durationMonths)) { plusMonths(it, durationMonths) }
            .take(renewals + 1)
            .toList()
        return Contract(
            id = id,
            number = "MNDT-%d-%06d".format(year, sequence),
            type = type,
            status = ContractStatus.SIGNED,
            parties = listOf(
                party("$id-mandator", ContractPartyRole.MANDATOR, customer, signedAt),
                party("$id-agent", ContractPartyRole.AGENT, agentParty, signedAt),
            ),
            createdAt = world.daysAgo(signedDaysAgo + 1),
            durationMonths = durationMonths,
            autoRenewal = autoRenewal,
            renewalHistory = endDates.zipWithNext { previous, next -> ContractRenewal(renewedAt = previous, validUntil = next) },
            commissionRate = commissionRate,
            signatureRequestedAt = world.daysAgo(signedDaysAgo + 1),
            signatureDeadline = world.daysAgo(signedDaysAgo - 6),
            validFrom = signedAt,
            validUntil = endDates.last(),
            signedAt = signedAt,
        )
    }

    private fun plusMonths(date: Date, months: Int): Date =
        Date.from(date.toInstant().atZone(TIME_ZONE).plusMonths(months.toLong()).toInstant())

    /**
     * A search's contract, sent for signature at [requestedAt]: the mandator must sign and has not, the agent party need
     * not sign (`MandateContractService`), so the contract is `PENDING_SIGNATURE` until the customer signs.
     */
    private fun pendingContract(
        id: String,
        sequence: Long,
        type: ContractType,
        customerId: Long,
        commissionRate: Double,
        requestedAt: Date,
        contentUrl: String? = null,
        autoRenewal: Boolean = false,
    ): Contract {
        val year = requestedAt.toInstant().atZone(TIME_ZONE).year
        val customer = customers.first { it.id == customerId }.party
        return Contract(
            id = id,
            number = "MNDT-%d-%06d".format(year, sequence),
            type = type,
            status = ContractStatus.PENDING_SIGNATURE,
            contentUrl = contentUrl,
            parties = listOf(
                party("$id-mandator", ContractPartyRole.MANDATOR, customer, signedAt = null),
                party("$id-agent", ContractPartyRole.AGENT, agentParty, signedAt = null, signatureRequired = false),
            ),
            createdAt = requestedAt,
            durationMonths = DURATION_MONTHS,
            autoRenewal = autoRenewal,
            commissionRate = commissionRate,
            signatureRequestedAt = requestedAt,
            signatureDeadline = Date.from(requestedAt.toInstant().plus(Duration.ofDays(SIGNATURE_DAYS))),
        )
    }

    /** A contract party, signed at [signedAt], or unsigned when it is null. */
    private fun party(
        id: String,
        role: ContractPartyRole,
        party: Party,
        signedAt: Date?,
        signatureRequired: Boolean = true,
    ) = ContractParty(
        id = id,
        role = role,
        partyId = party.id,
        legalName = "${party.firstName} ${party.lastName}",
        legalEmail = party.email,
        signatureRequired = signatureRequired,
        signed = signedAt != null,
        signedAt = signedAt,
    )
}
