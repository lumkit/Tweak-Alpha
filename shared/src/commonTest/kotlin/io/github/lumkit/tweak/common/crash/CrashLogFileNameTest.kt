package io.github.lumkit.tweak.common.crash

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CrashLogFileNameTest {
    @Test
    fun featureTokenRoundTrips() {
        val name = "${CrashLogSource.FEATURE.fileToken()}_1700000000000_42.log"
        assertEquals(CrashLogSource.FEATURE to 1700000000000L, parseCrashLogFileName(name))
    }

    @Test
    fun existingTokensStayValid() {
        assertEquals(CrashLogSource.CLIENT to 9L, parseCrashLogFileName("client_9_1.log"))
        assertEquals(CrashLogSource.DAEMON to 8L, parseCrashLogFileName("daemon_8_1.log"))
        assertNull(parseCrashLogFileName("other_1_1.log"))
    }
}
