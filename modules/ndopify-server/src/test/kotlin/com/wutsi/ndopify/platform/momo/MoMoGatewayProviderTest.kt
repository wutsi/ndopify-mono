package com.wutsi.ndopify.platform.momo

import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.platform.momo.mtn.MoMoGatewayMtn
import com.wutsi.ndopify.platform.momo.orange.MoMoGatewayOrange
import com.wutsi.ndopify.refdata.dto.MoMoGatewayType
import org.mockito.Mockito
import org.mockito.Mockito.mock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MoMoGatewayProviderTest {
    val mtnGateway = mock<MoMoGatewayMtn>()
    val orangeGateway = mock<MoMoGatewayOrange>()
    val provider = MoMoGatewayProvider(mtnGateway, orangeGateway)
    val realProvider = MoMoGatewayProvider(MoMoGatewayMtn(mock()), MoMoGatewayOrange())

    @Test
    fun mtn() {
        assertEquals(mtnGateway, provider.get(MoMoGatewayType.MTN))
    }

    @Test
    fun orange() {
        assertEquals(orangeGateway, provider.get(MoMoGatewayType.ORANGE))
    }

    @Test
    fun unknown() {
        assertEquals(null, provider.get(MoMoGatewayType.UNKNOWN))
    }

    @Test
    fun `get by number MTN`() {
        val phoneNumber = "+237650000000"
        val countryCode = "CM"
        val prefix = "23765"

        // Mock the MTN gateway to return the prefix for the country code
        Mockito.`when`(mtnGateway.getPhoneNumberPrefixes(countryCode)).thenReturn(listOf(prefix))

        val gateway = provider.getByPhoneNumber(phoneNumber)
        assertEquals(mtnGateway, gateway)
    }

    @Test
    fun `get by number from prefix`() {
        val phoneNumber = "+237671234567"
        val prefix = "23767"

        // Mock the MTN gateway to return the prefix for the country code
        doReturn(listOf(prefix)).whenever(mtnGateway).getPhoneNumberPrefixes("CM")

        val gateway = provider.getByPhoneNumber(phoneNumber)
        assertEquals(mtnGateway, gateway)
    }

    @Test
    fun `get by number from prefix - not found`() {
        val phoneNumber = "+237671234567"
        val prefix = "0000"

        // Mock the MTN gateway to return the prefix for the country code
        doReturn(listOf(prefix)).whenever(mtnGateway).getPhoneNumberPrefixes("CM")

        val gateway = provider.getByPhoneNumber(phoneNumber)
        assertEquals(null, gateway)
    }

    @Test
    fun `get by number from prefix - country not supported`() {
        val phoneNumber = "+221771234567"

        val gateway = provider.getByPhoneNumber(phoneNumber)
        assertEquals(null, gateway)
    }

    @Test
    fun `MTN numbers resolve to the MTN gateway`() {
        listOf(
            "+237671234567", "+237680000000", "+237685123456", "+237686123456", "+237689999999",
            "+237650000000", "+237654999999",
        ).forEach { number -> assertTrue(realProvider.getByPhoneNumber(number) is MoMoGatewayMtn, number) }
    }

    @Test
    fun `Orange numbers resolve to the Orange gateway`() {
        listOf("+237690000000", "+237699123456", "+237699999999", "+237655000000", "+237655123456", "+237659999999")
            .forEach { number -> assertTrue(realProvider.getByPhoneNumber(number) is MoMoGatewayOrange, number) }
    }

    @Test
    fun `numbers of no operator resolve to no gateway`() {
        listOf("+237660000044", "+237620000000")
            .forEach { number -> assertNull(realProvider.getByPhoneNumber(number), number) }
    }

    @Test
    fun `number without a leading plus resolves to no gateway`() {
        assertNull(realProvider.getByPhoneNumber("237671234567"))
        assertNull(realProvider.getByPhoneNumber("237699123456"))
    }
}
