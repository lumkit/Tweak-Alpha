package io.github.lumkit.tweak

import android.content.ComponentCallbacks
import android.content.res.Configuration
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

actual val systemDarkMode: Flow<Boolean>
    get() = callbackFlow {
        val listener = object : ComponentCallbacks {
            override fun onConfigurationChanged(newConfig: Configuration) {
                trySend(
                    (newConfig.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                            Configuration.UI_MODE_NIGHT_YES
                )
            }

            @Deprecated("Deprecated in Java")
            override fun onLowMemory() = Unit
        }

        application.registerComponentCallbacks(listener)

        trySend(
            (application.resources.configuration.uiMode and
                    Configuration.UI_MODE_NIGHT_MASK) ==
                    Configuration.UI_MODE_NIGHT_YES
        )

        awaitClose {
            application.unregisterComponentCallbacks(listener)
        }
    }.distinctUntilChanged()