package com.wutsi.ndopify.platform.momo

import com.wutsi.ndopify.platform.momo.mtn.MoMoGatewayMtn
import com.wutsi.ndopify.platform.momo.orange.MoMoGatewayOrange
import org.mockito.Mockito.mock
import kotlin.test.Test
import kotlin.test.assertFalse

class MoMoGatewayPrefixesTest {
    // The same gateways as MoMoGatewayProvider.all(): a new gateway joins both.
    private val gateways = listOf<MoMoGateway>(MoMoGatewayMtn(mock()), MoMoGatewayOrange())
    private val countries = listOf("CM")

    @Test
    fun `no prefix starts with another prefix of any gateway`() {
        countries.forEach { country ->
            val prefixes = gateways.flatMap { gateway ->
                val gatewayName = gateway.javaClass.simpleName
                gateway.getPhoneNumberPrefixes(country).map { prefix -> gatewayName to prefix }
            }
            prefixes.forEachIndexed { i, a ->
                prefixes.forEachIndexed { j, b ->
                    if (i != j) {
                        assertFalse(
                            b.second.startsWith(a.second),
                            "${a.first}:${a.second} overlaps ${b.first}:${b.second}",
                        )
                    }
                }
            }
        }
    }
}
