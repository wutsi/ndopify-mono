package com.wutsi.ndopify.esignature.ui.layout

import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorResponse
import org.slf4j.Logger
import org.springframework.web.client.HttpClientErrorException

/** How the pages read and log an error of ndopify-server. */
object ServerErrors {
    /** The error ndopify-server answered with, null when its body isn't an [ErrorResponse] (a proxy's page...). */
    fun of(ex: HttpClientErrorException): Error? =
        try {
            ex.getResponseBodyAs(ErrorResponse::class.java)?.error
        } catch (ignored: Exception) {
            null
        }

    /** Status and error code only: the body's message can name the e-mail ("User not found: <email>"). */
    fun warn(logger: Logger, ex: HttpClientErrorException) {
        logger.warn("Server error: ${ex.statusCode} ${of(ex)?.code}")
    }
}
