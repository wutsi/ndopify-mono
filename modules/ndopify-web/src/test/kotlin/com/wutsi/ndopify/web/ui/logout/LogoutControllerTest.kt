package com.wutsi.ndopify.web.ui.logout

import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.verify
import com.wutsi.ndopify.web.core.service.security.AccessTokenService
import org.springframework.http.HttpHeaders
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.servlet.view.InternalResourceViewResolver
import kotlin.test.Test
import kotlin.test.assertEquals

class LogoutControllerTest {
    private val accessTokenService = mock<AccessTokenService>()

    @Test
    fun `signs out and goes home`() {
        val result = MockMvcBuilders.standaloneSetup(LogoutController(accessTokenService))
            .setViewResolvers(InternalResourceViewResolver("/templates/", ".html"))
            .build()
            .perform(post("/logout"))
            .andReturn()

        assertEquals(302, result.response.status)
        assertEquals("/", result.response.getHeader(HttpHeaders.LOCATION))
        verify(accessTokenService).remove()
    }
}
