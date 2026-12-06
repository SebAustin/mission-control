package dev.missioncontrol.app.panel

import androidx.annotation.StringRes
import dev.missioncontrol.app.R
import dev.missioncontrol.app.briefing.FailureReason

/** A System Panel: shown by the app itself, not part of any Briefing (see GLOSSARY.md). */
sealed interface SystemPanel {
    /** Why a Briefing failed, with Retry where trying again can help. */
    data class Error(@StringRes val title: Int, @StringRes val body: Int, val canRetry: Boolean) : SystemPanel

    /** The list of saved Briefings. */
    data object History : SystemPanel

    /** First-launch greeting with example Questions. */
    data object Welcome : SystemPanel
}

object SystemPanels {

    /** The Error Panel for a failed Briefing. Retry is offered only where trying again can help. */
    fun forFailure(reason: FailureReason): SystemPanel.Error = when (reason) {
        FailureReason.RATE_LIMITED -> SystemPanel.Error(R.string.error_rate_limited_title, R.string.error_rate_limited_body, canRetry = false)
        FailureReason.NETWORK -> SystemPanel.Error(R.string.error_network_title, R.string.error_network_body, canRetry = true)
        FailureReason.TIMEOUT -> SystemPanel.Error(R.string.error_timeout_title, R.string.error_timeout_body, canRetry = true)
        FailureReason.UPSTREAM -> SystemPanel.Error(R.string.error_upstream_title, R.string.error_upstream_body, canRetry = true)
        FailureReason.NOTHING_VALID -> SystemPanel.Error(R.string.error_nothing_valid_title, R.string.error_nothing_valid_body, canRetry = true)
        FailureReason.INVALID_REQUEST -> SystemPanel.Error(R.string.error_invalid_request_title, R.string.error_invalid_request_body, canRetry = false)
        FailureReason.NOT_CONFIGURED -> SystemPanel.Error(R.string.error_not_configured_title, R.string.error_not_configured_body, canRetry = false)
    }
}
