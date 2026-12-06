package dev.missioncontrol.app

import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.foundation.dsl.DefaultWindowContainer
import com.pico.spatial.ui.foundation.dsl.Form
import com.pico.spatial.ui.foundation.dsl.SpatialAppScope
import com.pico.spatial.ui.foundation.dsl.WindowContainer
import com.pico.spatial.ui.foundation.dsl.WindowContainerSize
import dev.missioncontrol.app.panel.PanelWindow
import dev.missioncontrol.app.question.MissionControlBar
import dev.missioncontrol.app.spatial.PanelWindows

fun mainApp(scope: SpatialAppScope) =
    with(scope) {
        DefaultWindowContainer {
            PicoTheme { MissionControlBar() }
        }
        WindowContainer(
            id = PanelWindows.PANEL_ID,
            form = Form.Planar,
            defaultSize = WindowContainerSize(width = 900.dp, height = 520.dp),
            placement = PanelWindows::placementFor,
        ) {
            PicoTheme { PanelWindow(bundle?.getString(PanelWindows.ARG_PANEL_ID)) }
        }
    }
