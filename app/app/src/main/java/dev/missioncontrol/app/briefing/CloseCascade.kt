package dev.missioncontrol.app.briefing

/** Closing a Panel also closes every Panel Expanded from it (spec: "Spatial behaviour"). */
object CloseCascade {

    /**
     * Marks [panelId] and all its open descendants `closed`. Returns the updated Briefing and the ids that were
     * newly closed, the Panel first. An unknown or already closed Panel returns [briefing] unchanged.
     */
    fun close(briefing: Briefing, panelId: String): Pair<Briefing, List<String>> {
        val target = briefing.panels.firstOrNull { it.id == panelId }
        if (target == null || target.closed) return briefing to emptyList()

        val childrenOf = briefing.panels.groupBy { it.parentId }
        val subtree = generateSequence(listOf(target)) { level -> level.flatMap { childrenOf[it.id].orEmpty() }.ifEmpty { null } }
            .flatten()
            .map { it.id }
            .toSet()
        val newlyClosed = briefing.panels.filter { it.id in subtree && !it.closed }.map { it.id }
        val updated = briefing.copy(panels = briefing.panels.map { if (it.id in subtree) it.copy(closed = true) else it })
        return updated to newlyClosed
    }
}
