package com.wutsi.ndopify.npc.ui.mandate

import com.wutsi.ndopify.contract.dto.Contract
import com.wutsi.ndopify.contract.dto.ContractParty
import com.wutsi.ndopify.contract.dto.ContractPartyRole
import com.wutsi.ndopify.contract.dto.ContractStatus
import com.wutsi.ndopify.contract.dto.ContractType
import com.wutsi.ndopify.contract.dto.GetLeaseAgreementResponse
import com.wutsi.ndopify.contract.dto.LeaseAgreement
import com.wutsi.ndopify.contract.dto.LeaseAgreementSource
import com.wutsi.ndopify.contract.dto.LeaseChargeBearer
import com.wutsi.ndopify.contract.dto.LeaseParty
import com.wutsi.ndopify.contract.dto.ProofOfIdentityType
import com.wutsi.ndopify.listing.dto.FurnitureType
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.npc.service.TenantFixtures.FORMATTER
import com.wutsi.ndopify.npc.ui.common.ReviewRowView
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures.AKWA
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures.BONAPRISO
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures.DOUALA
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures.LOCATIONS
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate
import java.util.Date
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LeaseAgreementViewsTest {
    companion object {
        val MANDATE = Mandate(
            id = 3014,
            customerId = 555,
            agentId = 20,
            status = MandateStatus.UNDER_OFFER,
            mandateType = MandateType.LISTING,
            listingType = ListingType.RENTAL,
            propertyCategory = com.wutsi.ndopify.listing.dto.PropertyCategory.RESIDENTIAL,
            propertyType = PropertyType.APARTMENT,
            rooms = "3",
            area = 120,
            furnitureType = FurnitureType.UNFURNISHED,
            cityId = DOUALA,
            neighborhoodIds = listOf(BONAPRISO, AKWA),
            waterMeter = true,
            dedicatedWaterMeter = true,
            waterWell = true,
            generatorSet = true,
            roadPaved = true,
            securityGuard = true,
            videoSurveillance = true,
        )

        val LOCATION_NAMES = LOCATIONS.associateBy { it.id }

        val SOURCE = LeaseAgreementSource(
            mandateId = 3014,
            offerId = 9004,
            offerNumber = "OFF-2026-008010",
            owner = LeaseParty(
                name = "Emmanuel Tchoua",
                email = "emmanuel@demo.invalid",
                phoneNumber = "+237677001122",
            ),
            renter = LeaseParty(
                name = "Ariane Tchouta",
                email = "ariane@demo.invalid",
                phoneNumber = "+237655002233",
            ),
            agent = LeaseParty(
                name = "Serge Ngono",
                email = "serge@demo.invalid",
                phoneNumber = "+237699887766",
            ),
            rent = Money(295_000, "XAF", PeriodicityType.MONTHLY),
            advanceRent = 2,
            securityDeposit = 3,
            leaseTerm = 12,
        )

        val AGREEMENT = LeaseAgreement(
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
            specialConditions = "Le locataire pourra installer un climatiseur dans le séjour.",
        )

        val CONTRACT = Contract(
            id = "ctr-lease-3014",
            number = "BAIL-2026-000001",
            type = ContractType.LEASE_AGREEMENT,
            status = ContractStatus.DRAFT,
            mandateId = 3014,
            offerId = 9004,
            durationMonths = 12,
            autoRenewal = false,
            version = 2,
            leaseAgreement = AGREEMENT,
        )

        val DRAFT = GetLeaseAgreementResponse(contract = CONTRACT, source = SOURCE)

        val EMPTY = GetLeaseAgreementResponse(contract = null, source = SOURCE)

        /** The form the create page opens on, from [LeaseAgreementRules.form]. */
        val CREATE_FORM = LeaseAgreementRules.form(null)
    }

    private fun agreementView(
        contract: Contract = CONTRACT,
        source: LeaseAgreementSource = SOURCE,
        mandate: Mandate = MANDATE,
        outcome: String? = null,
        cancel: String? = null,
    ) = LeaseAgreementViews.agreementView(mandate, contract, source, LOCATION_NAMES, FORMATTER, outcome, cancel)

    private fun formView(
        form: LeaseAgreementForm = CREATE_FORM,
        errors: Map<String, String> = emptyMap(),
        formError: String? = null,
        leaseId: String? = null,
    ) = LeaseAgreementViews.formView(
        MANDATE,
        SOURCE,
        form,
        errors,
        formError,
        "warning",
        leaseId,
        LOCATION_NAMES,
        FORMATTER,
    )

    @Test
    fun `the section is null without a qualifying mandate or a read`() {
        assertNull(LeaseAgreementViews.section(MANDATE, null, FORMATTER))
        assertNull(LeaseAgreementViews.section(MANDATE.copy(listingType = ListingType.SALE), DRAFT, FORMATTER))
        assertNull(LeaseAgreementViews.section(MANDATE.copy(mandateType = MandateType.SEARCH), DRAFT, FORMATTER))
        for (status in listOf(MandateStatus.APPROVED, MandateStatus.CLOSED, MandateStatus.CANCELLED)) {
            assertNull(LeaseAgreementViews.section(MANDATE.copy(status = status), DRAFT, FORMATTER), status.name)
        }
    }

    @Test
    fun `the empty section offers the creation action and no open action`() {
        val section = LeaseAgreementViews.section(MANDATE, EMPTY, FORMATTER)

        assertNotNull(section)
        assertNull(section.id)
        assertEquals("/mandates/3014/lease-agreement/new", section.createUrl)
        assertNull(section.openUrl)
        assertNull(section.tag)
        assertNull(section.number)
        assertNull(section.ownerTag)
        assertNull(section.renterTag)
        assertEquals("Emmanuel Tchoua", section.ownerName)
        assertEquals("Ariane Tchouta", section.renterName)
    }

    @Test
    fun `the draft section shows its number, Brouillon and the two unsent parties`() {
        val section = LeaseAgreementViews.section(MANDATE, DRAFT, FORMATTER)

        assertNotNull(section)
        assertEquals("ctr-lease-3014", section.id)
        assertEquals("/mandates/3014/lease-agreement/new", section.createUrl)
        assertEquals("/mandates/3014/lease-agreement/ctr-lease-3014", section.openUrl)
        assertEquals(LeaseTagView("Brouillon", "info"), section.tag)
        assertEquals("BAIL-2026-000001", section.number)
        assertEquals("Emmanuel Tchoua", section.ownerName)
        assertEquals(LeaseTagView("Non envoyé"), section.ownerTag)
        assertEquals("Ariane Tchouta", section.renterName)
        assertEquals(LeaseTagView("Non envoyé"), section.renterTag)
    }

    @Test
    fun `the property row lists the type, rooms, area and furnishing`() {
        val row = LeaseAgreementViews.propertyRow(MANDATE)

        assertEquals(ReviewRowView("Bien", "Appartement · 3 chambres · 120 m² · Non meublé"), row)
    }

    @Test
    fun `the location row lists the neighbourhoods then the city`() {
        assertEquals(
            ReviewRowView("Localisation", "Bonapriso, Akwa, Douala"),
            LeaseAgreementViews.locationRow(MANDATE, LOCATION_NAMES),
        )
        assertNull(LeaseAgreementViews.locationRow(MANDATE.copy(cityId = -1, neighborhoodIds = emptyList()), LOCATION_NAMES))
    }

    @Test
    fun `the amenities row joins the mandate's amenity labels and is omitted when there are none`() {
        val row = LeaseAgreementViews.amenitiesRow(MANDATE)!!

        assertEquals("Équipements", row.label)
        assertTrue(row.value.startsWith("Compteur d'eau, Compteur d'eau individuel, Forage"), row.value)
        assertTrue(row.value.contains("Groupe électrogène"), row.value)
        assertTrue(row.value.contains("Vidéosurveillance"), row.value)
        assertNull(LeaseAgreementViews.amenitiesRow(MANDATE.copy(waterMeter = false, dedicatedWaterMeter = false, waterWell = false, generatorSet = false, roadPaved = false, securityGuard = false, videoSurveillance = false, dedicatedElectricityMeter = false, electricityMeter = false, solarPanel = false, waterTank = false, trackAccessibleByCar = false, trackInaccessibleByCar = false, securedFenced = false)))
    }

    @Test
    fun `the offer terms use the tenant formatter, full rent and the offer number`() {
        val rows = LeaseAgreementViews.offerTermRows(SOURCE, FORMATTER)

        assertEquals(
            listOf(
                ReviewRowView("Loyer mensuel", FORMATTER.money(295_000, "XAF") + " / mois"),
                ReviewRowView("Avance sur loyer", "2 mois"),
                ReviewRowView("Caution", "3 mois"),
                ReviewRowView("Durée du bail", "12 mois"),
                ReviewRowView("Offre acceptée", "Offre n° OFF-2026-008010"),
            ),
            rows,
        )
    }

    @Test
    fun `the offer terms omit a null advance, deposit, lease term or offer number`() {
        val rows = LeaseAgreementViews.offerTermRows(
            SOURCE.copy(
                offerNumber = " ",
                advanceRent = null,
                securityDeposit = null,
                leaseTerm = null,
                rent = Money(50_000, "XAF", PeriodicityType.NONE),
            ),
            FORMATTER,
        )

        assertEquals(listOf(ReviewRowView("Loyer mensuel", FORMATTER.money(50_000, "XAF"))), rows)
    }

    @Test
    fun `the create form view carries its title, back link, facts, offer terms and options`() {
        val view = formView()

        assertEquals("Créer le contrat de bail", view.title)
        assertEquals("/mandates/3014", view.backUrl)
        assertEquals("← Mandat", view.backLabel)
        assertEquals("/mandates/3014/lease-agreement", view.actionUrl)
        assertEquals("/mandates/3014", view.cancelUrl)
        assertEquals(false, view.edit)
        assertEquals(
            listOf("Bien", "Localisation", "Équipements", "Propriétaire", "Locataire"),
            view.facts.rows.map { it.label },
        )
        assertEquals(
            listOf(
                "Loyer mensuel",
                "Avance sur loyer",
                "Caution",
                "Durée du bail",
                "Offre acceptée",
            ),
            view.offerTerms.map { it.label },
        )
        assertEquals("Serge Ngono", view.agent.name)
        assertEquals("+237 6 99 88 77 66", view.agent.phone)
        assertEquals("+237699887766", view.agent.phoneHref)
        assertEquals("serge@demo.invalid", view.agent.email)
        assertEquals(
            listOf(
                LeaseOptionView("NATIONAL_ID", "Carte nationale d'identité"),
                LeaseOptionView("PASSPORT", "Passeport"),
            ),
            view.proofTypes,
        )
        assertEquals(
            listOf(
                LeaseOptionView("RENTER", "Locataire"),
                LeaseOptionView("OWNER", "Propriétaire"),
            ),
            view.bearers,
        )
        assertEquals("RENTER", view.form.taxesBearer)
        assertEquals("OWNER", view.form.structureBearer)
        assertEquals(false, view.form.autoRenewal)
    }

    @Test
    fun `the edit form view links back to the agreement page and posts to the edit route`() {
        val view = formView(
            form = LeaseAgreementRules.form(CONTRACT),
            errors = mapOf("ownerIdNumber" to LeaseAgreementRules.PROOF_NUMBER_ERROR),
            formError = "Ce contrat de bail a été modifié entre-temps.",
            leaseId = "ctr-lease-3014",
        )

        assertEquals("Modifier le contrat de bail", view.title)
        assertEquals("/mandates/3014/lease-agreement/ctr-lease-3014", view.backUrl)
        assertEquals("← Contrat de bail", view.backLabel)
        assertEquals("/mandates/3014/lease-agreement/ctr-lease-3014", view.actionUrl)
        assertEquals("/mandates/3014/lease-agreement/ctr-lease-3014", view.cancelUrl)
        assertEquals(true, view.edit)
        assertEquals("2", view.form.version)
        assertEquals(mapOf("ownerIdNumber" to LeaseAgreementRules.PROOF_NUMBER_ERROR), view.errors)
        assertEquals("Ce contrat de bail a été modifié entre-temps.", view.formError)
    }

    @Test
    fun `the agreement view renders the draft's parties, terms and renewal`() {
        val view = agreementView()

        assertEquals(3014L, view.mandateId)
        assertEquals("ctr-lease-3014", view.leaseId)
        assertEquals("/mandates/3014", view.backUrl)
        assertEquals("/mandates/3014/lease-agreement/ctr-lease-3014/edit", view.editUrl)
        assertEquals(LeaseTagView("Brouillon", "info"), view.tag)
        assertEquals("BAIL-2026-000001", view.number)
        assertEquals("OFF-2026-008010", view.offerNumber)
        assertEquals("Emmanuel Tchoua", view.owner.name)
        assertEquals(LeaseTagView("Non envoyé"), view.owner.tag)
        assertEquals("+237 6 77 00 11 22", view.owner.phone)
        assertEquals("+237677001122", view.owner.phoneHref)
        assertEquals("Carte nationale d'identité", view.owner.proofType)
        assertEquals("FICTIF-000001", view.owner.proofNumber)
        assertEquals("Ariane Tchouta", view.renter.name)
        assertEquals("Passeport", view.renter.proofType)
        assertEquals("FICTIF-000002", view.renter.proofNumber)
        assertEquals("Serge Ngono", view.agent.name)
        assertEquals("+237 6 99 88 77 66", view.agent.phone)
        assertEquals("+237699887766", view.agent.phoneHref)
        assertEquals("serge@demo.invalid", view.agent.email)
        assertEquals(
            listOf(
                "Bien",
                "Localisation",
                "Équipements",
                "Loyer mensuel",
                "Avance sur loyer",
                "Caution",
                "Durée du bail",
                "Date de début du bail",
                "Usage autorisé",
                "Restrictions",
                "Taxes et droits d'enregistrement",
                "Entretien courant et petites réparations",
                "Gros travaux de structure",
                "Transformations",
                "Énergies et charges",
                "Conditions particulières",
            ),
            view.terms.map { it.label },
        )
        assertEquals(FORMATTER.date(LocalDate.of(2027, 1, 1)), view.terms.first { it.label == "Date de début du bail" }.value)
        assertEquals("Locataire", view.terms.first { it.label == "Taxes et droits d'enregistrement" }.value)
        assertEquals("Propriétaire", view.terms.first { it.label == "Gros travaux de structure" }.value)
        assertTrue(view.terms.first { it.label == "Conditions particulières" }.multiline)
        assertEquals("Désactivé", view.renewal)
        assertEquals("", view.renewalStyle)
    }

    @Test
    fun `the agreement view reads Activé with its success tone when auto-renewal is on`() {
        val view = agreementView(contract = CONTRACT.copy(autoRenewal = true))

        assertEquals("Activé", view.renewal)
        assertEquals("success", view.renewalStyle)
    }

    @Test
    fun `the agreement view omits blank optional rows, proofs and phones`() {
        val view = agreementView(
            contract = CONTRACT.copy(
                leaseAgreement = LeaseAgreement(),
                number = "BAIL-2026-000002",
            ),
            source = SOURCE.copy(
                offerNumber = "",
                owner = LeaseParty("Emmanuel Tchoua"),
                renter = LeaseParty("Ariane Tchouta"),
                agent = LeaseParty("Serge Ngono"),
            ),
        )

        assertEquals(
            listOf(
                "Bien",
                "Localisation",
                "Équipements",
                "Loyer mensuel",
                "Avance sur loyer",
                "Caution",
                "Durée du bail",
                "Taxes et droits d'enregistrement",
                "Entretien courant et petites réparations",
                "Gros travaux de structure",
                "Transformations",
                "Énergies et charges",
            ),
            view.terms.map { it.label },
        )
        assertEquals("Locataire", view.terms.first { it.label == "Taxes et droits d'enregistrement" }.value)
        assertEquals("Locataire", view.terms.first { it.label == "Entretien courant et petites réparations" }.value)
        assertEquals("Propriétaire", view.terms.first { it.label == "Gros travaux de structure" }.value)
        assertNull(view.offerNumber)
        assertNull(view.owner.phone)
        assertNull(view.owner.phoneHref)
        assertNull(view.owner.proofType)
        assertNull(view.owner.proofNumber)
        assertNull(view.renter.phone)
        assertNull(view.agent.phone)
        assertNull(view.agent.phoneHref)
        assertNull(view.agent.email)
    }

    @Test
    fun `a proof with only a type or only a number keeps the part entered`() {
        val typeOnly = agreementView(
            contract = CONTRACT.copy(
                leaseAgreement = AGREEMENT.copy(ownerIdNumber = null, renterIdType = null),
            ),
        )
        assertEquals("Carte nationale d'identité", typeOnly.owner.proofType)
        assertNull(typeOnly.owner.proofNumber)
        assertNull(typeOnly.renter.proofType)
        assertEquals("FICTIF-000002", typeOnly.renter.proofNumber)
    }

    private fun party(
        id: String,
        role: ContractPartyRole,
        name: String,
        email: String,
        signed: Boolean = false,
        signedAt: String? = null,
    ) = ContractParty(
        id = id,
        role = role,
        legalName = name,
        legalEmail = email,
        signatureRequired = role != ContractPartyRole.AGENT,
        signed = signed,
        signedAt = signedAt?.let { Date.from(Instant.parse(it)) },
    )

    private fun contractOf(
        status: ContractStatus,
        ownerSigned: Boolean = false,
        renterSigned: Boolean = false,
        signedAt: String? = null,
        validUntil: String? = null,
        signedContentUrl: String? = null,
        ownerSignedAt: String = "2026-12-20T10:00:00Z",
        renterSignedAt: String = "2026-12-22T10:00:00Z",
    ) = CONTRACT.copy(
        status = status,
        parties = listOf(
            party(
                "cp-owner", ContractPartyRole.OWNER, "Emmanuel Tchoua", "emmanuel@demo.invalid",
                ownerSigned, if (ownerSigned) ownerSignedAt else null,
            ),
            party(
                "cp-renter", ContractPartyRole.RENTER, "Ariane Tchouta", "ariane@demo.invalid",
                renterSigned, if (renterSigned) renterSignedAt else null,
            ),
            party("cp-agent", ContractPartyRole.AGENT, "Serge Ngono", "serge@demo.invalid"),
        ),
        signedAt = signedAt?.let { Date.from(Instant.parse(it)) },
        validUntil = validUntil?.let { Date.from(Instant.parse(it)) },
        signedContentUrl = signedContentUrl,
    )

    private fun sectionOf(contract: Contract) =
        LeaseAgreementViews.section(MANDATE, DRAFT.copy(contract = contract), FORMATTER)!!

    @Test
    fun `an awaiting section tags both parties awaiting signature`() {
        val section = sectionOf(contractOf(ContractStatus.PENDING_SIGNATURE))

        assertEquals(LeaseAgreementViews.AWAITING_TAG, section.tag)
        assertEquals(LeaseAgreementViews.AWAITING_TAG, section.ownerTag)
        assertEquals(LeaseAgreementViews.AWAITING_TAG, section.renterTag)
        assertFalse(section.canCreate)
        assertNull(section.signedAt)
        assertNull(section.validUntil)
    }

    @Test
    fun `an awaiting section shows the party that signed and the other awaiting`() {
        val section = sectionOf(contractOf(ContractStatus.PENDING_SIGNATURE, ownerSigned = true))

        assertEquals(LeaseAgreementViews.AWAITING_TAG, section.tag)
        assertEquals(
            LeaseTagView("Signé le ${FORMATTER.date(Date.from(Instant.parse("2026-12-20T10:00:00Z")))}", "success"),
            section.ownerTag,
        )
        assertEquals(LeaseAgreementViews.AWAITING_TAG, section.renterTag)
        assertFalse(section.canCreate)
    }

    @Test
    fun `a signed section shows Signé, both signed dates and the signed rows`() {
        val section = sectionOf(
            contractOf(
                ContractStatus.SIGNED,
                ownerSigned = true,
                renterSigned = true,
                signedAt = "2026-12-22T10:00:00Z",
                validUntil = "2027-12-22T10:00:00Z",
            ),
        )

        assertEquals(LeaseAgreementViews.SIGNED_TAG, section.tag)
        assertEquals(
            LeaseTagView("Signé le ${FORMATTER.date(Date.from(Instant.parse("2026-12-20T10:00:00Z")))}", "success"),
            section.ownerTag,
        )
        assertEquals(
            LeaseTagView("Signé le ${FORMATTER.date(Date.from(Instant.parse("2026-12-22T10:00:00Z")))}", "success"),
            section.renterTag,
        )
        assertEquals(FORMATTER.date(Date.from(Instant.parse("2026-12-22T10:00:00Z"))), section.signedAt)
        assertEquals(FORMATTER.date(Date.from(Instant.parse("2027-12-22T10:00:00Z"))), section.validUntil)
        assertFalse(section.canCreate)
    }

    @Test
    fun `an expired section shows Expiré, Non signé and allows a new agreement`() {
        val section = sectionOf(contractOf(ContractStatus.EXPIRED))

        assertEquals(LeaseAgreementViews.EXPIRED_TAG, section.tag)
        assertEquals(LeaseAgreementViews.UNSIGNED_TAG, section.ownerTag)
        assertEquals(LeaseAgreementViews.UNSIGNED_TAG, section.renterTag)
        assertTrue(section.canCreate)
        assertNull(section.signedAt)
        assertNull(section.validUntil)
    }

    @Test
    fun `AC3 - a cancelled section shows Annulé, Non signé and allows a new agreement`() {
        val section = sectionOf(contractOf(ContractStatus.CANCELLED, ownerSigned = true))

        assertEquals(LeaseAgreementViews.CANCELLED_TAG, section.tag)
        assertEquals(LeaseTagView("Annulé", "neutral"), section.tag)
        assertEquals("BAIL-2026-000001", section.number)
        assertEquals(LeaseAgreementViews.UNSIGNED_TAG, section.ownerTag)
        assertEquals(LeaseAgreementViews.UNSIGNED_TAG, section.renterTag)
        assertEquals(LeaseTagView("Non signé", "neutral"), section.ownerTag)
        assertEquals(LeaseTagView("Non signé", "neutral"), section.renterTag)
        assertTrue(section.canCreate)
        assertEquals("/mandates/3014/lease-agreement/ctr-lease-3014", section.openUrl)
        assertNull(section.signedAt)
        assertNull(section.validUntil)
    }

    @Test
    fun `the draft agreement view offers the draft panel and the actions`() {
        val view = agreementView(contract = contractOf(ContractStatus.DRAFT))

        assertEquals(LeaseAgreementViews.PANEL_DRAFT, view.panel)
        assertTrue(view.editable)
        assertTrue(view.sendable)
        assertNull(view.remainingParty)
        assertNull(view.signedAt)
        assertNull(view.validUntil)
        assertNull(view.signedCopyUrl)
        assertTrue(view.editUrl.endsWith("/edit"))
        assertEquals("/mandates/3014/lease-agreement/ctr-lease-3014/send", view.sendUrl)
    }

    @Test
    fun `the awaiting agreement view shows the deadline and stays editable`() {
        val view = agreementView(
            contract = contractOf(ContractStatus.PENDING_SIGNATURE).copy(
                signatureDeadline = Date.from(Instant.parse("2027-01-03T00:00:00Z")),
            ),
        )

        assertEquals(LeaseAgreementViews.PANEL_AWAITING, view.panel)
        assertEquals(FORMATTER.date(Date.from(Instant.parse("2027-01-03T00:00:00Z"))), view.deadline)
        assertTrue(view.editable)
        assertTrue(view.sendable)
        assertNull(view.remainingParty)
    }

    @Test
    fun `the one-signed agreement view names the remaining party and locks the agreement`() {
        val ownerSigned = agreementView(contract = contractOf(ContractStatus.PENDING_SIGNATURE, ownerSigned = true))
        assertEquals(LeaseAgreementViews.PANEL_AWAITING_ONE, ownerSigned.panel)
        assertEquals(LeaseAgreementViews.REMAINING_RENTER, ownerSigned.remainingParty)
        assertFalse(ownerSigned.editable)
        assertFalse(ownerSigned.sendable)

        val renterSigned = agreementView(contract = contractOf(ContractStatus.PENDING_SIGNATURE, renterSigned = true))
        assertEquals(LeaseAgreementViews.PANEL_AWAITING_ONE, renterSigned.panel)
        assertEquals(LeaseAgreementViews.REMAINING_OWNER, renterSigned.remainingParty)
        assertFalse(renterSigned.editable)
    }

    @Test
    fun `the signed agreement view carries the signed section and its copy only when present`() {
        val signed = agreementView(
            contract = contractOf(
                ContractStatus.SIGNED,
                ownerSigned = true,
                renterSigned = true,
                signedAt = "2026-12-22T10:00:00Z",
                validUntil = "2027-12-22T10:00:00Z",
                signedContentUrl = "https://sign.example/contracts/signed.pdf",
            ),
        )

        assertEquals(LeaseAgreementViews.PANEL_SIGNED, signed.panel)
        assertEquals(FORMATTER.date(Date.from(Instant.parse("2026-12-22T10:00:00Z"))), signed.signedAt)
        assertEquals(FORMATTER.date(Date.from(Instant.parse("2027-12-22T10:00:00Z"))), signed.validUntil)
        assertEquals("https://sign.example/contracts/signed.pdf", signed.signedCopyUrl)
        assertFalse(signed.editable)
        assertFalse(signed.sendable)

        val withoutCopy = agreementView(
            contract = contractOf(
                ContractStatus.SIGNED,
                ownerSigned = true,
                renterSigned = true,
                signedAt = "2026-12-22T10:00:00Z",
                validUntil = "2027-12-22T10:00:00Z",
            ),
        )
        assertNull(withoutCopy.signedCopyUrl)
    }

    @Test
    fun `the expired agreement view shows the expired panel and no action`() {
        val view = agreementView(contract = contractOf(ContractStatus.EXPIRED))

        assertEquals(LeaseAgreementViews.PANEL_EXPIRED, view.panel)
        assertFalse(view.editable)
        assertFalse(view.sendable)
        assertNull(view.signedAt)
        assertNull(view.validUntil)
    }

    @Test
    fun `AC3 - the cancelled agreement view shows the cancelled panel, Non signé and no action`() {
        val view = agreementView(contract = contractOf(ContractStatus.CANCELLED, ownerSigned = true))

        assertEquals(LeaseAgreementViews.PANEL_CANCELLED, view.panel)
        assertEquals(LeaseAgreementViews.CANCELLED_TAG, view.tag)
        assertEquals(LeaseTagView("Annulé", "neutral"), view.tag)
        assertEquals(LeaseAgreementViews.UNSIGNED_TAG, view.owner.tag)
        assertEquals(LeaseAgreementViews.UNSIGNED_TAG, view.renter.tag)
        assertEquals(LeaseTagView("Non signé", "neutral"), view.owner.tag)
        assertEquals(LeaseTagView("Non signé", "neutral"), view.renter.tag)
        assertFalse(view.editable)
        assertFalse(view.sendable)
        assertFalse(view.cancellable)
        assertFalse(view.cancelOpen)
        assertNull(view.signedAt)
        assertNull(view.validUntil)
        assertNull(view.signedCopyUrl)
    }

    @Test
    fun `AC2 - cancellable and cancelOpen follow each status`() {
        for (status in listOf(ContractStatus.DRAFT, ContractStatus.PENDING_SIGNATURE)) {
            assertTrue(agreementView(contract = contractOf(status)).cancellable, status.name)
            assertFalse(agreementView(contract = contractOf(status)).cancelOpen, status.name)
            assertFalse(agreementView(contract = contractOf(status), cancel = "0").cancelOpen, status.name)
            assertTrue(agreementView(contract = contractOf(status), cancel = "1").cancelOpen, status.name)
        }
        assertTrue(
            agreementView(contract = contractOf(ContractStatus.PENDING_SIGNATURE, ownerSigned = true), cancel = "1").cancelOpen,
        )
        for (status in listOf(ContractStatus.SIGNED, ContractStatus.EXPIRED, ContractStatus.CANCELLED, ContractStatus.UNKNOWN)) {
            val view = agreementView(contract = contractOf(status), cancel = "1")
            assertFalse(view.cancellable, status.name)
            assertFalse(view.cancelOpen, status.name)
        }
    }

    @Test
    fun `an unexpected agreement status renders the unavailable panel`() {
        assertEquals(LeaseAgreementViews.PANEL_UNAVAILABLE, agreementView(contract = contractOf(ContractStatus.UNKNOWN)).panel)
    }

    @Test
    fun `the outcome flashes carry their text and tone`() {
        assertEquals(LeaseAgreementOutcomes.SAVED_TEXT, LeaseAgreementOutcomes.text(LeaseAgreementOutcomes.SAVED))
        assertEquals(LeaseAgreementOutcomes.UPDATED_TEXT, LeaseAgreementOutcomes.text(LeaseAgreementOutcomes.UPDATED))
        assertEquals(LeaseAgreementOutcomes.SENT_TEXT, LeaseAgreementOutcomes.text(LeaseAgreementOutcomes.SENT))
        assertEquals(LeaseAgreementOutcomes.RESENT_TEXT, LeaseAgreementOutcomes.text(LeaseAgreementOutcomes.RESENT))
        assertEquals(LeaseAgreementOutcomes.CANCELLED_TEXT, LeaseAgreementOutcomes.text(LeaseAgreementOutcomes.CANCELLED))
        assertEquals("success", LeaseAgreementOutcomes.style(LeaseAgreementOutcomes.CANCELLED))
        assertEquals(LeaseAgreementOutcomes.CHANGED_TEXT, LeaseAgreementOutcomes.text(LeaseAgreementOutcomes.CHANGED))
        assertEquals(LeaseAgreementOutcomes.ERROR_TEXT, LeaseAgreementOutcomes.text(LeaseAgreementOutcomes.ERROR))
        assertEquals("success", LeaseAgreementOutcomes.style(LeaseAgreementOutcomes.SENT))
        assertEquals("success", LeaseAgreementOutcomes.style(LeaseAgreementOutcomes.RESENT))
        assertEquals("warning", LeaseAgreementOutcomes.style(LeaseAgreementOutcomes.CHANGED))
        assertEquals("error", LeaseAgreementOutcomes.style(LeaseAgreementOutcomes.ERROR))
        assertNull(LeaseAgreementOutcomes.text("unknown"))
        assertEquals("", LeaseAgreementOutcomes.style("unknown"))

        val view = agreementView(contract = contractOf(ContractStatus.PENDING_SIGNATURE), outcome = LeaseAgreementOutcomes.SENT)
        assertEquals(
            LeaseFlashView(LeaseAgreementOutcomes.SENT, LeaseAgreementOutcomes.SENT_TEXT, "success"),
            view.flash,
        )
        assertNull(agreementView(contract = contractOf(ContractStatus.PENDING_SIGNATURE)).flash)
    }
}
