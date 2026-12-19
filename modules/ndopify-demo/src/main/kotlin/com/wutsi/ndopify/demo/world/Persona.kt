package com.wutsi.ndopify.demo.world

import com.wutsi.ndopify.agent.dto.Agent
import com.wutsi.ndopify.party.dto.KycCase
import com.wutsi.ndopify.security.dto.User

/** A demo account: one sign-in link (`/demo/sign-in?persona=<key>`), one user, its party and agent, its KYC case. */
data class Persona(
    val key: String,
    val user: User,
    val agent: Agent,
    val kycCase: KycCase?,
)
