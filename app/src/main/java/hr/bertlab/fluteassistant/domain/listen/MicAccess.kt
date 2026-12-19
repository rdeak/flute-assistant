// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.listen

/**
 * What the phone says of the microphone, for every tab that listens (the tuner, the flute's Listen to me, the notes tab's
 * Hold and scales game): one phone, one word, and one rule for it (since 2026-12-03; each view model had its own copy until
 * then, and the notes tab's was `GameMic`). [granted]: what the phone says now. [blocked]: it will not ask again, so the
 * microphone card shows Settings, the one button that leaves the app.
 */
data class MicAccess(val granted: Boolean = false, val blocked: Boolean = false) {

    /**
     * What a screen finds when it looks (as its tab opens, on coming back from the phone's settings): a yes ends the block,
     * and a no keeps what was known of it.
     */
    fun seen(granted: Boolean): MicAccess = MicAccess(granted, blocked = blocked && !granted)

    companion object {
        /**
         * The phone's answer to its own question (the first opening, or the card's "Yes"): after a no, [canAskAgain] false
         * leaves the phone's settings as the only way, and a no it will ask about again takes that offer back.
         */
        fun answered(granted: Boolean, canAskAgain: Boolean): MicAccess = MicAccess(granted, blocked = !granted && !canAskAgain)
    }
}
