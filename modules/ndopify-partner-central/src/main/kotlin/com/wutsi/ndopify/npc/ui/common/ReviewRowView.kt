package com.wutsi.ndopify.npc.ui.common

/** One row of the info list (`DESIGN.md`, *Info lists*): a French label and its value, already formatted. */
data class ReviewRowView(val label: String, val value: String, val multiline: Boolean = false)
