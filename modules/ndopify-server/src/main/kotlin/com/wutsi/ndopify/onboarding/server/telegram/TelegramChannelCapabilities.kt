package com.wutsi.ndopify.onboarding.server.telegram

import com.wutsi.ndopify.onboarding.server.conversation.ChatCapabilities

/** Telegram supports location pins, so its menu and position capture offer `/position`. */
val TELEGRAM_CAPABILITIES = ChatCapabilities(supportsLocationPin = true)
