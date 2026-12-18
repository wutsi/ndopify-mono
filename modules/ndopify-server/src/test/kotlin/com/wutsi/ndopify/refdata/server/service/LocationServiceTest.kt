package com.wutsi.ndopify.refdata.server.service

import com.wutsi.ndopify.BaseEndpointIntegrationTest
import com.wutsi.ndopify.refdata.dto.LocationType
import com.wutsi.ndopify.refdata.dto.SearchLocationRequest
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.test.context.jdbc.Sql
import kotlin.test.Test
import kotlin.test.assertEquals

@Sql(value = ["/db/test/clean.sql", "/db/test/refdata/LocationServiceTest.sql"])
class LocationServiceTest : BaseEndpointIntegrationTest() {
    @Autowired
    private lateinit var service: LocationService

    @Test
    fun `count applies the same keyword, parent, type and country filters as search`() {
        assertEquals(13L, service.count(SearchLocationRequest()))

        val byCountryAndType = SearchLocationRequest(country = "CM", types = listOf(LocationType.CITY))
        assertEquals(2L, service.count(byCountryAndType))
        assertEquals(2, service.search(byCountryAndType).size)

        val byParentAndType = SearchLocationRequest(parentId = 2370101L, types = listOf(LocationType.NEIGHBORHOOD))
        assertEquals(5L, service.count(byParentAndType))
        assertEquals(5, service.search(byParentAndType).size)

        val byKeyword = SearchLocationRequest(
            keyword = "ek",
            parentId = 2370101L,
            types = listOf(LocationType.NEIGHBORHOOD),
        )
        assertEquals(2L, service.count(byKeyword))
        assertEquals(2, service.search(byKeyword).size)

        val byParent = SearchLocationRequest(parentId = 2370201L)
        assertEquals(2L, service.count(byParent))
        assertEquals(2, service.search(byParent).size)

        val byIds = SearchLocationRequest(ids = listOf(237010101L, 237010103L, 151401L))
        assertEquals(3L, service.count(byIds))
        assertEquals(3, service.search(byIds).size)
    }

    @Test
    fun `count ignores paging limits while search applies them`() {
        val request = SearchLocationRequest(parentId = 2370101L, types = listOf(LocationType.NEIGHBORHOOD), limit = 1)

        assertEquals(5L, service.count(request))
        assertEquals(1, service.search(request).size)
    }

    @Test
    fun `count is zero when nothing matches`() {
        assertEquals(0L, service.count(SearchLocationRequest(keyword = "zzz", parentId = 2370101L)))
        assertEquals(
            0L,
            service.count(
                SearchLocationRequest(
                    country = "CA",
                    types = listOf(LocationType.CITY),
                    parentId = 2370101L,
                ),
            ),
        )
    }
}
