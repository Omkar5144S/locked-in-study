/*
 * Pure-JVM construction of the global search index. The app layer supplies
 * already-loaded data; this object adds settings commands and recent state.
 */
package app.omkar.lockedin.nativeui.data

object CommandIndex {

    data class Entry(
        val id: String,
        val title: String,
        val subtitle: String = "",
        val keywords: String = "",
        val recencyDays: Int = 30,
        val payload: String = ""
    )

    data class Source(
        val notes: List<Entry> = emptyList(),
        val pyqs: List<Entry> = emptyList(),
        val decks: List<Entry> = emptyList(),
        val doubts: List<Entry> = emptyList(),
        val videos: List<Entry> = emptyList(),
        val recentIds: List<String> = emptyList()
    )

    val SETTINGS_COMMANDS = listOf(
        Entry("cmd:appearance", "Appearance & themes", "Settings", "theme colour font", 30, "settings:appearance"),
        Entry("cmd:byok", "AI key (BYOK)", "Settings", "api key gemini provider", 30, "settings:byok"),
        Entry("cmd:notifications", "Notifications", "Settings", "reminder quiet hours daily pyq", 30, "settings:notifications"),
        Entry("cmd:diagnostics", "Admin diagnostics", "Settings", "metrics counters privacy", 30, "settings:diagnostics"),
        Entry("cmd:focus", "Start focus", "Focus", "timer pomodoro deep work", 30, "action:focus"),
        Entry("cmd:ask_doubt", "Ask AI doubt", "AI Tutor", "question chat tutor", 30, "action:doubt")
    )

    fun build(source: Source): List<GlobalSearchEngine.Item> = buildList {
        source.notes.forEach { add(it.toItem(GlobalSearchEngine.ResultType.NOTE)) }
        source.pyqs.forEach { add(it.toItem(GlobalSearchEngine.ResultType.PYQ)) }
        source.decks.forEach { add(it.toItem(GlobalSearchEngine.ResultType.DECK)) }
        source.doubts.forEach { add(it.toItem(GlobalSearchEngine.ResultType.DOUBT)) }
        source.videos.forEach { add(it.toItem(GlobalSearchEngine.ResultType.VIDEO)) }
        SETTINGS_COMMANDS.forEach { add(it.toItem(GlobalSearchEngine.ResultType.COMMAND)) }
    }

    private fun Entry.toItem(type: GlobalSearchEngine.ResultType) = GlobalSearchEngine.Item(
        id = id,
        type = type,
        title = title,
        subtitle = subtitle,
        keywords = keywords,
        recencyDays = recencyDays,
        payload = payload
    )
}
