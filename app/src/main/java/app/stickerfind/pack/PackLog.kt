package app.stickerfind.pack

/**
 * What WhatsApp asked for while it was looking at a pack, and what it was given. WhatsApp's own
 * reasons for turning one down say very little, and this shows how far it got. Kept in memory, a
 * few dozen lines at most; it leaves the phone only if the user copies it into a report.
 */
object PackLog {
    private const val MOST = 90
    private val lines = ArrayDeque<String>()

    @Synchronized
    fun start(line: String) {
        lines.clear()
        lines.add(line)
    }

    @Synchronized
    fun add(line: String) {
        if (lines.size >= MOST) lines.removeAt(1)
        lines.add(line)
    }

    @Synchronized
    fun text(): String = lines.joinToString("\n")
}
