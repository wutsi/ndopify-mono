package com.wutsi.ndopify.offer.server.service

import com.github.mustachejava.DefaultMustacheFactory
import com.github.mustachejava.resolver.ClasspathResolver
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.contract.dto.LeaseAgreement
import com.wutsi.ndopify.contract.dto.LeaseAgreementSource
import com.wutsi.ndopify.contract.dto.LeaseChargeBearer
import com.wutsi.ndopify.contract.dto.LeaseParty
import com.wutsi.ndopify.contract.dto.ProofOfIdentityType
import com.wutsi.ndopify.contract.server.domain.ContractEntity
import com.wutsi.ndopify.listing.dto.FurnitureType
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.platform.mail.MailBodyResolver
import com.wutsi.ndopify.platform.mail.filter.MailFilterNull
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.refdata.server.domain.LocationEntity
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.LocationService
import com.wutsi.ndopify.refdata.server.service.TenantService
import dev.jcputney.mjml.MjmlRenderer
import java.time.Instant
import java.time.LocalDate
import java.util.Date
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The *Contrat de bail* text: its parties, clauses, omissions, labels and formatting. */
class LeaseAgreementContractGeneratorTest {
    private val tenantService = mock<TenantService>()
    private val locationService = mock<LocationService>()
    private val generator = LeaseAgreementContractGenerator(
        tenantService,
        locationService,
        MailBodyResolver(
            MjmlRenderer.create(),
            DefaultMustacheFactory(ClasspathResolver()),
            listOf(MailFilterNull()),
        ),
    )

    private val mandate = MandateEntity(
        id = 3014L,
        tenantId = 1L,
        customerId = 10L,
        agentId = 20L,
        mandateType = MandateType.LISTING,
        listingType = ListingType.RENTAL,
        propertyCategory = PropertyCategory.RESIDENTIAL,
        propertyType = PropertyType.APARTMENT,
        furnitureType = FurnitureType.UNFURNISHED,
        rooms = "3",
        area = 120,
        cityId = 2370201L,
        neighborhoodIds = listOf(111L),
        dedicatedWaterMeter = true,
        waterWell = true,
        generatorSet = true,
        roadPaved = true,
        securityGuard = true,
        videoSurveillance = true,
    )

    // 23:30 UTC: already the next day in Douala (UTC+1)
    private val contract = ContractEntity(
        id = "ctr-lease-3014",
        number = "BAIL-2026-000001",
        createdAt = Date.from(Instant.parse("2026-10-16T23:30:00Z")),
        durationMonths = 12,
        autoRenewal = true,
    )

    private val source = LeaseAgreementSource(
        mandateId = 3014L,
        offerId = 9004L,
        offerNumber = "OFF-2026-000004",
        owner = LeaseParty("Emmanuel Tchoua", "e.tchoua@example.com", "+237699550001"),
        renter = LeaseParty("Ariane Tchouta", "ariane.tchouta@example.com", "+237699550002"),
        agent = LeaseParty("Serge Ngono", "serge@gmail.com", "+237699887766"),
        rent = Money(amount = 295000, currency = "XAF", periodicity = PeriodicityType.MONTHLY),
        advanceRent = 2,
        securityDeposit = 3,
        leaseTerm = 12,
    )

    private val agreement = LeaseAgreement(
        leaseStartDate = LocalDate.of(2027, 1, 1),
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
        specialConditions = "Le locataire pourra installer un climatiseur dans le séjour, à ses frais.",
    )

    @BeforeTest
    fun setUp() {
        doReturn(
            TenantEntity(
                id = 1L,
                name = "Ndopify",
                locales = listOf("fr-FR"),
                countryCode = "CM",
                currencyCode = "XAF",
                numberFormat = "#,###,##0",
                monetaryFormat = "#,###,##0 FCFA",
                dateFormat = "dd/MM/yyyy",
                timeZone = "Africa/Douala",
            )
        ).whenever(tenantService).findById(1L)
        doReturn(LocationEntity(id = 2370201L, name = "Douala")).whenever(locationService).findByIdOrNull(2370201L)
        doReturn(LocationEntity(id = 111L, name = "Bonapriso")).whenever(locationService).findByIdOrNull(111L)
    }

    @Test
    fun `AC3 - prints the parties, the fixed clauses and the Tenant's formats`() {
        val html = generator.generate(mandate, contract, agreement, source)

        listOf(
            "Contrat de bail",
            "BAIL-2026-000001",
            "17/10/2026",
            "Entre les soussignés",
            "Emmanuel Tchoua",
            "e.tchoua@example.com",
            "Carte nationale d&#39;identité",
            "FICTIF-000001",
            "Ariane Tchouta",
            "ariane.tchouta@example.com",
            "Passeport",
            "FICTIF-000002",
            "Serge Ngono",
            "+237 6 99 88 77 66",
            "serge@gmail.com",
            "1. Objet du bail",
            "Appartement",
            "3 chambres",
            "120 m²",
            "non meublé",
            "Douala",
            "Bonapriso",
            "Compteur d&#39;eau individuel",
            "Forage",
            "Groupe électrogène",
            "Route bitumée",
            "Gardien",
            "Vidéosurveillance",
            "2. Durée",
            "12 mois",
            "01/01/2027",
            "3. Loyer, avance et caution",
            "295 000 FCFA",
            "2 mois",
            "3 mois",
            "4. Usage autorisé",
            "Habitation principale",
            "5. Restrictions",
            "Aucun commerce ni activité professionnelle dans le bien.",
            "6. Taxes et droits d'enregistrement",
            "à la charge du Locataire",
            "7. Entretien et modifications",
            "Entretien courant et petites réparations",
            "à la charge du Propriétaire",
            "Transformations",
            "Énergies et charges",
            "8. Renouvellement automatique",
            "même durée",
            "9. Conditions particulières",
            "Le locataire pourra installer un climatiseur dans le séjour, à ses frais.",
        ).forEach { text -> assertTrue(html.contains(text), "missing: $text") }
        assertFalse(html.contains("CNI"))
        assertFalse(html.contains("+237 6 99 55 00 01"), "the Owner's phone number must not be printed")
        assertFalse(html.contains("+237 6 99 55 00 02"), "the Renter's phone number must not be printed")
    }

    @Test
    fun `AC3 - blank optional clauses are left out and the others keep their numbers`() {
        val html = generator.generate(
            mandate,
            contract.copy(autoRenewal = false),
            agreement.copy(
                ownerIdType = ProofOfIdentityType.PASSPORT,
                permittedUse = null,
                restrictions = null,
                specialConditions = null,
            ),
            source,
        )

        assertTrue(html.contains("Passeport"))
        assertFalse(html.contains("Carte nationale d'identité"))
        listOf(
            "4. Usage autorisé",
            "5. Restrictions",
            "8. Renouvellement automatique",
            "9. Conditions particulières",
        ).forEach { text -> assertFalse(html.contains(text), "unexpected: $text") }
        listOf(
            "1. Objet du bail",
            "2. Durée",
            "3. Loyer, avance et caution",
            "6. Taxes et droits d'enregistrement",
            "7. Entretien et modifications",
        ).forEach { text -> assertTrue(html.contains(text), "missing: $text") }
    }

    @Test
    fun `AC3 - prints the security deposit even when there is no advance rent`() {
        val html = generator.generate(mandate, contract, agreement, source.copy(advanceRent = null, securityDeposit = 3))

        assertTrue(html.contains("3. Loyer, avance et caution"))
        assertTrue(html.contains("Le Locataire verse une caution de 3 mois."))
        assertFalse(html.contains("avance sur loyer"))
    }

    @Test
    fun `AC3 - prints the advance rent even when there is no security deposit`() {
        val html = generator.generate(mandate, contract, agreement, source.copy(advanceRent = 2, securityDeposit = null))

        assertTrue(html.contains("3. Loyer, avance et caution"))
        assertTrue(html.contains("Le Locataire verse une avance sur loyer de 2 mois."))
        assertFalse(html.contains("caution de"))
    }
}
