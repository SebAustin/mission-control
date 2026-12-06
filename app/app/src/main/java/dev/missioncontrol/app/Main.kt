package dev.missioncontrol.app

import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.foundation.dsl.DefaultWindowContainer
import com.pico.spatial.ui.foundation.dsl.SpatialAppScope
import dev.missioncontrol.app.question.QuestionBar

fun mainApp(scope: SpatialAppScope) =
    with(scope) {
        DefaultWindowContainer {
            PicoTheme {
                // Asking is wired to the proxy in ticket 03; until then a valid Question is accepted and dropped.
                QuestionBar(onAsk = { })
            }
        }
    }
