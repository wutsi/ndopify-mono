package com.wutsi.ndopify.onboarding.server.conversation

/**
 * The channel-neutral bot-menu commands for a channel's [ChatCapabilities]: `/add` for adding a property, `/cancel`
 * (*Annuler l'ajout d'un bien*) right after it on every channel, `/photos` for adding photos to a draft listing on
 * every channel, `/position` for capturing a draft listing's position only on a channel that supports location pins,
 * and `/mandates` (*Mes mandats*) for listing the agent's open mandates on every channel. `/done` is typed only and
 * has no menu entry.
 */
object OnboardingMenu {
    fun commands(capabilities: ChatCapabilities): List<ChatMenuCommand> = buildList {
        add(ChatMenuCommand(OnboardingCommands.menuName(OnboardingCommands.ADD), OnboardingCopy.AJOUTER_UN_BIEN))
        add(
            ChatMenuCommand(
                OnboardingCommands.menuName(OnboardingCommands.CANCEL),
                OnboardingCopy.ANNULER_AJOUT_UN_BIEN,
            ),
        )
        add(ChatMenuCommand(OnboardingCommands.menuName(OnboardingCommands.PHOTOS), OnboardingCopy.AJOUTER_DES_PHOTOS))
        if (capabilities.supportsLocationPin) {
            add(
                ChatMenuCommand(
                    OnboardingCommands.menuName(OnboardingCommands.POSITION),
                    OnboardingCopy.CAPTURER_POSITION,
                ),
            )
        }
        add(ChatMenuCommand(OnboardingCommands.menuName(OnboardingCommands.MANDATES), OnboardingCopy.MES_MANDATS))
    }
}
