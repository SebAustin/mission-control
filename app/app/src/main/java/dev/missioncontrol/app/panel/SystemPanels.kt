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

    /** The Error Panel for a failed Briefing. Retry is offered only where trying again can help. */
    fun forFailure(reason: FailureReason): SystemPanel = when (reason) {
        FailureReason.RATE_LIMITED -> SystemPanel(R.string.error_rate_limited_title, R.string.error_rate_limited_body, canRetry = false)
        FailureReason.NETWORK -> SystemPanel(R.string.error_network_title, R.string.error_network_body, canRetry = true)
        FailureReason.TIMEOUT -> SystemPanel(R.string.error_timeout_title, R.string.error_timeout_body, canRetry = true)
        FailureReason.UPSTREAM -> SystemPanel(R.string.error_upstream_title, R.string.error_upstream_body, canRetry = true)
        FailureReason.NOTHING_VALID -> SystemPanel(R.string.error_nothing_valid_title, R.string.error_nothing_valid_body, canRetry = true)
        FailureReason.INVALID_REQUEST -> SystemPanel(R.string.error_invalid_request_title, R.string.error_invalid_request_body, canRetry = false)
        FailureReason.NOT_CONFIGURED -> SystemPanel(R.string.error_not_configured_title, R.string.error_not_configured_body, canRetry = false)
    }
}
