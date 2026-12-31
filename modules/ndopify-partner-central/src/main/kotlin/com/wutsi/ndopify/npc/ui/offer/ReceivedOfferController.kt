package com.wutsi.ndopify.npc.ui.offer

import com.wutsi.ndopify.npc.ui.common.OriginRules
import org.springframework.stereotype.Controller
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestParam

/**
 * The retired received-Offer page's URL (#959): `/mandates/{id}/offers-received/{offerId}` renders no page — it
 * redirects to the one Offer page `/offers/{offerId}`, keeping a valid same-origin `back` and dropping any other, so
 * a link in an e-mail or Telegram message already sent still lands on the Offer. An unknown id redirects home.
 */
@Controller
class ReceivedOfferController {
    @GetMapping("/mandates/{id}/offers-received/{offerId}")
    fun show(
        @PathVariable id: String,
        @PathVariable offerId: String,
        @RequestParam(required = false) back: String?,
    ): String {
        val offer = offerId.toLongOrNull() ?: return "redirect:/"
        return "redirect:/offers/$offer" + OriginRules.suffix(OriginRules.of(back)?.url, '?')
    }
}
