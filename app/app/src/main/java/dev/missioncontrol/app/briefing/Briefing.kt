package dev.missioncontrol.app.briefing

/** Domain model of a validated Briefing. See /contract/README.md and GLOSSARY.md. */
data class Briefing(
    val id: String,
    val question: String,
    val createdAt: String,
    val isSample: Boolean,
    val panels: List<Panel>,
)

data class Panel(
    val id: String,
    val title: String,
    val slot: Slot,
    val parentId: String?,
    val depth: Int,
    val closed: Boolean,
    val content: PanelContent,
)

sealed interface PanelContent {
    data class Summary(val text: String) : PanelContent
}

enum class Slot(val wireName: String) {
    CENTER("center"),
    LEFT("left"),
    RIGHT("right"),
    FAR_LEFT("farLeft"),
    FAR_RIGHT("farRight"),
    BELOW("below"),
    ;

    companion object {
        fun fromWire(name: String): Slot? = entries.firstOrNull { it.wireName == name }
    }
}
