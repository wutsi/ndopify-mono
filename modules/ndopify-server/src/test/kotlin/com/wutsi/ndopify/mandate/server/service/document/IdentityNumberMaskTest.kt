package com.wutsi.ndopify.mandate.server.service.document

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class IdentityNumberMaskTest {
    @Test
    fun `mask - the marker and the last four characters after the whitespace`() {
        assertEquals("•••• 6789", IdentityNumberMask.mask("AA 0000 6789"))
        assertEquals("•••• 5678", IdentityNumberMask.mask("SYNTH12345678"))
        assertEquals("•••• 1234", IdentityNumberMask.mask(" 12 34 "))
    }

    @Test
    fun `mask - fewer than four characters has no mask`() {
        assertNull(IdentityNumberMask.mask("AA1"))
        assertNull(IdentityNumberMask.mask(" 12 "))
        assertNull(IdentityNumberMask.mask(""))
        assertNull(IdentityNumberMask.mask(null))
    }
}
