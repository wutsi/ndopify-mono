package com.wutsi.ndopify.onboarding.server.conversation

/**
 * The slash commands of the Telegram bot's onboarding conversation, position capture and photo upload, with the
 * unlisted French aliases kept working after the rename. [menuName] gives the bare command the bot menu publishes.
 */
object OnboardingCommands {
    const val ADD = "/add"
    const val CANCEL = "/cancel"
    const val DONE = "/done"
    const val PHOTOS = "/photos"
    const val POSITION = "/position"
    const val MANDATES = "/mandates"

    /** The retired French command names, still accepted unlisted as aliases of [ADD] and [CANCEL]. */
    const val LEGACY_ADD = "/ajouter"
    const val LEGACY_CANCEL = "/annuler"

    fun menuName(command: String): String = command.removePrefix("/")
}
