package com.wutsi.ndopify.platform.telegram.model

import tools.jackson.databind.json.JsonMapper
import kotlin.test.Test
import kotlin.test.assertEquals

class TelegramModelsTest {
    private val mapper = JsonMapper.builder().build()

    @Test
    fun `AC11 - a Telegram location update parses latitude and longitude`() {
        val update = mapper.readValue(
            """{"update_id":1,"message":{"message_id":2,"chat":{"id":123,"type":"private"},
               "location":{"latitude":3.8925,"longitude":11.5114}}}""",
            TelegramUpdate::class.java,
        )

        val location = update.message?.location
        assertEquals(3.8925, location?.latitude)
        assertEquals(11.5114, location?.longitude)
        assertEquals(null, update.message?.photo)
        assertEquals(null, update.message?.text)
    }

    @Test
    fun `an update without a location keeps location null`() {
        val update = mapper.readValue(
            """{"update_id":1,"message":{"message_id":2,"chat":{"id":123,"type":"private"},"text":"hello"}}""",
            TelegramUpdate::class.java,
        )

        assertEquals(null, update.message?.location)
        assertEquals("hello", update.message?.text)
    }
}
