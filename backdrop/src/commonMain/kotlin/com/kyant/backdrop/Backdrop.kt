package com.kyant.backdrop

import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.Density

interface Backdrop {

    val isCoordinatesDependent: Boolean

    /**
     * 被采样图层的内容版本号。
     *
     * 玻璃在绘制阶段读取它；图层内容更新（滚动、重录）时版本号变化，
     * 玻璃会跟着重绘，避免缓存上一次的采样结果。
     */
    val contentVersion: Int get() = 0

    fun DrawScope.drawBackdrop(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)? = null
    )
}
