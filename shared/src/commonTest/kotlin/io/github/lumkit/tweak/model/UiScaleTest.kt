package io.github.lumkit.tweak.model

import kotlin.test.Test
import kotlin.test.assertEquals

class UiScaleTest {

    @Test
    fun designWidthKeepsTheCurrentDensity() {
        assertEquals(1f, defaultUiScale(411f))
    }

    @Test
    fun narrowerWidthShrinksTowardTheDesignWidth() {
        assertEquals(360f / 411f, defaultUiScale(360f))
    }

    @Test
    fun widthAtLeast420KeepsTheCurrentDensity() {
        assertEquals(1f, defaultUiScale(420f))
        assertEquals(1f, defaultUiScale(800f))
    }

    @Test
    fun scaleStaysInsideTheSliderRange() {
        assertEquals(UI_SCALE_MIN, defaultUiScale(200f))
    }

    @Test
    fun unknownWidthFallsBackToOne() {
        assertEquals(1f, defaultUiScale(0f))
    }
}
