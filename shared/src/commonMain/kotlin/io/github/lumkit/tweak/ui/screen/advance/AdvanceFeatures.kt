package io.github.lumkit.tweak.ui.screen.advance

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.shapes.Capsule
import com.kyant.shapes.copy
import io.github.lumkit.tweak.common.component.ScreenSurface
import io.github.lumkit.tweak.common.component.rememberWallpaperGlass
import io.github.lumkit.tweak.common.component.TopBar
import io.github.lumkit.tweak.navigation.LocalNavigator
import io.github.lumkit.tweak.navigation.Screen
import io.github.lumkit.tweak.ui.screen.feature.FeatureProvider
import io.github.lumkit.tweak.ui.screen.feature.model.Capability
import io.github.lumkit.tweak.ui.screen.feature.model.Feature
import io.github.lumkit.tweak.ui.screen.feature.model.FeatureState
import org.jetbrains.compose.resources.stringResource
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import io.github.lumkit.tweak.common.component.WallpaperScaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.ToolbarPosition
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import tweak_alpha.shared.generated.resources.Res
import tweak_alpha.shared.generated.resources.ic_advance_feature
import tweak_alpha.shared.generated.resources.text_advance_feature
import tweak_alpha.shared.generated.resources.text_advance_feature_description
import tweak_alpha.shared.generated.resources.text_feature_rule_description_update_sys
import tweak_alpha.shared.generated.resources.text_go_back
import androidx.compose.ui.graphics.Color
import io.github.lumkit.tweak.common.component.LocalBackdrop

internal val AdvanceFeaturesProvider = object : FeatureProvider {
    override val feature: Feature
        get() = Feature(
            key = "AdvanceFeaturesProvider",
            title = Res.string.text_advance_feature,
            icon = Res.drawable.ic_advance_feature,
            description = Res.string.text_advance_feature_description,
            capabilities = setOf(
                Capability.SHIZUKU_OR_ROOT,
            ),
            route = Screen.AdvanceFeatures,
            defaultState = FeatureState.ENABLED,
            ruleDescription = {
                stringResource(Res.string.text_feature_rule_description_update_sys)
            }
        )

    @Composable
    override fun Content() {
        AdvanceFeaturesScreen()
    }
}

@Composable
private fun AdvanceFeaturesScreen(
    viewModel: AdvanceFeatureViewModel = viewModel { AdvanceFeatureViewModel() }
) {
    val scrollBehavior = MiuixScrollBehavior()
    val navigator = LocalNavigator.current
    val direction = LocalLayoutDirection.current

    val featureItems by viewModel.featuresState.collectAsStateWithLifecycle()

    ScreenSurface {
        WallpaperScaffold(
            topBar = {
                val backdrop = LocalBackdrop.current
                TopBar(
                    title = stringResource(Res.string.text_advance_feature),
                    scrollBehavior = scrollBehavior,
                    backdrop = backdrop,
                    navigationIcon = {
                        IconButton(onClick = navigator::goBack) {
                            Icon(
                                MiuixIcons.Back,
                                contentDescription = stringResource(Res.string.text_go_back),
                            )
                        }
                    },
                )
            },
            floatingToolbarPosition = ToolbarPosition.BottomEnd,
        ) { padding ->
            val backdrop = LocalBackdrop.current
            LazyColumn(
                modifier = Modifier.layerBackdrop(backdrop)
                    .nestedScroll(scrollBehavior.nestedScrollConnection)
                    .overScrollVertical()
                    .fillMaxSize(),
                contentPadding = PaddingValues(
                    start = padding.calculateStartPadding(direction) + 16.dp,
                    top = padding.calculateTopPadding() + 16.dp,
                    end = padding.calculateEndPadding(direction) + 16.dp,
                    bottom = padding.calculateBottomPadding() + 16.dp,
                ),
            ) {
                featureItems.onEach { categorize ->
                    item {
                        Column {
                            Spacer(modifier = Modifier.height(12.dp))
                            SmallTitle(text = categorize.title)
                        }
                    }

                    categorize.features.onEachIndexed { index, feature ->
                        item {
                            val shape = remember(index) {
                                when {
                                    index == 0 && categorize.features.size == 1 -> Capsule().copy(
                                        cornerRadius = 16.dp,
                                    )
                                    index == 0 &&  categorize.features.size > 1 -> Capsule().copy(
                                        topStart = 16.dp,
                                        topEnd = 16.dp,
                                        bottomStart = 0.dp,
                                        bottomEnd = 0.dp,
                                    )
                                    index == categorize.features.lastIndex -> Capsule().copy(
                                        topStart = 0.dp,
                                        topEnd = 0.dp,
                                        bottomStart = 16.dp,
                                        bottomEnd = 16.dp,
                                    )
                                    else -> RoundedCornerShape(0.dp)
                                }
                            }

                            val glass = rememberWallpaperGlass(shape = shape)
                            Row(
                                modifier = Modifier.fillMaxWidth()
                                    .then(glass.modifier)
                                    .clip(shape)
                                    .background(glass.color),
                            ){
                                feature.item(this, feature)
                            }
                        }
                    }
                }
            }
        }
    }
}