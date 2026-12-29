package com.wutsi.ndopify.util.jpa

import com.wutsi.ndopify.agent.dto.AgentType
import com.wutsi.ndopify.agent.dto.ExperienceLevel
import com.wutsi.ndopify.contract.dto.ContractPartyRole
import com.wutsi.ndopify.contract.dto.ContractStatus
import com.wutsi.ndopify.contract.dto.ContractType
import com.wutsi.ndopify.contract.dto.LeaseChargeBearer
import com.wutsi.ndopify.contract.dto.ProofOfIdentityType
import com.wutsi.ndopify.listing.dto.ContactPeriodType
import com.wutsi.ndopify.listing.dto.FurnitureType
import com.wutsi.ndopify.listing.dto.ImageStatus
import com.wutsi.ndopify.listing.dto.ListingSection
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.MovingPeriod
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.listing.server.domain.ImageKind
import com.wutsi.ndopify.mandate.dto.AssignmentStatus
import com.wutsi.ndopify.mandate.dto.DocumentSource
import com.wutsi.ndopify.mandate.dto.DocumentStatus
import com.wutsi.ndopify.mandate.dto.DocumentType
import com.wutsi.ndopify.mandate.dto.FinancingType
import com.wutsi.ndopify.mandate.dto.MandateCancellationCode
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.match.dto.MatchRejectionReason
import com.wutsi.ndopify.match.dto.MatchStatus
import com.wutsi.ndopify.offer.dto.OfferCloseReason
import com.wutsi.ndopify.offer.dto.OfferFallThroughReason
import com.wutsi.ndopify.offer.dto.OfferRefusalReason
import com.wutsi.ndopify.offer.dto.OfferSignatureDecision
import com.wutsi.ndopify.offer.dto.OfferSignatureRole
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.onboarding.server.domain.OnboardingStep
import com.wutsi.ndopify.party.dto.IdentificationStatus
import com.wutsi.ndopify.party.dto.IdentificationType
import com.wutsi.ndopify.party.dto.KycImageType
import com.wutsi.ndopify.party.dto.KycStatus
import com.wutsi.ndopify.party.dto.KycVerificationType
import com.wutsi.ndopify.party.dto.PaymentMethodStatus
import com.wutsi.ndopify.party.dto.PaymentMethodType
import com.wutsi.ndopify.platform.mail.verification.Verdict
import com.wutsi.ndopify.platform.mail.verification.VerificationReason
import com.wutsi.ndopify.refdata.dto.AuthType
import com.wutsi.ndopify.refdata.dto.LocationType
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.refdata.dto.StorageType
import com.wutsi.ndopify.visit.dto.VisitInterest
import com.wutsi.ndopify.visit.dto.VisitNoShowReason
import com.wutsi.ndopify.visit.dto.VisitParty
import com.wutsi.ndopify.visit.dto.VisitStatus
import com.wutsi.ndopify.visit.dto.VisitType
import jakarta.persistence.Converter

// The enums of the entities, stored by name (see EnumConverter). Applied to every attribute of their type, so an
// entity's enum field needs no annotation: add one here for each new enum stored in an entity.

// agent
@Converter(autoApply = true)
class AgentTypeConverter : EnumConverter<AgentType>(AgentType::class.java, AgentType.UNKNOWN)

@Converter(autoApply = true)
class ExperienceLevelConverter : EnumConverter<ExperienceLevel>(ExperienceLevel::class.java, ExperienceLevel.UNKNOWN)

// contract
@Converter(autoApply = true)
class ContractPartyRoleConverter :
    EnumConverter<ContractPartyRole>(ContractPartyRole::class.java, ContractPartyRole.UNKNOWN)

@Converter(autoApply = true)
class ContractStatusConverter : EnumConverter<ContractStatus>(ContractStatus::class.java, ContractStatus.UNKNOWN)

@Converter(autoApply = true)
class ContractTypeConverter : EnumConverter<ContractType>(ContractType::class.java, ContractType.UNKNOWN)

// A Lease agreement's optional enums: null when not entered
@Converter(autoApply = true)
class LeaseChargeBearerConverter : EnumConverter<LeaseChargeBearer>(LeaseChargeBearer::class.java, null)

@Converter(autoApply = true)
class ProofOfIdentityTypeConverter : EnumConverter<ProofOfIdentityType>(ProofOfIdentityType::class.java, null)

// email. A missing or unknown verdict reads HIGH, so an unreadable row never refuses an address
@Converter(autoApply = true)
class VerdictConverter : EnumConverter<Verdict>(Verdict::class.java, Verdict.HIGH)

@Converter(autoApply = true)
class VerificationReasonConverter :
    EnumConverter<VerificationReason>(VerificationReason::class.java, VerificationReason.NONE)

// listing. PropertyType, FurnitureType and ContactPeriodType are optional (null when not set)
@Converter(autoApply = true)
class ContactPeriodTypeConverter : EnumConverter<ContactPeriodType>(ContactPeriodType::class.java, null)

@Converter(autoApply = true)
class FurnitureTypeConverter : EnumConverter<FurnitureType>(FurnitureType::class.java, null)

@Converter(autoApply = true)
class ImageStatusConverter : EnumConverter<ImageStatus>(ImageStatus::class.java, ImageStatus.UNKNOWN)

@Converter(autoApply = true)
class ImageKindConverter : EnumConverter<ImageKind>(ImageKind::class.java, ImageKind.PHOTO)

@Converter(autoApply = true)
class ListingSectionConverter : EnumConverter<ListingSection>(ListingSection::class.java, ListingSection.UNKNOWN)

@Converter(autoApply = true)
class ListingStatusConverter : EnumConverter<ListingStatus>(ListingStatus::class.java, ListingStatus.UNKNOWN)

@Converter(autoApply = true)
class ListingTypeConverter : EnumConverter<ListingType>(ListingType::class.java, ListingType.UNKNOWN)

@Converter(autoApply = true)
class MovingPeriodConverter : EnumConverter<MovingPeriod>(MovingPeriod::class.java, MovingPeriod.UNKNOWN)

@Converter(autoApply = true)
class PropertyCategoryConverter :
    EnumConverter<PropertyCategory>(PropertyCategory::class.java, PropertyCategory.UNKNOWN)

@Converter(autoApply = true)
class PropertyTypeConverter : EnumConverter<PropertyType>(PropertyType::class.java, null)

// mandate
@Converter(autoApply = true)
class AssignmentStatusConverter :
    EnumConverter<AssignmentStatus>(AssignmentStatus::class.java, AssignmentStatus.UNKNOWN)

@Converter(autoApply = true)
class DocumentSourceConverter : EnumConverter<DocumentSource>(DocumentSource::class.java, DocumentSource.UNKNOWN)

@Converter(autoApply = true)
class DocumentStatusConverter :
    EnumConverter<DocumentStatus>(DocumentStatus::class.java, DocumentStatus.UNKNOWN)

@Converter(autoApply = true)
class DocumentTypeConverter : EnumConverter<DocumentType>(DocumentType::class.java, DocumentType.UNKNOWN)

@Converter(autoApply = true)
class FinancingTypeConverter : EnumConverter<FinancingType>(FinancingType::class.java, null)

@Converter(autoApply = true)
class MandateCancellationCodeConverter :
    EnumConverter<MandateCancellationCode>(MandateCancellationCode::class.java, null)

@Converter(autoApply = true)
class MandateStatusConverter : EnumConverter<MandateStatus>(MandateStatus::class.java, MandateStatus.UNKNOWN)

@Converter(autoApply = true)
class MandateTypeConverter : EnumConverter<MandateType>(MandateType::class.java, MandateType.UNKNOWN)

// match
@Converter(autoApply = true)
class MatchStatusConverter : EnumConverter<MatchStatus>(MatchStatus::class.java, MatchStatus.UNKNOWN)

@Converter(autoApply = true)
class MatchRejectionReasonConverter :
    EnumConverter<MatchRejectionReason>(MatchRejectionReason::class.java, null)

// offer
@Converter(autoApply = true)
class OfferStatusConverter : EnumConverter<OfferStatus>(OfferStatus::class.java, OfferStatus.UNKNOWN)

// The close reason and the refusal reason are optional (null when not set)
@Converter(autoApply = true)
class OfferCloseReasonConverter : EnumConverter<OfferCloseReason>(OfferCloseReason::class.java, null)

@Converter(autoApply = true)
class OfferRefusalReasonConverter : EnumConverter<OfferRefusalReason>(OfferRefusalReason::class.java, null)

// The fall-through reason is optional too: null on an offer that never fell through
@Converter(autoApply = true)
class OfferFallThroughReasonConverter :
    EnumConverter<OfferFallThroughReason>(OfferFallThroughReason::class.java, null)

@Converter(autoApply = true)
class OfferSignatureRoleConverter :
    EnumConverter<OfferSignatureRole>(OfferSignatureRole::class.java, OfferSignatureRole.UNKNOWN)

@Converter(autoApply = true)
class OfferSignatureDecisionConverter :
    EnumConverter<OfferSignatureDecision>(OfferSignatureDecision::class.java, OfferSignatureDecision.UNKNOWN)

// onboarding
@Converter(autoApply = true)
class OnboardingStepConverter :
    EnumConverter<OnboardingStep>(OnboardingStep::class.java, OnboardingStep.UNKNOWN)

// The onboarding draft's category is optional: null until chosen (and for migrated rows without a type)
@Converter
class OptionalPropertyCategoryConverter :
    EnumConverter<PropertyCategory>(PropertyCategory::class.java, null)

// party
@Converter(autoApply = true)
class IdentificationStatusConverter :
    EnumConverter<IdentificationStatus>(IdentificationStatus::class.java, IdentificationStatus.UNKNOWN)

@Converter(autoApply = true)
class IdentificationTypeConverter :
    EnumConverter<IdentificationType>(IdentificationType::class.java, IdentificationType.UNKNOWN)

@Converter(autoApply = true)
class KycImageTypeConverter : EnumConverter<KycImageType>(KycImageType::class.java, KycImageType.UNKNOWN)

@Converter(autoApply = true)
class KycStatusConverter : EnumConverter<KycStatus>(KycStatus::class.java, KycStatus.UNKNOWN)

@Converter(autoApply = true)
class KycVerificationTypeConverter :
    EnumConverter<KycVerificationType>(KycVerificationType::class.java, KycVerificationType.UNKNOWN)

@Converter(autoApply = true)
class PaymentMethodStatusConverter :
    EnumConverter<PaymentMethodStatus>(PaymentMethodStatus::class.java, PaymentMethodStatus.UNKNOWN)

@Converter(autoApply = true)
class PaymentMethodTypeConverter :
    EnumConverter<PaymentMethodType>(PaymentMethodType::class.java, PaymentMethodType.UNKNOWN)

// refdata
@Converter(autoApply = true)
class AuthTypeConverter : EnumConverter<AuthType>(AuthType::class.java, AuthType.UNKNOWN)

@Converter(autoApply = true)
class LocationTypeConverter : EnumConverter<LocationType>(LocationType::class.java, LocationType.UNKNOWN)

@Converter(autoApply = true)
class PeriodicityTypeConverter : EnumConverter<PeriodicityType>(PeriodicityType::class.java, PeriodicityType.UNKNOWN)

@Converter(autoApply = true)
class StorageTypeConverter : EnumConverter<StorageType>(StorageType::class.java, StorageType.UNKNOWN)

// visit. VisitParty, VisitNoShowReason and VisitInterest are optional (null when not set)
@Converter(autoApply = true)
class VisitInterestConverter : EnumConverter<VisitInterest>(VisitInterest::class.java, null)

@Converter(autoApply = true)
class VisitNoShowReasonConverter : EnumConverter<VisitNoShowReason>(VisitNoShowReason::class.java, null)

@Converter(autoApply = true)
class VisitPartyConverter : EnumConverter<VisitParty>(VisitParty::class.java, null)

@Converter(autoApply = true)
class VisitStatusConverter : EnumConverter<VisitStatus>(VisitStatus::class.java, VisitStatus.UNKNOWN)

@Converter(autoApply = true)
class VisitTypeConverter : EnumConverter<VisitType>(VisitType::class.java, VisitType.UNKNOWN)
