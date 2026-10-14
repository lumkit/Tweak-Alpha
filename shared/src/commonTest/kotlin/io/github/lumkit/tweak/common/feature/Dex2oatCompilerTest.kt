package io.github.lumkit.tweak.common.feature

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class Dex2oatCompilerTest {

    @Test
    fun supportStartsAtAndroid7() {
        assertFalse(dex2oatSupported(23))
        assertTrue(dex2oatSupported(24))
        assertTrue(dex2oatSupported(36))
    }

    @Test
    fun exitMarkUsesTheLastStatus() {
        val output = """
            Success
            DEX2OAT_DONE:0
        """.trimIndent()
        assertEquals(0, parseDex2oatExit(output))
        assertEquals(2, parseDex2oatExit("DEX2OAT_DONE:1\nDEX2OAT_DONE:2"))
        assertNull(parseDex2oatExit("Success"))
    }

    @Test
    fun commandsCoverEachCompileMode() {
        assertEquals(
            "cmd package compile -m speed-profile -f -a",
            Dex2oatMode.SpeedProfile.command(),
        )
        assertEquals(
            "cmd package compile -m speed -f -a",
            Dex2oatMode.Speed.command(),
        )
        assertEquals(
            "cmd package compile -m everything -f -a",
            Dex2oatMode.Everything.command(),
        )
        assertEquals(
            "cmd package compile --reset -a",
            Dex2oatMode.Reset.command(),
        )
        assertEquals(
            "cmd package compile -m space-profile -f -a || cmd package compile -m space -f -a",
            Dex2oatMode.Compact.command(),
        )
        assertTrue(dex2oatCommandScript(Dex2oatMode.Speed).contains("DEX2OAT_DONE:$?"))
    }
}
