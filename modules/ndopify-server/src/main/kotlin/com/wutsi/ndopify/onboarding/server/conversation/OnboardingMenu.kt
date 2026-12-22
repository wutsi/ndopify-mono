package com.wutsi.ndopify.onboarding.server.conversation

/**
 * The channel-neutral bot-menu commands for a channel's [ChatCapabilities]: `/ajouter` for adding a property,
 * `/photos` for adding photos to a draft listing on every channel, `/position` for capturing a draft listing's
 * position only on a channel that supports location pins, and `/mandates` (*Mes mandats*) for listing the agent's
 * open mandates on every channel.
 */
object OnboardingMenu {
    fun commands(capabilities: ChatCapabilities): List<ChatMenuCommand> = buildList {
        add(ChatMenuCommand("ajouter", OnboardingCopy.AJOUTER_UN_BIEN))
        add(ChatMenuCommand("photos", OnboardingCopy.AJOUTER_DES_PHOTOS))
        if (capabilities.supportsLocationPin) {
            add(ChatMenuCommand("position", OnboardingCopy.CAPTURER_POSITION))
        }
        add(ChatMenuCommand("mandates", OnboardingCopy.MES_MANDATS))
    }
}
