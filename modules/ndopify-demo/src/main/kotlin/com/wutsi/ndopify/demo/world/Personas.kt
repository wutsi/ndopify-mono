package com.wutsi.ndopify.demo.world

import com.wutsi.ndopify.agent.dto.Agent
import com.wutsi.ndopify.agent.dto.AgentType
import com.wutsi.ndopify.agent.dto.ExperienceLevel
import com.wutsi.ndopify.party.dto.IdentificationType
import com.wutsi.ndopify.party.dto.KycCase
import com.wutsi.ndopify.party.dto.KycStatus
import com.wutsi.ndopify.party.dto.Party
import com.wutsi.ndopify.refdata.dto.KycErrorCode
import com.wutsi.ndopify.security.dto.User
import org.springframework.stereotype.Component

/**
 * The demo's accounts. Each persona is a whole account in a known state; its user, party and agent share one readable
 * id. The data is synthetic and visibly fictitious: "(démo)" names, `@demo.invalid` e-mails, `+23769900000x` phones.
 * - [NEW_AGENT]: a verified agent who owns nothing, so Partner Central shows its empty states;
 * - [REJECTED_AGENT]: an agent whose identity check was rejected, so it shows the rejected banner and its reason;
 * - [BUSY_AGENT]: a verified agent of several months, whose offer, mandates and contracts are in [DemoMandates].
 */
@Component
class Personas(world: DemoWorld) {
    companion object {
        const val NEW_AGENT = "new-agent"
        const val REJECTED_AGENT = "rejected-agent"
        const val NEW_AGENT_ID = 1001L
        const val REJECTED_AGENT_ID = 1002L
        const val REJECTED_CASE_ID = "kyc-1002"
        const val BUSY_AGENT = "busy-agent"
        const val BUSY_AGENT_ID = 1003L
        const val BUSY_AGENT_JOINED_DAYS_AGO = 180L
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
            neighborhoodIds = listOf(DemoLocations.AKWA, DemoLocations.BONAPRISO, DemoLocations.BONANJO),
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
        world: DemoWorld,
        joinedDaysAgo: Long = 2,
        experienceLevel: ExperienceLevel = ExperienceLevel.NOVICE,
        neighborhoodIds: List<Long> = listOf(DemoLocations.AKWA),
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
            agent = Agent(
                id = id,
                party = party,
                agentType = AgentType.INDEPENDANT,
                cityId = DemoLocations.DOUALA,
                neighborhoodIds = neighborhoodIds,
                experienceLevel = experienceLevel,
                whatsappNumber = whatsapp,
                telegramConnected = false,
                createdAt = joined,
                modifiedAt = joined,
                joinedAt = joined,
            ),
            kycCase = kycCase(party),
        )
    }
}
