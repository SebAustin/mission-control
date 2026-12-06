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
    data class Sources(val items: List<SourceItem>) : PanelContent
    data class Chart(val kind: ChartKind, val xLabel: String, val yLabel: String, val points: List<ChartPoint>) : PanelContent
    data class Timeline(val entries: List<TimelineEntry>) : PanelContent
}

/** One event on a Timeline. [date] is the contract text; [when] is it parsed, for ordering and display. */
data class TimelineEntry(val date: String, val `when`: TimelineDate, val label: String)

enum class ChartKind(val wireName: String) {
    BAR("bar"),
    LINE("line"),
    ;

    companion object {
        fun fromWire(name: String?): ChartKind? = entries.firstOrNull { it.wireName == name }
    }
}

data class ChartPoint(val label: String, val value: Double)

/** One web page a Briefing drew on. [publisher] is the site's host name, when known. */
data class SourceItem(val title: String, val url: String, val publisher: String?)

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
