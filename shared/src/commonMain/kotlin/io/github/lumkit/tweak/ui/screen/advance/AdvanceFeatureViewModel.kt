package io.github.lumkit.tweak.ui.screen.advance

import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import io.github.lumkit.tweak.common.base.BaseViewModel
import io.github.lumkit.tweak.common.base.LoadSlot
import io.github.lumkit.tweak.ui.screen.feature.model.Capability
import io.github.lumkit.tweak.ui.screen.feature.model.FeatureState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.getString
import tweak_alpha.shared.generated.resources.Res
import tweak_alpha.shared.generated.resources.text_other_feature
import tweak_alpha.shared.generated.resources.text_system_feature

@Stable
data class FeatureCategorize(
    val title: String,
    val features: List<Feature>,
)

@Stable
data class Feature(
    val title: String,
    val summary: String? = null,
    val item: @Composable RowScope.(Feature) -> Unit,
    val icon: DrawableResource? = null,
    val capabilities: Set<Capability>,
    val defaultState: FeatureState,
    val rule: suspend () -> Boolean = { true },
    val ruleDescription: String?,
)

class AdvanceFeatureViewModel: BaseViewModel() {

    companion object {
        val initFeaturesSlot = LoadSlot()
    }

    private val _featuresState = MutableStateFlow<List<FeatureCategorize>>(emptyList())
    val featuresState = _featuresState.asStateFlow()

    init {
        suspendLaunch(
            slot = initFeaturesSlot,
        ) {
            _featuresState.value = listOf(
                FeatureCategorize(
                    title = getString(Res.string.text_system_feature),
                    features = listOf(
                        blockSystemUpdatePreferenceProvider(),
                    ),
                ),
                FeatureCategorize(
                    title = getString(Res.string.text_other_feature),
                    features = listOf(
                        dex2oatPreferenceProvider(),
                        savedWifiPreferenceProvider(),
                    )
                )
            )
        }
    }

}