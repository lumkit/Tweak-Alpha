package io.github.lumkit.tweak.ui.screen.advance

import androidx.compose.foundation.background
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.shapes.Rectangle
import com.kyant.shapes.copy
import io.github.lumkit.tweak.common.component.LocalBackdrop
import io.github.lumkit.tweak.common.component.ScreenSurface
import io.github.lumkit.tweak.common.component.TopBar
import io.github.lumkit.tweak.common.component.WallpaperScaffold
import io.github.lumkit.tweak.common.component.rememberWallpaperGlass
import io.github.lumkit.tweak.navigation.LocalNavigator
import io.github.lumkit.tweak.navigation.Screen
import io.github.lumkit.tweak.ui.screen.feature.FeatureProvider
import io.github.lumkit.tweak.ui.screen.feature.model.Capability
import io.github.lumkit.tweak.ui.screen.feature.model.Feature
import io.github.lumkit.tweak.ui.screen.feature.model.FeatureState
import org.jetbrains.compose.resources.stringResource
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.ToolbarPosition
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.utils.overScrollVertical
import tweak_alpha.shared.generated.resources.Res
import tweak_alpha.shared.generated.resources.ic_advance_feature
import tweak_alpha.shared.generated.resources.text_advance_feature
import tweak_alpha.shared.generated.resources.text_advance_feature_description
import tweak_alpha.shared.generated.resources.text_feature_rule_description_update_sys
import tweak_alpha.shared.generated.resources.text_go_back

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
                featureItems.forEach { categorize ->
                    item {
                        Column {
                            Spacer(modifier = Modifier.height(12.dp))
                            SmallTitle(text = categorize.title)
                            val glass = rememberWallpaperGlass()
                            Column(
                                modifier = Modifier.fillMaxWidth()
                                    .then(glass.modifier)
                                    .clip(Rectangle.copy(cornerRadius = CardDefaults.CornerRadius))
                                    .background(glass.color),
                            ) {
                                categorize.features.forEach { feature ->
                                    Row {
                                        feature.item(this, feature)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}