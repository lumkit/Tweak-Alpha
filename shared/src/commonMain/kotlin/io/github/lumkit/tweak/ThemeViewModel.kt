package io.github.lumkit.tweak

import androidx.lifecycle.viewModelScope
import io.github.lumkit.tweak.common.base.BaseViewModel
import io.github.lumkit.tweak.common.utils.TweakDataStore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import okio.FileSystem
import okio.Path.Companion.toPath
import top.yukonga.miuix.kmp.theme.ColorSchemeMode

class ThemeViewModel : BaseViewModel() {

    val themeMode: StateFlow<ColorSchemeMode> = TweakDataStore.themeModeFlow()
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = ColorSchemeMode.System
        )

    val backgroundImagePath: StateFlow<String?> = TweakDataStore.backgroundImagePathFlow()
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    val wallpaperAlpha: StateFlow<Float> = TweakDataStore.wallpaperAlphaFlow()
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = 1f,
        )

    val wallpaperBlur: StateFlow<Float> = TweakDataStore.wallpaperBlurFlow()
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = 1f,
        )

    val wallpaperDim: StateFlow<Float> = TweakDataStore.wallpaperDimFlow()
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = 0f,
        )

    val enabledBackgroundImage: StateFlow<Boolean> = combine(
        TweakDataStore.backgroundImagePathFlow(),
        TweakDataStore.wallpaperEnabledFlow(),
    ) { uri, enabled ->
        enabled && runCatching {
            uri?.let { FileSystem.SYSTEM.exists(it.toPath()) } ?: false
        }.getOrDefault(false)
    }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = false
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val isDark: StateFlow<Boolean> = TweakDataStore.themeModeFlow()
        .flatMapLatest { mode ->
            when (mode) {
                ColorSchemeMode.System,
                ColorSchemeMode.MonetSystem -> systemDarkMode

                ColorSchemeMode.Light,
                ColorSchemeMode.MonetLight -> flowOf(false)

                ColorSchemeMode.Dark,
                ColorSchemeMode.MonetDark -> flowOf(true)
            }
        }.distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = false
        )

    suspend fun setThemeMode(mode: ColorSchemeMode) {
        TweakDataStore.setThemeMode(mode)
    }

    suspend fun setBackgroundImagePath(path: String) {
        TweakDataStore.setBackgroundImagePath(path)
    }
}

expect val systemDarkMode: Flow<Boolean>