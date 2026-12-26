package com.wutsi.ndopify.sandbox.world

import com.wutsi.ndopify.agent.dto.Agent
import com.wutsi.ndopify.agent.dto.AgentType
import com.wutsi.ndopify.agent.dto.ExperienceLevel
import com.wutsi.ndopify.party.dto.IdentificationType
import com.wutsi.ndopify.party.dto.KycCase
import com.wutsi.ndopify.party.dto.KycStatus
import com.wutsi.ndopify.party.dto.Party
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import com.wutsi.ndopify.refdata.dto.KycErrorCode
import com.wutsi.ndopify.security.dto.User
import org.springframework.stereotype.Component

/**
 * The sandbox's accounts. Each persona is a whole account in a known state; its user, party and agent share one readable
 * id. The data is synthetic and visibly fictitious: "(démo)" names, `@demo.invalid` e-mails, `+23769900000x` phones.
 * - [NEW_AGENT]: a verified agent who owns nothing, so Partner Central shows its empty states;
 * - [REJECTED_AGENT]: an agent whose identity check was rejected, so it shows the rejected banner and its reason;
 * - [BUSY_AGENT]: a verified agent of several months, whose assignment, mandates and contracts are in [SandboxMandates].
 * - [CONTRACT_PARTY]: the busy agent's tenant customer, Marc Locataire (démo) ([SandboxMandates.TENANT_CUSTOMER]), signed
 *   in to the e-signature portal: a mandate contract to sign, two signed ones, one cancelled with its mandate after its
 *   signature, and an offer to answer. He has no agent and no KYC case. His [Party] is built once, here, and is the
 *   customer's own ([SandboxMandates.customers]): the server's buyer and contract checks compare the token's party with the
 *   customer's, so the two can never differ.
 *
 * The agents' tokens are Partner Central's, the contract party's the e-signature portal's ([Persona.application]).
 */
@Component
class Personas(world: SandboxWorld) {
    companion object {
        const val NEW_AGENT = "new-agent"
        const val REJECTED_AGENT = "rejected-agent"
        const val NEW_AGENT_ID = 1001L
        const val REJECTED_AGENT_ID = 1002L
        const val REJECTED_CASE_ID = "kyc-1002"
        const val BUSY_AGENT = "busy-agent"
        const val BUSY_AGENT_ID = 1003L
        const val BUSY_AGENT_JOINED_DAYS_AGO = 180L
        const val CONTRACT_PARTY = "contract-party"
        const val CONTRACT_PARTY_ID = 2003L
        const val CONTRACT_PARTY_CREATED_DAYS_AGO = 10L
    }

    /** Marc Locataire (démo)'s party: the [CONTRACT_PARTY] persona's and customer `2003`'s, the one instance. */
    val contractParty: Party = world.daysAgo(CONTRACT_PARTY_CREATED_DAYS_AGO).let { created ->
        Party(
            id = CONTRACT_PARTY_ID,
            firstName = "Marc",
            lastName = "Locataire (démo)",
            email = "marc.locataire@demo.invalid",
            kycStatus = KycStatus.UNKNOWN,
            createdAt = created,
            modifiedAt = created,
        )
    }

    private val personas: List<Persona> = listOf(
        persona(
            key = NEW_AGENT,
            id = NEW_AGENT_ID,
            firstName = "Nadine",
            lastName = "Nouvelle (démo)",
            email = "nadine.nouvelle@demo.invalid",
            whatsapp = "+237699000001",
            kycStatus = KycStatus.VERIFIED,
            world = world,
        ) { party ->
            KycCase(
                id = "kyc-$NEW_AGENT_ID",
                partyId = party.id,
                identificationType = IdentificationType.NATIONAL_ID,
                status = KycStatus.VERIFIED,
                createdAt = world.daysAgo(2),
                updatedAt = world.daysAgo(2),
            )
        },
        persona(
            key = REJECTED_AGENT,
            id = REJECTED_AGENT_ID,
            firstName = "Rémi",
            lastName = "Refusé (démo)",
            email = "remi.refuse@demo.invalid",
            whatsapp = "+237699000002",
            kycStatus = KycStatus.REJECTED,
            world = world,
        ) { party ->
            KycCase(
                id = REJECTED_CASE_ID,
                partyId = party.id,
                identificationType = IdentificationType.NATIONAL_ID,
                status = KycStatus.REJECTED,
                errorCode = KycErrorCode.IDENTIFICATION_REJECTED,
                retries = 0,
                createdAt = world.daysAgo(3),
                updatedAt = world.daysAgo(1),
            )
        },
        persona(
            key = BUSY_AGENT,
            id = BUSY_AGENT_ID,
            firstName = "Brigitte",
            lastName = "Occupée (démo)",
            email = "brigitte.occupee@demo.invalid",
            whatsapp = "+237699000003",
            kycStatus = KycStatus.VERIFIED,
            world = world,
            joinedDaysAgo = BUSY_AGENT_JOINED_DAYS_AGO,
            experienceLevel = ExperienceLevel.INTERMEDIATE,
            neighborhoodIds = listOf(SandboxLocations.AKWA, SandboxLocations.BONAPRISO, SandboxLocations.BONANJO),
        ) { party ->
            KycCase(
                id = "kyc-$BUSY_AGENT_ID",
                partyId = party.id,
                identificationType = IdentificationType.NATIONAL_ID,
                status = KycStatus.VERIFIED,
                createdAt = world.daysAgo(BUSY_AGENT_JOINED_DAYS_AGO),
                updatedAt = world.daysAgo(BUSY_AGENT_JOINED_DAYS_AGO - 1),
            )
        },
        Persona(
            key = CONTRACT_PARTY,
            user = User(
                id = CONTRACT_PARTY_ID,
                email = contractParty.email,
                party = contractParty,
                createdAt = contractParty.createdAt,
            ),
            party = contractParty,
            agent = null,
            kycCase = null,
            application = ApplicationCode.E_SIGNATURE,
        ),
    )

    fun all(): List<Persona> = personas

    fun byKey(key: String): Persona? = personas.firstOrNull { it.key == key }

    fun byUserId(id: Long): Persona? = personas.firstOrNull { it.user.id == id }

    private fun persona(
        key: String,
        id: Long,
        firstName: String,
        lastName: String,
        email: String,
        whatsapp: String,
        kycStatus: KycStatus,
        world: SandboxWorld,
        joinedDaysAgo: Long = 2,
        experienceLevel: ExperienceLevel = ExperienceLevel.NOVICE,
        neighborhoodIds: List<Long> = listOf(SandboxLocations.AKWA),
        kycCase: (Party) -> KycCase,
    ): Persona {
        val joined = world.daysAgo(joinedDaysAgo)
        val party = Party(
            id = id,
            firstName = firstName,
            lastName = lastName,
            email = email,
            kycStatus = kycStatus,
            createdAt = joined,
            modifiedAt = joined,
        )
        return Persona(
            key = key,
            user = User(id = id, email = email, party = party, createdAt = joined),
            party = party,
            agent = Agent(
                id = id,
                party = party,
                agentType = AgentType.INDEPENDANT,
                cityId = SandboxLocations.DOUALA,
                neighborhoodIds = neighborhoodIds,
                experienceLevel = experienceLevel,
                whatsappNumber = whatsapp,
                telegramConnected = false,
                createdAt = joined,
                modifiedAt = joined,
                joinedAt = joined,
            ),
            kycCase = kycCase(party),
            application = ApplicationCode.PARTNER_CENTRAL,
        )
    }
}
