package io.github.lumkit.tweak.ui.screen.settings

import androidx.compose.ui.unit.dp
import io.github.lumkit.tweak.ui.screen.settings.wallpaper.wallpaperPreviewHeight
import kotlin.test.Test
import kotlin.test.assertEquals

class WallpaperPreviewTest {

    @Test
    fun heightFollowsScreenAspect() {
        assertEquals(400.dp, wallpaperPreviewHeight(200.dp, 1080, 2160))
    }

    @Test
    fun landscapeScreenIsShorterThanTheWidth() {
        assertEquals(100.dp, wallpaperPreviewHeight(200.dp, 2160, 1080))
    }

    @Test
    fun unknownSizeKeepsThePreviewSquare() {
        assertEquals(200.dp, wallpaperPreviewHeight(200.dp, 0, 2400))
    }
}
