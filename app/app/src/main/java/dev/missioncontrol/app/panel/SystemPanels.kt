package dev.missioncontrol.app.panel

import androidx.annotation.StringRes
import dev.missioncontrol.app.R
import dev.missioncontrol.app.briefing.FailureReason

/** A System Panel: shown by the app itself, not part of any Briefing (see GLOSSARY.md). */
data class SystemPanel(
    @StringRes val title: Int,
    @StringRes val body: Int,
    val canRetry: Boolean,
)

object SystemPanels {

    /**
     * The System Panel a failure opens, or null if it's still shown as the Question Bar's one-line status.
     * Only `rate_limited` gets a Panel for now; ticket 08 adds the Retry-able Error Panel for the rest.
     */
    fun forFailure(reason: FailureReason): SystemPanel? = when (reason) {
        FailureReason.RATE_LIMITED -> SystemPanel(
            title = R.string.error_rate_limited_title,
            body = R.string.error_rate_limited_body,
            canRetry = false,
        )
        else -> null
    }
}
