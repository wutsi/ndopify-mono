package com.wutsi.ndopify.web.ui.logout

import com.wutsi.ndopify.web.core.service.security.AccessTokenService
import jakarta.servlet.http.HttpServletRequest
import org.springframework.stereotype.Controller
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping

/**
 * Signs the customer out: drops the access-token cookie and the HTTP session, then goes home. A POST, from the
 * header's form, so that another site cannot sign the visitor out with a link (the cookie is `SameSite=Lax`, sent on a
 * GET from anywhere). ndopify-server has no revocation endpoint: the token itself stays valid until its `exp`, and a
 * link token is never renewed anyway.
 */
@Controller
@RequestMapping("/logout")
class LogoutController(private val accessTokenService: AccessTokenService) {
    @PostMapping
    fun logout(request: HttpServletRequest): String {
        request.getSession(false)?.invalidate()
        accessTokenService.remove()

        return "redirect:/"
    }
}
