package com.wutsi.ndopify.onboarding.server.conversation

/**
 * The channel-neutral bot-menu commands for a channel's [ChatCapabilities]: `/ajouter` for adding a property and,
 * only on a channel that supports location pins, `/position` for capturing a draft listing's position.
 */
object OnboardingMenu {
    fun commands(capabilities: ChatCapabilities): List<ChatMenuCommand> = buildList {
        add(ChatMenuCommand("ajouter", OnboardingCopy.AJOUTER_UN_BIEN))
        if (capabilities.supportsLocationPin) {
            add(ChatMenuCommand("position", OnboardingCopy.CAPTURER_POSITION))
        }
    }
}
