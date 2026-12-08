package com.wutsi.ndopify.offer.server.service

import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.mandate.dto.DocumentType
import com.wutsi.ndopify.offer.dto.OfferDocument
import com.wutsi.ndopify.offer.dto.OfferRefusalReason
import com.wutsi.ndopify.offer.dto.OfferSignatureDecision
import com.wutsi.ndopify.offer.dto.OfferSignatureRole
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.offer.server.domain.OfferSignatureEntity
import com.wutsi.ndopify.offer.server.mapper.OfferMapper
import com.wutsi.ndopify.platform.qrcode.QrCodes
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.refdata.server.domain.LocationEntity
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.LocationService
import com.wutsi.ndopify.refdata.server.service.TenantFormatter
import java.time.Clock
import java.time.LocalDate
import java.util.Base64
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OfferFinalPdfLabelsTest {
    private val locationService = mock<LocationService>()
    private val labels = OfferFinalPdfLabels(locationService, OfferMapper(mock(), Clock.systemUTC()))

    private val tenant = TenantEntity(
        id = 1L,
        name = "Ndopify",
        currencyCode = "XAF",
        monetaryFormat = "#,###,##0 FCFA",
        dateFormat = "dd/MM/yyyy",
        timeFormat = "HH:mm",
        timeZone = "Africa/Douala",
        locales = listOf("fr-CM"),
        eSignaturePortalUrl = "https://esign.test",
    )
    private val formatter = TenantFormatter(tenant)

    private val decidedAt = Date.from(LocalDate.parse("2026-12-13").atStartOfDay(java.time.ZoneOffset.UTC).toInstant())

    private val listing = ListingEntity(
        id = 101L,
        title = "Appartement meublé",
        listingType = ListingType.RENTAL,
        propertyType = PropertyType.APARTMENT,
        cityId = 2370001L,
        neighborhoodId = 42L,
        landmark = "Derrière la pharmacie",
        price = 250000,
        currencyCode = "XAF",
        pricePeriodicityType = PeriodicityType.MONTHLY,
        advanceRent = 4,
        securityDeposit = 3,
        leaseTerm = 24,
        availableFrom = LocalDate.parse("2027-01-15"),
    )
    private val offer = OfferEntity(
        id = 12L,
        tenantId = 1L,
        listing = listing,
        number = "OFF-2026-000042",
        price = 235000,
        currencyCode = "XAF",
        pricePeriodicityType = PeriodicityType.MONTHLY,
        advanceRent = 3,
        securityDeposit = 2,
        leaseTerm = 12,
        comment = "L'acheteur propose 235 000 par mois.",
    )
    private val buyer = OfferSignatureEntity(
        id = 1L,
        offerId = 12L,
        role = OfferSignatureRole.BUYER,
        decision = OfferSignatureDecision.SIGNED,
        legalName = "Sandrine Eboa",
        legalEmail = "buyer@example.com",
        decidedAt = decidedAt,
        signatureHash = "b".repeat(64),
    )
    private val owner = OfferSignatureEntity(
        id = 2L,
        offerId = 12L,
        role = OfferSignatureRole.OWNER,
        decision = OfferSignatureDecision.SIGNED,
        legalName = "Proprietaire Secret",
        legalEmail = "owner@example.com",
        decidedAt = decidedAt,
        signatureHash = "a".repeat(64),
    )

    private fun view(
        offer: OfferEntity = this.offer,
        listing: ListingEntity = this.listing,
        buyer: OfferSignatureEntity = this.buyer,
        owner: OfferSignatureEntity = this.owner,
        documents: List<OfferDocument> = emptyList(),
        buyerIdentity: String? = "CNI •••• 6789",
        ownerIdentity: String? = "Passeport •••• 1234",
        tenant: TenantEntity = this.tenant,
    ) = labels.view(offer, listing, buyer, owner, tenant, documents, buyerIdentity, ownerIdentity)

    private fun qrDataUri(hash: String): String = "data:image/png;base64," +
        Base64.getEncoder().encodeToString(QrCodes.png("https://esign.test/verify/offers/12/$hash"))

    @Test
    fun `a rental's terms`() {
        val terms = view().terms.associate { it.label to it.value }

        assertEquals("235 000 FCFA / mois", terms["Loyer mensuel"])
        assertEquals("3 mois", terms["Avance"])
        assertEquals("2 mois", terms["Caution"])
        assertEquals("12 mois", terms["Durée du bail"])
        assertEquals("L'acheteur propose 235 000 par mois.", terms["Commentaire"])
        assertFalse(terms.containsKey("Prix"))
        assertFalse(terms.containsKey("Arrhes"))
    }

    @Test
    fun `a sale's terms`() {
        val saleListing = listing.copy(listingType = ListingType.SALE)
        val saleOffer = offer.copy(
            listing = saleListing,
            pricePeriodicityType = PeriodicityType.UNKNOWN,
            earnestMoney = 5000000,
            advanceRent = null,
            securityDeposit = null,
            leaseTerm = null,
        )
        val view = view(offer = saleOffer, listing = saleListing)
        val terms = view.terms.associate { it.label to it.value }

        assertEquals("Offre de vente", view.title)
        assertEquals("235 000 FCFA", terms["Prix"])
        assertEquals("5 000 000 FCFA", terms["Arrhes"])
        assertFalse(terms.containsKey("Loyer mensuel"))
        assertFalse(terms.containsKey("Avance"))
        assertFalse(terms.containsKey("Caution"))
        assertFalse(terms.containsKey("Durée du bail"))
    }

    @Test
    fun `a pay slip's figures`() {
        val document = OfferDocument(
            type = DocumentType.PAY_SLIP,
            fields = listOf(
                com.wutsi.ndopify.mandate.dto.DocumentField("payMonth", "2026-10"),
                com.wutsi.ndopify.mandate.dto.DocumentField("grossSalary", "500000"),
                com.wutsi.ndopify.mandate.dto.DocumentField("netSalary", "450000"),
                com.wutsi.ndopify.mandate.dto.DocumentField("currency", "XAF"),
            ),
        )

        val figures = view(documents = listOf(document)).documents.single().figures

        assertTrue(figures.contains("Mois de paie : Octobre 2026"))
        assertTrue(figures.contains("Salaire brut : 500 000 FCFA"))
        assertTrue(figures.contains("Salaire net : 450 000 FCFA"))
        assertFalse(figures.any { it.startsWith("Devise") || it.contains("XAF :") }, "the currency is hidden as a row")
    }

    @Test
    fun `a land title's figures`() {
        val document = OfferDocument(
            type = DocumentType.LAND_TITLE,
            fields = listOf(
                com.wutsi.ndopify.mandate.dto.DocumentField("titleNumber", "TF/2026/1234"),
                com.wutsi.ndopify.mandate.dto.DocumentField("owners", "Famille Eboa"),
                com.wutsi.ndopify.mandate.dto.DocumentField("surface", "120"),
                com.wutsi.ndopify.mandate.dto.DocumentField("locality", "Douala"),
            ),
        )

        val figures = view(documents = listOf(document)).documents.single().figures

        assertTrue(figures.contains("Numéro du titre : TF/2026/1234"))
        assertTrue(figures.contains("Propriétaires : Famille Eboa"))
        assertTrue(figures.contains("Surface : 120 m²"))
        assertTrue(figures.contains("Localité : Douala"))
        assertFalse(figures.any { it.contains("naissance") || it.contains("Prénom") }, "no identity field")
    }

    @Test
    fun `a proof of funds' figures`() {
        val document = OfferDocument(
            type = DocumentType.PROOF_OF_FUNDS,
            fields = listOf(
                com.wutsi.ndopify.mandate.dto.DocumentField("accountLast4", "1234"),
                com.wutsi.ndopify.mandate.dto.DocumentField("amountKind", "BALANCE"),
                com.wutsi.ndopify.mandate.dto.DocumentField("statementDate", "2026-11-18"),
                com.wutsi.ndopify.mandate.dto.DocumentField("amount", "45000000"),
            ),
        )

        val figures = view(documents = listOf(document)).documents.single().figures

        assertTrue(figures.contains("Compte : •••• 1234"))
        assertTrue(figures.contains("Nature du montant : Solde"))
        assertTrue(figures.contains("Date du relevé : 18/11/2026"))
        assertTrue(figures.contains("Montant : 45 000 000 FCFA"))
    }

    @Test
    fun `the parties carry their name, e-mail and masked identity`() {
        assertEquals(
            listOf(
                OfferFinalPdfParty("Acheteur", "Sandrine Eboa", "buyer@example.com", "CNI •••• 6789"),
                OfferFinalPdfParty("Propriétaire", "Proprietaire Secret", "owner@example.com", "Passeport •••• 1234"),
            ),
            view().parties,
        )
    }

    @Test
    fun `a party without an identity still prints its name and e-mail`() {
        val parties = view(buyerIdentity = null, ownerIdentity = null).parties

        assertNull(parties.first().identity)
        assertEquals("Sandrine Eboa", parties.first().name)
        assertEquals("buyer@example.com", parties.first().email)
    }

    @Test
    fun `the property section`() {
        doReturn(LocationEntity(id = 2370001L, name = "Douala")).whenever(locationService).findByIdOrNull(2370001L)
        doReturn(LocationEntity(id = 42L, name = "Bonapriso")).whenever(locationService).findByIdOrNull(42L)

        val rows = view().property.associate { it.label to it.value }

        assertEquals("n° 101", rows["Annonce"])
        assertEquals("Appartement meublé", rows["Titre"])
        assertEquals("Bonapriso, Douala — près de Derrière la pharmacie", rows["Adresse"])
        assertEquals("250 000 FCFA / mois", rows["Loyer demandé"])
        assertEquals("4 mois", rows["Avance"])
        assertEquals("3 mois", rows["Caution"])
        assertEquals("24 mois", rows["Durée du bail"])
        assertEquals("15/01/2027", rows["Disponible le"])
        assertEquals("235 000 FCFA / mois", view().terms.associate { it.label to it.value }["Loyer mensuel"])
    }

    @Test
    fun `the property section falls back to the type and omits what is not set`() {
        doReturn(null).whenever(locationService).findByIdOrNull(2370001L)
        doReturn(null).whenever(locationService).findByIdOrNull(42L)
        val bare = listing.copy(
            title = "",
            cityId = -1,
            neighborhoodId = null,
            landmark = null,
            advanceRent = null,
            securityDeposit = null,
            leaseTerm = null,
            availableFrom = null,
        )

        val rows = view(listing = bare).property.associate { it.label to it.value }

        assertEquals("Appartement", rows["Titre"])
        assertFalse(rows.containsKey("Adresse"))
        assertFalse(rows.containsKey("Avance"))
        assertFalse(rows.containsKey("Caution"))
        assertFalse(rows.containsKey("Durée du bail"))
        assertFalse(rows.containsKey("Disponible le"))
        assertEquals("250 000 FCFA / mois", rows["Loyer demandé"])
    }

    @Test
    fun `a sale's property prints the asking price and the availability, not the rental conditions`() {
        val saleListing = listing.copy(listingType = ListingType.SALE, pricePeriodicityType = PeriodicityType.UNKNOWN)
        val saleOffer = offer.copy(listing = saleListing, pricePeriodicityType = PeriodicityType.UNKNOWN)

        val rows = view(offer = saleOffer, listing = saleListing).property.associate { it.label to it.value }

        assertEquals("250 000 FCFA", rows["Prix demandé"])
        assertTrue(rows.containsKey("Disponible le"))
        listOf("Loyer demandé", "Avance", "Caution", "Durée du bail").forEach {
            assertFalse(rows.containsKey(it), "a sale prints no rental condition: $it")
        }
    }

    @Test
    fun `the buyer's and the owner's approvals carry a QR code`() {
        val view = view()
        assertEquals(qrDataUri("b".repeat(64)), view.buyerSignature.qrCodeDataUri)
        assertEquals(qrDataUri("a".repeat(64)), view.ownerSignature.qrCodeDataUri)
    }

    @Test
    fun `a refusal carries no QR code`() {
        val refused = owner.copy(
            decision = OfferSignatureDecision.REFUSED,
            signatureHash = null,
            reason = OfferRefusalReason.TERMS,
        )

        val view = view(owner = refused)

        assertNull(view.ownerSignature.qrCodeDataUri)
        assertNotNull(view.buyerSignature.qrCodeDataUri)
    }

    @Test
    fun `a relayed refusal names the owner but prints no QR and names no agent`() {
        val relayed = owner.copy(
            decision = OfferSignatureDecision.REFUSED,
            signatureHash = null,
            reason = OfferRefusalReason.PRICE,
            comment = "Trop cher.",
            relayed = true,
            relayedByName = "Kim Possible",
        )

        val view = view(owner = relayed)

        assertEquals("Proprietaire Secret", view.parties.last().name)
        assertEquals("owner@example.com", view.parties.last().email)
        assertEquals("Passeport •••• 1234", view.parties.last().identity)
        assertEquals("refused", view.ownerSignature.tone)
        assertNull(view.ownerSignature.qrCodeDataUri)
        assertNull(view.ownerSignature.hash)
        assertEquals(
            "Refus déclaré par l'agent du bien, pour le compte du propriétaire.",
            view.ownerSignature.declaration,
        )
        assertFalse(view.toString().contains("Kim Possible"))
    }

    @Test
    fun `the approved copy`() {
        val view = view()

        assertEquals("Offre de location", view.title)
        assertEquals("Ndopify", view.tenantName)
        assertEquals("OFF-2026-000042", view.offerNumber)
        assertEquals(formatter.date(owner.decidedAt), view.documentDate)
        assertEquals(
            listOf(
                OfferFinalPdfParty("Acheteur", "Sandrine Eboa", "buyer@example.com", "CNI •••• 6789"),
                OfferFinalPdfParty("Propriétaire", "Proprietaire Secret", "owner@example.com", "Passeport •••• 1234"),
            ),
            view.parties,
        )
        assertEquals("Accord de l'acheteur", view.buyerSignature.label)
        assertNull(view.buyerSignature.decision)
        assertEquals("", view.buyerSignature.tone)
        assertEquals("${formatter.date(buyer.decidedAt)} à ${formatter.time(buyer.decidedAt)}", view.buyerSignature.decidedAt)
        assertEquals("b".repeat(64), view.buyerSignature.hash)
        assertNull(view.buyerSignature.declaration)
        assertEquals("Décision du propriétaire", view.ownerSignature.label)
        assertEquals("Approuvée", view.ownerSignature.decision)
        assertEquals("approved", view.ownerSignature.tone)
        assertEquals(formatter.date(owner.decidedAt), view.ownerSignature.decidedAt)
        assertEquals("a".repeat(64), view.ownerSignature.hash)
        assertNull(view.ownerSignature.declaration)
        assertEquals(
            "Document généré par Ndopify. Une copie est envoyée à chaque client. " +
                "Ce document est le relevé de l'accord des parties ; il ne constitue ni un contrat de location " +
                "ni un contrat de vente.",
            view.disclaimer,
        )
    }

    @Test
    fun `the tenant's name prints in the footer`() {
        val view = view(tenant = tenant.copy(name = "Agence Test"))

        assertTrue(view.disclaimer.startsWith("Document généré par Agence Test."))
    }

    @Test
    fun `the refused copy`() {
        val refused = owner.copy(
            decision = OfferSignatureDecision.REFUSED,
            signatureHash = null,
            reason = OfferRefusalReason.TERMS,
            comment = "Je veux un bail de 2 ans minimum.",
        )

        val view = view(owner = refused)

        assertEquals("Offre de location", view.title)
        assertEquals("Refusée", view.ownerSignature.decision)
        assertEquals("refused", view.ownerSignature.tone)
        assertEquals("Conditions", view.ownerSignature.reason)
        assertEquals("Je veux un bail de 2 ans minimum.", view.ownerSignature.comment)
        assertEquals(formatter.date(owner.decidedAt), view.ownerSignature.decidedAt)
        assertNull(view.ownerSignature.hash)
        assertNull(view.ownerSignature.qrCodeDataUri)
        assertNull(view.ownerSignature.declaration)
        assertTrue(view.disclaimer.contains("Document généré par Ndopify."))
        assertTrue(view.disclaimer.contains("Le refus met fin à cette offre"))
    }

    @Test
    fun `the snapshot's figures, never the live ones`() {
        // The labels only ever receive the documents frozen in the offer's snapshot: what they print is what
        // that list carries — a figure, never a file, page or path
        val snapshotDocument = OfferDocument(
            type = DocumentType.PAY_SLIP,
            title = "Bulletin synthetique",
            fields = listOf(
                com.wutsi.ndopify.mandate.dto.DocumentField("netSalary", "450000"),
                com.wutsi.ndopify.mandate.dto.DocumentField("currency", "XAF"),
            ),
        )

        val view = view(documents = listOf(snapshotDocument))

        assertEquals("Bulletin de paie", view.documents.single().type)
        assertEquals("Bulletin synthetique", view.documents.single().title)
        assertTrue(view.documents.single().figures.contains("Salaire net : 450 000 FCFA"))
        assertFalse(view.toString().contains("http"), "no path or URL")
        assertTrue(view.hasDocuments)
        assertFalse(view(documents = emptyList()).hasDocuments)
    }
}
