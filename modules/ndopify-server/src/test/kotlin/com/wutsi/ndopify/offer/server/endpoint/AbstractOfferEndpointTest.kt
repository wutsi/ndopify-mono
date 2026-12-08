package com.wutsi.ndopify.offer.server.endpoint

import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import com.wutsi.ndopify.refdata.server.dao.ApplicationRepository
import com.wutsi.ndopify.security.server.dao.MembershipRepository
import com.wutsi.ndopify.security.server.dao.UserApplicationRepository
import com.wutsi.ndopify.security.server.dao.UserRepository
import org.springframework.beans.factory.annotation.Autowired
import kotlin.test.assertEquals

/**
 * The offer endpoint tests' shared assertions: what a party may sign in to once a transition granted it access.
 */
abstract class AbstractOfferEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    @Autowired
    private lateinit var userDao: UserRepository

    @Autowired
    private lateinit var membershipDao: MembershipRepository

    @Autowired
    private lateinit var applicationDao: ApplicationRepository

    @Autowired
    private lateinit var userApplicationDao: UserApplicationRepository

    // The owner may sign in to the e-signature portal: their membership carries that application
    protected fun assertOwnerMaySignIn(email: String, partyId: Long) {
        val user = userDao.findByEmailIgnoreCase(email).orElseThrow()
        val membership = membershipDao.findByUser(user)!!
        assertEquals(partyId, membership.party?.id)
        val application = applicationDao.findByCode(ApplicationCode.E_SIGNATURE).get()
        assertEquals(
            1,
            userApplicationDao.findByMembershipAndApplication(membership, application).stream().count(),
        )
    }
}
