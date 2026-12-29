package com.wutsi.ndopify.error.dto

object ErrorCode {
    private val PREFIX = "urn:wutsi:ndopify:error"

    val AGENT_NOT_FOUND = "$PREFIX:agent:not-found"
    val AGENT_ALREADY_EXISTS = "$PREFIX:agent:already-exists"
    val AGENT_TELEGRAM_ALREADY_CONNECTED = "$PREFIX:agent:telegram-already-connected"
    val AGENT_VERSION_CONFLICT = "$PREFIX:agent:version-conflict"

    val API_KEY_INVALID = "$PREFIX:api-key:invalid"
    val API_KEY_EXPIRED = "$PREFIX:api-key:expired"
    val API_KEY_REVOKED = "$PREFIX:api-key:revoked"
    val API_KEY_TENANT_MISMATCH = "$PREFIX:api-key:tenant-mismatch"
    val API_KEY_USER_INVALID = "$PREFIX:api-key:user-invalid"
    val API_KEY_USER_NOT_ADMIN = "$PREFIX:api-key:user-not-admin"
    val API_KEY_SCOPE_INVALID = "$PREFIX:api-key:scope-invalid"
    val API_KEY_NOT_FOUND = "$PREFIX:api-key:not-found"
    val API_KEY_SESSION_REQUIRED = "$PREFIX:api-key:session-required"
    val API_KEY_READ_ONLY = "$PREFIX:api-key:read-only"
    val API_KEY_READ_EXCLUDED = "$PREFIX:api-key:read-excluded"

    val APPLICATION_NOT_FOUND = "$PREFIX:application:not-found"

    val ASSIGNMENT_NOT_FOUND = "$PREFIX:assignment:not-found"
    val ASSIGNMENT_NOT_PENDING = "$PREFIX:assignment:not-pending"
    val ASSIGNMENT_ACCESS_DENIED = "$PREFIX:assignment:access-denied"

    val AUTH_ACCOUNT_LOCKED = "$PREFIX:auth:account-locked"
    val AUTH_ACCESS_DENIED = "$PREFIX:auth:access-denied"
    val AUTH_CREDENTIALS_EXPIRED = "$PREFIX:auth:credentials-expired"
    val AUTH_CREDENTIALS_ALREADY_USED = "$PREFIX:auth:credentials-already-used"
    val AUTH_FACTOR_NOT_FOUND = "$PREFIX:auth:factor-not-found"
    val AUTH_INVALID_CREDENTIALS = "$PREFIX:auth:invalid-credentials"
    val AUTH_MISSING_PAYLOAD = "$PREFIX:auth:missing-payload"
    val AUTH_MISSING_SECRET = "$PREFIX:auth:missing-secret"

    /** Too many one-time codes were requested for this address: `data.retryAt` says when the next request is allowed. */
    val AUTH_RATE_LIMITED = "$PREFIX:auth:rate-limited"

    val AUTH_TYPE_NOT_SUPPORTED = "$PREFIX:auth:auth-type-not-supported"
    val AUTH_UNAUTHORIZED = "$PREFIX:auth:unauthorized"

    val CONTRACT_ACCESS_DENIED = "$PREFIX:contract:access-denied"
    val CONTRACT_NOT_FOUND = "$PREFIX:contract:not-found"
    val CONTRACT_NOT_DRAFT = "$PREFIX:contract:not-draft"
    val CONTRACT_NOT_PENDING = "$PREFIX:contract:not-pending"
    val CONTRACT_CANCELLED = "$PREFIX:contract:cancelled"
    val CONTRACT_CONTENT_MISMATCH = "$PREFIX:contract:content-mismatch"
    val CONTRACT_ALREADY_SIGNED = "$PREFIX:contract:already-signed"
    val CONTRACT_EXPIRED = "$PREFIX:contract:expired"
    val CONTRACT_NOT_RENEWABLE = "$PREFIX:contract:not-renewable"
    val CONTRACT_PARTY_NOT_FOUND = "$PREFIX:contract:party-not-found"
    val CONTRACT_PARTY_MEMBERSHIP_CONFLICT = "$PREFIX:contract:party-membership-conflict"
    val CONTRACT_PARTY_ALREADY_SIGNED = "$PREFIX:contract:party-already-signed"
    val CONTRACT_PARTY_SIGNATURE_NOT_REQUIRED = "$PREFIX:contract:party-signature-not-required"
    val CONTRACT_SIGNATURE_NOT_FOUND = "$PREFIX:contract:signature-not-found"
    val CONTRACT_VERSION_CONFLICT = "$PREFIX:contract:version-conflict"

    /** No Lease agreement with that id (404). */
    val LEASE_AGREEMENT_NOT_FOUND = "$PREFIX:lease-agreement:not-found"

    /** An active Lease agreement already exists for the accepted Offer (409). */
    val LEASE_AGREEMENT_ALREADY_EXISTS = "$PREFIX:lease-agreement:already-exists"

    /** The Lease agreement is not a draft any more (409). */
    val LEASE_AGREEMENT_NOT_EDITABLE = "$PREFIX:lease-agreement:not-editable"

    /** The listing mandate or its accepted Offer cannot carry a Lease agreement: a sale, or an Offer without a lease term (409). */
    val LEASE_AGREEMENT_NOT_ALLOWED = "$PREFIX:lease-agreement:not-allowed"

    val CUSTOMER_NOT_FOUND = "$PREFIX:customer:not-found"

    val HTTP_MISSING_PARAMETER = "$PREFIX:http:missing-parameter"
    val HTTP_INVALID_PARAMETER = "$PREFIX:http:invalid-parameter"
    val HTTP_INTERNAL = "$PREFIX:http:unexpected-error"
    val HTTP_METHOD_NOT_SUPPORTED = "$PREFIX:http:method-not-supported"
    val HTTP_NOT_FOUND = "$PREFIX:http:not-found"
    val HTTP_ACCESS_DENIED = "$PREFIX:http:access-denied"
    val HTTP_AUTHENTICATION_FAILED = "$PREFIX:http:authentication-failed"
    val HTTP_DOWNSTREAM_ERROR = "$PREFIX:http:downstream-error"
    val HTTP_VERSION_CONFLICT = "$PREFIX:http:version-conflict"

    val IDENTIFICATION_NOT_FOUND = "$PREFIX:identification:not-found"

    val KYC_CASE_NOT_FOUND = "$PREFIX:kyc-case:not-found"
    val KYC_CASE_NOT_PENDING = "$PREFIX:kyc-case:not-pending"
    val KYC_CASE_NOT_SUBMITTED = "$PREFIX:kyc-case:not-submitted"
    val KYC_CASE_MISSING_IDENTIFICATION_IMAGE = "$PREFIX:kyc-case:missing-identification-image"
    val KYC_CASE_VERSION_CONFLICT = "$PREFIX:kyc-case:version-conflict"
    val KYC_IMAGE_INVALID_MIME_TYPE = "$PREFIX:kyc-image:invalid-mime-type"
    val KYC_IMAGE_NOT_FOUND = "$PREFIX:kyc-image:not-found"
    val KYC_IMAGE_NO_CONTENT = "$PREFIX:kyc-image:image-no-content"

    val LISTING_NOT_FOUND = "$PREFIX:listing:not-found"
    val LISTING_ALREADY_EXISTS = "$PREFIX:listing:already-exists"
    val LISTING_VERSION_CONFLICT = "$PREFIX:listing:version-conflict"
    val LISTING_NOT_DRAFT = "$PREFIX:listing:not-draft"
    val LISTING_NOT_VERIFIED = "$PREFIX:listing:not-verified"
    val LISTING_OWNERSHIP_NOT_VERIFIED = "$PREFIX:listing:ownership-not-verified"
    val LISTING_NOT_PUBLISHED = "$PREFIX:listing:not-published"
    val LISTING_INCOMPLETE = "$PREFIX:listing:incomplete"
    val LISTING_IMAGE_NOT_FOUND = "$PREFIX:listing-image:not-found"
    val LISTING_NOT_ENOUGH_IMAGES = "$PREFIX:listing:not-enough-images"
    val LISTING_MISSING_PHOTO = "$PREFIX:listing:missing-photo"
    val LISTING_MISSING_LAT_LONG = "$PREFIX:listing:missing-lat-long"
    val LISTING_MISSING_NEIGHBORHOOD = "$PREFIX:listing:missing-neighborhood"
    val LISTING_OUTSIDE_NEIGHBORHOOD = "$PREFIX:listing:outside-neighborhood"
    val LISTING_INVALID_NEIGHBORHOOD = "$PREFIX:listing:invalid-neighborhood"

    /** The listing has an open offer: another offer waits for it to close. */
    val LISTING_UNDER_OFFER = "$PREFIX:listing:under-offer"

    val LOCATION_NOT_FOUND = "$PREFIX:location:not-found"
    val LOCATION_FEED_NOT_FOUND = "$PREFIX:location:feed-not-found"

    val MANDATE_ACCESS_DENIED = "$PREFIX:mandate:access-denied"
    val MANDATE_NOT_FOUND = "$PREFIX:mandate:not-found"

    /** The action only exists on a LISTING mandate: the ownership verdict (#297), the co-brokerage share (#525). */
    val MANDATE_NOT_LISTING = "$PREFIX:mandate:not-listing"

    /** An override is refused unless the mandate still has an identity and an ownership document (#377). */
    val MANDATE_OWNERSHIP_OVERRIDE_WITHOUT_DOCUMENTS = "$PREFIX:mandate:ownership-override-without-documents"
    val MANDATE_NOT_ASSIGNED = "$PREFIX:mandate:not-assigned"
    val MANDATE_NOT_APPROVED = "$PREFIX:mandate:not-approved"

    /** A deal closes only on both mandates under offer (accepted by the owner); a fall-through or a first close refuses it (#520). */
    val MANDATE_NOT_UNDER_OFFER = "$PREFIX:mandate:not-under-offer"

    /** An offer only starts from a buyer's SEARCH mandate. */
    val MANDATE_NOT_SEARCH = "$PREFIX:mandate:not-search"
    val MANDATE_CANNOT_BE_APPROVED = "$PREFIX:mandate:cannot-be-approved"
    val MANDATE_ALREADY_APPROVED = "$PREFIX:mandate:already-approved"
    val MANDATE_ALREADY_CLOSED = "$PREFIX:mandate:already-closed"

    /** A listing mandate's co-brokerage share is frozen once its listing is published (#440). */
    val MANDATE_CO_BROKERAGE_LOCKED = "$PREFIX:mandate:co-brokerage-locked"

    /** A listing mandate's visit fee is frozen once its listing is published (#835). */
    val MANDATE_VISIT_FEE_LOCKED = "$PREFIX:mandate:visit-fee-locked"
    val MANDATE_RATE_LIMITED = "$PREFIX:mandate:rate-limited"
    val MANDATE_VERSION_CONFLICT = "$PREFIX:mandate:version-conflict"

    /** A confirmation link names no mandate of the current tenant, or the request is malformed. */
    val MANDATE_CONFIRMATION_NOT_FOUND = "$PREFIX:mandate:confirmation-not-found"

    /** The 72-hour confirmation window of the link passed. */
    val MANDATE_CONFIRMATION_EXPIRED = "$PREFIX:mandate:confirmation-expired"

    /** The link was already used: the address is confirmed, and the mandate was dispatched once. */
    val MANDATE_ALREADY_CONFIRMED = "$PREFIX:mandate:already-confirmed"

    val MANDATE_DOCUMENT_LAST_PAGE = "$PREFIX:mandate-document:last-page"

    /** A mandate holds 5 documents at most. */
    val MANDATE_DOCUMENT_LIMIT_REACHED = "$PREFIX:mandate-document:limit-reached"

    /** A document is photos or one PDF, never both nor two PDFs. */
    val MANDATE_DOCUMENT_MIXED_SOURCES = "$PREFIX:mandate-document:mixed-sources"
    val MANDATE_DOCUMENT_NOT_FOUND = "$PREFIX:mandate-document:not-found"
    val MANDATE_DOCUMENT_PAGE_NOT_FOUND = "$PREFIX:mandate-document-page:not-found"

    /** A PDF is refused when it needs a password, cannot be read or has no page, or renders more pages than allowed. */
    val MANDATE_DOCUMENT_PDF_ENCRYPTED = "$PREFIX:mandate-document:pdf-encrypted"
    val MANDATE_DOCUMENT_PDF_TOO_MANY_PAGES = "$PREFIX:mandate-document:pdf-too-many-pages"
    val MANDATE_DOCUMENT_PDF_UNREADABLE = "$PREFIX:mandate-document:pdf-unreadable"
    val MANDATE_DOCUMENT_VERSION_CONFLICT = "$PREFIX:mandate-document:version-conflict"

    val MATCH_NOT_FOUND = "$PREFIX:match:not-found"
    val MATCH_NOT_ACTIVE = "$PREFIX:match:not-active"
    val MATCH_NOT_ACCEPTED = "$PREFIX:match:not-accepted"
    val MATCH_NOT_PROPOSED = "$PREFIX:match:not-proposed"
    val MATCH_RATE_LIMITED = "$PREFIX:match:rate-limited"

    val OFFER_NOT_FOUND = "$PREFIX:offer:not-found"
    val OFFER_ALREADY_EXISTS = "$PREFIX:offer:already-exists"
    val OFFER_VERSION_CONFLICT = "$PREFIX:offer:version-conflict"
    val OFFER_NOT_DRAFT = "$PREFIX:offer:not-draft"
    val OFFER_NOT_AWAITING_BUYER = "$PREFIX:offer:not-awaiting-buyer"
    val OFFER_NOT_WITHDRAWABLE = "$PREFIX:offer:not-withdrawable"
    val OFFER_EXPIRED = "$PREFIX:offer:expired"
    val OFFER_CONTENT_MISMATCH = "$PREFIX:offer:content-mismatch"

    /** Only an offer the owner accepted (and not yet closed) can be closed (#520). */
    val OFFER_NOT_OWNER_APPROVED = "$PREFIX:offer:not-owner-approved"

    /** The offer was not signed by the buyer yet. */
    val OFFER_NOT_BUYER_SIGNED = "$PREFIX:offer:not-buyer-signed"

    /** The offer isn't waiting with the listing's agent. */
    val OFFER_NOT_WITH_AGENT = "$PREFIX:offer:not-with-agent"

    /** The offer isn't waiting with the owner. */
    val OFFER_NOT_WITH_OWNER = "$PREFIX:offer:not-with-owner"

    /** Only an offer with the listing's agent or the owner can be refused on the owner's behalf. */
    val OFFER_NOT_RELAYABLE = "$PREFIX:offer:not-relayable"

    /** The offer awaits no customer's answer: its e-mail cannot be sent again (#920). */
    val OFFER_NOT_AWAITING_ANSWER = "$PREFIX:offer:not-awaiting-answer"

    /** An offer's e-mail was last attempted inside the resend's minimum interval (#920). */
    val OFFER_RATE_LIMITED = "$PREFIX:offer:rate-limited"

    /** The caller is not the offer's buyer (an e-signature token of the search mandate customer's party). */
    val OFFER_ACCESS_DENIED = "$PREFIX:offer:access-denied"
    val OFFER_SIGNATURE_NOT_FOUND = "$PREFIX:offer:signature-not-found"

    val PARTY_NOT_FOUND = "$PREFIX:party:not-found"
    val PARTY_EMAIL_ALREADY_EXISTS = "$PREFIX:party:email-already-exists"

    val PAYMENT_METHOD_NOT_FOUND = "$PREFIX:payment-method:not-found"
    val PAYMENT_METHOD_ALREADY_EXISTS = "$PREFIX:payment-method:already-exists"
    val PAYMENT_METHOD_EOL = "$PREFIX:payment-method:eol"
    val PAYMENT_METHOD_NUMBER_NOT_VALID = "$PREFIX:payment-method:number-not-valid"

    val TENANT_NOT_FOUND: String = "$PREFIX:tenant:not-found"
    val TENANT_MISSING_HEADER: String = "$PREFIX:tenant:missing-header"
    val TENANT_NOT_ACTIVE: String = "$PREFIX:tenant:not-active"
    val TENANT_ID_NOT_VALID: String = "$PREFIX:tenant:id-not-valid"

    val USER_NOT_FOUND: String = "$PREFIX:user:not-found"
    val USER_EMAIL_ALREADY_EXISTS: String = "$PREFIX:user:email-already-exists"

    val VISIT_NOT_FOUND = "$PREFIX:visit:not-found"
    val VISIT_ACCESS_DENIED = "$PREFIX:visit:access-denied"
    val VISIT_ALREADY_EXISTS = "$PREFIX:visit:already-exists"
    val VISIT_INVALID_SLOT = "$PREFIX:visit:invalid-slot"
    val VISIT_NOT_REQUESTED = "$PREFIX:visit:not-requested"
    val VISIT_NOT_CONFIRMED = "$PREFIX:visit:not-confirmed"
    val VISIT_NOT_CHECKED_IN = "$PREFIX:visit:not-checked-in"
    val VISIT_NOT_COMPLETED = "$PREFIX:visit:not-completed"
    val VISIT_OUTSIDE_WINDOW = "$PREFIX:visit:outside-window"
    val VISIT_CODE_INVALID = "$PREFIX:visit:code-invalid"
    val VISIT_CODE_LOCKED = "$PREFIX:visit:code-locked"
    val VISIT_FEEDBACK_ALREADY_SENT = "$PREFIX:visit:feedback-already-sent"
    val VISIT_CANNOT_BE_CANCELLED = "$PREFIX:visit:cannot-be-cancelled"
    val VISIT_VERSION_CONFLICT = "$PREFIX:visit:version-conflict"
    val VISIT_WHATSAPP_MISSING = "$PREFIX:visit:whatsapp-missing"

    val INTERNAL_ERROR: String = "$PREFIX:internal-error"
}
