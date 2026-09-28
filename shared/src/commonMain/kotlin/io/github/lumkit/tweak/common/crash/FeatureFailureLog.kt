package io.github.lumkit.tweak.common.crash

fun recordFeatureFailure(message: String) {
    CrashLogStore.write(
        source = CrashLogSource.FEATURE,
        threadName = "line-flash",
        throwable = IllegalStateException(message),
    )
}
