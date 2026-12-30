package com.wutsi.ndopify.onboarding.server.conversation

import com.wutsi.ndopify.listing.dto.FurnitureType
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.onboarding.server.domain.OnboardingDraftEntity
import com.wutsi.ndopify.onboarding.server.domain.OnboardingStep
import com.wutsi.ndopify.refdata.server.domain.LocationEntity
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.TenantFormatter
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OnboardingCopyTest {
    private val tenant = TenantEntity(
        id = 1L,
        name = "Ndopify",
        countryCode = "CM",
        currencyCode = "XAF",
        currencySymbol = "FCFA",
        locales = listOf("fr-CM"),
        numberFormat = "#,##0",
        monetaryFormat = "#,##0 FCFA",
        dateFormat = "dd MMM yyyy",
        timeFormat = "HH:mm",
        timeZone = "Africa/Douala",
        partnerCentralUrl = "https://npc.example",
    )
    private val formatter = TenantFormatter(tenant)
    private val yaounde = LocationEntity(id = 10L, name = "Yaoundé", country = "CM")
    private val douala = LocationEntity(id = 11L, name = "Douala", country = "CM")
    private val bastos = LocationEntity(id = 100L, name = "Bastos", country = "CM", parentId = 10L)
    private val biyemAssi = LocationEntity(id = 101L, name = "Biyem-Assi", country = "CM", parentId = 10L)
    private val nlongkak = LocationEntity(id = 102L, name = "Nlongkak", country = "CM", parentId = 10L)
    private val anguissa = LocationEntity(id = 103L, name = "Anguissa", country = "CM", parentId = 10L)

    private fun draft(
        listingType: ListingType = ListingType.RENTAL,
        propertyType: PropertyType = PropertyType.APARTMENT,
        propertyCategory: PropertyCategory? = null,
        furnitureType: FurnitureType? = null,
        rooms: String? = "3",
        bathrooms: Int? = 2,
        area: Int? = 120,
        price: Long = 150_000L,
        securityDeposit: Int? = 2,
        advanceRent: Int? = 1,
        leaseTerm: Int? = 12,
        availableFrom: LocalDate? = LocalDate.of(2027, 1, 15),
    ) = OnboardingDraftEntity(
        id = 1L,
        step = OnboardingStep.RECAP,
        listingType = listingType,
        propertyCategory = propertyCategory,
        propertyType = propertyType,
        cityId = 10L,
        neighborhoodId = 100L,
        rooms = rooms,
        bathrooms = bathrooms,
        area = area,
        price = price,
        securityDeposit = securityDeposit,
        advanceRent = advanceRent,
        leaseTerm = leaseTerm,
        availableFrom = availableFrom,
        ownerFirstName = "Étienne",
        ownerLastName = "Nkoulou",
        ownerEmail = "etienne.nkoulou@exemple.test",
        ownerWhatsapp = "+237690000042",
        furnitureType = furnitureType,
    )

    private fun saleDraft(
        propertyType: PropertyType = PropertyType.HOUSE,
        propertyCategory: PropertyCategory? = null,
        furnitureType: FurnitureType? = null,
        rooms: String? = null,
        bathrooms: Int? = null,
        area: Int? = null,
    ) = draft(
        listingType = ListingType.SALE,
        propertyType = propertyType,
        propertyCategory = propertyCategory,
        furnitureType = furnitureType,
        rooms = rooms,
        bathrooms = bathrooms,
        area = area,
        price = 45_000_000L,
        securityDeposit = null,
        advanceRent = null,
        leaseTerm = null,
        availableFrom = null,
    )

    private fun draftWithAmenities(
        vararg amenities: OnboardingAmenity,
        draft: OnboardingDraftEntity = draft(),
    ): OnboardingDraftEntity = amenities.fold(draft) { current, amenity -> amenity.set(current, true) }

    private fun assertAskingLine(message: ChatMessage) {
        val lastLine = message.text.substringAfterLast('\n')
        assertEquals(
            listOf(ChatSpan(message.text.length - lastLine.length, message.text.length)),
            message.emphasis,
        )
    }

    @Test
    fun `AC1 - every question prompt emphasizes only its asking line`() {
        val availableFrom = LocalDate.of(2027, 1, 15)
        val prompts = listOf(
            OnboardingCopy.transactionPrompt().messages.single(),
            OnboardingCopy.categoryPrompt().messages.single(),
            OnboardingCopy.typePrompt(PropertyCategory.RESIDENTIAL, ListingType.RENTAL).messages.single(),
            OnboardingCopy.cityPrompt(10L, "Yaoundé").messages.single(),
            OnboardingCopy.cityListPrompt(listOf(douala, yaounde)).messages.single(),
            OnboardingCopy.neighbourhoodSectorPrompt("Yaoundé", listOf(bastos)).messages.single(),
            OnboardingCopy.neighbourhoodOtherPrompt(
                "Yaoundé",
                81,
                listOf(LocationEntity(id = 103L, name = "Anguissa", country = "CM", parentId = 10L)),
            ).messages.single(),
            OnboardingCopy.neighbourhoodCityPrompt(
                "Douala",
                3,
                listOf(LocationEntity(id = 20L, name = "Akwa", country = "CM", parentId = 11L)),
            ).messages.single(),
            OnboardingCopy.neighbourhoodSearchPrompt(
                "Yaoundé",
                "ek",
                listOf(LocationEntity(id = 103L, name = "Ekié", country = "CM", parentId = 10L)),
            ).messages.single(),
            OnboardingCopy.roomsPrompt().messages.single(),
            OnboardingCopy.bathroomsPrompt().messages.single(),
            OnboardingCopy.areaPrompt().messages.single(),
            OnboardingCopy.furniturePrompt().messages.single(),
            OnboardingCopy.amenitiesPrompt(OnboardingAmenity.Group.WATER, draft()).messages.single(),
            OnboardingCopy.amenitiesPrompt(OnboardingAmenity.Group.ELECTRICITY, draft()).messages.single(),
            OnboardingCopy.amenitiesPrompt(OnboardingAmenity.Group.ACCESS, draft()).messages.single(),
            OnboardingCopy.amenitiesInvalidPrompt(OnboardingAmenity.Group.WATER, draft()).messages.single(),
            OnboardingCopy.salePricePrompt(formatter).messages.single(),
            OnboardingCopy.rentPrompt(formatter).messages.single(),
            OnboardingCopy.depositPrompt().messages.single(),
            OnboardingCopy.advancePrompt().messages.single(),
            OnboardingCopy.leaseTermPrompt().messages.single(),
            OnboardingCopy.availabilityPrompt().messages.single(),
            OnboardingCopy.availabilityDatePrompt().messages.single(),
            OnboardingCopy.ownerFirstNamePrompt(formatter, availableFrom),
            OnboardingCopy.ownerLastNamePrompt(),
            OnboardingCopy.ownerEmailPrompt(),
            OnboardingCopy.ownerWhatsappPrompt(formatter),
            OnboardingCopy.photosPrompt().messages.single(),
            OnboardingCopy.editPickerPrompt(amenities = true).messages.single(),
            OnboardingCopy.editPickerPrompt(ListingType.SALE, amenities = true).messages.single(),
            OnboardingCopy.editRentPrompt(150_000L, formatter).messages.single(),
            OnboardingCopy.draftExistsPrompt("Location · Appartement · Yaoundé — Bastos", 4),
        )
        prompts.forEach { assertAskingLine(it) }

        val firstName = OnboardingCopy.ownerFirstNamePrompt(formatter, availableFrom)
        assertTrue(firstName.text.startsWith("Étape 6 sur 8 · Propriétaire\nDisponible à partir du "))
        assertTrue(firstName.emphasis.single().start == firstName.text.length - "Prénom du propriétaire :".length)

        val draft = OnboardingCopy.draftExistsPrompt("Location · Appartement · Yaoundé — Bastos", 4)
        assertTrue(draft.text.startsWith("Brouillon en cours\n"))
        assertTrue(draft.text.endsWith("\n\nReprendre ou recommencer ? Recommencer efface ce brouillon."))
    }

    @Test
    fun `AC1 - acknowledgement, refusal, recap, attestation and handoff messages carry no emphasis`() {
        val plain = listOf(
            OnboardingCopy.unlinked().messages.single(),
            OnboardingCopy.unverified(null).messages.single(),
            OnboardingCopy.group("@ndopify_bot").messages.single(),
            OnboardingCopy.categoryInvalidPrompt().messages[0],
            OnboardingCopy.typeInvalidPrompt(PropertyCategory.RESIDENTIAL, ListingType.RENTAL).messages[0],
            OnboardingCopy.neighbourhoodInvalid("Yaoundé", listOf(bastos)).messages.single(),
            OnboardingCopy.photosCountPrompt(1).messages.single(),
            OnboardingCopy.photosLimitPrompt().messages.single(),
            OnboardingCopy.photosInvalidPrompt().messages.single(),
            OnboardingCopy.recap(draft(), "Yaoundé", "Bastos", formatter, photoCount = 2).messages[0],
            OnboardingCopy.recap(draft(), "Yaoundé", "Bastos", formatter, photoCount = 2).messages[1],
            OnboardingCopy.handoff(PropertyType.APARTMENT, "Bastos", 203L, "https://npc.example").messages.single(),
            OnboardingCopy.confirmFailed().messages.single(),
            OnboardingCopy.unavailable().messages.single(),
            ChatMessage("Réponse mise à jour."),
            ChatMessage("Loyer mis à jour."),
            ChatMessage("Adresse e-mail invalide. Exemple : nom@exemple.test."),
            ChatMessage(OnboardingCopy.expired()),
            ChatMessage(OnboardingCopy.cancelled("Location · Appartement · Yaoundé — Bastos")),
        )
        plain.forEach { assertTrue(it.emphasis.isEmpty(), it.text) }
    }

    @Test
    fun `AC2 - answerLine and answering carry the tapped button label without changing the messages`() {
        assertEquals("Réponse : Location", OnboardingCopy.answerLine("Location"))
        val prompt = OnboardingCopy.transactionPrompt()
        val answered = OnboardingCopy.answering(prompt, "Location")
        assertEquals("Réponse : Location", answered.answerLine)
        assertEquals(prompt.messages, answered.messages)

        assertEquals(
            listOf("Maintenant", "1 mois", "3 mois", "Autre date"),
            AvailabilityChoice.entries.map { OnboardingCopy.availabilityLabel(it) },
        )
        assertEquals(
            listOf(
                "Transaction",
                "Type de bien",
                "Ville",
                "Quartier",
                "Informations clés",
                "Équipements",
                "Prix de vente",
                "Loyer",
                "Dépôt de garantie",
                "Avance",
                "Durée du bail",
                "Disponible à partir du",
                "Propriétaire",
                "Photos",
            ),
            listOf(
                OnboardingEdit.TRANSACTION,
                OnboardingEdit.TYPE,
                OnboardingEdit.CITY,
                OnboardingEdit.NEIGHBOURHOOD,
                OnboardingEdit.FACTS,
                OnboardingEdit.AMENITIES,
                OnboardingEdit.SALE_PRICE,
                OnboardingEdit.RENT,
                OnboardingEdit.DEPOSIT,
                OnboardingEdit.ADVANCE,
                OnboardingEdit.LEASE_TERM,
                OnboardingEdit.AVAILABILITY,
                OnboardingEdit.OWNER,
                OnboardingEdit.PHOTOS,
            ).map { OnboardingCopy.editLabel(it) },
        )
        assertEquals("Autre ville", OnboardingCopy.OTHER_CITY_LABEL)
        assertEquals("Autre quartier", OnboardingCopy.OTHER_NEIGHBOURHOOD_LABEL)
        val values = OnboardingCopy.availabilityPrompt().messages.single().buttons.map { it.label }
        assertEquals(listOf("Maintenant", "1 mois", "3 mois", "Autre date"), values)
        val edits = OnboardingCopy.editPickerPrompt(amenities = true).messages.single().buttons.map { it.label }
        assertTrue(edits.containsAll(listOf("Transaction", "Type de bien", "Propriétaire", "Loyer", "Photos")))
    }

    @Test
    fun `AC1 - access and entry copy matches the approved prototype without deferred lines`() {
        val intro = OnboardingCopy.entry(48).messages[0]
        assertEquals(
            "Ajouter un bien\n" +
                "Enregistrez le mandat d'un bien que vous gérez déjà pour un client. Votre client n'a rien à signer.\n\n" +
                "Vos réponses sont conservées 48 h ; envoyez /cancel pour effacer.",
            intro.text,
        )
        assertTrue(intro.buttons.isEmpty())

        assertEquals("Location ou vente ?", OnboardingCopy.TRANSACTION_PROMPT)
        assertEquals("Étape 1 sur 8 · Transaction", OnboardingCopy.TRANSACTION_META)
        assertEquals("Location", OnboardingCopy.transactionLabel(ListingType.RENTAL))
        assertEquals("Vente", OnboardingCopy.transactionLabel(ListingType.SALE))

        val transaction = OnboardingCopy.transactionPrompt().messages.single()
        assertEquals(
            "Étape 1 sur 8 · Transaction\nLocation ou vente ?",
            transaction.text,
        )
        assertEquals(listOf("Location", "Vente"), transaction.buttons.map { it.label })
        assertEquals(
            listOf(
                ChatButton("Location", action = OnboardingActions.transaction(ListingType.RENTAL)),
                ChatButton("Vente", action = OnboardingActions.transaction(ListingType.SALE)),
            ),
            transaction.buttons,
        )
        assertEquals("transaction:RENTAL", OnboardingActions.transaction(ListingType.RENTAL))
        assertEquals("transaction:SALE", OnboardingActions.transaction(ListingType.SALE))

        val entry = OnboardingCopy.entry(48)
        assertEquals(2, entry.messages.size)
        assertEquals(intro, entry.messages[0])
        assertEquals(transaction, entry.messages[1])

        val unlinked = OnboardingCopy.unlinked()
        assertEquals(
            "Ajouter un bien est réservé aux comptes agents liés à Ndopify.\n" +
                "Pour lier ce compte :\n" +
                "1. Dans votre espace agent, ouvrez la page Telegram et demandez votre lien.\n" +
                "2. Ouvrez le lien reçu par e-mail depuis l'appareil où Telegram est installé.\n" +
                "3. Appuyez sur Démarrer.",
            unlinked.messages.single().text,
        )
        assertTrue(unlinked.messages.single().buttons.isEmpty())

        val unverified = OnboardingCopy.unverified("https://npc.example/")
        assertEquals(
            "Votre compte agent doit être vérifié pour ajouter un bien.\n" +
                "Complétez votre vérification d'identité dans Partner Central, puis revenez dans cette conversation.",
            unverified.messages.single().text,
        )
        assertEquals(
            listOf(ChatButton("Vérifier mon identité", url = "https://npc.example/kyc")),
            unverified.messages.single().buttons,
        )
        assertTrue(OnboardingCopy.unverified(null).messages.single().buttons.isEmpty())
        assertTrue(OnboardingCopy.unverified("  ").messages.single().buttons.isEmpty())

        val group = OnboardingCopy.group("@ndopify_bot")
        assertEquals(
            "Ajouter un bien se fait en conversation privée avec le bot. Ouvrez une discussion privée pour continuer.",
            group.messages.single().text,
        )
        assertEquals(
            listOf(ChatButton("Ouvrir la discussion privée", url = "https://t.me/ndopify_bot")),
            group.messages.single().buttons,
        )
    }

    @Test
    fun `AC1 - entry sends the transaction question and the category prompt is step 2 of 8`() {
        val entry = OnboardingCopy.entry(48)
        assertEquals(2, entry.messages.size)
        assertEquals("Ajouter un bien\n" + OnboardingCopy.intro(48), entry.messages[0].text)
        assertEquals("Étape 1 sur 8 · Transaction\nLocation ou vente ?", entry.messages[1].text)
        assertEquals(
            listOf(
                ChatButton("Location", action = OnboardingActions.transaction(ListingType.RENTAL)),
                ChatButton("Vente", action = OnboardingActions.transaction(ListingType.SALE)),
            ),
            entry.messages[1].buttons,
        )

        val category = OnboardingCopy.categoryPrompt().messages.single()
        assertEquals(
            "Étape 2 sur 8 · Catégorie\nLe bien est-il pour y habiter ou pour une activité ?",
            category.text,
        )
        assertEquals(
            listOf(
                ChatButton("Résidentiel", action = OnboardingActions.category(PropertyCategory.RESIDENTIAL)),
                ChatButton("Commercial", action = OnboardingActions.category(PropertyCategory.COMMERCIAL)),
            ),
            category.buttons,
        )
        assertEquals("Choisissez la catégorie du bien.", OnboardingCopy.CATEGORY_INVALID)
        val invalid = OnboardingCopy.categoryInvalidPrompt()
        assertEquals(2, invalid.messages.size)
        assertEquals(OnboardingCopy.CATEGORY_INVALID, invalid.messages[0].text)
        assertEquals(category, invalid.messages[1])
    }

    @Test
    fun `AC2 - type prompt offers only the category's types for the transaction with Proposer un bien labels and Retour`() {
        fun labelsAndActions(category: PropertyCategory, listingType: ListingType): Pair<List<String>, List<String?>> {
            val prompt = OnboardingCopy.typePrompt(category, listingType).messages.single()
            return prompt.buttons.map { it.label } to prompt.buttons.map { it.action }
        }

        val residentialRental = OnboardingCopy.typePrompt(PropertyCategory.RESIDENTIAL, ListingType.RENTAL)
            .messages.single()
        assertEquals("Étape 2 sur 8 · Type de bien\nQuel type de bien ?", residentialRental.text)
        assertEquals(
            listOf("Appartement", "Villa, maison", "Chambre", "Studio", "Duplex", "Retour"),
            residentialRental.buttons.map { it.label },
        )
        assertEquals(
            listOf(
                OnboardingActions.type(PropertyType.APARTMENT),
                OnboardingActions.type(PropertyType.HOUSE),
                OnboardingActions.type(PropertyType.ROOM),
                OnboardingActions.type(PropertyType.STUDIO),
                OnboardingActions.type(PropertyType.DUPLEX),
                OnboardingActions.TYPE_BACK,
            ),
            residentialRental.buttons.map { it.action },
        )

        val commercialRental = labelsAndActions(PropertyCategory.COMMERCIAL, ListingType.RENTAL)
        assertEquals(
            listOf("Bureau", "Boutique, local commercial", "Entrepôt, local industriel", "Retour"),
            commercialRental.first,
        )
        assertEquals(
            listOf(
                OnboardingActions.type(PropertyType.OFFICE),
                OnboardingActions.type(PropertyType.RETAIL),
                OnboardingActions.type(PropertyType.INDUSTRIAL),
                OnboardingActions.TYPE_BACK,
            ),
            commercialRental.second,
        )

        val residentialSale = labelsAndActions(PropertyCategory.RESIDENTIAL, ListingType.SALE)
        assertEquals(
            listOf("Appartement", "Villa, maison", "Studio", "Duplex", "Terrain", "Retour"),
            residentialSale.first,
        )
        assertEquals(
            listOf(
                OnboardingActions.type(PropertyType.APARTMENT),
                OnboardingActions.type(PropertyType.HOUSE),
                OnboardingActions.type(PropertyType.STUDIO),
                OnboardingActions.type(PropertyType.DUPLEX),
                OnboardingActions.type(PropertyType.LAND),
                OnboardingActions.TYPE_BACK,
            ),
            residentialSale.second,
        )

        val commercialSale = labelsAndActions(PropertyCategory.COMMERCIAL, ListingType.SALE)
        assertEquals(
            listOf(
                "Bureau",
                "Boutique, local commercial",
                "Entrepôt, local industriel",
                "Terrain",
                "Immeuble entier",
                "Retour",
            ),
            commercialSale.first,
        )
        assertEquals(
            listOf(
                OnboardingActions.type(PropertyType.OFFICE),
                OnboardingActions.type(PropertyType.RETAIL),
                OnboardingActions.type(PropertyType.INDUSTRIAL),
                OnboardingActions.type(PropertyType.LAND),
                OnboardingActions.type(PropertyType.BUILDING),
                OnboardingActions.TYPE_BACK,
            ),
            commercialSale.second,
        )

        assertFalse(residentialRental.buttons.map { it.label }.contains("Terrain"))
        assertFalse(residentialRental.buttons.map { it.label }.contains("Immeuble entier"))
        assertFalse(commercialRental.first.contains("Terrain"))
        assertFalse(residentialSale.first.contains("Chambre"))
        assertFalse(commercialSale.first.contains("Chambre"))
        assertFalse(commercialSale.first.contains("Appartement"))

        assertEquals("Choisissez le type de bien dans la liste.", OnboardingCopy.INVALID_TYPE)
        val invalid = OnboardingCopy.typeInvalidPrompt(PropertyCategory.RESIDENTIAL, ListingType.RENTAL)
        assertEquals(2, invalid.messages.size)
        assertEquals(OnboardingCopy.INVALID_TYPE, invalid.messages[0].text)
        assertEquals(residentialRental, invalid.messages[1])
    }

    @Test
    fun `AC2 - city and neighbourhood copy matches the approved prototype`() {
        val city = OnboardingCopy.cityPrompt(10L, "Yaoundé").messages.single()
        assertEquals(
            "Étape 3 sur 8 · Ville\nVotre ville enregistrée est Yaoundé. On continue à Yaoundé ?",
            city.text,
        )
        assertEquals(
            listOf(
                ChatButton("Yaoundé", action = OnboardingActions.city(10L)),
                ChatButton("Autre ville", action = OnboardingActions.CITY_OTHER),
            ),
            city.buttons,
        )

        val cityList = OnboardingCopy.cityListPrompt(listOf(yaounde, douala)).messages.single()
        assertEquals(
            "Étape 3 sur 8 · Ville\nChoisissez la ville. Écrivez son nom ou choisissez dans la liste :",
            cityList.text,
        )
        assertEquals(
            listOf(
                ChatButton("Yaoundé", action = OnboardingActions.city(10L)),
                ChatButton("Douala", action = OnboardingActions.city(11L)),
            ),
            cityList.buttons,
        )
        assertEquals("Aucune ville ne correspond. Essayez un autre nom.", OnboardingCopy.CITY_NO_MATCH)

        val covered = listOf(bastos, biyemAssi, nlongkak)
        val sector = OnboardingCopy.neighbourhoodSectorPrompt("Yaoundé", covered).messages.single()
        assertEquals("Étape 3 sur 8 · Quartier\nVotre secteur à Yaoundé :", sector.text)
        assertEquals(
            listOf(
                ChatButton("Bastos", action = OnboardingActions.neighbourhood(100L)),
                ChatButton("Biyem-Assi", action = OnboardingActions.neighbourhood(101L)),
                ChatButton("Nlongkak", action = OnboardingActions.neighbourhood(102L)),
                ChatButton("Autre quartier", action = OnboardingActions.NEIGHBOURHOOD_OTHER),
            ),
            sector.buttons,
        )

        val other = OnboardingCopy.neighbourhoodOtherPrompt("Yaoundé", 81, listOf(anguissa)).messages.single()
        assertEquals(
            "Étape 3 sur 8 · Quartier\nTous les quartiers de Yaoundé (81). Écrivez le nom du quartier pour le rechercher, ou choisissez dans la liste :",
            other.text,
        )
        assertEquals(listOf(ChatButton("Anguissa", action = OnboardingActions.neighbourhood(103L))), other.buttons)

        val otherCity = OnboardingCopy.neighbourhoodCityPrompt("Douala", 117, listOf(LocationEntity(id = 200L, name = "Akwa")))
            .messages.single()
        assertEquals(
            "Étape 3 sur 8 · Quartier\nChoisissez le quartier à Douala (117 quartiers). Écrivez son nom ou choisissez dans la liste :",
            otherCity.text,
        )
        assertEquals(listOf(ChatButton("Akwa", action = OnboardingActions.neighbourhood(200L))), otherCity.buttons)

        val search = OnboardingCopy.neighbourhoodSearchPrompt("Yaoundé", "ek", listOf(LocationEntity(id = 104L, name = "Ekié")))
            .messages.single()
        assertEquals("Étape 3 sur 8 · Quartier\nQuartiers de Yaoundé pour « ek » :", search.text)
        assertEquals(listOf(ChatButton("Ekié", action = OnboardingActions.neighbourhood(104L))), search.buttons)

        val invalid = OnboardingCopy.neighbourhoodInvalid("Yaoundé", covered).messages.single()
        assertEquals(
            "Choisissez un quartier dans la liste, ou Autre quartier pour tous les quartiers de Yaoundé.",
            invalid.text,
        )
        assertEquals(sector.buttons, invalid.buttons)
        assertEquals("Aucun quartier ne correspond. Essayez un autre nom.", OnboardingCopy.NEIGHBOURHOOD_NO_MATCH)
    }

    @Test
    fun `AC3 - facts and rental terms copy matches the approved prototype`() {
        val rooms = OnboardingCopy.roomsPrompt().messages.single()
        assertEquals("Étape 4 sur 8 · Informations clés (optionnel)\nCombien de pièces ?", rooms.text)
        assertEquals(
            listOf("1", "2", "3", "4", "5 et +", "Passer"),
            rooms.buttons.map { it.label },
        )
        assertEquals(
            listOf(
                ChatButton("1", action = OnboardingActions.rooms("1")),
                ChatButton("2", action = OnboardingActions.rooms("2")),
                ChatButton("3", action = OnboardingActions.rooms("3")),
                ChatButton("4", action = OnboardingActions.rooms("4")),
                ChatButton("5 et +", action = OnboardingActions.rooms("5+")),
                ChatButton("Passer", action = OnboardingActions.SKIP),
            ),
            rooms.buttons,
        )

        val bathrooms = OnboardingCopy.bathroomsPrompt().messages.single()
        assertEquals("Étape 4 sur 8 · Informations clés (optionnel)\nCombien de salles de bain ?", bathrooms.text)
        assertEquals(
            listOf("1", "2", "3", "4", "Passer"),
            bathrooms.buttons.map { it.label },
        )
        assertEquals(
            listOf(
                ChatButton("1", action = OnboardingActions.bathrooms(1)),
                ChatButton("2", action = OnboardingActions.bathrooms(2)),
                ChatButton("3", action = OnboardingActions.bathrooms(3)),
                ChatButton("4", action = OnboardingActions.bathrooms(4)),
                ChatButton("Passer", action = OnboardingActions.SKIP),
            ),
            bathrooms.buttons,
        )

        val area = OnboardingCopy.areaPrompt().messages.single()
        assertEquals("Étape 4 sur 8 · Informations clés (optionnel)\nQuelle est la surface ? (en m²)", area.text)
        assertEquals(listOf(ChatButton("Passer", action = OnboardingActions.SKIP)), area.buttons)
        assertEquals("Indiquez une surface en m², par exemple 120.", OnboardingCopy.AREA_INVALID)
        assertEquals("Informations clés mises à jour.", OnboardingCopy.FACTS_UPDATED)

        assertEquals(
            "Étape 5 sur 8 · Loyer\nQuel est le loyer mensuel ? Ex. : 150K FCFA",
            OnboardingCopy.rentPrompt(formatter).messages.single().text,
        )
        assertEquals(
            "Indiquez un loyer en chiffres, par exemple 150K FCFA.",
            OnboardingCopy.rentInvalidMessage(formatter),
        )
        assertEquals(
            "Indiquez le montant en FCFA, ou sans devise.",
            OnboardingCopy.rentForeignCurrencyMessage(formatter),
        )
        assertEquals(
            "Indiquez un loyer d'au moins 5K FCFA par mois.",
            OnboardingCopy.rentBelowMinimumMessage(formatter),
        )
        assertEquals(
            "Étape 5 sur 8 · Dépôt de garantie\nCombien de mois ? (0 pour aucun)",
            OnboardingCopy.depositPrompt().messages.single().text,
        )
        assertEquals(
            "Étape 5 sur 8 · Avance\nCombien de mois ? (0 pour aucune)",
            OnboardingCopy.advancePrompt().messages.single().text,
        )
        assertEquals(
            "Étape 5 sur 8 · Durée du bail\nCombien de mois ? Ex. : 12 mois",
            OnboardingCopy.leaseTermPrompt().messages.single().text,
        )
        assertEquals("Indiquez un nombre de mois entre 0 et 24.", OnboardingCopy.MONTHS_INVALID)
        assertEquals("Indiquez une durée du bail entre 1 et 12 mois.", OnboardingCopy.LEASE_TERM_INVALID)
        assertEquals("Aucun", OnboardingCopy.DEPOSIT_NONE)
        assertEquals("Aucune", OnboardingCopy.ADVANCE_NONE)
        assertEquals("Non renseignées", OnboardingCopy.FACTS_NONE)
    }

    @Test
    fun `AC1 - recap shows the chosen 5 et + rooms label`() {
        val fivePlus = OnboardingCopy.recap(
            draft(rooms = "5+", bathrooms = 2, area = 120),
            "Yaoundé",
            "Bastos",
            formatter,
        ).messages[0].text
        assertTrue(fivePlus.contains("Pièces : 5 et +"))
        assertFalse(fivePlus.contains("Pièces : 5+"))
        assertTrue(fivePlus.contains("Salles de bain : 2"))
        assertTrue(fivePlus.contains("Surface : 120 m²"))

        val three = OnboardingCopy.recap(draft(), "Yaoundé", "Bastos", formatter).messages[0].text
        assertTrue(three.contains("Pièces : 3"))

        val empty = OnboardingCopy.recap(
            draft(rooms = null, bathrooms = null, area = null),
            "Yaoundé",
            "Bastos",
            formatter,
        ).messages[0].text
        assertTrue(empty.contains("Informations clés : Non renseignées"))
    }

    @Test
    fun `AC4 - availability copy matches the approved prototype`() {
        val availability = OnboardingCopy.availabilityPrompt().messages.single()
        assertEquals(
            "Étape 5 sur 8 · Disponible à partir du\nQuand le bien est-il disponible ?",
            availability.text,
        )
        assertEquals(
            listOf("Maintenant", "1 mois", "3 mois", "Autre date"),
            availability.buttons.map { it.label },
        )
        assertEquals(
            listOf(
                OnboardingActions.availability(AvailabilityChoice.NOW),
                OnboardingActions.availability(AvailabilityChoice.ONE_MONTH),
                OnboardingActions.availability(AvailabilityChoice.THREE_MONTHS),
                OnboardingActions.availability(AvailabilityChoice.OTHER),
            ),
            availability.buttons.map { it.action },
        )
        assertEquals(
            "Étape 5 sur 8 · Disponible à partir du\nQuelle date ? Ex. : 15/01/2027",
            OnboardingCopy.availabilityDatePrompt().messages.single().text,
        )
        assertEquals(
            "Indiquez une date au format JJ/MM/AAAA, par exemple 15/01/2027.",
            OnboardingCopy.DATE_INVALID,
        )
        assertEquals(
            "Choisissez une date entre aujourd'hui et dans 12 mois.",
            OnboardingCopy.DATE_OUT_OF_RANGE,
        )
        assertEquals(
            "Disponible à partir du 15 janv. 2027.",
            OnboardingCopy.availabilityConfirmation(LocalDate.of(2027, 1, 15), formatter),
        )
        assertEquals(
            "Étape 6 sur 8 · Propriétaire\nDisponible à partir du 15 janv. 2027.\nPrénom du propriétaire :",
            OnboardingCopy.ownerFirstNamePrompt(formatter, LocalDate.of(2027, 1, 15)).text,
        )
        assertEquals(
            "Étape 6 sur 8 · Propriétaire\nPrénom du propriétaire :",
            OnboardingCopy.ownerFirstNamePrompt(formatter).text,
        )
    }

    @Test
    fun `owner copy matches the prototype and authored additions`() {
        assertEquals(
            "Étape 6 sur 8 · Propriétaire\nNom du propriétaire :",
            OnboardingCopy.ownerLastNamePrompt().text,
        )
        assertEquals(
            "Étape 6 sur 8 · Propriétaire\nE-mail du propriétaire :",
            OnboardingCopy.ownerEmailPrompt().text,
        )
        assertEquals(
            "Ce champ est obligatoire. Envoyez le prénom du propriétaire.",
            OnboardingCopy.requiredField(OnboardingCopy.FIRST_NAME_LABEL),
        )
        assertEquals(
            "Ce champ est obligatoire. Envoyez le nom du propriétaire.",
            OnboardingCopy.requiredField(OnboardingCopy.LAST_NAME_LABEL),
        )
        assertEquals(
            "Ce champ est obligatoire. Envoyez l'e-mail du propriétaire.",
            OnboardingCopy.EMAIL_REQUIRED,
        )
        assertEquals(
            "Ce champ est obligatoire. Envoyez le numéro WhatsApp du propriétaire.",
            OnboardingCopy.WHATSAPP_REQUIRED,
        )
        assertEquals(
            "Utilisez uniquement des lettres, des espaces, des tirets ou des apostrophes.",
            OnboardingCopy.NAME_INVALID,
        )
        assertEquals(
            "Adresse e-mail invalide. Exemple : nom@exemple.test.",
            OnboardingCopy.EMAIL_INVALID,
        )
        assertEquals(
            "Le service est indisponible pour le moment. Votre réponse n'a pas été enregistrée ; renvoyez-la dans un instant.",
            OnboardingCopy.unavailable().messages.single().text,
        )
        assertEquals(
            listOf(ChatButton("Réessayer", action = OnboardingActions.RETRY)),
            OnboardingCopy.unavailable().messages.single().buttons,
        )
    }

    @Test
    fun `AC1 - owner WhatsApp question shows the national example with word joiners and no country code`() {
        val question = OnboardingCopy.ownerWhatsappPrompt(formatter).text
        assertEquals(
            "Étape 6 sur 8 · Propriétaire\nNuméro WhatsApp du propriétaire : Ex. : 6 7\u20601 2\u20603 4\u20605 6\u20607",
            question,
        )
        assertEquals(
            "Étape 6 sur 8 · Propriétaire\nNuméro WhatsApp du propriétaire : Ex. : 6 71 23 45 67",
            question.replace("\u2060", ""),
        )
        assertFalse(question.contains("+237"))

        val senegal = tenant.copy(countryCode = "SN")
        val snQuestion = OnboardingCopy.ownerWhatsappPrompt(TenantFormatter(senegal)).text
        assertEquals(
            "Étape 6 sur 8 · Propriétaire\nNuméro WhatsApp du propriétaire : Ex. : 7\u20600 1\u20602\u20603 4\u20605 6\u20607",
            snQuestion,
        )
        assertFalse(snQuestion.contains("+221"))
        assertFalse(snQuestion.contains("+237"))
    }

    @Test
    fun `AC2 - invalid WhatsApp refusal repeats the national example with word joiners`() {
        val refusal = OnboardingCopy.whatsappInvalidMessage(formatter)
        assertEquals(
            "Ce numéro n'est pas un numéro mobile valide. Exemple : 6 7\u20601 2\u20603 4\u20605 6\u20607",
            refusal,
        )
        assertEquals(
            "Ce numéro n'est pas un numéro mobile valide. Exemple : 6 71 23 45 67",
            refusal.replace("\u2060", ""),
        )
        assertFalse(refusal.contains("+237"))

        val senegal = tenant.copy(countryCode = "SN")
        val snRefusal = OnboardingCopy.whatsappInvalidMessage(TenantFormatter(senegal))
        assertEquals(
            "Ce numéro n'est pas un numéro mobile valide. Exemple : 7\u20600 1\u20602\u20603 4\u20605 6\u20607",
            snRefusal,
        )
        assertFalse(snRefusal.contains("+221"))
        assertFalse(snRefusal.contains("+237"))
    }

    @Test
    fun `AC1 and AC2 - WhatsApp question and refusal omit the example without a mobile example`() {
        for (tenant in listOf(tenant.copy(countryCode = ""), tenant.copy(countryCode = "ZZ"))) {
            val formatter = TenantFormatter(tenant)
            assertEquals(
                "Étape 6 sur 8 · Propriétaire\nNuméro WhatsApp du propriétaire :",
                OnboardingCopy.ownerWhatsappPrompt(formatter).text,
            )
            assertEquals(
                "Ce numéro n'est pas un numéro mobile valide.",
                OnboardingCopy.whatsappInvalidMessage(formatter),
            )
        }
    }

    @Test
    fun `AC6 - recap, edit picker, handoff and failure copy match`() {
        val recap = OnboardingCopy.recap(draft(), "Yaoundé", "Bastos", formatter)
        assertEquals(2, recap.messages.size)
        assertEquals(
            listOf(
                "Récapitulatif",
                "Bien",
                "Transaction : Location",
                "Type de bien : Appartement",
                "Ville : Yaoundé",
                "Quartier : Bastos",
                "Pièces : 3",
                "Salles de bain : 2",
                "Surface : 120 m²",
                "Équipements : Non renseignés",
                "Loyer : 150K FCFA / mois",
                "Dépôt de garantie : 2 mois",
                "Avance : 1 mois",
                "Durée du bail : 12 mois",
                "Disponible à partir du : 15 janv. 2027",
                "Propriétaire",
                "Prénom : Étienne",
                "Nom : Nkoulou",
                "E-mail : etienne.nkoulou@exemple.test",
                "Numéro WhatsApp : +237 6 90 00 00 42",
                "Photos",
                "Photos : Aucune",
            ).joinToString("\n"),
            recap.messages[0].text,
        )
        assertTrue(recap.messages[0].buttons.isEmpty())
        assertEquals(
            "En appuyant sur Confirmer, vous attestez :\nJe confirme avoir l'accord de mon client pour enregistrer ce mandat.",
            recap.messages[1].text,
        )
        assertEquals(
            listOf(
                ChatButton("Confirmer", action = OnboardingActions.CONFIRM),
                ChatButton("Modifier", action = OnboardingActions.MODIFY),
                ChatButton("Annuler", action = OnboardingActions.CANCEL),
            ),
            recap.messages[1].buttons,
        )
        assertEquals("Je confirme avoir l'accord de mon client pour enregistrer ce mandat.", OnboardingCopy.ATTESTATION)

        val emptyRecap = OnboardingCopy.recap(
            draft(rooms = null, bathrooms = null, area = null, securityDeposit = null, advanceRent = null),
            "Yaoundé",
            "Bastos",
            formatter,
        ).messages[0].text
        assertTrue(emptyRecap.contains("Informations clés : Non renseignées"))
        assertTrue(emptyRecap.contains("Dépôt de garantie : Aucun"))
        assertTrue(emptyRecap.contains("Avance : Aucune"))
        assertFalse(emptyRecap.contains("Pièces :"))
        assertFalse(emptyRecap.contains("Salles de bain :"))
        assertFalse(emptyRecap.contains("Surface :"))

        val partialRecap = OnboardingCopy.recap(
            draft(bathrooms = null, area = null),
            "Yaoundé",
            "Bastos",
            formatter,
        ).messages[0].text
        assertTrue(partialRecap.contains("Pièces : 3"))
        assertFalse(partialRecap.contains("Salles de bain :"))
        assertFalse(partialRecap.contains("Surface :"))
        assertFalse(partialRecap.contains("Non renseignées"))

        val picker = OnboardingCopy.editPickerPrompt(amenities = true).messages.single()
        assertEquals("Récapitulatif\nQue voulez-vous modifier ?", picker.text)
        assertEquals(
            listOf(
                "Transaction",
                "Type de bien",
                "Ville",
                "Quartier",
                "Informations clés",
                "Équipements",
                "Loyer",
                "Dépôt de garantie",
                "Avance",
                "Durée du bail",
                "Disponible à partir du",
                "Propriétaire",
                "Photos",
                "Retour au récapitulatif",
            ),
            picker.buttons.map { it.label },
        )
        assertEquals(
            listOf(
                OnboardingActions.edit(OnboardingEdit.TRANSACTION),
                OnboardingActions.edit(OnboardingEdit.TYPE),
                OnboardingActions.edit(OnboardingEdit.CITY),
                OnboardingActions.edit(OnboardingEdit.NEIGHBOURHOOD),
                OnboardingActions.edit(OnboardingEdit.FACTS),
                OnboardingActions.edit(OnboardingEdit.AMENITIES),
                OnboardingActions.edit(OnboardingEdit.RENT),
                OnboardingActions.edit(OnboardingEdit.DEPOSIT),
                OnboardingActions.edit(OnboardingEdit.ADVANCE),
                OnboardingActions.edit(OnboardingEdit.LEASE_TERM),
                OnboardingActions.edit(OnboardingEdit.AVAILABILITY),
                OnboardingActions.edit(OnboardingEdit.OWNER),
                "edit:photos",
                OnboardingActions.RECAP,
            ),
            picker.buttons.map { it.action },
        )
        assertEquals(
            "Étape 5 sur 8 · Loyer\nNouveau loyer mensuel ? Actuel : 150K FCFA",
            OnboardingCopy.editRentPrompt(150_000L, formatter).messages.single().text,
        )
        assertEquals("Loyer mis à jour.", OnboardingCopy.RENT_UPDATED)
        assertEquals("Réponse mise à jour.", OnboardingCopy.UPDATED)

        val handoff = OnboardingCopy.handoff(
            PropertyType.APARTMENT,
            "Bastos",
            203L,
            "https://npc.example/",
        ).messages.single()
        assertEquals(
            "Mandat créé.\nAppartement, Bastos · Location\n" +
                "Le mandat est actif, le propriétaire est enregistré et l'annonce est en brouillon jusqu'à sa soumission pour vérification.\n" +
                "Quand vous serez sur place, envoyez /position pour relever la position GPS du bien, ou complétez-la dans Partner Central.",
            handoff.text,
        )
        assertEquals(
            listOf(
                ChatButton("Voir le mandat", url = "https://npc.example/mandates/203"),
                ChatButton("Ajouter un autre bien", action = OnboardingActions.START),
            ),
            handoff.buttons,
        )
        assertEquals(
            listOf(ChatButton("Ajouter un autre bien", action = OnboardingActions.START)),
            OnboardingCopy.handoff(PropertyType.HOUSE, "Bastos", 203L, null).messages.single().buttons,
        )

        val failed = OnboardingCopy.confirmFailed().messages.single()
        assertEquals(
            "L'enregistrement a échoué. Rien n'a été créé ; vos réponses sont conservées. Réessayez dans un instant.",
            failed.text,
        )
        assertEquals(
            listOf(
                ChatButton("Réessayer", action = OnboardingActions.CONFIRM),
                ChatButton("Annuler", action = OnboardingActions.CANCEL),
            ),
            failed.buttons,
        )
    }

    @Test
    fun `AC3 - sale price copy matches the approved prototype`() {
        assertEquals("Étape 5 sur 8 · Prix de vente", OnboardingCopy.SALE_PRICE_META)
        assertEquals("Prix de vente mis à jour.", OnboardingCopy.SALE_PRICE_UPDATED)

        val prompt = OnboardingCopy.salePricePrompt(formatter).messages.single()
        assertEquals(
            "Étape 5 sur 8 · Prix de vente\nQuel est le prix de vente ? Ex. : 45M FCFA",
            prompt.text,
        )
        assertTrue(prompt.buttons.isEmpty())

        val edit = OnboardingCopy.salePricePrompt(formatter, 45_000_000L).messages.single()
        assertEquals(
            "Étape 5 sur 8 · Prix de vente\nNouveau prix de vente ? Actuel : 45M FCFA",
            edit.text,
        )
        assertTrue(edit.buttons.isEmpty())

        assertEquals(
            "Indiquez un prix de vente en chiffres, par exemple 45M FCFA.",
            OnboardingCopy.salePriceInvalid(formatter),
        )
        assertEquals(
            "Indiquez un prix d'au moins 1M FCFA.",
            OnboardingCopy.salePriceBelowMinimum(formatter),
        )
        assertEquals(
            "Indiquez le montant en FCFA, ou sans devise.",
            OnboardingCopy.rentForeignCurrencyMessage(formatter),
        )
        assertEquals(1_000_000L, OnboardingRules.MIN_SALE_PRICE)
    }

    @Test
    fun `AC5 - sale recap and edit picker match the approved prototype`() {
        val saleRecap = OnboardingCopy.recap(saleDraft(), "Douala", "Bonapriso", formatter)
        assertEquals(2, saleRecap.messages.size)
        assertEquals(
            listOf(
                "Récapitulatif",
                "Bien",
                "Transaction : Vente",
                "Type de bien : Villa, maison",
                "Ville : Douala",
                "Quartier : Bonapriso",
                "Informations clés : Non renseignées",
                "Équipements : Non renseignés",
                "Prix de vente : 45M FCFA",
                "Propriétaire",
                "Prénom : Étienne",
                "Nom : Nkoulou",
                "E-mail : etienne.nkoulou@exemple.test",
                "Numéro WhatsApp : +237 6 90 00 00 42",
                "Photos",
                "Photos : Aucune",
            ).joinToString("\n"),
            saleRecap.messages[0].text,
        )
        val saleRecapText = saleRecap.messages[0].text
        for (forbidden in listOf(
            "Loyer",
            "Dépôt de garantie",
            "Avance",
            "Durée du bail",
            "Disponible à partir du",
        )) {
            assertFalse(saleRecapText.contains(forbidden), "sale recap must not contain '$forbidden'")
        }
        assertTrue(saleRecap.messages[0].buttons.isEmpty())
        assertEquals(
            "En appuyant sur Confirmer, vous attestez :\nJe confirme avoir l'accord de mon client pour enregistrer ce mandat.",
            saleRecap.messages[1].text,
        )
        assertEquals(
            listOf(
                ChatButton("Confirmer", action = OnboardingActions.CONFIRM),
                ChatButton("Modifier", action = OnboardingActions.MODIFY),
                ChatButton("Annuler", action = OnboardingActions.CANCEL),
            ),
            saleRecap.messages[1].buttons,
        )

        val saleWithFacts = OnboardingCopy.recap(
            saleDraft(rooms = "3", bathrooms = 2, area = 120),
            "Yaoundé",
            "Bastos",
            formatter,
        ).messages[0].text
        assertTrue(saleWithFacts.contains("Pièces : 3"))
        assertTrue(saleWithFacts.contains("Salles de bain : 2"))
        assertTrue(saleWithFacts.contains("Surface : 120 m²"))
        assertTrue(saleWithFacts.contains("Prix de vente : 45M FCFA"))
        assertFalse(saleWithFacts.contains("Non renseignées"))
        assertFalse(saleWithFacts.contains("Loyer"))

        val picker = OnboardingCopy.editPickerPrompt(ListingType.SALE, amenities = true).messages.single()
        assertEquals("Récapitulatif\nQue voulez-vous modifier ?", picker.text)
        assertEquals(
            listOf(
                "Transaction",
                "Type de bien",
                "Ville",
                "Quartier",
                "Informations clés",
                "Équipements",
                "Prix de vente",
                "Propriétaire",
                "Photos",
                "Retour au récapitulatif",
            ),
            picker.buttons.map { it.label },
        )
        assertEquals(
            listOf(
                OnboardingActions.edit(OnboardingEdit.TRANSACTION),
                OnboardingActions.edit(OnboardingEdit.TYPE),
                OnboardingActions.edit(OnboardingEdit.CITY),
                OnboardingActions.edit(OnboardingEdit.NEIGHBOURHOOD),
                OnboardingActions.edit(OnboardingEdit.FACTS),
                OnboardingActions.edit(OnboardingEdit.AMENITIES),
                OnboardingActions.edit(OnboardingEdit.SALE_PRICE),
                OnboardingActions.edit(OnboardingEdit.OWNER),
                "edit:photos",
                OnboardingActions.RECAP,
            ),
            picker.buttons.map { it.action },
        )
        val salePickerText = picker.buttons.joinToString("\n") { it.label }
        for (forbidden in listOf(
            "Loyer",
            "Dépôt de garantie",
            "Avance",
            "Durée du bail",
            "Disponible à partir du",
        )) {
            assertFalse(salePickerText.contains(forbidden), "sale picker must not contain '$forbidden'")
        }
    }

    @Test
    fun `AC1 - all progress labels use the approved eight steps`() {
        assertEquals("Étape 1 sur 8 · Transaction", OnboardingCopy.TRANSACTION_META)
        assertEquals("Étape 2 sur 8 · Catégorie", OnboardingCopy.PROPERTY_CATEGORY_META)
        assertEquals("Étape 2 sur 8 · Type de bien", OnboardingCopy.TYPE_META)
        assertEquals("Étape 3 sur 8 · Ville", OnboardingCopy.CITY_META)
        assertEquals("Étape 3 sur 8 · Quartier", OnboardingCopy.NEIGHBOURHOOD_META)
        assertEquals("Étape 4 sur 8 · Informations clés (optionnel)", OnboardingCopy.FACTS_META)
        assertEquals("Étape 5 sur 8 · Loyer", OnboardingCopy.RENT_META)
        assertEquals("Étape 5 sur 8 · Dépôt de garantie", OnboardingCopy.DEPOSIT_META)
        assertEquals("Étape 5 sur 8 · Avance", OnboardingCopy.ADVANCE_META)
        assertEquals("Étape 5 sur 8 · Durée du bail", OnboardingCopy.LEASE_TERM_META)
        assertEquals("Étape 5 sur 8 · Disponible à partir du", OnboardingCopy.AVAILABILITY_META)
        assertEquals("Étape 5 sur 8 · Prix de vente", OnboardingCopy.SALE_PRICE_META)
        assertEquals("Étape 6 sur 8 · Propriétaire", OnboardingCopy.OWNER_META)
        assertEquals("Étape 7 sur 8 · Photos (optionnel)", OnboardingCopy.PHOTOS_META)
        assertEquals("Récapitulatif", OnboardingCopy.RECAP_META)
        assertTrue(allCopy().none { it.contains("sur 7") })
        assertTrue(allCopy().none { it.contains("Étape 1 sur 6") })
        assertTrue(allCopy().none { it.contains("Autre type") })
    }

    @Test
    fun `AC1 - photo prompts and skip copy match the prototype`() {
        assertEquals("Étape 7 sur 8 · Photos (optionnel)", OnboardingCopy.PHOTOS_META)
        assertEquals(
            "Envoyez les photos du bien. Images uniquement, 5 Mo au plus chacune, 20 photos au plus.",
            OnboardingCopy.PHOTOS_PROMPT,
        )
        assertEquals("Aucune photo ajoutée. Vous pourrez en ajouter dans Partner Central.", OnboardingCopy.PHOTOS_NONE)
        assertEquals("Passer", OnboardingCopy.SKIP_LABEL)
        assertEquals("Continuer", OnboardingCopy.CONTINUE_LABEL)
    }

    @Test
    fun `AC2 - the photo count line agrees singular and plural`() {
        assertEquals(
            "1 photo sur 20 enregistrée. Envoyez d'autres photos ou continuez.",
            OnboardingCopy.photoCount(1),
        )
        assertEquals(
            "2 photos sur 20 enregistrées. Envoyez d'autres photos ou continuez.",
            OnboardingCopy.photoCount(2),
        )
        assertEquals(
            "20 photos sur 20 enregistrées. Envoyez d'autres photos ou continuez.",
            OnboardingCopy.photoCount(20),
        )
    }

    @Test
    fun `AC3 - the photo refusal and cap copy match the prototype`() {
        assertEquals("Photo refusée : envoyez une image de 5 Mo au plus, ou passez.", OnboardingCopy.PHOTOS_INVALID)
        assertEquals(
            "Vous avez atteint la limite de 20 photos. Continuez ; vous pourrez compléter dans Partner Central.",
            OnboardingCopy.PHOTOS_LIMIT,
        )
    }

    @Test
    fun `AC4 - both recaps show the Photos section for 0, 1, 2 and 20 photos`() {
        for ((count, label) in listOf(0 to "Aucune", 1 to "1 photo", 2 to "2 photos", 20 to "20 photos")) {
            val rental = OnboardingCopy.recap(draft(), "Yaoundé", "Bastos", formatter, count).messages[0].text
            assertTrue(rental.contains("Photos\nPhotos : $label"), "rental recap with $count photos: $rental")
            assertTrue(
                rental.indexOf("Photos\nPhotos :") > rental.indexOf("Numéro WhatsApp"),
                "rental Photos block must follow the owner block",
            )
            val sale = OnboardingCopy.recap(saleDraft(), "Douala", "Bonapriso", formatter, count).messages[0].text
            assertTrue(sale.contains("Photos\nPhotos : $label"), "sale recap with $count photos: $sale")
            assertTrue(
                sale.indexOf("Photos\nPhotos :") > sale.indexOf("Numéro WhatsApp"),
                "sale Photos block must follow the owner block",
            )
        }
        assertEquals("Aucune", OnboardingCopy.photoRecap(0))
        assertEquals("1 photo", OnboardingCopy.photoRecap(1))
        assertEquals("2 photos", OnboardingCopy.photoRecap(2))
        assertEquals("20 photos", OnboardingCopy.photoRecap(20))
    }

    @Test
    fun `AC4 - both pickers offer Photos before Retour au récapitulatif`() {
        for (type in listOf(ListingType.RENTAL, ListingType.SALE)) {
            val picker = OnboardingCopy.editPickerPrompt(type, amenities = true).messages.single()
            val labels = picker.buttons.map { it.label }
            val actions = picker.buttons.map { it.action }
            val photosIndex = labels.indexOf("Photos")
            assertTrue(photosIndex in 0 until labels.indexOf("Retour au récapitulatif"), "picker $type")
            assertEquals("edit:photos", actions[photosIndex])
            assertEquals(OnboardingActions.RECAP, actions.last())
        }
    }

    @Test
    fun `AC7 - handoff names the transaction`() {
        val saleHandoff = OnboardingCopy.handoff(
            PropertyType.HOUSE,
            "Bonapriso",
            203L,
            "https://npc.example/",
            ListingType.SALE,
        ).messages.single()
        assertEquals(
            "Mandat créé.\nVilla, maison, Bonapriso · Vente\n" +
                "Le mandat est actif, le propriétaire est enregistré et l'annonce est en brouillon jusqu'à sa soumission pour vérification.\n" +
                "Quand vous serez sur place, envoyez /position pour relever la position GPS du bien, ou complétez-la dans Partner Central.",
            saleHandoff.text,
        )
        assertEquals(
            listOf(
                ChatButton("Voir le mandat", url = "https://npc.example/mandates/203"),
                ChatButton("Ajouter un autre bien", action = OnboardingActions.START),
            ),
            saleHandoff.buttons,
        )

        val rentalHandoff = OnboardingCopy.handoff(
            PropertyType.APARTMENT,
            "Bastos",
            203L,
            null,
            ListingType.RENTAL,
        ).messages.single()
        assertEquals(
            "Mandat créé.\nAppartement, Bastos · Location\n" +
                "Le mandat est actif, le propriétaire est enregistré et l'annonce est en brouillon jusqu'à sa soumission pour vérification.\n" +
                "Quand vous serez sur place, envoyez /position pour relever la position GPS du bien, ou complétez-la dans Partner Central.",
            rentalHandoff.text,
        )
        assertEquals(
            listOf(ChatButton("Ajouter un autre bien", action = OnboardingActions.START)),
            rentalHandoff.buttons,
        )
    }

    @Test
    fun `AC7 - intro shows the configured conservation window and annuler`() {
        assertEquals(
            "Enregistrez le mandat d'un bien que vous gérez déjà pour un client. Votre client n'a rien à signer.\n\n" +
                "Vos réponses sont conservées 48 h ; envoyez /cancel pour effacer.",
            OnboardingCopy.intro(48),
        )
        assertTrue(OnboardingCopy.intro(24).contains("Vos réponses sont conservées 24 h ; envoyez /cancel pour effacer."))
        assertFalse(OnboardingCopy.intro(24).contains("48 h"))
        assertEquals(
            "Ajouter un bien\n" + OnboardingCopy.intro(24),
            OnboardingCopy.entry(24).messages[0].text,
        )
        assertEquals(OnboardingCopy.intro(24), OnboardingCopy.entry(24).messages[0].text.removePrefix("Ajouter un bien\n"))
    }

    @Test
    fun `AC7 - draft exists, resumed, discarded, cancelled and expired copy matches the prototype`() {
        assertEquals(
            "Vous avez un brouillon en cours :\n\n" +
                "Location · Appartement · Yaoundé — Bastos (étape 4 sur 8).\n\n" +
                "Reprendre ou recommencer ? Recommencer efface ce brouillon.",
            OnboardingCopy.draftExists("Location · Appartement · Yaoundé — Bastos", 4),
        )
        assertEquals(
            "Vous avez un brouillon en cours (étape 4 sur 8).\n\n" +
                "Reprendre ou recommencer ? Recommencer efface ce brouillon.",
            OnboardingCopy.draftExists("", 4),
        )
        assertEquals(
            "Vous avez un brouillon en cours (étape 4 sur 8).\n\n" +
                "Reprendre ou recommencer ? Recommencer efface ce brouillon.",
            OnboardingCopy.draftExists("   ", 4),
        )
        assertEquals(
            "Reprenons : Location · Appartement · Yaoundé — Bastos.",
            OnboardingCopy.resumed("Location · Appartement · Yaoundé — Bastos"),
        )
        assertEquals("Reprenons.", OnboardingCopy.resumed(""))
        assertEquals("Brouillon supprimé. Aucun mandat n'a été créé.", OnboardingCopy.draftDiscarded())
        assertEquals(
            "Brouillon supprimé : Location · Appartement · Yaoundé — Bastos. Aucun mandat n'a été créé.\n\n" +
                "Envoyez /add ou Ajouter un bien pour recommencer.",
            OnboardingCopy.cancelled("Location · Appartement · Yaoundé — Bastos"),
        )
        assertEquals(
            "Brouillon supprimé. Aucun mandat n'a été créé.\n\n" +
                "Envoyez /add ou Ajouter un bien pour recommencer.",
            OnboardingCopy.cancelled(""),
        )
        assertEquals(
            "Ce brouillon a expiré. Envoyez Ajouter un bien pour recommencer.",
            OnboardingCopy.expired(),
        )
    }

    @Test
    fun `AC5 - every command-naming reply uses the English command`() {
        assertEquals(
            "Vos réponses sont conservées 48 h ; envoyez /cancel pour effacer.",
            OnboardingCopy.intro(48).substringAfter("\n\n"),
        )
        assertEquals(
            "Envoyez /add ou Ajouter un bien pour recommencer.",
            OnboardingCopy.cancelled("").substringAfter("\n\n"),
        )
        assertTrue(OnboardingCopy.PHOTO_UPLOAD_CANCELLED.contains("/photos"))
        assertTrue(OnboardingCopy.PHOTO_UPLOAD_EXPIRED.contains("/photos"))
        assertTrue(OnboardingCopy.photoUploadLeftDraft("Bien").messages.single().text.contains("/photos"))
        assertTrue(OnboardingCopy.POSITION_CANCELLED.contains("/position"))
        assertTrue(OnboardingCopy.POSITION_EXPIRED.contains("/position"))
        assertTrue(OnboardingCopy.POSITION_REMINDER.contains("/position"))
        val copy = allCopy() + listOf(
            OnboardingCopy.photoUploadNothingToFinish().messages.single().text,
            OnboardingCopy.positionNothingToFinish().messages.single().text,
            OnboardingCopy.draftNothingToFinish().messages.single().text,
            OnboardingCopy.nothingToFinish().messages.single().text,
        )
        assertTrue(copy.none { it.contains("/ajouter") || it.contains("/annuler") })
    }

    @Test
    fun `AC10 - done replies with nothing to finish keep the pending state and name the next step`() {
        assertEquals(
            "Aucune photo à terminer. Envoyez une photo du bien, ou /cancel pour annuler la sélection.",
            OnboardingCopy.photoUploadNothingToFinish().messages.single().text,
        )
        assertTrue(OnboardingCopy.photoUploadNothingToFinish().messages.single().buttons.isEmpty())
        assertEquals(
            "Aucune photo à terminer. Envoyez la position du bien : pièce jointe › Position, " +
                "ou /cancel pour annuler la sélection.",
            OnboardingCopy.positionNothingToFinish().messages.single().text,
        )
        assertTrue(OnboardingCopy.positionNothingToFinish().messages.single().buttons.isEmpty())
        assertEquals(
            "Aucune photo à terminer. Terminez l'étape en cours, ou envoyez /cancel pour abandonner le brouillon.",
            OnboardingCopy.draftNothingToFinish().messages.single().text,
        )
        assertTrue(OnboardingCopy.draftNothingToFinish().messages.single().buttons.isEmpty())
        val idle = OnboardingCopy.nothingToFinish().messages.single()
        assertEquals(
            "Aucune photo à terminer. Envoyez /add pour ajouter un bien, ou /photos pour ajouter des photos.",
            idle.text,
        )
        assertEquals(
            listOf(
                ChatButton("Ajouter un bien", action = OnboardingActions.START),
                ChatButton("Ajouter des photos", action = OnboardingActions.PHOTO_UPLOAD),
            ),
            idle.buttons,
        )
    }

    @Test
    fun `AC7 - reopen, cancel and annuler labels are exact`() {
        assertEquals("Brouillon en cours", OnboardingCopy.DRAFT_META)
        assertEquals("Reprendre", OnboardingCopy.REPRENDRE)
        assertEquals("Recommencer", OnboardingCopy.RECOMMENCER)
        assertEquals("Annuler", OnboardingCopy.ANNULER)
        assertEquals("Ajouter un bien", OnboardingCopy.AJOUTER_UN_BIEN)
    }

    @Test
    fun `AC2 - position chooser labels and menu strings match the approved prototype`() {
        assertEquals("Capturer la position d'un bien", OnboardingCopy.CAPTURER_POSITION)
        assertEquals("Choisissez le bien parmi tous vos biens en brouillon :", OnboardingCopy.LISTING_CHOOSER_PROMPT)
        assertEquals("position enregistrée", OnboardingCopy.positionStatus(true))
        assertEquals("position non enregistrée", OnboardingCopy.positionStatus(false))
        assertEquals(
            "Capturer la position d'un bien\n\nChoisissez le bien parmi tous vos biens en brouillon :",
            OnboardingCopy.positionChooserMessage(),
        )
    }

    @Test
    fun `AC3 - sole and empty chooser copy match the prototype`() {
        val identity = "Appartement, Bastos · mandat n° 203 · Étienne Nkoulou · 150K FCFA / mois"
        assertEquals(
            "Capturer la position d'un bien\n\nChoisissez le bien :\n\n" +
                "Un seul bien en brouillon — $identity (position non enregistrée).",
            OnboardingCopy.positionSoleMessage(identity, hasPosition = false),
        )
        assertEquals(
            "Capturer la position d'un bien\n\nChoisissez le bien :\n\n" +
                "Un seul bien en brouillon — $identity (position enregistrée).",
            OnboardingCopy.positionSoleMessage(identity, hasPosition = true),
        )
        assertEquals(
            "Vous n'avez aucune annonce en brouillon pour le moment. Relevez la position GPS dans Partner Central.",
            OnboardingCopy.POSITION_EMPTY,
        )
    }

    @Test
    fun `AC4 - pin request and replacement copy match the prototype`() {
        val identity = "Appartement, Bastos · mandat n° 203 · Étienne Nkoulou · 150K FCFA / mois"
        assertEquals("Envoyer la position du bien", OnboardingCopy.POSITION_PIN_META)
        assertEquals(
            "Envoyez la position du bien : pièce jointe › Position.",
            OnboardingCopy.POSITION_PIN_REQUEST,
        )
        assertEquals(
            "Envoyez la nouvelle position du bien : elle remplacera la position enregistrée.",
            OnboardingCopy.POSITION_REPLACE_REQUEST,
        )
        assertEquals(
            "Envoyer la position du bien\n\n" +
                "$identity (position non enregistrée).\n\n" +
                "Envoyez la position du bien : pièce jointe › Position.",
            OnboardingCopy.positionPinRequest(identity, hasPosition = false),
        )
        assertEquals(
            "Envoyer la position du bien\n\n" +
                "$identity (position enregistrée).\n\n" +
                "Envoyez la nouvelle position du bien : elle remplacera la position enregistrée.",
            OnboardingCopy.positionPinRequest(identity, hasPosition = true),
        )
    }

    @Test
    fun `AC5 - saved and replaced confirmations name the listing`() {
        val identity = "Appartement, Bastos · mandat n° 203 · Étienne Nkoulou · 150K FCFA / mois"
        assertEquals(
            "Position du bien enregistrée pour $identity.",
            OnboardingCopy.positionSavedConfirmation(identity, replaced = false, outside = false),
        )
        assertEquals(
            "Position du bien remplacée pour $identity.",
            OnboardingCopy.positionSavedConfirmation(identity, replaced = true, outside = false),
        )
    }

    @Test
    fun `AC6 - outside-neighbourhood confirmation adds the verification notice`() {
        val identity = "Appartement, Bastos · mandat n° 203 · Étienne Nkoulou · 150K FCFA / mois"
        assertEquals(
            "La position est hors du quartier : elle est enregistrée telle quelle et signalée à la vérification.",
            OnboardingCopy.POSITION_OUTSIDE,
        )
        assertEquals(
            "Position du bien enregistrée pour $identity.\n\n" +
                "La position est hors du quartier : elle est enregistrée telle quelle et signalée à la vérification.",
            OnboardingCopy.positionSavedConfirmation(identity, replaced = false, outside = true),
        )
        assertEquals(
            "Position du bien remplacée pour $identity.\n\n" +
                "La position est hors du quartier : elle est enregistrée telle quelle et signalée à la vérification.",
            OnboardingCopy.positionSavedConfirmation(identity, replaced = true, outside = true),
        )
    }

    @Test
    fun `AC7 - unsolicited pin and save-failed copy match the prototype`() {
        assertEquals(
            "Aucune position n'a été enregistrée. Sélectionnez d'abord un bien avec Capturer la position d'un bien.",
            OnboardingCopy.POSITION_UNSOLICITED,
        )
        assertEquals(
            "La position n'a pas pu être enregistrée. Renvoyez la position du bien pour réessayer.",
            OnboardingCopy.POSITION_SAVE_FAILED,
        )
    }

    @Test
    fun `AC8 - cancelled and expired copy match the prototype`() {
        assertEquals(
            "Sélection annulée. Aucune position n'a été modifiée. Envoyez /position pour recommencer.",
            OnboardingCopy.POSITION_CANCELLED,
        )
        assertEquals(
            "La sélection du bien a expiré. Aucune position n'a été modifiée. Envoyez /position pour recommencer.",
            OnboardingCopy.POSITION_EXPIRED,
        )
    }

    @Test
    fun `AC9 - unsupported channel copy matches the prototype`() {
        assertEquals("Ouvrir Partner Central", OnboardingCopy.OUVRIR_PARTNER_CENTRAL)
        assertEquals(
            "La capture de position n'est pas disponible sur ce canal. Relevez la position GPS dans Partner Central.",
            OnboardingCopy.POSITION_UNSUPPORTED,
        )
    }

    @Test
    fun `AC10 - handoff reminder string is exact`() {
        assertEquals(
            "Quand vous serez sur place, envoyez /position pour relever la position GPS du bien, ou complétez-la dans Partner Central.",
            OnboardingCopy.POSITION_REMINDER,
        )
    }

    @Test
    fun `AC10 - no proactive-reminder copy appears in the bot copy`() {
        val all = allCopy()
        val deferred = listOf("rappel", "relance")
        for (text in all) {
            for (word in deferred) {
                assertFalse(text.contains(word, ignoreCase = true), "copy must not contain '$word': $text")
            }
        }
    }

    @Test
    fun `AC1 - photo upload menu label and chooser prompt match the approved prototype`() {
        assertEquals("Ajouter des photos", OnboardingCopy.AJOUTER_DES_PHOTOS)
        assertEquals("Choisissez le bien parmi tous vos biens en brouillon :", OnboardingCopy.LISTING_CHOOSER_PROMPT)
        val choice = ChatButton("n° 203 · 150K · Étienne · Bastos", action = OnboardingActions.photoUploadListing(203L))
        val reply = OnboardingCopy.photoUploadChooser(listOf(choice))
        assertNull(reply.answerLine)
        assertFalse(reply.inPlace)
        val message = reply.messages.single()
        assertEquals(
            "Ajouter des photos\n\nChoisissez le bien parmi tous vos biens en brouillon :",
            message.text,
        )
        assertAskingLine(message)
        assertEquals(
            listOf(
                choice,
                ChatButton("Annuler", action = OnboardingActions.PHOTO_UPLOAD_CANCEL),
            ),
            message.buttons,
        )
    }

    @Test
    fun `AC1 - the cancel menu label matches the approved prototype`() {
        assertEquals("Annuler l'ajout d'un bien", OnboardingCopy.ANNULER_AJOUT_UN_BIEN)
    }

    @Test
    fun `AC3 - cancel with nothing in progress replies the idle copy with Ajouter un bien`() {
        val reply = OnboardingCopy.nothingToCancel()
        val message = reply.messages.single()
        assertEquals(
            "Aucune action en cours à annuler. Envoyez /add pour ajouter un bien.",
            message.text,
        )
        assertEquals(
            listOf(ChatButton("Ajouter un bien", action = OnboardingActions.START)),
            message.buttons,
        )
        assertTrue(message.emphasis.isEmpty())
    }

    @Test
    fun `AC2 - photo upload chooser labels and count format match the approved prototype`() {
        assertEquals("0 photo / 20", OnboardingCopy.photoRatio(0))
        assertEquals("1 photo / 20", OnboardingCopy.photoRatio(1))
        assertEquals("2 photos / 20", OnboardingCopy.photoRatio(2))
        assertEquals("20 photos / 20", OnboardingCopy.photoRatio(20))
    }

    @Test
    fun `AC3 - photo upload sole and no-draft chooser copy match the prototype`() {
        val identity = "Appartement, Bastos · mandat n° 203 · Étienne Nkoulou · 150K FCFA / mois"
        val choice = ChatButton("n° 203 · 150K · Étienne · Bastos", action = OnboardingActions.photoUploadListing(203L))
        val sole = OnboardingCopy.photoUploadSole(identity, 2, choice).messages.single()
        val expected = "Ajouter des photos\n\nChoisissez le bien :\n\n" +
            "Un seul bien en brouillon — $identity (2 photos / 20)."
        assertEquals(expected, sole.text)
        assertEquals("Choisissez le bien :", OnboardingCopy.LISTING_CHOOSER_SOLE_TITLE)
        val start = expected.indexOf("Choisissez le bien :")
        assertEquals(
            listOf(ChatSpan(start, start + "Choisissez le bien :".length)),
            sole.emphasis,
        )
        assertEquals(
            listOf(choice, ChatButton("Annuler", action = OnboardingActions.PHOTO_UPLOAD_CANCEL)),
            sole.buttons,
        )
        assertEquals(
            "Vous n'avez aucune annonce en brouillon pour le moment. Complétez vos annonces dans Partner Central.",
            OnboardingCopy.PHOTO_UPLOAD_EMPTY,
        )
        val withUrl = OnboardingCopy.photoUploadEmpty("https://npc.example").messages.single()
        assertEquals(
            "Ajouter des photos\n\nVous n'avez aucune annonce en brouillon pour le moment. Complétez vos annonces dans Partner Central.",
            withUrl.text,
        )
        assertTrue(withUrl.emphasis.isEmpty())
        assertEquals(
            listOf(ChatButton("Ouvrir Partner Central", url = "https://npc.example")),
            withUrl.buttons,
        )
        val withoutUrl = OnboardingCopy.photoUploadEmpty(null).messages.single()
        assertTrue(withoutUrl.buttons.isEmpty())
    }

    @Test
    fun `AC4 - photo upload request and cap notice copy match the prototype`() {
        val identity = "Appartement, Bastos · mandat n° 203 · Étienne Nkoulou · 150K FCFA / mois"
        val request = OnboardingCopy.photoUploadPrompt(identity, 2).messages.single()
        assertEquals(
            "Ajouter des photos\n\n$identity (2 photos / 20).\n\n" +
                "Envoyez les photos du bien. Images uniquement, 5 Mo au plus chacune, 20 photos au plus.",
            request.text,
        )
        assertAskingLine(request)
        assertEquals(listOf(ChatButton("Annuler", action = OnboardingActions.PHOTO_UPLOAD_CANCEL)), request.buttons)

        assertEquals(
            "Vous avez atteint la limite de 20 photos. Pour en ajouter d'autres, complétez dans Partner Central.",
            OnboardingCopy.PHOTO_UPLOAD_CAP,
        )
        val cap = OnboardingCopy.photoUploadCapNotice(identity, 20, 197L, "https://npc.example").messages.single()
        assertEquals(
            "Ajouter des photos\n\n$identity (20 photos / 20).\n\n" +
                "Vous avez atteint la limite de 20 photos. Pour en ajouter d'autres, complétez dans Partner Central.",
            cap.text,
        )
        assertTrue(cap.emphasis.isEmpty())
        assertEquals(
            listOf(
                ChatButton("Ouvrir Partner Central", url = "https://npc.example/listings/197/photos"),
                ChatButton("Annuler", action = OnboardingActions.PHOTO_UPLOAD_CANCEL),
            ),
            cap.buttons,
        )
        val withoutUrl = OnboardingCopy.photoUploadCapNotice(identity, 20, 197L, null).messages.single()
        assertEquals(listOf(ChatButton("Annuler", action = OnboardingActions.PHOTO_UPLOAD_CANCEL)), withoutUrl.buttons)
    }

    @Test
    fun `AC5 - photo upload acknowledgements name the listing and the updated total`() {
        val identity = "Appartement, Bastos · mandat n° 203 · Étienne Nkoulou · 150K FCFA / mois"
        val one = OnboardingCopy.photoUploadAcknowledgement(identity, 1, 3, 203L, "https://npc.example").messages.single()
        assertEquals(
            "Photo ajoutée à $identity.\n\n" +
                "3 photos sur 20 enregistrées. Envoyez d'autres photos, ou touchez Terminer.",
            one.text,
        )
        assertTrue(one.emphasis.isEmpty())
        assertEquals(listOf(ChatButton("Terminer", action = OnboardingActions.PHOTO_UPLOAD_CANCEL)), one.buttons)

        val album = OnboardingCopy.photoUploadAcknowledgement(identity, 2, 4, 203L, "https://npc.example").messages.single()
        assertEquals(
            "2 photos ajoutées à $identity.\n\n" +
                "4 photos sur 20 enregistrées. Envoyez d'autres photos, ou touchez Terminer.",
            album.text,
        )

        val single = OnboardingCopy.photoUploadAcknowledgement(identity, 1, 1, 203L, "https://npc.example").messages.single()
        assertEquals(
            "Photo ajoutée à $identity.\n\n" +
                "1 photo sur 20 enregistrée. Envoyez d'autres photos, ou touchez Terminer.",
            single.text,
        )

        val cap = OnboardingCopy.photoUploadAcknowledgement(identity, 1, 20, 203L, "https://npc.example").messages.single()
        assertEquals(
            "Photo ajoutée à $identity.\n\n" +
                "20 photos sur 20 enregistrées. Vous avez atteint la limite de 20 photos. " +
                "Pour en ajouter d'autres, complétez dans Partner Central.",
            cap.text,
        )
        assertTrue(cap.emphasis.isEmpty())
        assertEquals(
            listOf(
                ChatButton("Ouvrir Partner Central", url = "https://npc.example/listings/203/photos"),
                ChatButton("Terminer", action = OnboardingActions.PHOTO_UPLOAD_CANCEL),
            ),
            cap.buttons,
        )
    }

    @Test
    fun `AC1 - the acknowledgement at the cap gains the singular refused line and keeps its buttons`() {
        val identity = "Appartement, Bastos · mandat n° 203 · Étienne Nkoulou · 150K FCFA / mois"
        val reply = OnboardingCopy.photoUploadAcknowledgement(identity, 1, 20, 203L, "https://npc.example", 1)
        val message = reply.messages.single()
        assertEquals(
            "Photo ajoutée à $identity.\n\n" +
                "20 photos sur 20 enregistrées. Vous avez atteint la limite de 20 photos. " +
                "Pour en ajouter d'autres, complétez dans Partner Central.\n\n" +
                "1 photo non enregistrée : limite de 20 photos atteinte.",
            message.text,
        )
        assertTrue(message.emphasis.isEmpty())
        assertEquals(
            listOf(
                ChatButton("Ouvrir Partner Central", url = "https://npc.example/listings/203/photos"),
                ChatButton("Terminer", action = OnboardingActions.PHOTO_UPLOAD_CANCEL),
            ),
            message.buttons,
        )
    }

    @Test
    fun `AC2 - the refused line counts the batch's refused photos in the plural`() {
        val identity = "Appartement, Bastos · mandat n° 208 · Chantal Mbarga · 175K FCFA / mois"
        val message = OnboardingCopy.photoUploadAcknowledgement(identity, 20, 20, 208L, "https://npc.example", 5)
            .messages.single()
        assertEquals(
            "20 photos ajoutées à $identity.\n\n" +
                "20 photos sur 20 enregistrées. Vous avez atteint la limite de 20 photos. " +
                "Pour en ajouter d'autres, complétez dans Partner Central.\n\n" +
                "5 photos non enregistrées : limite de 20 photos atteinte.",
            message.text,
        )
        assertEquals(
            listOf(
                ChatButton("Ouvrir Partner Central", url = "https://npc.example/listings/208/photos"),
                ChatButton("Terminer", action = OnboardingActions.PHOTO_UPLOAD_CANCEL),
            ),
            message.buttons,
        )
    }

    @Test
    fun `AC3 - the cap notice gains the refused line`() {
        val identity = "Maison, Bonapriso · mandat n° 197 · Mireille Ebongue · 45M FCFA"
        val message = OnboardingCopy.photoUploadCapNotice(identity, 20, 197L, "https://npc.example", 2)
            .messages.single()
        assertEquals(
            "Ajouter des photos\n\n$identity (20 photos / 20).\n\n" +
                "Vous avez atteint la limite de 20 photos. Pour en ajouter d'autres, complétez dans Partner Central.\n\n" +
                "2 photos non enregistrées : limite de 20 photos atteinte.",
            message.text,
        )
        assertTrue(message.emphasis.isEmpty())
        assertEquals(
            listOf(
                ChatButton("Ouvrir Partner Central", url = "https://npc.example/listings/197/photos"),
                ChatButton("Annuler", action = OnboardingActions.PHOTO_UPLOAD_CANCEL),
            ),
            message.buttons,
        )
    }

    @Test
    fun `AC1 - no refused photo leaves the acknowledgement and the cap notice unchanged`() {
        val identity = "Appartement, Bastos · mandat n° 203 · Étienne Nkoulou · 150K FCFA / mois"
        assertEquals(
            OnboardingCopy.photoUploadAcknowledgement(identity, 1, 20, 203L, "https://npc.example"),
            OnboardingCopy.photoUploadAcknowledgement(identity, 1, 20, 203L, "https://npc.example", 0),
        )
        assertEquals(
            OnboardingCopy.photoUploadCapNotice(identity, 20, 197L, "https://npc.example"),
            OnboardingCopy.photoUploadCapNotice(identity, 20, 197L, "https://npc.example", 0),
        )
    }

    @Test
    fun `AC1 - the acknowledgement after a saved photo shows Terminer and the new line`() {
        val identity = "Appartement, Bastos · mandat n° 203 · Étienne Nkoulou · 150K FCFA / mois"
        val one = OnboardingCopy.photoUploadAcknowledgement(identity, 1, 3, 203L, "https://npc.example").messages.single()
        assertEquals(
            "Photo ajoutée à $identity.\n\n" +
                "3 photos sur 20 enregistrées. Envoyez d'autres photos, ou touchez Terminer.",
            one.text,
        )
        assertEquals(
            listOf(ChatButton("Terminer", action = OnboardingActions.PHOTO_UPLOAD_CANCEL)),
            one.buttons,
        )
        assertEquals("Envoyez d'autres photos, ou touchez Terminer.", OnboardingCopy.PHOTO_UPLOAD_MORE)
    }

    @Test
    fun `AC2 - the finish reply names the listing with the batch count and only Ouvrir Partner Central`() {
        val identity = "Appartement, Bastos · mandat n° 203 · Étienne Nkoulou · 150K FCFA / mois"
        val one = OnboardingCopy.photoUploadFinished(identity, 1, 203L, "https://npc.example").messages.single()
        assertEquals("Photo ajoutée à $identity.", one.text)
        assertEquals(
            listOf(ChatButton("Ouvrir Partner Central", url = "https://npc.example/listings/203/photos")),
            one.buttons,
        )
        assertTrue(one.emphasis.isEmpty())
        val many = OnboardingCopy.photoUploadFinished(identity, 5, 203L, "https://npc.example").messages.single()
        assertEquals("5 photos ajoutées à $identity.", many.text)
        val withoutUrl = OnboardingCopy.photoUploadFinished(identity, 2, 203L, null).messages.single()
        assertEquals("2 photos ajoutées à $identity.", withoutUrl.text)
        assertTrue(withoutUrl.buttons.isEmpty())
    }

    @Test
    fun `AC4 - the chooser request and cap notice keep Annuler without a saved photo`() {
        val identity = "Appartement, Bastos · mandat n° 203 · Étienne Nkoulou · 150K FCFA / mois"
        val annuler = ChatButton("Annuler", action = OnboardingActions.PHOTO_UPLOAD_CANCEL)
        val choice = ChatButton("n° 203 · 150K · Étienne · Bastos", action = OnboardingActions.photoUploadListing(203L))
        assertEquals(listOf(choice, annuler), OnboardingCopy.photoUploadChooser(listOf(choice)).messages.single().buttons)
        assertEquals(listOf(annuler), OnboardingCopy.photoUploadPrompt(identity, 2).messages.single().buttons)
        assertEquals(listOf(annuler), OnboardingCopy.photoUploadCapNotice(identity, 20, 203L, null).messages.single().buttons)
    }

    @Test
    fun `AC5 - refusals after a saved photo show Terminer`() {
        val terminer = ChatButton("Terminer", action = OnboardingActions.PHOTO_UPLOAD_CANCEL)
        val invalid = OnboardingCopy.photoUploadInvalid(finishing = true).messages.single()
        assertEquals("Photo refusée : envoyez une image de 5 Mo au plus.", invalid.text)
        assertEquals(listOf(terminer), invalid.buttons)
        val failed = OnboardingCopy.photoUploadSaveFailed(finishing = true).messages.single()
        assertEquals("La photo n'a pas pu être enregistrée. Renvoyez la photo pour réessayer.", failed.text)
        assertEquals(listOf(terminer), failed.buttons)
    }

    @Test
    fun `AC6 - photo upload refusal and cap messages match the prototype`() {
        val invalid = OnboardingCopy.photoUploadInvalid().messages.single()
        assertEquals("Photo refusée : envoyez une image de 5 Mo au plus.", invalid.text)
        assertTrue(invalid.emphasis.isEmpty())
        assertEquals(
            listOf(ChatButton("Annuler", action = OnboardingActions.PHOTO_UPLOAD_CANCEL)),
            invalid.buttons,
        )
        assertEquals(
            "Vous avez atteint la limite de 20 photos. Pour en ajouter d'autres, complétez dans Partner Central.",
            OnboardingCopy.PHOTO_UPLOAD_CAP,
        )
    }

    @Test
    fun `AC7 - photo upload unsolicited and save-failed copy match the prototype`() {
        val unsolicited = OnboardingCopy.photoUploadUnsolicited().messages.single()
        assertEquals(
            "Aucune photo n'a été enregistrée. Sélectionnez d'abord un bien avec Ajouter des photos.",
            unsolicited.text,
        )
        assertTrue(unsolicited.emphasis.isEmpty())
        assertEquals(
            listOf(ChatButton("Ajouter des photos", action = OnboardingActions.PHOTO_UPLOAD)),
            unsolicited.buttons,
        )
        val failed = OnboardingCopy.photoUploadSaveFailed().messages.single()
        assertEquals("La photo n'a pas pu être enregistrée. Renvoyez la photo pour réessayer.", failed.text)
        assertTrue(failed.emphasis.isEmpty())
        assertEquals(
            listOf(ChatButton("Annuler", action = OnboardingActions.PHOTO_UPLOAD_CANCEL)),
            failed.buttons,
        )
    }

    @Test
    fun `AC8 - photo upload cancelled expired and left-draft copy match the prototype`() {
        val identity = "Appartement, Bastos · mandat n° 203 · Étienne Nkoulou · 150K FCFA / mois"
        val cancelled = OnboardingCopy.photoUploadCancelled().messages.single()
        assertEquals(
            "Sélection annulée. Aucune photo n'a été modifiée. Envoyez /photos pour recommencer.",
            cancelled.text,
        )
        assertTrue(cancelled.emphasis.isEmpty())
        assertEquals(
            listOf(ChatButton("Ajouter des photos", action = OnboardingActions.PHOTO_UPLOAD)),
            cancelled.buttons,
        )
        val expired = OnboardingCopy.photoUploadExpired().messages.single()
        assertEquals(
            "La sélection du bien a expiré. Aucune photo n'a été modifiée. Envoyez /photos pour recommencer.",
            expired.text,
        )
        assertTrue(expired.emphasis.isEmpty())
        assertEquals(
            listOf(ChatButton("Ajouter des photos", action = OnboardingActions.PHOTO_UPLOAD)),
            expired.buttons,
        )
        val leftDraft = OnboardingCopy.photoUploadLeftDraft(identity).messages.single()
        assertEquals(
            "L'annonce $identity n'est plus en brouillon. Aucune photo n'a été enregistrée. " +
                "Envoyez /photos pour choisir un autre bien.",
            leftDraft.text,
        )
        assertTrue(leftDraft.emphasis.isEmpty())
        assertEquals(
            listOf(ChatButton("Ajouter des photos", action = OnboardingActions.PHOTO_UPLOAD)),
            leftDraft.buttons,
        )
    }

    @Test
    fun `AC1 - furniture prompt offers the two furnishing choices and Passer`() {
        val reply = OnboardingCopy.furniturePrompt()
        assertEquals(1, reply.messages.size)
        assertNull(reply.answerLine)
        val message = reply.messages.single()
        assertEquals("Étape 4 sur 8 · Informations clés (optionnel)\nMeublé\u00A0?", message.text)
        assertFalse(message.text.contains("Meublé ?"))
        assertAskingLine(message)
        assertEquals(
            listOf(
                ChatButton("Meublé", action = OnboardingActions.furniture(FurnitureType.FULLY_FURNISHED)),
                ChatButton("Non meublé", action = OnboardingActions.furniture(FurnitureType.UNFURNISHED)),
                ChatButton("Passer", action = OnboardingActions.SKIP),
            ),
            message.buttons,
        )
        assertEquals("furniture:FULLY_FURNISHED", message.buttons[0].action)
        assertEquals("furniture:UNFURNISHED", message.buttons[1].action)
    }

    @Test
    fun `AC2 - water toggle prompt lists unticked choices and Passer when nothing is ticked`() {
        val message = OnboardingCopy.amenitiesPrompt(OnboardingAmenity.Group.WATER, draft()).messages.single()
        assertEquals(
            "Étape 4 sur 8 · Équipements (optionnel)\nQuel accès à l'eau\u00A0? (plusieurs choix possibles)",
            message.text,
        )
        assertFalse(message.text.contains("l'eau ?"))
        assertAskingLine(message)
        assertEquals(
            listOf(
                ChatButton("Compteur d'eau", action = "amenity:waterMeter"),
                ChatButton("Compteur d'eau individuel", action = "amenity:dedicatedWaterMeter"),
                ChatButton("Citerne", action = "amenity:waterTank"),
                ChatButton("Forage", action = "amenity:waterWell"),
                ChatButton("Passer", action = OnboardingActions.SKIP),
            ),
            message.buttons,
        )
        assertNull(OnboardingCopy.amenitiesPrompt(OnboardingAmenity.Group.WATER, draft()).answerLine)
    }

    @Test
    fun `AC2 - electricity toggle prompt lists its choices with the U+00A0 asking line`() {
        val message = OnboardingCopy.amenitiesPrompt(OnboardingAmenity.Group.ELECTRICITY, draft()).messages.single()
        assertEquals(
            "Étape 4 sur 8 · Équipements (optionnel)\nQuel accès à l'électricité\u00A0? (plusieurs choix possibles)",
            message.text,
        )
        assertAskingLine(message)
        assertEquals(
            listOf(
                ChatButton("Compteur électrique", action = "amenity:electricityMeter"),
                ChatButton("Compteur électrique individuel", action = "amenity:dedicatedElectricityMeter"),
                ChatButton("Groupe électrogène", action = "amenity:generatorSet"),
                ChatButton("Panneaux solaires", action = "amenity:solarPanel"),
                ChatButton("Passer", action = OnboardingActions.SKIP),
            ),
            message.buttons,
        )
    }

    @Test
    fun `AC3 - a ticked choice is prefixed with a check mark and Valider replaces Passer`() {
        val water = draftWithAmenities(OnboardingAmenity.WATER_METER, OnboardingAmenity.WATER_WELL)
        val waterMessage = OnboardingCopy.amenitiesPrompt(OnboardingAmenity.Group.WATER, water).messages.single()
        assertEquals(
            listOf("✓ Compteur d'eau", "Compteur d'eau individuel", "Citerne", "✓ Forage", "Valider"),
            waterMessage.buttons.map { it.label },
        )
        assertEquals(
            listOf(
                "amenity:waterMeter",
                "amenity:dedicatedWaterMeter",
                "amenity:waterTank",
                "amenity:waterWell",
                "validate",
            ),
            waterMessage.buttons.map { it.action },
        )
        assertEquals('\u2713', waterMessage.buttons[0].label[0])
        assertEquals(' ', waterMessage.buttons[0].label[1])

        val electricity = draftWithAmenities(
            OnboardingAmenity.ELECTRICITY_METER,
            OnboardingAmenity.DEDICATED_ELECTRICITY_METER,
        )
        val electricityMessage = OnboardingCopy.amenitiesPrompt(OnboardingAmenity.Group.ELECTRICITY, electricity)
            .messages.single()
        assertEquals(
            listOf(
                "✓ Compteur électrique",
                "✓ Compteur électrique individuel",
                "Groupe électrogène",
                "Panneaux solaires",
                "Valider",
            ),
            electricityMessage.buttons.map { it.label },
        )
        assertEquals("validate", electricityMessage.buttons.last().action)
    }

    @Test
    fun `AC8 - the toggle refusal keeps the asking line last and the ticks`() {
        val draft = draftWithAmenities(OnboardingAmenity.WATER_METER, OnboardingAmenity.WATER_WELL)
        val reply = OnboardingCopy.amenitiesInvalidPrompt(OnboardingAmenity.Group.WATER, draft)
        assertEquals(1, reply.messages.size)
        val message = reply.messages.single()
        assertEquals(
            "Étape 4 sur 8 · Équipements (optionnel)\n" +
                "Choisissez une ou plusieurs réponses avec les boutons.\n" +
                "Quel accès à l'eau\u00A0? (plusieurs choix possibles)",
            message.text,
        )
        assertAskingLine(message)
        assertEquals(
            OnboardingCopy.amenitiesPrompt(OnboardingAmenity.Group.WATER, draft).messages.single().buttons,
            message.buttons,
        )
        assertEquals(
            listOf("✓ Compteur d'eau", "Compteur d'eau individuel", "Citerne", "✓ Forage", "Valider"),
            message.buttons.map { it.label },
        )
        assertEquals("Étape 4 sur 8 · Équipements (optionnel)", OnboardingCopy.AMENITIES_META)
        assertEquals("Choisissez une ou plusieurs réponses avec les boutons.", OnboardingCopy.AMENITIES_INVALID)
        assertEquals("Équipements mis à jour.", OnboardingCopy.AMENITIES_UPDATED)
    }

    @Test
    fun `AC4 - access prompt offers the three access choices and Passer without ticks`() {
        for (draft in listOf(draft(), draftWithAmenities(OnboardingAmenity.ROAD_PAVED))) {
            val message = OnboardingCopy.amenitiesPrompt(OnboardingAmenity.Group.ACCESS, draft).messages.single()
            assertEquals(
                "Étape 4 sur 8 · Équipements (optionnel)\nComment accède-t-on au bien\u00A0?",
                message.text,
            )
            assertAskingLine(message)
            assertEquals(
                listOf(
                    ChatButton("Route bitumée", action = "amenity:roadPaved"),
                    ChatButton("Piste accessible en voiture", action = "amenity:trackAccessibleByCar"),
                    ChatButton("Piste accessible à pied seulement", action = "amenity:trackInaccessibleByCar"),
                    ChatButton("Passer", action = OnboardingActions.SKIP),
                ),
                message.buttons,
            )
            assertTrue(message.buttons.none { it.label.startsWith("✓") })
        }
    }

    @Test
    fun `AC2 - selected labels join the ticked labels in button order or Passer`() {
        assertEquals("Passer", OnboardingCopy.selectedLabels(OnboardingAmenity.Group.WATER, draft()))
        assertEquals(
            "Compteur d'eau, Forage",
            OnboardingCopy.selectedLabels(
                OnboardingAmenity.Group.WATER,
                draftWithAmenities(OnboardingAmenity.WATER_WELL, OnboardingAmenity.WATER_METER),
            ),
        )
        assertEquals(
            "Compteur électrique, Groupe électrogène",
            OnboardingCopy.selectedLabels(
                OnboardingAmenity.Group.ELECTRICITY,
                draftWithAmenities(OnboardingAmenity.GENERATOR_SET, OnboardingAmenity.ELECTRICITY_METER),
            ),
        )
        assertEquals(
            "Route bitumée",
            OnboardingCopy.selectedLabels(
                OnboardingAmenity.Group.ACCESS,
                draftWithAmenities(OnboardingAmenity.ROAD_PAVED),
            ),
        )
        assertEquals("Passer", OnboardingCopy.selectedLabels(OnboardingAmenity.Group.ACCESS, draft()))
    }

    @Test
    fun `AC6 - recap shows furnishing and answered amenity groups after the key facts`() {
        val draft = draftWithAmenities(
            OnboardingAmenity.WATER_METER,
            OnboardingAmenity.WATER_WELL,
            OnboardingAmenity.ELECTRICITY_METER,
            OnboardingAmenity.GENERATOR_SET,
            OnboardingAmenity.ROAD_PAVED,
            draft = draft(
                propertyCategory = PropertyCategory.RESIDENTIAL,
                furnitureType = FurnitureType.UNFURNISHED,
            ),
        )
        val lines = OnboardingCopy.recap(draft, "Yaoundé", "Bastos", formatter, photoCount = 2)
            .messages[0].text.split("\n")
        val expected = listOf(
            "Surface : 120 m²",
            "Meublé : Non meublé",
            "Eau : Compteur d'eau, Forage",
            "Électricité : Compteur électrique, Groupe électrogène",
            "Accès : Route bitumée",
            "Loyer : 150K FCFA / mois",
        )
        val indexes = expected.map { line ->
            lines.indexOf(line).also { assertTrue(it >= 0, "missing '$line' in ${lines.joinToString(" | ")}") }
        }
        assertEquals(indexes.sorted(), indexes)
    }

    @Test
    fun `AC6 - recap without amenities shows Équipements Non renseignés and answered furnishing`() {
        val draft = draft(
            propertyCategory = PropertyCategory.RESIDENTIAL,
            furnitureType = FurnitureType.FULLY_FURNISHED,
            rooms = null,
            bathrooms = null,
            area = null,
        )
        val text = OnboardingCopy.recap(draft, "Yaoundé", "Bastos", formatter).messages[0].text
        assertEquals("Non renseignés", OnboardingCopy.AMENITIES_NONE)
        assertTrue(
            text.contains(
                "Informations clés : Non renseignées\nMeublé : Meublé\nÉquipements : Non renseignés\nLoyer :",
            ),
            text,
        )
    }

    @Test
    fun `AC6 - recap omits furnishing and amenities when the type does not ask them`() {
        val sale = OnboardingCopy.recap(saleDraft(), "Douala", "Bonapriso", formatter).messages[0].text
        assertTrue(
            sale.contains("Informations clés : Non renseignées\nÉquipements : Non renseignés\nPrix de vente : 45M FCFA"),
            sale,
        )
        assertFalse(sale.contains("Meublé :"))

        val building = draftWithAmenities(
            OnboardingAmenity.WATER_METER,
            draft = saleDraft(
                propertyType = PropertyType.BUILDING,
                propertyCategory = PropertyCategory.COMMERCIAL,
                furnitureType = FurnitureType.FULLY_FURNISHED,
            ),
        )
        val buildingText = OnboardingCopy.recap(building, "Douala", "Bonapriso", formatter).messages[0].text
        assertFalse(buildingText.contains("Équipements"))
        assertFalse(buildingText.contains("Eau :"))
        assertFalse(buildingText.contains("Meublé"))

        val office = draftWithAmenities(
            OnboardingAmenity.WATER_METER,
            draft = draft(
                propertyType = PropertyType.OFFICE,
                propertyCategory = PropertyCategory.COMMERCIAL,
                furnitureType = FurnitureType.FULLY_FURNISHED,
            ),
        )
        val officeText = OnboardingCopy.recap(office, "Yaoundé", "Bastos", formatter).messages[0].text
        assertFalse(officeText.contains("Meublé"))
        assertTrue(officeText.contains("Eau : Compteur d'eau"), officeText)
    }

    @Test
    fun `AC6 - edit picker offers Équipements right after Informations clés when amenities apply`() {
        for (listingType in listOf(ListingType.RENTAL, ListingType.SALE)) {
            val buttons = OnboardingCopy.editPickerPrompt(listingType, amenities = true).messages.single().buttons
            val labels = buttons.map { it.label }
            val facts = labels.indexOf("Informations clés")
            assertTrue(facts >= 0)
            assertEquals(facts + 1, labels.indexOf("Équipements"), "picker $listingType")
            assertEquals("edit:amenities", buttons[facts + 1].action)
            assertFalse(
                OnboardingCopy.editPickerPrompt(listingType, amenities = false).messages.single()
                    .buttons.any { it.label == "Équipements" },
                "picker without amenities $listingType",
            )
        }
        assertEquals("Équipements", OnboardingCopy.editLabel(OnboardingEdit.AMENITIES))
    }

    @Test
    fun `AC1 and AC2 - the menu label, title and count lines match the approved copy`() {
        assertEquals("Mes mandats", OnboardingCopy.MES_MANDATS)
        assertEquals("Mes mandats en cours", OnboardingCopy.MANDATES_TITLE)
        assertEquals(
            "Mes mandats en cours\n12 mandats · page 1 sur 3",
            OnboardingCopy.mandatesPageText(12, 1, 3),
        )
        assertEquals(
            "Mes mandats en cours\n12 mandats · page 2 sur 3",
            OnboardingCopy.mandatesPageText(12, 2, 3),
        )
        assertEquals("Mes mandats en cours\n5 mandats", OnboardingCopy.mandatesPageText(5, 1, 1))
        assertEquals("Mes mandats en cours\n1 mandat", OnboardingCopy.mandatesPageText(1, 1, 1))
    }

    @Test
    fun `AC4 and AC5 - mandatesList keeps the buttons it is given`() {
        val buttons = listOf(
            ChatButton("🔑 n° 203 · 150K · Étienne · Bastos", url = "https://npc.example/mandates/203"),
            ChatButton("Suivant", action = OnboardingActions.mandatesPage(2)),
        )
        val reply = OnboardingCopy.mandatesList(3, 1, 1, buttons)
        assertFalse(reply.inPlace)
        assertEquals(
            OnboardingCopy.mandatesPageText(3, 1, 1),
            reply.messages.single().text,
        )
        assertEquals(buttons, reply.messages.single().buttons)
    }

    @Test
    fun `AC7 - the empty reply offers Ajouter un bien`() {
        val reply = OnboardingCopy.mandatesEmpty()
        assertFalse(reply.inPlace)
        val message = reply.messages.single()
        assertEquals("Mes mandats en cours\nVous n'avez aucun mandat en cours.", message.text)
        assertEquals(
            listOf(ChatButton("Ajouter un bien", action = OnboardingActions.START)),
            message.buttons,
        )
    }

    @Test
    fun `AC10 - the no-Partner-Central refusal has the approved copy and no button`() {
        val reply = OnboardingCopy.mandatesUnavailable()
        assertFalse(reply.inPlace)
        val message = reply.messages.single()
        assertEquals(
            "La liste de vos mandats n'est pas disponible dans cette conversation. " +
                "Consultez vos mandats dans Partner Central.",
            message.text,
        )
        assertEquals(OnboardingCopy.MANDATES_UNAVAILABLE, message.text)
        assertEquals(emptyList(), message.buttons)
    }

    @Test
    fun `AC4 - the mandate-ended replies match the approved prototype`() {
        val identity = "Appartement, Bastos · mandat n° 203 · Étienne Nkoulou · 150K FCFA / mois"
        val photo = OnboardingCopy.photoUploadMandateEnded(identity).messages.single()
        assertEquals(
            "Le mandat du bien $identity est terminé. Cette photo n'a pas été enregistrée. " +
                "Envoyez /photos pour choisir un autre bien.",
            photo.text,
        )
        assertTrue(photo.emphasis.isEmpty())
        assertEquals(
            listOf(ChatButton("Ajouter des photos", action = OnboardingActions.PHOTO_UPLOAD)),
            photo.buttons,
        )

        val position = OnboardingCopy.positionMandateEnded(identity).messages.single()
        assertEquals(
            "Le mandat du bien $identity est terminé. La position n'a pas été enregistrée. " +
                "Envoyez /position pour choisir un autre bien.",
            position.text,
        )
        assertTrue(position.emphasis.isEmpty())
        assertEquals(
            listOf(ChatButton("Capturer la position d'un bien", action = OnboardingActions.POSITION)),
            position.buttons,
        )
    }

    private fun allCopy(): List<String> {
        val messages = buildList {
            addAll(OnboardingCopy.entry(48).messages)
            addAll(OnboardingCopy.entry(24).messages)
            addAll(OnboardingCopy.transactionPrompt().messages)
            addAll(OnboardingCopy.unlinked().messages)
            addAll(OnboardingCopy.unverified("https://npc.example").messages)
            addAll(OnboardingCopy.unverified(null).messages)
            addAll(OnboardingCopy.group("ndopify_bot").messages)
            addAll(OnboardingCopy.categoryPrompt().messages)
            addAll(OnboardingCopy.categoryInvalidPrompt().messages)
            addAll(OnboardingCopy.typePrompt(PropertyCategory.RESIDENTIAL, ListingType.RENTAL).messages)
            addAll(OnboardingCopy.typePrompt(PropertyCategory.COMMERCIAL, ListingType.RENTAL).messages)
            addAll(OnboardingCopy.typePrompt(PropertyCategory.RESIDENTIAL, ListingType.SALE).messages)
            addAll(OnboardingCopy.typePrompt(PropertyCategory.COMMERCIAL, ListingType.SALE).messages)
            addAll(OnboardingCopy.typeInvalidPrompt(PropertyCategory.RESIDENTIAL, ListingType.RENTAL).messages)
            addAll(OnboardingCopy.cityPrompt(10L, "Yaoundé").messages)
            addAll(OnboardingCopy.cityListPrompt(listOf(yaounde, douala)).messages)
            addAll(OnboardingCopy.neighbourhoodSectorPrompt("Yaoundé", listOf(bastos)).messages)
            addAll(OnboardingCopy.neighbourhoodOtherPrompt("Yaoundé", 81, listOf(anguissa)).messages)
            addAll(OnboardingCopy.neighbourhoodCityPrompt("Douala", 117, listOf(douala)).messages)
            addAll(OnboardingCopy.neighbourhoodSearchPrompt("Yaoundé", "ek", listOf(anguissa)).messages)
            addAll(OnboardingCopy.neighbourhoodInvalid("Yaoundé", listOf(bastos)).messages)
            addAll(OnboardingCopy.roomsPrompt().messages)
            addAll(OnboardingCopy.bathroomsPrompt().messages)
            addAll(OnboardingCopy.areaPrompt().messages)
            addAll(OnboardingCopy.furniturePrompt().messages)
            addAll(OnboardingCopy.amenitiesPrompt(OnboardingAmenity.Group.WATER, draft()).messages)
            addAll(OnboardingCopy.amenitiesInvalidPrompt(OnboardingAmenity.Group.WATER, draft()).messages)
            addAll(OnboardingCopy.amenitiesPrompt(OnboardingAmenity.Group.ELECTRICITY, draft()).messages)
            addAll(OnboardingCopy.amenitiesPrompt(OnboardingAmenity.Group.ACCESS, draft()).messages)
            addAll(OnboardingCopy.rentPrompt(formatter).messages)
            addAll(OnboardingCopy.salePricePrompt(formatter).messages)
            addAll(OnboardingCopy.salePricePrompt(formatter, 45_000_000L).messages)
            addAll(OnboardingCopy.depositPrompt().messages)
            addAll(OnboardingCopy.advancePrompt().messages)
            addAll(OnboardingCopy.leaseTermPrompt().messages)
            addAll(OnboardingCopy.availabilityPrompt().messages)
            addAll(OnboardingCopy.availabilityDatePrompt().messages)
            add(OnboardingCopy.ownerFirstNamePrompt(formatter, LocalDate.of(2027, 1, 15)))
            add(OnboardingCopy.ownerLastNamePrompt())
            add(OnboardingCopy.ownerEmailPrompt())
            add(OnboardingCopy.ownerWhatsappPrompt(formatter))
            addAll(OnboardingCopy.editPickerPrompt(amenities = true).messages)
            addAll(OnboardingCopy.editPickerPrompt(ListingType.SALE, amenities = true).messages)
            addAll(OnboardingCopy.editRentPrompt(150_000L, formatter).messages)
            addAll(OnboardingCopy.recap(draft(), "Yaoundé", "Bastos", formatter).messages)
            addAll(OnboardingCopy.recap(draft(rooms = null, bathrooms = null, area = null), "Yaoundé", "Bastos", formatter).messages)
            addAll(OnboardingCopy.recap(saleDraft(), "Douala", "Bonapriso", formatter).messages)
            addAll(OnboardingCopy.recap(saleDraft(rooms = "3", bathrooms = 2, area = 120), "Yaoundé", "Bastos", formatter).messages)
            addAll(OnboardingCopy.handoff(PropertyType.APARTMENT, "Bastos", 203L, "https://npc.example").messages)
            addAll(OnboardingCopy.handoff(PropertyType.HOUSE, "Bonapriso", 203L, "https://npc.example", ListingType.SALE).messages)
            addAll(OnboardingCopy.confirmFailed().messages)
            addAll(OnboardingCopy.unavailable().messages)
            addAll(OnboardingCopy.photoUploadChooser(listOf(ChatButton("Bien", action = "photo-upload-listing:1"))).messages)
            addAll(OnboardingCopy.photoUploadSole("Bien", 2, ChatButton("Bien", action = "photo-upload-listing:1")).messages)
            addAll(OnboardingCopy.photoUploadEmpty("https://npc.example").messages)
            addAll(OnboardingCopy.photoUploadEmpty(null).messages)
            addAll(OnboardingCopy.photoUploadPrompt("Bien", 2).messages)
            addAll(OnboardingCopy.photoUploadCapNotice("Bien", 20, 1L, "https://npc.example").messages)
            addAll(OnboardingCopy.photoUploadAcknowledgement("Bien", 1, 3, 1L, "https://npc.example").messages)
            addAll(OnboardingCopy.photoUploadFinished("Bien", 1, 1L, "https://npc.example").messages)
            addAll(OnboardingCopy.photoUploadInvalid().messages)
            addAll(OnboardingCopy.photoUploadInvalid(finishing = true).messages)
            addAll(OnboardingCopy.photoUploadSaveFailed().messages)
            addAll(OnboardingCopy.photoUploadSaveFailed(finishing = true).messages)
            addAll(OnboardingCopy.photoUploadCancelled().messages)
            addAll(OnboardingCopy.photoUploadExpired().messages)
            addAll(OnboardingCopy.photoUploadLeftDraft("Bien").messages)
            addAll(OnboardingCopy.photoUploadMandateEnded("Bien").messages)
            addAll(OnboardingCopy.photoUploadUnsolicited().messages)
            addAll(OnboardingCopy.positionMandateEnded("Bien").messages)
            addAll(OnboardingCopy.photoUploadNothingToFinish().messages)
            addAll(OnboardingCopy.positionNothingToFinish().messages)
            addAll(OnboardingCopy.draftNothingToFinish().messages)
            addAll(OnboardingCopy.nothingToFinish().messages)
            addAll(OnboardingCopy.nothingToCancel().messages)
        }
        val lifecycleCopy = listOf(
            OnboardingCopy.draftExists("Location · Appartement · Yaoundé — Bastos", 4),
            OnboardingCopy.draftExists("", 4),
            OnboardingCopy.resumed("Location · Appartement · Yaoundé — Bastos"),
            OnboardingCopy.resumed(""),
            OnboardingCopy.draftDiscarded(),
            OnboardingCopy.cancelled("Location · Appartement · Yaoundé — Bastos"),
            OnboardingCopy.cancelled(""),
            OnboardingCopy.expired(),
            OnboardingCopy.DRAFT_META,
            OnboardingCopy.REPRENDRE,
            OnboardingCopy.RECOMMENCER,
            OnboardingCopy.ANNULER,
            OnboardingCopy.TERMINER,
            OnboardingCopy.AJOUTER_UN_BIEN,
            OnboardingCopy.ANNULER_AJOUT_UN_BIEN,
            OnboardingCopy.positionChooserMessage(),
            OnboardingCopy.positionSoleMessage("Appartement, Bastos · mandat n° 203", false),
            OnboardingCopy.positionPinRequest("Appartement, Bastos · mandat n° 203", false),
            OnboardingCopy.positionPinRequest("Appartement, Bastos · mandat n° 203", true),
            OnboardingCopy.positionSavedConfirmation("Appartement, Bastos · mandat n° 203", false, false),
            OnboardingCopy.positionSavedConfirmation("Appartement, Bastos · mandat n° 203", true, true),
            OnboardingCopy.POSITION_UNSOLICITED,
            OnboardingCopy.POSITION_SAVE_FAILED,
            OnboardingCopy.POSITION_CANCELLED,
            OnboardingCopy.POSITION_EXPIRED,
            OnboardingCopy.POSITION_EMPTY,
            OnboardingCopy.POSITION_UNSUPPORTED,
            OnboardingCopy.POSITION_REMINDER,
        )
        return messages.flatMap { message -> listOf(message.text) + message.buttons.map { it.label } } + lifecycleCopy + listOf(
            OnboardingCopy.CATEGORY_INVALID,
            OnboardingCopy.INVALID_TYPE,
            OnboardingCopy.CITY_NO_MATCH,
            OnboardingCopy.NEIGHBOURHOOD_NO_MATCH,
            OnboardingCopy.MONTHS_INVALID,
            OnboardingCopy.LEASE_TERM_INVALID,
            OnboardingCopy.EMAIL_REQUIRED,
            OnboardingCopy.EMAIL_INVALID,
            OnboardingCopy.WHATSAPP_REQUIRED,
            OnboardingCopy.whatsappInvalidMessage(formatter),
            OnboardingCopy.NAME_INVALID,
            OnboardingCopy.DATE_INVALID,
            OnboardingCopy.DATE_OUT_OF_RANGE,
            OnboardingCopy.UPDATED,
            OnboardingCopy.RENT_UPDATED,
            OnboardingCopy.SALE_PRICE_META,
            OnboardingCopy.SALE_PRICE_UPDATED,
            OnboardingCopy.PHOTOS_META,
            OnboardingCopy.PHOTOS_PROMPT,
            OnboardingCopy.PHOTOS_NONE,
            OnboardingCopy.PHOTOS_INVALID,
            OnboardingCopy.PHOTOS_LIMIT,
            OnboardingCopy.SKIP_LABEL,
            OnboardingCopy.CONTINUE_LABEL,
            OnboardingCopy.photoCount(1),
            OnboardingCopy.photoCount(2),
            OnboardingCopy.photoRecap(0),
            OnboardingCopy.photoRecap(1),
            OnboardingCopy.photoRecap(2),
            OnboardingCopy.DEPOSIT_NONE,
            OnboardingCopy.ADVANCE_NONE,
            OnboardingCopy.FACTS_NONE,
            OnboardingCopy.AREA_INVALID,
            OnboardingCopy.FACTS_UPDATED,
            OnboardingCopy.AMENITIES_META,
            OnboardingCopy.AMENITIES_INVALID,
            OnboardingCopy.AMENITIES_UPDATED,
            OnboardingCopy.AMENITIES_NONE,
            OnboardingCopy.CONFIRM_FAILED,
            OnboardingCopy.UNAVAILABLE,
            OnboardingCopy.rentInvalidMessage(formatter),
            OnboardingCopy.rentForeignCurrencyMessage(formatter),
            OnboardingCopy.rentBelowMinimumMessage(formatter),
            OnboardingCopy.salePriceInvalid(formatter),
            OnboardingCopy.salePriceBelowMinimum(formatter),
            OnboardingCopy.requiredField(OnboardingCopy.FIRST_NAME_LABEL),
            OnboardingCopy.requiredField(OnboardingCopy.LAST_NAME_LABEL),
        )
    }
}
