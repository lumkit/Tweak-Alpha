package io.github.lumkit.tweak.common.crash

fun CrashLogSource.fileToken(): String = when (this) {
    CrashLogSource.DAEMON -> "daemon"
    CrashLogSource.CLIENT -> "client"
    CrashLogSource.FEATURE -> "feature"
}

fun parseCrashLogFileName(name: String): Pair<CrashLogSource, Long>? {
    val match = Regex("(daemon|client|feature)_(\\d+)_\\d+\\.log").matchEntire(name) ?: return null
    val source = when (match.groupValues[1]) {
        "daemon" -> CrashLogSource.DAEMON
        "client" -> CrashLogSource.CLIENT
        "feature" -> CrashLogSource.FEATURE
        else -> return null
    }
    val timestamp = match.groupValues[2].toLongOrNull() ?: return null
    return source to timestamp
}
