package com.wutsi.ndopify.onboarding.server.conversation

import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.onboarding.server.domain.OnboardingDraftEntity
import com.wutsi.ndopify.refdata.server.domain.LocationEntity
import com.wutsi.ndopify.refdata.server.service.TenantFormatter
import java.time.LocalDate

/**
 * Every French string of the property onboarding conversation (rental and sale), the later position capture, the
 * photo upload to a draft listing and the open-mandates list, in one place, built verbatim from the approved
 * prototype's states (entry with the
 * configured conservation window, draft-exists, resumed, draft-discarded, cancelled, expired, the three structured
 * key-facts prompts — rooms and bathrooms from buttons, area typed in m² —, the furnishing question, the
 * water/electricity toggle prompts and their refusal, the single-choice access prompt, recap variants with their
 * furnishing and amenity lines and *Annuler*, the edit picker, failed confirmation with *Annuler*, the position
 * chooser/pin/confirmation/cancel/expiry/unsupported/mandate-ended states, the photo-upload chooser/request/
 * acknowledgement/cap/refusal/finish/cancel/expiry/mandate-ended states — the chooser buttons carrying the short
 * choice label of [DraftListingChoiceLabel],
 * the cancel-slot button *Terminer* once a photo was saved and the finish reply naming the batch count —
 * the `/cancel` idle reply when nothing is in progress — the handoff reminder; no proactive-reminder copy) plus the
 * authored validation and
 * unavailable messages. Dates, amounts, currency, phone display and the tenant's mobile example go through
 * [TenantFormatter], never a hard-coded pattern or currency.
 *
 * Prompts that offer buttons return a [ChatReply]; single questions return a [ChatMessage]; error and update texts are
 * [String] constants or builders so parsers, rules and the conversation service share the same wording.
 */
object OnboardingCopy {
    const val ATTESTATION = "Je confirme avoir l'accord de mon client pour enregistrer ce mandat."

    const val DRAFT_META = "Brouillon en cours"
    const val REPRENDRE = "Reprendre"
    const val RECOMMENCER = "Recommencer"
    const val ANNULER = "Annuler"
    const val TERMINER = "Terminer"
    const val AJOUTER_UN_BIEN = "Ajouter un bien"
    const val ANNULER_AJOUT_UN_BIEN = "Annuler l'ajout d'un bien"
    const val AJOUTER_DES_PHOTOS = "Ajouter des photos"

    const val CAPTURER_POSITION = "Capturer la position d'un bien"
    const val OUVRIR_PARTNER_CENTRAL = "Ouvrir Partner Central"
    const val LISTING_CHOOSER_PROMPT = "Choisissez le bien parmi tous vos biens en brouillon :"
    const val LISTING_CHOOSER_SOLE_TITLE = "Choisissez le bien :"
    const val POSITION_PIN_META = "Envoyer la position du bien"
    const val POSITION_PIN_REQUEST = "Envoyez la position du bien : pièce jointe › Position."
    const val POSITION_REPLACE_REQUEST =
        "Envoyez la nouvelle position du bien : elle remplacera la position enregistrée."
    const val POSITION_OUTSIDE =
        "La position est hors du quartier : elle est enregistrée telle quelle et signalée à la vérification."
    const val POSITION_UNSOLICITED =
        "Aucune position n'a été enregistrée. Sélectionnez d'abord un bien avec Capturer la position d'un bien."
    const val POSITION_SAVE_FAILED =
        "La position n'a pas pu être enregistrée. Renvoyez la position du bien pour réessayer."
    const val POSITION_CANCELLED =
        "Sélection annulée. Aucune position n'a été modifiée. Envoyez " + OnboardingCommands.POSITION +
            " pour recommencer."
    const val POSITION_EXPIRED =
        "La sélection du bien a expiré. Aucune position n'a été modifiée. Envoyez " + OnboardingCommands.POSITION +
            " pour recommencer."
    const val POSITION_EMPTY =
        "Vous n'avez aucune annonce en brouillon pour le moment. Relevez la position GPS dans Partner Central."
    const val POSITION_UNSUPPORTED =
        "La capture de position n'est pas disponible sur ce canal. Relevez la position GPS dans Partner Central."
    const val POSITION_REMINDER =
        "Quand vous serez sur place, envoyez " + OnboardingCommands.POSITION +
            " pour relever la position GPS du bien, ou complétez-la dans Partner Central."

    const val TRANSACTION_META = "Étape 1 sur 8 · Transaction"
    const val TRANSACTION_PROMPT = "Location ou vente ?"
    const val PROPERTY_CATEGORY_META = "Étape 2 sur 8 · Catégorie"
    const val TYPE_META = "Étape 2 sur 8 · Type de bien"
    const val CITY_META = "Étape 3 sur 8 · Ville"
    const val NEIGHBOURHOOD_META = "Étape 3 sur 8 · Quartier"
    const val FACTS_META = "Étape 4 sur 8 · Informations clés (optionnel)"
    const val AMENITIES_META = "Étape 4 sur 8 · Équipements (optionnel)"
    const val SALE_PRICE_META = "Étape 5 sur 8 · Prix de vente"
    const val RENT_META = "Étape 5 sur 8 · Loyer"
    const val DEPOSIT_META = "Étape 5 sur 8 · Dépôt de garantie"
    const val ADVANCE_META = "Étape 5 sur 8 · Avance"
    const val LEASE_TERM_META = "Étape 5 sur 8 · Durée du bail"
    const val AVAILABILITY_META = "Étape 5 sur 8 · Disponible à partir du"
    const val OWNER_META = "Étape 6 sur 8 · Propriétaire"
    const val PHOTOS_META = "Étape 7 sur 8 · Photos (optionnel)"
    const val RECAP_META = "Récapitulatif"

    val PHOTOS_PROMPT =
        "Envoyez les photos du bien. Images uniquement, ${OnboardingRules.MAX_PHOTO_MB} Mo au plus chacune, " +
            "${OnboardingRules.MAX_PHOTOS} photos au plus."
    const val PHOTOS_NONE = "Aucune photo ajoutée. Vous pourrez en ajouter dans Partner Central."
    val PHOTOS_INVALID =
        "Photo refusée : envoyez une image de ${OnboardingRules.MAX_PHOTO_MB} Mo au plus, ou passez."
    val PHOTOS_LIMIT =
        "Vous avez atteint la limite de ${OnboardingRules.MAX_PHOTOS} photos. " +
            "Continuez ; vous pourrez compléter dans Partner Central."
    const val SKIP_LABEL = "Passer"
    const val VALIDATE_LABEL = "Valider"
    const val CONTINUE_LABEL = "Continuer"
    const val OTHER_CITY_LABEL = "Autre ville"
    const val OTHER_NEIGHBOURHOOD_LABEL = "Autre quartier"

    const val FIRST_NAME_LABEL = "prénom"
    const val LAST_NAME_LABEL = "nom"

    const val CATEGORY_INVALID = "Choisissez la catégorie du bien."
    const val INVALID_TYPE = "Choisissez le type de bien dans la liste."
    const val CITY_NO_MATCH = "Aucune ville ne correspond. Essayez un autre nom."
    const val NEIGHBOURHOOD_NO_MATCH = "Aucun quartier ne correspond. Essayez un autre nom."
    const val MONTHS_INVALID = "Indiquez un nombre de mois entre 0 et 24."
    const val LEASE_TERM_INVALID = "Indiquez une durée du bail entre 1 et 12 mois."
    const val EMAIL_REQUIRED = "Ce champ est obligatoire. Envoyez l'e-mail du propriétaire."
    const val EMAIL_INVALID = "Adresse e-mail invalide. Exemple : nom@exemple.test."
    const val WHATSAPP_REQUIRED = "Ce champ est obligatoire. Envoyez le numéro WhatsApp du propriétaire."
    const val NAME_INVALID = "Utilisez uniquement des lettres, des espaces, des tirets ou des apostrophes."
    const val DATE_INVALID = "Indiquez une date au format JJ/MM/AAAA, par exemple 15/01/2027."
    const val DATE_OUT_OF_RANGE = "Choisissez une date entre aujourd'hui et dans 12 mois."
    const val UPDATED = "Réponse mise à jour."
    const val RENT_UPDATED = "Loyer mis à jour."
    const val SALE_PRICE_UPDATED = "Prix de vente mis à jour."
    const val DEPOSIT_NONE = "Aucun"
    const val ADVANCE_NONE = "Aucune"
    const val FACTS_NONE = "Non renseignées"
    const val AREA_INVALID = "Indiquez une surface en m², par exemple 120."
    const val FACTS_UPDATED = "Informations clés mises à jour."
    const val AMENITIES_INVALID = "Choisissez une ou plusieurs réponses avec les boutons."
    const val AMENITIES_UPDATED = "Équipements mis à jour."
    const val AMENITIES_NONE = "Non renseignés"
    const val CONFIRM_FAILED =
        "L'enregistrement a échoué. Rien n'a été créé ; vos réponses sont conservées. Réessayez dans un instant."
    const val UNAVAILABLE =
        "Le service est indisponible pour le moment. Votre réponse n'a pas été enregistrée ; renvoyez-la dans un instant."

    private const val RENT_EXAMPLE = 150_000L
    private const val SALE_PRICE_EXAMPLE = 45_000_000L
    private const val CONFIRM = "Confirmer"
    private const val MODIFY = "Modifier"
    private const val RETRY = "Réessayer"
    private const val FURNITURE_ASK = "Meublé\u00A0?"
    private const val WATER_ASK = "Quel accès à l'eau\u00A0? (plusieurs choix possibles)"
    private const val ELECTRICITY_ASK = "Quel accès à l'électricité\u00A0? (plusieurs choix possibles)"
    private const val ACCESS_ASK = "Comment accède-t-on au bien\u00A0?"
    private const val CHECK_PREFIX = "✓ "

    /** The required-field message for an owner name field whose French label is [fieldLabel] ("prénom", "nom"). */
    fun requiredField(fieldLabel: String): String = "Ce champ est obligatoire. Envoyez le $fieldLabel du propriétaire."

    /**
     * The invalid-WhatsApp refusal, naming the tenant country's mobile example in the national format with U+2060
     * separators between adjacent digits when one exists (`Ce numéro n'est pas un numéro mobile valide. Exemple :
     * 6 71 23 45 67`), or omitting the example when none exists.
     */
    fun whatsappInvalidMessage(formatter: TenantFormatter): String {
        val example = chatPhoneExample(formatter)
        return if (example == null) {
            "Ce numéro n'est pas un numéro mobile valide."
        } else {
            "Ce numéro n'est pas un numéro mobile valide. Exemple : $example"
        }
    }

    /**
     * The tenant country's mobile example formatted for chat copy: national format with a word joiner (U+2060) between
     * every two adjacent digits, so Telegram does not detect a phone number and make the example a tappable call link.
     * Null when the tenant country has no mobile example.
     */
    private fun chatPhoneExample(formatter: TenantFormatter): String? =
        formatter.phoneExample()?.let { example ->
            buildString {
                example.forEachIndexed { index, char ->
                    append(char)
                    if (char.isDigit() && example.getOrNull(index + 1)?.isDigit() == true) append('\u2060')
                }
            }
        }

    /** The unreadable-rent refusal, its example compact-formatted for the tenant (`150K FCFA`). */
    fun rentInvalidMessage(formatter: TenantFormatter): String =
        "Indiquez un loyer en chiffres, par exemple ${formatter.compactMoney(RENT_EXAMPLE)}."

    /** The foreign-currency refusal naming the tenant's currency (`FCFA`). */
    fun rentForeignCurrencyMessage(formatter: TenantFormatter): String =
        "Indiquez le montant en ${formatter.currency()}, ou sans devise."

    /** The below-floor refusal showing the compact minimum (`5K FCFA`). */
    fun rentBelowMinimumMessage(formatter: TenantFormatter): String =
        "Indiquez un loyer d'au moins ${formatter.compactMoney(OnboardingRules.MIN_MONTHLY_RENT)} par mois."

    /** A monthly rent in the tenant's compact format (`150K FCFA / mois`). */
    fun compactRent(amount: Long, formatter: TenantFormatter): String = "${formatter.compactMoney(amount)} / mois"

    /**
     * The acknowledgement after an accepted photo with the updated [count]: singular for the first photo, plural
     * otherwise (`2 photos sur 20 enregistrées. Envoyez d'autres photos ou continuez.`).
     */
    fun photoCount(count: Int): String = if (count == 1) {
        "1 photo sur ${OnboardingRules.MAX_PHOTOS} enregistrée. Envoyez d'autres photos ou continuez."
    } else {
        "$count photos sur ${OnboardingRules.MAX_PHOTOS} enregistrées. Envoyez d'autres photos ou continuez."
    }

    /** The recap's photo value: `Aucune` for none, `1 photo` for one, `N photos` otherwise. */
    fun photoRecap(count: Int): String = when (count) {
        0 -> "Aucune"
        1 -> "1 photo"
        else -> "$count photos"
    }

    /** The optional photo prompt with its progress line, the bold instruction and *Passer*. */
    fun photosPrompt(): ChatReply = ChatReply.one(
        question(
            lines(PHOTOS_META, PHOTOS_PROMPT),
            listOf(ChatButton(SKIP_LABEL, action = OnboardingActions.SKIP)),
        ),
    )

    /** The acknowledgement after an accepted photo: [photoCount] and *Continuer*. */
    fun photosCountPrompt(count: Int): ChatReply = ChatReply.one(
        ChatMessage(
            text = photoCount(count),
            buttons = listOf(ChatButton(CONTINUE_LABEL, action = OnboardingActions.CONTINUE)),
        ),
    )

    /** The cap notice at 20 photos with *Continuer*. */
    fun photosLimitPrompt(): ChatReply = ChatReply.one(
        ChatMessage(
            text = PHOTOS_LIMIT,
            buttons = listOf(ChatButton(CONTINUE_LABEL, action = OnboardingActions.CONTINUE)),
        ),
    )

    /** The refusal of an invalid photo with *Passer*. */
    fun photosInvalidPrompt(): ChatReply = ChatReply.one(
        ChatMessage(
            text = PHOTOS_INVALID,
            buttons = listOf(ChatButton(SKIP_LABEL, action = OnboardingActions.SKIP)),
        ),
    )

    /** The French label of [listingType] shown on the transaction buttons, the recap and the handoff. */
    fun transactionLabel(listingType: ListingType): String = when (listingType) {
        ListingType.SALE -> "Vente"
        ListingType.RENTAL, ListingType.UNKNOWN -> "Location"
    }

    /** The answer line a channel appends to the tapped prompt, carrying the label of the button tapped. */
    fun answerLine(label: String): String = "Réponse : $label"

    /** A copy of [reply] carrying the [answerLine] of the tapped [label], leaving its messages unchanged. */
    fun answering(reply: ChatReply, label: String): ChatReply = reply.copy(answerLine = answerLine(label))

    /** The button label of an [AvailabilityChoice], so the availability button and the answer line cannot drift. */
    fun availabilityLabel(choice: AvailabilityChoice): String = when (choice) {
        AvailabilityChoice.NOW -> "Maintenant"
        AvailabilityChoice.ONE_MONTH -> "1 mois"
        AvailabilityChoice.THREE_MONTHS -> "3 mois"
        AvailabilityChoice.OTHER -> "Autre date"
    }

    /** The button label of an [OnboardingEdit], so the edit picker button and the answer line cannot drift. */
    fun editLabel(edit: OnboardingEdit): String = when (edit) {
        OnboardingEdit.TRANSACTION -> "Transaction"
        OnboardingEdit.TYPE -> "Type de bien"
        OnboardingEdit.CITY -> "Ville"
        OnboardingEdit.NEIGHBOURHOOD -> "Quartier"
        OnboardingEdit.FACTS -> "Informations clés"
        OnboardingEdit.AMENITIES -> "Équipements"
        OnboardingEdit.SALE_PRICE -> "Prix de vente"
        OnboardingEdit.RENT -> "Loyer"
        OnboardingEdit.DEPOSIT -> "Dépôt de garantie"
        OnboardingEdit.ADVANCE -> "Avance"
        OnboardingEdit.LEASE_TERM -> "Durée du bail"
        OnboardingEdit.AVAILABILITY -> "Disponible à partir du"
        OnboardingEdit.OWNER -> "Propriétaire"
        OnboardingEdit.PHOTOS -> "Photos"
    }

    /** Builds a question message whose last line is its asking line, emphasized as a [ChatSpan]. */
    private fun question(text: String, buttons: List<ChatButton> = emptyList()): ChatMessage {
        val lastLine = text.substringAfterLast('\n')
        return ChatMessage(
            text = text,
            buttons = buttons,
            emphasis = listOf(ChatSpan(text.length - lastLine.length, text.length)),
        )
    }

    /** The unreadable-sale-price refusal, its example compact-formatted for the tenant (`45M FCFA`). */
    fun salePriceInvalid(formatter: TenantFormatter): String =
        "Indiquez un prix de vente en chiffres, par exemple ${formatter.compactMoney(SALE_PRICE_EXAMPLE)}."

    /** The below-floor sale refusal showing the compact minimum (`1M FCFA`). */
    fun salePriceBelowMinimum(formatter: TenantFormatter): String =
        "Indiquez un prix d'au moins ${formatter.compactMoney(OnboardingRules.MIN_SALE_PRICE)}."

    /** The availability confirmation line shown with the first owner question (`Disponible à partir du … .`). */
    fun availabilityConfirmation(date: LocalDate, formatter: TenantFormatter): String =
        "Disponible à partir du ${formatter.date(date)}."

    /** The written position status, shown in the sole-listing body, pin request and confirmation lines. */
    fun positionStatus(hasPosition: Boolean): String =
        if (hasPosition) "position enregistrée" else "position non enregistrée"

    /** The chooser message when the agent has several draft listings. */
    fun positionChooserMessage(): String = "$CAPTURER_POSITION\n\n$LISTING_CHOOSER_PROMPT"

    /** The sole-draft chooser message naming the listing and its position status. */
    fun positionSoleMessage(identity: String, hasPosition: Boolean): String =
        "$CAPTURER_POSITION\n\n$LISTING_CHOOSER_SOLE_TITLE\n\nUn seul bien en brouillon — $identity (${positionStatus(hasPosition)})."

    /** The pin request (or replacement warning) for the chosen [identity] and its position status. */
    fun positionPinRequest(identity: String, hasPosition: Boolean): String =
        "$POSITION_PIN_META\n\n$identity (${positionStatus(hasPosition)}).\n\n" +
            if (hasPosition) POSITION_REPLACE_REQUEST else POSITION_PIN_REQUEST

    /** The confirmation after a successful capture, optionally adding the outside-neighbourhood notice. */
    fun positionSavedConfirmation(identity: String, replaced: Boolean, outside: Boolean): String =
        (if (replaced) "Position du bien remplacée pour $identity." else "Position du bien enregistrée pour $identity.") +
            if (outside) "\n\n$POSITION_OUTSIDE" else ""

    /**
     * The reply when the chosen listing's mandate has ended, naming its [identity], with *Capturer la position d'un
     * bien* to restart the chooser.
     */
    fun positionMandateEnded(identity: String): ChatReply = ChatReply.one(
        ChatMessage(
            "Le mandat du bien $identity est terminé. La position n'a pas été enregistrée. " +
                "Envoyez " + OnboardingCommands.POSITION + " pour choisir un autre bien.",
            listOf(ChatButton(CAPTURER_POSITION, action = OnboardingActions.POSITION)),
        ),
    )

    // --- Photo upload ---

    val PHOTO_UPLOAD_CAP =
        "Vous avez atteint la limite de ${OnboardingRules.MAX_PHOTOS} photos. " +
            "Pour en ajouter d'autres, complétez dans Partner Central."
    const val PHOTO_UPLOAD_MORE = "Envoyez d'autres photos, ou touchez Terminer."
    val PHOTO_UPLOAD_INVALID = "Photo refusée : envoyez une image de ${OnboardingRules.MAX_PHOTO_MB} Mo au plus."
    const val PHOTO_UPLOAD_SAVE_FAILED =
        "La photo n'a pas pu être enregistrée. Renvoyez la photo pour réessayer."
    const val PHOTO_UPLOAD_CANCELLED =
        "Sélection annulée. Aucune photo n'a été modifiée. Envoyez " + OnboardingCommands.PHOTOS + " pour recommencer."
    const val PHOTO_UPLOAD_EXPIRED =
        "La sélection du bien a expiré. Aucune photo n'a été modifiée. Envoyez " + OnboardingCommands.PHOTOS +
            " pour recommencer."
    const val PHOTO_UPLOAD_EMPTY =
        "Vous n'avez aucune annonce en brouillon pour le moment. Complétez vos annonces dans Partner Central."
    const val PHOTO_UPLOAD_UNSOLICITED =
        "Aucune photo n'a été enregistrée. Sélectionnez d'abord un bien avec Ajouter des photos."

    /** The photo count shown in the chooser label, the request and the cap notice (`N photo(s) / 20`). */
    fun photoRatio(count: Int): String =
        if (count <= 1) "$count photo / ${OnboardingRules.MAX_PHOTOS}" else "$count photos / ${OnboardingRules.MAX_PHOTOS}"

    /** The chooser of all the agent's draft listings with their short choice labels, plus *Annuler*. */
    fun photoUploadChooser(choices: List<ChatButton>): ChatReply = ChatReply.one(
        question(
            "$AJOUTER_DES_PHOTOS\n\n$LISTING_CHOOSER_PROMPT",
            choices + photoUploadCancelButton(),
        ),
    )

    /** The sole-draft chooser naming the listing and its photo count, with its choice and *Annuler*. */
    fun photoUploadSole(identity: String, count: Int, choice: ChatButton): ChatReply {
        val text = "$AJOUTER_DES_PHOTOS\n\n$LISTING_CHOOSER_SOLE_TITLE\n\n" +
            "Un seul bien en brouillon — $identity (${photoRatio(count)})."
        val start = text.indexOf(LISTING_CHOOSER_SOLE_TITLE)
        return ChatReply.one(
            ChatMessage(
                text,
                listOf(choice, photoUploadCancelButton()),
                listOf(ChatSpan(start, start + LISTING_CHOOSER_SOLE_TITLE.length)),
            ),
        )
    }

    /** The reply when the agent has no draft listing, with the Partner Central button only with a URL. */
    fun photoUploadEmpty(partnerCentralUrl: String?): ChatReply = ChatReply.one(
        ChatMessage(
            "$AJOUTER_DES_PHOTOS\n\n$PHOTO_UPLOAD_EMPTY",
            partnerCentralButton(partnerCentralUrl),
        ),
    )

    /** The photo request naming the chosen listing with its photo count, the bold photo rules and *Annuler*. */
    fun photoUploadPrompt(identity: String, count: Int): ChatReply = ChatReply.one(
        question(
            "$AJOUTER_DES_PHOTOS\n\n$identity (${photoRatio(count)}).\n\n$PHOTOS_PROMPT",
            listOf(photoUploadCancelButton()),
        ),
    )

    /**
     * The cap notice naming the chosen listing at [OnboardingRules.MAX_PHOTOS] photos, with *Ouvrir Partner Central*
     * pointing at the listing's photos page when a URL is configured, and *Annuler*. [refused] photos refused at the
     * cap in the batch add the paragraph *N photo(s) non enregistrée(s) : limite de 20 photos atteinte.*; 0 leaves
     * the message unchanged.
     */
    fun photoUploadCapNotice(
        identity: String,
        count: Int,
        listingId: Long,
        partnerCentralUrl: String?,
        refused: Int = 0,
    ): ChatReply =
        ChatReply.one(
            ChatMessage(
                "$AJOUTER_DES_PHOTOS\n\n$identity (${photoRatio(count)}).\n\n$PHOTO_UPLOAD_CAP" +
                    photoUploadRefusedLine(refused),
                partnerCentralButton(partnerCentralUrl, "/listings/$listingId/photos") + photoUploadCancelButton(),
            ),
        )

    /**
     * The batch acknowledgement after an accepted photo or a photo refused at the cap (`/photos`): [added] photos in
     * the current batch and the listing's updated [total], with the cap notice and *Ouvrir Partner Central* at
     * [OnboardingRules.MAX_PHOTOS], and *Terminer* (a photo was saved since the choice). [refused] photos refused at
     * the cap in the batch add the paragraph *N photo(s) non enregistrée(s) : limite de 20 photos atteinte.*; 0 leaves
     * the message unchanged.
     */
    fun photoUploadAcknowledgement(
        identity: String,
        added: Int,
        total: Int,
        listingId: Long,
        partnerCentralUrl: String?,
        refused: Int = 0,
    ): ChatReply {
        val batch = photoUploadBatchLine(identity, added)
        val buttons = if (total >= OnboardingRules.MAX_PHOTOS) {
            partnerCentralButton(partnerCentralUrl, "/listings/$listingId/photos") + photoUploadCancelButton(TERMINER)
        } else {
            listOf(photoUploadCancelButton(TERMINER))
        }
        val text = "$batch\n\n${photoUploadTotalLine(total)}" + photoUploadRefusedLine(refused)
        return ChatReply.one(ChatMessage(text, buttons))
    }

    /** The reply when the agent finishes a photo upload after at least one saved photo, with *Ouvrir Partner Central*. */
    fun photoUploadFinished(
        identity: String,
        added: Int,
        listingId: Long,
        partnerCentralUrl: String?,
    ): ChatReply = ChatReply.one(
        ChatMessage(
            photoUploadBatchLine(identity, added),
            partnerCentralButton(partnerCentralUrl, "/listings/$listingId/photos"),
        ),
    )

    /** The refused-at-the-cap paragraph for [refused] photos of the batch, empty when none was refused. */
    private fun photoUploadRefusedLine(refused: Int): String = when {
        refused <= 0 -> ""
        refused == 1 -> "\n\n1 photo non enregistrée : limite de ${OnboardingRules.MAX_PHOTOS} photos atteinte."
        else -> "\n\n$refused photos non enregistrées : limite de ${OnboardingRules.MAX_PHOTOS} photos atteinte."
    }

    private fun photoUploadTotalLine(total: Int): String = when {
        total >= OnboardingRules.MAX_PHOTOS ->
            "${OnboardingRules.MAX_PHOTOS} photos sur ${OnboardingRules.MAX_PHOTOS} enregistrées. $PHOTO_UPLOAD_CAP"
        total == 1 -> "1 photo sur ${OnboardingRules.MAX_PHOTOS} enregistrée. $PHOTO_UPLOAD_MORE"
        else -> "$total photos sur ${OnboardingRules.MAX_PHOTOS} enregistrées. $PHOTO_UPLOAD_MORE"
    }

    /**
     * The refusal of an invalid photo, keeping the selection: *Terminer* when [finishing] (a photo was saved since the
     * choice), *Annuler* otherwise.
     */
    fun photoUploadInvalid(finishing: Boolean = false): ChatReply = ChatReply.one(
        ChatMessage(PHOTO_UPLOAD_INVALID, listOf(photoUploadCancelButton(cancelSlotLabel(finishing)))),
    )

    /**
     * The save-failure reply asking to resend the photo, keeping the selection: *Terminer* when [finishing] (a photo
     * was saved since the choice), *Annuler* otherwise.
     */
    fun photoUploadSaveFailed(finishing: Boolean = false): ChatReply = ChatReply.one(
        ChatMessage(PHOTO_UPLOAD_SAVE_FAILED, listOf(photoUploadCancelButton(cancelSlotLabel(finishing)))),
    )

    /** The cancelled-selection reply with *Ajouter des photos* to restart the chooser. */
    fun photoUploadCancelled(): ChatReply = ChatReply.one(
        ChatMessage(PHOTO_UPLOAD_CANCELLED, listOf(photoUploadRestartButton())),
    )

    /** The expired-selection reply with *Ajouter des photos* to restart the chooser. */
    fun photoUploadExpired(): ChatReply = ChatReply.one(
        ChatMessage(PHOTO_UPLOAD_EXPIRED, listOf(photoUploadRestartButton())),
    )

    /** The reply when the chosen listing left draft, naming its [identity], with *Ajouter des photos*. */
    fun photoUploadLeftDraft(identity: String): ChatReply = ChatReply.one(
        ChatMessage(
            "L'annonce $identity n'est plus en brouillon. Aucune photo n'a été enregistrée. " +
                "Envoyez " + OnboardingCommands.PHOTOS + " pour choisir un autre bien.",
            listOf(photoUploadRestartButton()),
        ),
    )

    /** The reply when the chosen listing's mandate has ended, naming its [identity], with *Ajouter des photos*. */
    fun photoUploadMandateEnded(identity: String): ChatReply = ChatReply.one(
        ChatMessage(
            "Le mandat du bien $identity est terminé. Cette photo n'a pas été enregistrée. " +
                "Envoyez " + OnboardingCommands.PHOTOS + " pour choisir un autre bien.",
            listOf(photoUploadRestartButton()),
        ),
    )

    /** The reply to a photo sent with no chosen listing, explaining how to add with *Ajouter des photos*. */
    fun photoUploadUnsolicited(): ChatReply = ChatReply.one(
        ChatMessage(PHOTO_UPLOAD_UNSOLICITED, listOf(photoUploadRestartButton())),
    )

    private fun photoUploadBatchLine(identity: String, added: Int): String =
        if (added == 1) "Photo ajoutée à $identity." else "$added photos ajoutées à $identity."

    private fun cancelSlotLabel(finishing: Boolean): String = if (finishing) TERMINER else ANNULER

    private fun photoUploadCancelButton(label: String = ANNULER): ChatButton =
        ChatButton(label, action = OnboardingActions.PHOTO_UPLOAD_CANCEL)

    private fun photoUploadRestartButton(): ChatButton =
        ChatButton(AJOUTER_DES_PHOTOS, action = OnboardingActions.PHOTO_UPLOAD)

    /**
     * The *Ouvrir Partner Central* button for [partnerCentralUrl] plus [path], omitted when the configured URL is
     * blank.
     */
    private fun partnerCentralButton(partnerCentralUrl: String?, path: String = ""): List<ChatButton> {
        val base = partnerCentralUrl?.trim()?.trimEnd('/')?.takeIf { it.isNotEmpty() } ?: return emptyList()
        return listOf(ChatButton(OUVRIR_PARTNER_CENTRAL, url = "$base$path"))
    }

    // --- Open mandates ---

    const val MES_MANDATS = "Mes mandats"
    const val MANDATES_TITLE = "Mes mandats en cours"
    const val MANDATES_EMPTY = "Vous n'avez aucun mandat en cours."
    const val MANDATES_UNAVAILABLE =
        "La liste de vos mandats n'est pas disponible dans cette conversation. Consultez vos mandats dans Partner Central."
    const val MANDATES_PREVIOUS = "Précédent"
    const val MANDATES_NEXT = "Suivant"

    /** The open-mandates list text: title, then the total and, when more than one page, `· page P sur C`. */
    fun mandatesPageText(total: Int, page: Int, pageCount: Int): String {
        val count = if (total == 1) "1 mandat" else "$total mandats"
        val line = if (pageCount > 1) "$count · page $page sur $pageCount" else count
        return "$MANDATES_TITLE\n$line"
    }

    /** The open-mandates list reply: [buttons] are the mandate URL buttons then the page controls. */
    fun mandatesList(total: Int, page: Int, pageCount: Int, buttons: List<ChatButton>): ChatReply =
        ChatReply.one(ChatMessage(mandatesPageText(total, page, pageCount), buttons))

    /** The reply when the agent has no open mandate: the empty copy and *Ajouter un bien* starting onboarding. */
    fun mandatesEmpty(): ChatReply = ChatReply.one(
        ChatMessage(
            "$MANDATES_TITLE\n$MANDATES_EMPTY",
            listOf(ChatButton(AJOUTER_UN_BIEN, action = OnboardingActions.START)),
        ),
    )

    /** The refusal when the tenant has no Partner Central URL: no mandate, no button. */
    fun mandatesUnavailable(): ChatReply = ChatReply.one(ChatMessage(MANDATES_UNAVAILABLE))

    // --- /done ---

    /** The `/done` reply when a `/photos` selection has no saved photo yet, keeping the selection. */
    fun photoUploadNothingToFinish(): ChatReply = ChatReply.one(
        ChatMessage(
            "Aucune photo à terminer. Envoyez une photo du bien, ou " + OnboardingCommands.CANCEL +
                " pour annuler la sélection.",
        ),
    )

    /** The `/done` reply while a `/position` capture is pending, keeping the capture. */
    fun positionNothingToFinish(): ChatReply = ChatReply.one(
        ChatMessage(
            "Aucune photo à terminer. Envoyez la position du bien : pièce jointe › Position, ou " +
                OnboardingCommands.CANCEL + " pour annuler la sélection.",
        ),
    )

    /** The `/done` reply during an `/add` draft, keeping the draft. */
    fun draftNothingToFinish(): ChatReply = ChatReply.one(
        ChatMessage(
            "Aucune photo à terminer. Terminez l'étape en cours, ou envoyez " + OnboardingCommands.CANCEL +
                " pour abandonner le brouillon.",
        ),
    )

    /** The `/done` reply when nothing is in progress, with *Ajouter un bien* and *Ajouter des photos*. */
    fun nothingToFinish(): ChatReply = ChatReply.one(
        ChatMessage(
            "Aucune photo à terminer. Envoyez " + OnboardingCommands.ADD + " pour ajouter un bien, ou " +
                OnboardingCommands.PHOTOS + " pour ajouter des photos.",
            listOf(
                ChatButton(AJOUTER_UN_BIEN, action = OnboardingActions.START),
                ChatButton(AJOUTER_DES_PHOTOS, action = OnboardingActions.PHOTO_UPLOAD),
            ),
        ),
    )

    // --- /cancel ---

    /** The `/cancel` reply when nothing is in progress, with *Ajouter un bien* starting onboarding. */
    fun nothingToCancel(): ChatReply = ChatReply.one(
        ChatMessage(
            "Aucune action en cours à annuler. Envoyez " + OnboardingCommands.ADD + " pour ajouter un bien.",
            listOf(ChatButton(AJOUTER_UN_BIEN, action = OnboardingActions.START)),
        ),
    )

    // --- Access and entry ---

    /**
     * The intro body after `/add`, showing the configured conservation window in hours and `/cancel`.
     * The caller prefixes it with the `Ajouter un bien` title, as [entry] does.
     */
    fun intro(ttlHours: Int): String =
        "Enregistrez le mandat d'un bien que vous gérez déjà pour un client. Votre client n'a rien à signer.\n\n" +
            "Vos réponses sont conservées $ttlHours h ; envoyez " + OnboardingCommands.CANCEL + " pour effacer."

    /**
     * The draft-exists reply body naming the drafted [summary] and [step] (on 8); a blank summary keeps only the
     * step. The caller prefixes it with [DRAFT_META].
     */
    fun draftExists(summary: String, step: Int): String {
        val heading = if (summary.isBlank()) {
            "Vous avez un brouillon en cours (étape $step sur 8)."
        } else {
            "Vous avez un brouillon en cours :\n\n$summary (étape $step sur 8)."
        }
        return "$heading\n\nReprendre ou recommencer ? Recommencer efface ce brouillon."
    }

    /** The draft-resume prompt with *Reprendre* and *Recommencer*; its asking line is the last line. */
    fun draftExistsPrompt(summary: String, step: Int): ChatMessage = question(
        lines(DRAFT_META, draftExists(summary, step)),
        listOf(
            ChatButton(REPRENDRE, action = OnboardingActions.RESUME),
            ChatButton(RECOMMENCER, action = OnboardingActions.RESTART),
        ),
    )

    /** The resumed-prefix sentence naming the drafted [summary], or `Reprenons.` for a blank one. */
    fun resumed(summary: String): String = if (summary.isBlank()) "Reprenons." else "Reprenons : $summary."

    /** The acknowledgement after *Recommencer* discards the old draft and starts a fresh one. */
    fun draftDiscarded(): String = "Brouillon supprimé. Aucun mandat n'a été créé."

    /** The cancelled reply naming the discarded [summary], or the short fallback for a blank one. */
    fun cancelled(summary: String): String =
        if (summary.isBlank()) {
            "Brouillon supprimé. Aucun mandat n'a été créé.\n\n" +
                "Envoyez " + OnboardingCommands.ADD + " ou Ajouter un bien pour recommencer."
        } else {
            "Brouillon supprimé : $summary. Aucun mandat n'a été créé.\n\n" +
                "Envoyez " + OnboardingCommands.ADD + " ou Ajouter un bien pour recommencer."
        }

    /** The explanation sent when an untouched draft expired and was discarded. */
    fun expired(): String = "Ce brouillon a expiré. Envoyez Ajouter un bien pour recommencer."

    /** The two messages sent when an eligible agent starts: the intro and the transaction question. */
    fun entry(ttlHours: Int): ChatReply = ChatReply.of(
        ChatMessage(text = lines(AJOUTER_UN_BIEN, intro(ttlHours))),
        transactionPrompt().messages.single(),
    )

    /** The transaction question with *Location* and *Vente*. */
    fun transactionPrompt(): ChatReply = ChatReply.one(
        question(
            lines(TRANSACTION_META, TRANSACTION_PROMPT),
            listOf(
                ChatButton(
                    transactionLabel(ListingType.RENTAL),
                    action = OnboardingActions.transaction(ListingType.RENTAL),
                ),
                ChatButton(
                    transactionLabel(ListingType.SALE),
                    action = OnboardingActions.transaction(ListingType.SALE),
                ),
            ),
        ),
    )

    /** The unlinked-chat guidance; no tenant is resolved, so no Partner Central link button is offered. */
    fun unlinked(): ChatReply = ChatReply.one(
        ChatMessage(
            text = listOf(
                "Ajouter un bien est réservé aux comptes agents liés à Ndopify.",
                "Pour lier ce compte :",
                "1. Dans votre espace agent, ouvrez la page Telegram et demandez votre lien.",
                "2. Ouvrez le lien reçu par e-mail depuis l'appareil où Telegram est installé.",
                "3. Appuyez sur Démarrer.",
            ).joinToString("\n"),
        ),
    )

    /** The KYC refusal, with the partner-central `/kyc` button only when a [partnerCentralUrl] is configured. */
    fun unverified(partnerCentralUrl: String?): ChatReply {
        val base = partnerCentralUrl?.trim()?.trimEnd('/')?.takeIf { it.isNotEmpty() }
        val buttons = base?.let { listOf(ChatButton("Vérifier mon identité", url = "$it/kyc")) }.orEmpty()
        return ChatReply.one(
            ChatMessage(
                text = listOf(
                    "Votre compte agent doit être vérifié pour ajouter un bien.",
                    "Complétez votre vérification d'identité dans Partner Central, puis revenez dans cette conversation.",
                ).joinToString("\n"),
                buttons = buttons,
            ),
        )
    }

    /** The group-chat refusal with the private-chat link built from the configured [botUsername]. */
    fun group(botUsername: String): ChatReply {
        val username = botUsername.trim().removePrefix("@")
        return ChatReply.one(
            ChatMessage(
                text = "Ajouter un bien se fait en conversation privée avec le bot. " +
                    "Ouvrez une discussion privée pour continuer.",
                buttons = listOf(ChatButton("Ouvrir la discussion privée", url = "https://t.me/$username")),
            ),
        )
    }

    // --- Property category and type ---

    /** The category question with *Résidentiel* and *Commercial*, the two categories of *Proposer un bien*. */
    fun categoryPrompt(): ChatReply = ChatReply.one(
        question(
            lines(PROPERTY_CATEGORY_META, "Le bien est-il pour y habiter ou pour une activité ?"),
            listOf(
                ChatButton(
                    OnboardingRules.categoryLabel(PropertyCategory.RESIDENTIAL),
                    action = OnboardingActions.category(PropertyCategory.RESIDENTIAL),
                ),
                ChatButton(
                    OnboardingRules.categoryLabel(PropertyCategory.COMMERCIAL),
                    action = OnboardingActions.category(PropertyCategory.COMMERCIAL),
                ),
            ),
        ),
    )

    /** The invalid-category re-ask: the refusal followed by the category question with its buttons. */
    fun categoryInvalidPrompt(): ChatReply =
        ChatReply.of(ChatMessage(CATEGORY_INVALID), categoryPrompt().messages.single())

    /**
     * The type question for [category] and [listingType]: the types *Proposer un bien* offers for that category and
     * transaction, in its order and with its labels, plus *Retour* to change category.
     */
    fun typePrompt(category: PropertyCategory, listingType: ListingType): ChatReply = ChatReply.one(
        question(
            lines(TYPE_META, "Quel type de bien ?"),
            OnboardingRules.propertyTypes(category, listingType).map { type ->
                ChatButton(OnboardingRules.typeLabel(type), action = OnboardingActions.type(type))
            } + ChatButton("Retour", action = OnboardingActions.TYPE_BACK),
        ),
    )

    /** The invalid-type re-ask: the refusal followed by the type question for [category] and [listingType]. */
    fun typeInvalidPrompt(category: PropertyCategory, listingType: ListingType): ChatReply =
        ChatReply.of(ChatMessage(INVALID_TYPE), typePrompt(category, listingType).messages.single())

    // --- City ---

    /** The registered-city question with the city itself and *Autre ville*. */
    fun cityPrompt(cityId: Long, cityName: String): ChatReply = ChatReply.one(
        question(
            lines(CITY_META, "Votre ville enregistrée est $cityName. On continue à $cityName ?"),
            listOf(
                ChatButton(cityName, action = OnboardingActions.city(cityId)),
                ChatButton(OTHER_CITY_LABEL, action = OnboardingActions.CITY_OTHER),
            ),
        ),
    )

    /** The city list question offering up to the service's [OnboardingRules.LIST_LIMIT] cities as buttons. */
    fun cityListPrompt(cities: List<LocationEntity>): ChatReply = ChatReply.one(
        question(
            lines(CITY_META, "Choisissez la ville. Écrivez son nom ou choisissez dans la liste :"),
            cities.map { ChatButton(it.name, action = OnboardingActions.city(it.id)) },
        ),
    )

    // --- Neighbourhood ---

    /** The covered-sectors question with the agent's covered neighbourhoods and *Autre quartier*. */
    fun neighbourhoodSectorPrompt(cityName: String, covered: List<LocationEntity>): ChatReply = ChatReply.one(
        question(
            lines(NEIGHBOURHOOD_META, "Votre secteur à $cityName :"),
            covered.map { ChatButton(it.name, action = OnboardingActions.neighbourhood(it.id)) } +
                ChatButton(OTHER_NEIGHBOURHOOD_LABEL, action = OnboardingActions.NEIGHBOURHOOD_OTHER),
        ),
    )

    /** The all-neighbourhoods question reached through *Autre quartier*, showing the city's total count. */
    fun neighbourhoodOtherPrompt(
        cityName: String,
        total: Long,
        neighbourhoods: List<LocationEntity>,
    ): ChatReply = ChatReply.one(
        question(
            lines(
                NEIGHBOURHOOD_META,
                "Tous les quartiers de $cityName ($total). " +
                    "Écrivez le nom du quartier pour le rechercher, ou choisissez dans la liste :",
            ),
            neighbourhoods.map {
                ChatButton(it.name, action = OnboardingActions.neighbourhood(it.id))
            },
        ),
    )

    /** The neighbourhood question for a city without covered sectors, showing the city's total count. */
    fun neighbourhoodCityPrompt(
        cityName: String,
        total: Long,
        neighbourhoods: List<LocationEntity>,
    ): ChatReply = ChatReply.one(
        question(
            lines(
                NEIGHBOURHOOD_META,
                "Choisissez le quartier à $cityName ($total quartiers). " +
                    "Écrivez son nom ou choisissez dans la liste :",
            ),
            neighbourhoods.map {
                ChatButton(it.name, action = OnboardingActions.neighbourhood(it.id))
            },
        ),
    )

    /** The filtered neighbourhood question for typed [keyword]. */
    fun neighbourhoodSearchPrompt(
        cityName: String,
        keyword: String,
        neighbourhoods: List<LocationEntity>,
    ): ChatReply = ChatReply.one(
        question(
            lines(NEIGHBOURHOOD_META, "Quartiers de $cityName pour « $keyword » :"),
            neighbourhoods.map {
                ChatButton(it.name, action = OnboardingActions.neighbourhood(it.id))
            },
        ),
    )

    /** The invalid-neighbourhood refusal re-offering the covered sectors and *Autre quartier*. */
    fun neighbourhoodInvalid(cityName: String, covered: List<LocationEntity>): ChatReply = ChatReply.one(
        ChatMessage(
            text = "Choisissez un quartier dans la liste, ou $OTHER_NEIGHBOURHOOD_LABEL pour tous les quartiers de $cityName.",
            buttons = covered.map { ChatButton(it.name, action = OnboardingActions.neighbourhood(it.id)) } +
                ChatButton(OTHER_NEIGHBOURHOOD_LABEL, action = OnboardingActions.NEIGHBOURHOOD_OTHER),
        ),
    )

    // --- Key facts ---

    /** The optional rooms question with the offer-property scale (*1*–*4*, *5 et +*) and *Passer*. */
    fun roomsPrompt(): ChatReply = ChatReply.one(
        question(
            lines(FACTS_META, "Combien de pièces ?"),
            OnboardingRules.ROOM_CHOICES.map { value ->
                ChatButton(OnboardingRules.roomsLabel(value), action = OnboardingActions.rooms(value))
            } + ChatButton(SKIP_LABEL, action = OnboardingActions.SKIP),
        ),
    )

    /** The optional bathrooms question with *1*–*4* and *Passer*. */
    fun bathroomsPrompt(): ChatReply = ChatReply.one(
        question(
            lines(FACTS_META, "Combien de salles de bain ?"),
            OnboardingRules.BATHROOM_CHOICES.map { count ->
                ChatButton(count.toString(), action = OnboardingActions.bathrooms(count))
            } + ChatButton(SKIP_LABEL, action = OnboardingActions.SKIP),
        ),
    )

    /** The optional area question with a single *Passer*; the agent types the value alone in m². */
    fun areaPrompt(): ChatReply = ChatReply.one(
        question(
            lines(FACTS_META, "Quelle est la surface ? (en m²)"),
            listOf(ChatButton(SKIP_LABEL, action = OnboardingActions.SKIP)),
        ),
    )

    // --- Furnishing and amenities ---

    /**
     * The optional *Meublé ?* question with *Meublé* and *Non meublé* (in [OnboardingRules.FURNITURE_CHOICES] order)
     * and *Passer*, its asking line emphasized last.
     */
    fun furniturePrompt(): ChatReply = ChatReply.one(
        question(
            lines(FACTS_META, FURNITURE_ASK),
            OnboardingRules.FURNITURE_CHOICES.map { type ->
                ChatButton(OnboardingRules.furnitureLabel(type), action = OnboardingActions.furniture(type))
            } + ChatButton(SKIP_LABEL, action = OnboardingActions.SKIP),
        ),
    )

    /**
     * The amenity question for [group] showing [draft]'s stored ticks: one button per `OnboardingAmenity.of(group)` in
     * button order, labelled `✓ <label>` for a water or electricity choice that is set and `<label>` otherwise, then
     * *Valider* when at least one water or electricity choice is ticked, else *Passer*. The single-choice access
     * question never shows a tick and always ends with *Passer*.
     */
    fun amenitiesPrompt(group: OnboardingAmenity.Group, draft: OnboardingDraftEntity): ChatReply = ChatReply.one(
        question(lines(AMENITIES_META, amenityAsk(group)), amenityButtons(group, draft)),
    )

    /**
     * The refusal of a typed answer at a toggle question: one message with the meta, [AMENITIES_INVALID] and the
     * [group] asking line emphasized last, keeping the same buttons and ticks as [amenitiesPrompt].
     */
    fun amenitiesInvalidPrompt(group: OnboardingAmenity.Group, draft: OnboardingDraftEntity): ChatReply = ChatReply.one(
        question(lines(AMENITIES_META, AMENITIES_INVALID, amenityAsk(group)), amenityButtons(group, draft)),
    )

    /**
     * The answer line of a toggle or access question for [draft]: the labels of the set amenities of [group] joined
     * with `, ` in button order, or [SKIP_LABEL] when none is set.
     */
    fun selectedLabels(group: OnboardingAmenity.Group, draft: OnboardingDraftEntity): String =
        OnboardingAmenity.of(group)
            .filter { it.isSet(draft) }
            .map { it.label }
            .ifEmpty { listOf(SKIP_LABEL) }
            .joinToString(", ")

    private fun amenityAsk(group: OnboardingAmenity.Group): String = when (group) {
        OnboardingAmenity.Group.WATER -> WATER_ASK
        OnboardingAmenity.Group.ELECTRICITY -> ELECTRICITY_ASK
        OnboardingAmenity.Group.ACCESS -> ACCESS_ASK
    }

    private fun amenityGroupLabel(group: OnboardingAmenity.Group): String = when (group) {
        OnboardingAmenity.Group.WATER -> "Eau"
        OnboardingAmenity.Group.ELECTRICITY -> "Électricité"
        OnboardingAmenity.Group.ACCESS -> "Accès"
    }

    private fun amenityButtons(group: OnboardingAmenity.Group, draft: OnboardingDraftEntity): List<ChatButton> {
        val multiple = group != OnboardingAmenity.Group.ACCESS
        val choices = OnboardingAmenity.of(group).map { amenity ->
            val label = if (multiple && amenity.isSet(draft)) "$CHECK_PREFIX${amenity.label}" else amenity.label
            ChatButton(label, action = OnboardingActions.amenity(amenity))
        }
        val anySet = multiple && OnboardingAmenity.of(group).any { it.isSet(draft) }
        return choices + if (anySet) {
            ChatButton(VALIDATE_LABEL, action = OnboardingActions.VALIDATE)
        } else {
            ChatButton(SKIP_LABEL, action = OnboardingActions.SKIP)
        }
    }

    // --- Sale price ---

    /**
     * The sale-price question, its example compact-formatted in the tenant's currency (`45M FCFA`), or the edit
     * question repeating the current price (`Actuel : 45M FCFA`) when [current] is set.
     */
    fun salePricePrompt(formatter: TenantFormatter, current: Long? = null): ChatReply = ChatReply.one(
        question(
            lines(
                SALE_PRICE_META,
                if (current == null) {
                    "Quel est le prix de vente ? Ex. : ${formatter.compactMoney(SALE_PRICE_EXAMPLE)}"
                } else {
                    "Nouveau prix de vente ? Actuel : ${formatter.compactMoney(current)}"
                },
            ),
        ),
    )

    // --- Rent and terms ---

    /** The monthly-rent question, its example compact-formatted in the tenant's currency (`150K FCFA`). */
    fun rentPrompt(formatter: TenantFormatter): ChatReply = ChatReply.one(
        question(
            lines(RENT_META, "Quel est le loyer mensuel ? Ex. : ${formatter.compactMoney(RENT_EXAMPLE)}"),
        ),
    )

    fun depositPrompt(): ChatReply = ChatReply.one(
        question(lines(DEPOSIT_META, "Combien de mois ? (0 pour aucun)")),
    )

    fun advancePrompt(): ChatReply = ChatReply.one(
        question(lines(ADVANCE_META, "Combien de mois ? (0 pour aucune)")),
    )

    fun leaseTermPrompt(): ChatReply = ChatReply.one(
        question(lines(LEASE_TERM_META, "Combien de mois ? Ex. : 12 mois")),
    )

    // --- Availability ---

    /** The availability question with *Maintenant*, *1 mois*, *3 mois* and *Autre date*. */
    fun availabilityPrompt(): ChatReply = ChatReply.one(
        question(
            lines(AVAILABILITY_META, "Quand le bien est-il disponible ?"),
            listOf(
                ChatButton(availabilityLabel(AvailabilityChoice.NOW), action = OnboardingActions.availability(AvailabilityChoice.NOW)),
                ChatButton(
                    availabilityLabel(AvailabilityChoice.ONE_MONTH),
                    action = OnboardingActions.availability(AvailabilityChoice.ONE_MONTH),
                ),
                ChatButton(
                    availabilityLabel(AvailabilityChoice.THREE_MONTHS),
                    action = OnboardingActions.availability(AvailabilityChoice.THREE_MONTHS),
                ),
                ChatButton(availabilityLabel(AvailabilityChoice.OTHER), action = OnboardingActions.availability(AvailabilityChoice.OTHER)),
            ),
        ),
    )

    /** The typed-date question for *Autre date*. */
    fun availabilityDatePrompt(): ChatReply = ChatReply.one(
        question(lines(AVAILABILITY_META, "Quelle date ? Ex. : 15/01/2027")),
    )

    // --- Owner ---

    /**
     * The owner first-name question. When [availableFrom] is set (a relative availability choice or accepted typed
     * date), the confirmation `Disponible à partir du {date}.` is shown as its first body line, regular, and the
     * question on the last line is emphasized.
     */
    fun ownerFirstNamePrompt(formatter: TenantFormatter, availableFrom: LocalDate? = null): ChatMessage {
        val body = buildList {
            if (availableFrom != null) add(availabilityConfirmation(availableFrom, formatter))
            add("Prénom du propriétaire :")
        }
        return question(lines(OWNER_META, *body.toTypedArray()))
    }

    fun ownerLastNamePrompt(): ChatMessage = question(lines(OWNER_META, "Nom du propriétaire :"))

    fun ownerEmailPrompt(): ChatMessage = question(lines(OWNER_META, "E-mail du propriétaire :"))

    /**
     * The owner WhatsApp question, its example being the tenant country's mobile example in the national format with
     * U+2060 separators between adjacent digits when one exists
     * (`Numéro WhatsApp du propriétaire : Ex. : 6 71 23 45 67`), or omitting the example when none exists. The whole
     * asking line, example included, is emphasized.
     */
    fun ownerWhatsappPrompt(formatter: TenantFormatter): ChatMessage {
        val example = chatPhoneExample(formatter)
        val body = if (example == null) {
            "Numéro WhatsApp du propriétaire :"
        } else {
            "Numéro WhatsApp du propriétaire : Ex. : $example"
        }
        return question(lines(OWNER_META, body))
    }

    // --- Recap, edits, handoff and failures ---

    /**
     * The recap and attestation pair for [draft], with the city and neighbourhood names resolved by the service.
     * Key facts show their known `Pièces`/`Salles de bain`/`Surface` lines (the rooms label maps the stored `5+` to
     * `5 et +`), or `Informations clés : Non renseignées` when none was given. After them, *Meublé* shows
     * `Meublé : <label>` when the type asks it and it was answered; when the type asks amenities, each answered group
     * shows `Eau`, `Électricité` or `Accès` with [selectedLabels], or the single `Équipements : Non renseignés` line
     * when none is set; a question the type does not ask shows nothing. A sale shows only `Prix de vente` (no rental
     * terms); a rental shows `Loyer`, its terms (an absent deposit shows `Aucun`, an absent advance `Aucune`) and
     * availability. The Photos block follows the owner block and shows `Photos : {photoRecap(photoCount)}` (`Aucune`
     * when none was kept or the step was skipped).
     */
    fun recap(
        draft: OnboardingDraftEntity,
        cityName: String,
        neighbourhoodName: String,
        formatter: TenantFormatter,
        photoCount: Int = 0,
    ): ChatReply {
        val lines = mutableListOf(
            RECAP_META,
            "Bien",
            "Transaction : ${transactionLabel(draft.listingType)}",
            "Type de bien : ${draft.propertyType?.let { OnboardingRules.typeLabel(it) } ?: ""}",
            "Ville : $cityName",
            "Quartier : $neighbourhoodName",
        )
        val rooms = draft.rooms?.trim()?.takeIf { it.isNotEmpty() }
        if (rooms == null && draft.bathrooms == null && draft.area == null) {
            lines += "Informations clés : $FACTS_NONE"
        } else {
            rooms?.let { lines += "Pièces : ${OnboardingRules.roomsLabel(it)}" }
            draft.bathrooms?.let { lines += "Salles de bain : $it" }
            draft.area?.let { lines += "Surface : $it m²" }
        }
        if (OnboardingRules.asksFurniture(draft.propertyCategory, draft.propertyType)) {
            draft.furnitureType?.let { lines += "Meublé : ${OnboardingRules.furnitureLabel(it)}" }
        }
        if (OnboardingRules.asksAmenities(draft.listingType, draft.propertyType)) {
            val answered = OnboardingAmenity.Group.entries.filter { group ->
                OnboardingAmenity.of(group).any { it.isSet(draft) }
            }
            if (answered.isEmpty()) {
                lines += "Équipements : $AMENITIES_NONE"
            } else {
                answered.forEach { group ->
                    lines += "${amenityGroupLabel(group)} : ${selectedLabels(group, draft)}"
                }
            }
        }
        if (draft.listingType == ListingType.SALE) {
            lines += "Prix de vente : ${formatter.compactMoney(draft.price ?: 0L)}"
        } else {
            lines += "Loyer : ${compactRent(draft.price ?: 0L, formatter)}"
            lines += "Dépôt de garantie : ${draft.securityDeposit?.takeIf { it > 0 }?.let { "$it mois" } ?: DEPOSIT_NONE}"
            lines += "Avance : ${draft.advanceRent?.takeIf { it > 0 }?.let { "$it mois" } ?: ADVANCE_NONE}"
            lines += "Durée du bail : ${draft.leaseTerm ?: 0} mois"
            lines += draft.availableFrom?.let { "Disponible à partir du : ${formatter.date(it)}" }
                ?: "Disponible à partir du : "
        }
        lines += "Propriétaire"
        lines += "Prénom : ${draft.ownerFirstName.orEmpty()}"
        lines += "Nom : ${draft.ownerLastName.orEmpty()}"
        lines += "E-mail : ${draft.ownerEmail.orEmpty()}"
        lines += "Numéro WhatsApp : ${formatter.phone(draft.ownerWhatsapp).orEmpty()}"
        lines += "Photos"
        lines += "Photos : ${photoRecap(photoCount)}"
        return ChatReply.of(ChatMessage(lines.joinToString("\n")), confirmationPrompt())
    }

    /** The attestation message with *Confirmer*, *Modifier* and *Annuler* buttons. */
    fun confirmationPrompt(): ChatMessage = ChatMessage(
        text = lines("En appuyant sur Confirmer, vous attestez :", ATTESTATION),
        buttons = listOf(
            ChatButton(CONFIRM, action = OnboardingActions.CONFIRM),
            ChatButton(MODIFY, action = OnboardingActions.MODIFY),
            ChatButton(ANNULER, action = OnboardingActions.CANCEL),
        ),
    )

    /**
     * The Modifier picker: *Transaction*, the shared answers, then *Équipements* right after *Informations clés* when
     * [amenities] applies to the draft, the rental terms or the sale price, *Propriétaire*, *Photos* and *Retour au
     * récapitulatif*.
     */
    fun editPickerPrompt(listingType: ListingType = ListingType.RENTAL, amenities: Boolean): ChatReply {
        val buttons = buildList {
            add(ChatButton(editLabel(OnboardingEdit.TRANSACTION), action = OnboardingActions.edit(OnboardingEdit.TRANSACTION)))
            add(ChatButton(editLabel(OnboardingEdit.TYPE), action = OnboardingActions.edit(OnboardingEdit.TYPE)))
            add(ChatButton(editLabel(OnboardingEdit.CITY), action = OnboardingActions.edit(OnboardingEdit.CITY)))
            add(ChatButton(editLabel(OnboardingEdit.NEIGHBOURHOOD), action = OnboardingActions.edit(OnboardingEdit.NEIGHBOURHOOD)))
            add(ChatButton(editLabel(OnboardingEdit.FACTS), action = OnboardingActions.edit(OnboardingEdit.FACTS)))
            if (amenities) {
                add(ChatButton(editLabel(OnboardingEdit.AMENITIES), action = OnboardingActions.edit(OnboardingEdit.AMENITIES)))
            }
            if (listingType == ListingType.SALE) {
                add(ChatButton(editLabel(OnboardingEdit.SALE_PRICE), action = OnboardingActions.edit(OnboardingEdit.SALE_PRICE)))
            } else {
                add(ChatButton(editLabel(OnboardingEdit.RENT), action = OnboardingActions.edit(OnboardingEdit.RENT)))
                add(ChatButton(editLabel(OnboardingEdit.DEPOSIT), action = OnboardingActions.edit(OnboardingEdit.DEPOSIT)))
                add(ChatButton(editLabel(OnboardingEdit.ADVANCE), action = OnboardingActions.edit(OnboardingEdit.ADVANCE)))
                add(ChatButton(editLabel(OnboardingEdit.LEASE_TERM), action = OnboardingActions.edit(OnboardingEdit.LEASE_TERM)))
                add(
                    ChatButton(
                        editLabel(OnboardingEdit.AVAILABILITY),
                        action = OnboardingActions.edit(OnboardingEdit.AVAILABILITY),
                    ),
                )
            }
            add(ChatButton(editLabel(OnboardingEdit.OWNER), action = OnboardingActions.edit(OnboardingEdit.OWNER)))
            add(ChatButton(editLabel(OnboardingEdit.PHOTOS), action = OnboardingActions.edit(OnboardingEdit.PHOTOS)))
            add(ChatButton("Retour au récapitulatif", action = OnboardingActions.RECAP))
        }
        return ChatReply.one(
            question(
                lines(RECAP_META, "Que voulez-vous modifier ?"),
                buttons,
            ),
        )
    }

    /** The rent edit question showing the current rent in compact form (`Actuel : 150K FCFA`). */
    fun editRentPrompt(currentPrice: Long, formatter: TenantFormatter): ChatReply = ChatReply.one(
        question(
            lines(
                RENT_META,
                "Nouveau loyer mensuel ? Actuel : ${formatter.compactMoney(currentPrice)}",
            ),
        ),
    )

    /**
     * The handoff after a confirmed creation: the created line, `{type}, {neighbourhood} · {Location|Vente}`, the
     * active/owner/draft line and the later-capture reminder. *Voir le mandat* opens
     * `{partnerCentralUrl}/mandates/{mandateId}` only when a URL is configured; *Ajouter un autre bien* starts over.
     */
    fun handoff(
        type: PropertyType,
        neighbourhoodName: String,
        mandateId: Long,
        partnerCentralUrl: String?,
        listingType: ListingType = ListingType.RENTAL,
    ): ChatReply {
        val base = partnerCentralUrl?.trim()?.trimEnd('/')?.takeIf { it.isNotEmpty() }
        val buttons = buildList {
            base?.let { add(ChatButton("Voir le mandat", url = "$it/mandates/$mandateId")) }
            add(ChatButton("Ajouter un autre bien", action = OnboardingActions.START))
        }
        return ChatReply.one(
            ChatMessage(
                text = listOf(
                    "Mandat créé.",
                    "${OnboardingRules.typeLabel(type)}, $neighbourhoodName · ${transactionLabel(listingType)}",
                    "Le mandat est actif, le propriétaire est enregistré et l'annonce est en brouillon " +
                        "jusqu'à sa soumission pour vérification.",
                    POSITION_REMINDER,
                ).joinToString("\n"),
                buttons = buttons,
            ),
        )
    }

    /** The failed-confirmation reply keeping the draft, with *Réessayer* (`CONFIRM`) and *Annuler*. */
    fun confirmFailed(): ChatReply = ChatReply.one(
        ChatMessage(
            text = CONFIRM_FAILED,
            buttons = listOf(
                ChatButton(RETRY, action = OnboardingActions.CONFIRM),
                ChatButton(ANNULER, action = OnboardingActions.CANCEL),
            ),
        ),
    )

    /** The transient-service reply asking to retry the last answer, with *Réessayer* (`RETRY`). */
    fun unavailable(): ChatReply = ChatReply.one(
        ChatMessage(
            text = UNAVAILABLE,
            buttons = listOf(ChatButton(RETRY, action = OnboardingActions.RETRY)),
        ),
    )

    private fun lines(vararg parts: String): String = parts.joinToString("\n")
}
