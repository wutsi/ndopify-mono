package com.wutsi.ndopify.onboarding.server.dao

import com.wutsi.ndopify.TenantAwareEndpointIntegrationTest
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.onboarding.server.domain.OnboardingDraftEntity
import com.wutsi.ndopify.onboarding.server.domain.OnboardingStep
import com.wutsi.ndopify.platform.tenant.TenantContext
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.test.context.jdbc.Sql
import org.springframework.transaction.support.TransactionTemplate
import java.time.LocalDate
import java.util.Date
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Sql(scripts = ["/db/test/clean.sql", "/db/test/onboarding/OnboardingDraftRepository.sql"])
class OnboardingDraftRepositoryTest : TenantAwareEndpointIntegrationTest() {
    @Autowired
    private lateinit var dao: OnboardingDraftRepository

    @Autowired
    private lateinit var transactionTemplate: TransactionTemplate

    @AfterTest
    fun cleanup() {
        TenantContext.remove()
    }

    @Test
    fun `every answer is saved and read back by agent`() {
        TenantContext.set(TENANT_ID)
        transactionTemplate.execute {
            dao.save(
                OnboardingDraftEntity(
                    agentId = 20,
                    step = OnboardingStep.RECAP,
                    editing = true,
                    propertyType = PropertyType.APARTMENT,
                    cityId = 2370201,
                    neighborhoodId = 111,
                    rooms = "3",
                    bathrooms = 2,
                    area = 85,
                    price = 250000,
                    securityDeposit = 2,
                    advanceRent = 1,
                    leaseTerm = 12,
                    availableFrom = LocalDate.of(2026, 1, 15),
                    ownerFirstName = "Marie",
                    ownerLastName = "Ngo",
                    ownerEmail = "marie.ngo@example.test",
                    ownerWhatsapp = "+237670000123",
                    photoAckMessageId = 77L,
                )
            )
        }

        val row = transactionTemplate.execute { dao.findByAgentId(20) }

        assertEquals(20L, row?.agentId)
        assertEquals(TENANT_ID, row?.tenantId)
        assertEquals(0L, row?.version)
        assertEquals(OnboardingStep.RECAP, row?.step)
        assertEquals(true, row?.editing)
        assertEquals(PropertyType.APARTMENT, row?.propertyType)
        assertNull(row?.propertyCategory)
        assertEquals(2370201L, row?.cityId)
        assertEquals(111L, row?.neighborhoodId)
        assertEquals("3", row?.rooms)
        assertEquals(2, row?.bathrooms)
        assertEquals(85, row?.area)
        assertEquals(250000L, row?.price)
        assertEquals(2, row?.securityDeposit)
        assertEquals(1, row?.advanceRent)
        assertEquals(12, row?.leaseTerm)
        assertEquals(LocalDate.of(2026, 1, 15), row?.availableFrom)
        assertEquals("Marie", row?.ownerFirstName)
        assertEquals("Ngo", row?.ownerLastName)
        assertEquals("marie.ngo@example.test", row?.ownerEmail)
        assertEquals("+237670000123", row?.ownerWhatsapp)
        assertEquals(77L, row?.photoAckMessageId)
    }

    @Test
    fun `AC5 - the acknowledgement reference is null by default and scoped to its tenant`() {
        TenantContext.set(TENANT_ID)
        transactionTemplate.execute {
            dao.save(
                OnboardingDraftEntity(
                    agentId = 20,
                    step = OnboardingStep.PHOTOS,
                    photoAckMessageId = 501L,
                )
            )
            dao.save(
                OnboardingDraftEntity(
                    agentId = 30,
                    step = OnboardingStep.PHOTOS,
                )
            )
        }

        val ack = transactionTemplate.execute { dao.findByAgentId(20) }
        val none = transactionTemplate.execute { dao.findByAgentId(30) }

        assertEquals(501L, ack?.photoAckMessageId)
        assertNull(none?.photoAckMessageId)

        TenantContext.set(2L)
        transactionTemplate.execute {
            dao.save(
                OnboardingDraftEntity(
                    agentId = 90,
                    step = OnboardingStep.PHOTOS,
                    photoAckMessageId = 902L,
                )
            )
        }

        assertNull(transactionTemplate.execute { dao.findByAgentId(20) })
        val other = transactionTemplate.execute { dao.findByAgentId(90) }
        assertEquals(902L, other?.photoAckMessageId)
    }

    @Test
    fun `AC1 - a draft stores its listing type and reads back by agent`() {
        TenantContext.set(TENANT_ID)
        transactionTemplate.execute {
            dao.save(
                OnboardingDraftEntity(
                    agentId = 20,
                    step = OnboardingStep.RECAP,
                    listingType = ListingType.SALE,
                    changingTransaction = true,
                )
            )
            dao.save(
                OnboardingDraftEntity(
                    agentId = 30,
                    step = OnboardingStep.PROPERTY_TYPE,
                )
            )
        }
        TenantContext.set(2L)
        transactionTemplate.execute {
            dao.save(
                OnboardingDraftEntity(
                    agentId = 90,
                    step = OnboardingStep.RECAP,
                    listingType = ListingType.SALE,
                    changingTransaction = true,
                )
            )
        }
        TenantContext.set(TENANT_ID)

        val sale = transactionTemplate.execute { dao.findByAgentId(20) }
        val rental = transactionTemplate.execute { dao.findByAgentId(30) }

        assertEquals(ListingType.SALE, sale?.listingType)
        assertEquals(true, sale?.changingTransaction)
        assertEquals(ListingType.RENTAL, rental?.listingType)
        assertEquals(false, rental?.changingTransaction)
        assertNull(transactionTemplate.execute { dao.findByAgentId(90) })
    }

    @Test
    fun `AC5 - property category, when chosen, is saved and read back`() {
        TenantContext.set(TENANT_ID)
        transactionTemplate.execute {
            dao.save(
                OnboardingDraftEntity(
                    agentId = 20,
                    step = OnboardingStep.PROPERTY_TYPE,
                    listingType = ListingType.RENTAL,
                    propertyCategory = PropertyCategory.COMMERCIAL,
                    propertyType = PropertyType.OFFICE,
                )
            )
        }

        val row = transactionTemplate.execute { dao.findByAgentId(20) }

        assertEquals(PropertyCategory.COMMERCIAL, row?.propertyCategory)
        assertEquals(PropertyType.OFFICE, row?.propertyType)
    }

    @Test
    fun `AC5 - a draft saved without a category keeps the column null`() {
        TenantContext.set(TENANT_ID)
        transactionTemplate.execute {
            dao.save(OnboardingDraftEntity(agentId = 20, step = OnboardingStep.TRANSACTION))
        }

        val row = transactionTemplate.execute { dao.findByAgentId(20) }

        assertNull(row?.propertyCategory)
        assertNull(row?.propertyType)
    }

    @Test
    fun `find by id for update locks and returns the draft`() {
        TenantContext.set(TENANT_ID)
        val id = transactionTemplate.execute {
            dao.save(OnboardingDraftEntity(agentId = 20, step = OnboardingStep.RECAP)).id
        }

        val locked = transactionTemplate.execute { dao.findByIdForUpdate(id!!) }

        assertEquals(20L, locked?.agentId)
        assertEquals(OnboardingStep.RECAP, locked?.step)
    }

    @Test
    fun `one draft per tenant and agent`() {
        TenantContext.set(TENANT_ID)
        transactionTemplate.execute {
            dao.save(OnboardingDraftEntity(agentId = 20))
        }

        assertFailsWith<DataIntegrityViolationException> {
            transactionTemplate.execute {
                dao.save(OnboardingDraftEntity(agentId = 20, step = OnboardingStep.CITY))
            }
        }
    }

    @Test
    fun `another tenant's draft is never read under tenant 1`() {
        TenantContext.set(2L)
        transactionTemplate.execute {
            dao.save(OnboardingDraftEntity(agentId = 90, step = OnboardingStep.FACTS))
        }

        TenantContext.set(TENANT_ID)

        assertNull(transactionTemplate.execute { dao.findByAgentId(90) })
        assertTrue(transactionTemplate.execute { dao.findByModifiedAtBefore(Date()) }.orEmpty().isEmpty())
    }

    @Test
    fun `find by modified at before never returns another tenant's old draft`() {
        val old = Date(1000L * 60 * 60 * 24 * 30) // 1970-01-31
        TenantContext.set(2L)
        transactionTemplate.execute {
            dao.save(OnboardingDraftEntity(agentId = 90, modifiedAt = old))
        }
        TenantContext.set(TENANT_ID)
        transactionTemplate.execute {
            dao.save(OnboardingDraftEntity(agentId = 20, modifiedAt = old))
        }

        val expired = transactionTemplate.execute { dao.findByModifiedAtBefore(Date()) }

        assertEquals(listOf(20L), expired?.map { it.agentId })
    }

    @Test
    fun `find by modified at before returns only older rows`() {
        TenantContext.set(TENANT_ID)
        val old = Date(1000L * 60 * 60 * 24 * 30) // 1970-01-31
        val recent = Date()
        transactionTemplate.execute {
            dao.save(OnboardingDraftEntity(agentId = 20, modifiedAt = old))
            dao.save(OnboardingDraftEntity(agentId = 30, modifiedAt = recent))
        }
        val threshold = Date(old.time + 60_000)

        val expired = transactionTemplate.execute { dao.findByModifiedAtBefore(threshold) }

        assertEquals(listOf(20L), expired?.map { it.agentId })
    }
}
