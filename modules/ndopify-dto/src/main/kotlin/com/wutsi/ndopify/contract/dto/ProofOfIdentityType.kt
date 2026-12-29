package com.wutsi.ndopify.contract.dto

/** The kind of identity document a Lease agreement's Owner or Renter presented. */
enum class ProofOfIdentityType {
    UNKNOWN,

    /** National identity card (*Carte nationale d'identité*). */
    NATIONAL_ID,

    /** Passport (*Passeport*). */
    PASSPORT,
}
