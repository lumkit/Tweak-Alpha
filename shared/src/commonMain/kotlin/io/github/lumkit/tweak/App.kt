package io.github.lumkit.tweak

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import io.github.lumkit.tweak.common.database.battery.BatteryLogSyncSignals
import io.github.lumkit.tweak.common.utils.ripple
import io.github.lumkit.tweak.model.AppearanceSettingsStore
import io.github.lumkit.tweak.model.CrashSession
import io.github.lumkit.tweak.model.LocalDefaultUiScale
import io.github.lumkit.tweak.model.defaultUiScale
import io.github.lumkit.tweak.navigation.LocalNavigator
import io.github.lumkit.tweak.navigation.Navigator
import io.github.lumkit.tweak.navigation.Screen
import io.github.lumkit.tweak.navigation.rememberNavigationState
import io.github.lumkit.tweak.ui.screen.crash.CrashHistoryDetailScreen
import io.github.lumkit.tweak.ui.screen.crash.CrashHistoryScreen
import io.github.lumkit.tweak.ui.screen.crash.CrashScreen
import io.github.lumkit.tweak.ui.screen.feature.FeatureRegistry
import io.github.lumkit.tweak.ui.screen.filePicker.FilePickerScreen
import io.github.lumkit.tweak.ui.screen.fpsRecord.FpsRecordDetailScreen
import io.github.lumkit.tweak.ui.screen.fpsRecord.FpsRecordThreadsScreen
import io.github.lumkit.tweak.ui.screen.main.MainScreen
import io.github.lumkit.tweak.ui.screen.processManager.ProcessManagerContent
import io.github.lumkit.tweak.ui.screen.settings.OpenSourceScreen
import io.github.lumkit.tweak.ui.screen.settings.SpecialThanksScreen
import io.github.lumkit.tweak.ui.screen.settings.wallpaper.WallpaperCropScreen
import io.github.lumkit.tweak.ui.screen.settings.wallpaper.WallpaperScreen
import io.github.lumkit.tweak.ui.screen.splash.SplashScreen
import io.github.lumkit.tweak.common.component.WallpaperScaffold
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Surface
import org.jetbrains.compose.resources.stringResource
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.theme.MiuixTheme
import tweak_alpha.shared.generated.resources.Res
import tweak_alpha.shared.generated.resources.text_battery_log_sync_done
import kotlin.math.roundToInt

@Composable
@Preview
fun App() {
    ContextContent {
        val backgroundColor = MiuixTheme.colorScheme.surfaceContainer

        GlobalCompositionProvider {
            val snackbarHostState = LocalSnackBarHostState.current
            val batteryLogSynced = stringResource(Res.string.text_battery_log_sync_done)
            LaunchedEffect(batteryLogSynced) {
                BatteryLogSyncSignals.completed.collect {
                    snackbarHostState.showSnackbar(batteryLogSynced)
                }
            }

            Surface(
                modifier = Modifier.fillMaxSize(),
                color = backgroundColor,
            ) {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    snackbarHost = {
                        SnackbarHost(state = snackbarHostState)
                    }
                ) {
                    AppRoute(modifier = Modifier.fillMaxSize())
                }
            }
        }
    }
}

@Composable
fun ContextContent(
    fontFamily: FontFamily? = null,
    content: @Composable () -> Unit
) {
    val themeViewModel = viewModel { ThemeViewModel() }

    TweakTheme(
        fontFamily = fontFamily,
        viewModel = themeViewModel,
    ) {
        content()
    }
}

val LocalSnackBarHostState = staticCompositionLocalOf<SnackbarHostState> { error("not provided.") }

@Composable
private fun GlobalCompositionProvider(
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current
    val windowInfo = LocalWindowInfo.current
    val defaultScale = with(density) {
        val width = windowInfo.containerSize.width.toDp().value
        val height = windowInfo.containerSize.height.toDp().value
        defaultUiScale(minOf(width, height))
    }
    val userScale by AppearanceSettingsStore.globalScaleDensity.collectAsStateWithLifecycle()
    val uiScale = userScale ?: defaultScale

    val startRoute = remember {
        if (CrashSession.hasPending()) Screen.Crash else Screen.Splash
    }
    val navigationState = rememberNavigationState(startRoute = startRoute)
    val navigator = remember { Navigator(navigationState) }
    val snackbarHostState = remember { SnackbarHostState() }
    val uiScaleAni by animateFloatAsState(
        targetValue = uiScale,
        animationSpec = tween(
            easing = LinearEasing,
            durationMillis = 210
        )
    )

    CompositionLocalProvider(
        LocalNavigator provides navigator,
        LocalSnackBarHostState provides snackbarHostState,
        LocalDefaultUiScale provides defaultScale,
        LocalIndication provides ripple(color = MiuixTheme.colorScheme.onSurface),
        LocalDensity provides Density(
            density = density.density * uiScaleAni,
            fontScale = density.fontScale
        ),
        content = content,
    )
}

@Composable
private fun AppRoute(
    modifier: Modifier = Modifier,
) {
    val navigator = LocalNavigator.current
    val navigationState = remember(navigator) { navigator.state }
    val provides by FeatureRegistry.providers
    val featureProviders = remember(provides) { provides.flatMap { it.features } }

    val entryProvider = remember(provides) {
        entryProvider<NavKey> {
            entry<Screen.Splash> {
                SplashScreen()
            }
            entry<Screen.Crash> {
                CrashScreen()
            }
            entry<Screen.CrashHistory> {
                CrashHistoryScreen()
            }
            entry<Screen.Main> {
                MainScreen()
            }
            featureProviders.onEach { featureProvider ->
                when (val route = featureProvider.feature.route) {
                    is Screen.ProcessManager -> Unit
                    else -> entry(route) {
                        featureProvider.Content()
                    }
                }
            }

            entry<Screen.ProcessManager> {
                ProcessManagerContent(
                    scrollToPackage = it.scrollToPackage,
                    scrollToPid = it.scrollToPid,
                )
            }

            entry<Screen.FpsRecordDetail> {
                FpsRecordDetailScreen(it.id)
            }

            entry<Screen.OpenSources> {
                OpenSourceScreen()
            }

            entry<Screen.SpecialThanks> {
                SpecialThanksScreen()
            }

            entry<Screen.FilePicker> {
                FilePickerScreen(it)
            }

            entry<Screen.FpsRecordThreads> {
                FpsRecordThreadsScreen(it.id)
            }

            entry<Screen.CrashDetail> {
                CrashHistoryDetailScreen(it)
            }

            entry<Screen.Wallpaper> {
                WallpaperScreen(it)
            }

            entry<Screen.WallpaperCrop> {
                WallpaperCropScreen(it)
            }
        }
    }

    NavDisplay(
        modifier = modifier,
        backStack = navigator.state.backStacks[navigationState.topLevelRoute] ?: emptyList(),
        transitionSpec = {
            // Slide in from right when navigating forward
            (slideInHorizontally(
                animationSpec = tween(durationMillis = 400),
                initialOffsetX = { it })
                    ) togetherWith (slideOutHorizontally(
                animationSpec = tween(durationMillis = 400),
                targetOffsetX = { (-it * .31f).roundToInt() }) + scaleOut(
                targetScale = .75f,
                animationSpec = tween(durationMillis = 400)
            ) + fadeOut(animationSpec = tween(durationMillis = 400), targetAlpha = .75f))
        },
        popTransitionSpec = {
            // Slide in from left when navigating back
            (slideInHorizontally(
                animationSpec = tween(durationMillis = 400),
                initialOffsetX = { (-it * .31f).roundToInt() }) +
                    scaleIn(animationSpec = tween(durationMillis = 400), initialScale = .75f) +
                    fadeIn(animationSpec = tween(durationMillis = 400), initialAlpha = .75f)
                    ) togetherWith (slideOutHorizontally(
                animationSpec = tween(durationMillis = 400),
                targetOffsetX = { it }))
        },
        predictivePopTransitionSpec = {
            // Slide in from left when navigating back
            (slideInHorizontally(
                animationSpec = tween(durationMillis = 400),
                initialOffsetX = { (-it * .31f).roundToInt() }) +
                    scaleIn(animationSpec = tween(durationMillis = 400), initialScale = .75f) +
                    fadeIn(animationSpec = tween(durationMillis = 400), initialAlpha = .75f)
                    ) togetherWith (slideOutHorizontally(
                animationSpec = tween(durationMillis = 400),
                targetOffsetX = { it }))
        },
        entryProvider = entryProvider,
    )
}