package com.wutsi.ndopify.demo.world

import com.wutsi.ndopify.agent.dto.Agent
import com.wutsi.ndopify.party.dto.KycCase
import com.wutsi.ndopify.party.dto.Party
import com.wutsi.ndopify.security.dto.User

/**
 * A demo account of one application: one sign-in link (`/demo/sign-in?persona=<key>`), one user and its party, and
 * the [application] its token is for (an `ApplicationCode`). An agent of Partner Central has its [agent] and its KYC
 * case; a customer of the e-signature portal has neither, so every agent route refuses it.
 */
data class Persona(
    val key: String,
    val user: User,
    val party: Party,
    val agent: Agent?,
    val kycCase: KycCase?,
    val application: String,
)
