package io.github.lumkit.tweak.common.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kyant.backdrop.Backdrop
import com.kyant.shapes.Rectangle
import com.kyant.shapes.copy
import io.github.lumkit.tweak.common.utils.TweakDataStore
import io.github.lumkit.tweak.common.utils.isAdvancedBackdropEffectSupported
import io.github.lumkit.tweak.common.utils.isAdvancedRenderEffectSupported
import io.github.lumkit.tweak.model.AppearanceSettingsStore
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun TopBar(
    title: String,
    modifier: Modifier = Modifier,
    largeTitle: String = title,
    subTitle: String = "",
    scrollBehavior: ScrollBehavior,
    backdrop: Backdrop,
    transparentBackground: Boolean = false,
    navigationIcon: @Composable (() -> Unit) = {},
    actions: @Composable (RowScope.() -> Unit) = {},
) {
    val background = MiuixTheme.colorScheme.surface
    val advancedBackdropEffectSupported = remember { isAdvancedBackdropEffectSupported() }
    val renderEffectSupported = remember { isAdvancedRenderEffectSupported() }
    val wallpaperVisible = LocalWallpaperVisible.current
    val enableWallpaperLiquidGlass by TweakDataStore.wallpaperLiquidGlassFlow().collectAsStateWithLifecycle(false)
    // 不支持模糊但显示壁纸时让出底色，交给 glassBlur 的 60% 透明表面
    val transparentGlass = advancedBackdropEffectSupported || transparentBackground ||
        (wallpaperVisible && !renderEffectSupported)
    val compactToolbar by AppearanceSettingsStore.compactToolbar.collectAsStateWithLifecycle()

    if (compactToolbar) {
        SmallTopAppBar(
            title = title,
            modifier = modifier,
            subTitle = subTitle,
            scrollBehavior = scrollBehavior,
            backdrop = backdrop,
            navigationIcon = navigationIcon,
            actions = actions,
        )
        return
    }

    TopAppBar(
        title = title,
        largeTitle = largeTitle,
        subtitle = subTitle,
        scrollBehavior = scrollBehavior,
        color = if (transparentGlass) {
            Color.Transparent
        } else {
            background
        },
        navigationIcon = navigationIcon,
        actions = actions,
        modifier = modifier.fillMaxWidth()
            .glassBlur(
                backdrop = backdrop,
                shape = if (enableWallpaperLiquidGlass) {
                    val radius = CardDefaults.CornerRadius
                    Rectangle.copy(
                        bottomStart = radius,
                        bottomEnd = radius,
                    )
                } else {
                    RoundedCornerShape(0.dp)
                }
            )
    )
}

@Composable
fun SmallTopAppBar(
    title: String,
    modifier: Modifier = Modifier,
    subTitle: String = "",
    scrollBehavior: ScrollBehavior,
    backdrop: Backdrop,
    navigationIcon: @Composable (() -> Unit) = {},
    actions: @Composable (RowScope.() -> Unit) = {},
    expander: @Composable (ColumnScope.() -> Unit)? = null,
    onSizeChanged: (DpSize) -> Unit = {},
) {
    val background = MiuixTheme.colorScheme.surface
    val advancedBackdropEffectSupported = remember { isAdvancedBackdropEffectSupported() }
    val renderEffectSupported = remember { isAdvancedRenderEffectSupported() }
    val wallpaperVisible = LocalWallpaperVisible.current
    val enableWallpaperLiquidGlass by TweakDataStore.wallpaperLiquidGlassFlow().collectAsStateWithLifecycle(false)
    val transparentGlass = advancedBackdropEffectSupported ||
        (wallpaperVisible && !renderEffectSupported)
    val density = LocalDensity.current

    val shape = if (enableWallpaperLiquidGlass) {
        val radius = CardDefaults.CornerRadius
        Rectangle.copy(
            bottomStart = radius,
            bottomEnd = radius,
        )
    } else {
        RoundedCornerShape(0.dp)
    }
    Column(
        modifier = modifier.fillMaxWidth()
            .clip(shape)
            .glassBlur(
                backdrop = backdrop,
                shape = shape
            )
            .onSizeChanged {
                with(density) { onSizeChanged(it.toSize().toDpSize()) }
            }
    ) {
        SmallTopAppBar(
            title = title,
            subtitle = subTitle,
            scrollBehavior = scrollBehavior,
            color = if (transparentGlass) {
                Color.Transparent
            } else {
                background
            },
            navigationIcon = navigationIcon,
            actions = actions,
            modifier = Modifier.fillMaxWidth()
        )

        expander?.invoke(this)
    }
}