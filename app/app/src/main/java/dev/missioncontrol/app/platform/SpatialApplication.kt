package dev.missioncontrol.app.platform

import android.app.Application
import com.pico.spatial.ui.foundation.dsl.launch
import dev.missioncontrol.app.mainApp

class SpatialApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        launch(::mainApp)
    }
}
