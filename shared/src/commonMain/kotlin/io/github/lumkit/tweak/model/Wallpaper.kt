package io.github.lumkit.tweak.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

internal const val WALLPAPER_ALPHA_MIN = 0f
internal const val WALLPAPER_ALPHA_MAX = 1f
internal const val WALLPAPER_BLUR_MIN = 0f
internal const val WALLPAPER_BLUR_MAX = 1f
internal const val WALLPAPER_BLUR_DEFAULT = 1f
internal const val WALLPAPER_DIM_MIN = 0f
internal const val WALLPAPER_DIM_MAX = 1f
internal const val WALLPAPER_DARK_MODE_DIM = 0.2f
internal const val WALLPAPER_HISTORY_LIMIT = 20

@Serializable
data class WallpaperHistoryEntry(
    val path: String,
    val addedAt: Long,
)

data class WallpaperSelection(
    val path: String,
    val history: List<WallpaperHistoryEntry>,
    val removedPaths: List<String>,
)

private val wallpaperHistoryJson = Json { ignoreUnknownKeys = true }

internal fun coerceWallpaperAlpha(value: Float): Float =
    value.coerceIn(WALLPAPER_ALPHA_MIN, WALLPAPER_ALPHA_MAX)

internal fun coerceWallpaperBlur(value: Float): Float =
    value.coerceIn(WALLPAPER_BLUR_MIN, WALLPAPER_BLUR_MAX)

internal fun normalizeStoredWallpaperBlur(value: Float): Float {
    val fraction = if (value > WALLPAPER_BLUR_MAX) value / 24f else value
    return coerceWallpaperBlur(fraction)
}

internal fun coerceWallpaperDim(value: Float): Float =
    value.coerceIn(WALLPAPER_DIM_MIN, WALLPAPER_DIM_MAX)

internal fun wallpaperDisplayedDim(dim: Float, dark: Boolean): Float {
    val amount = coerceWallpaperDim(dim)
    if (!dark) return amount
    return amount + WALLPAPER_DARK_MODE_DIM * (1f - amount)
}

internal fun sortedWallpaperHistory(
    entries: List<WallpaperHistoryEntry>,
): List<WallpaperHistoryEntry> {
    return entries
        .filter { it.path.isNotBlank() }
        .sortedByDescending { it.addedAt }
        .distinctBy { it.path }
        .take(WALLPAPER_HISTORY_LIMIT)
}

internal fun applyWallpaperSelection(
    history: List<WallpaperHistoryEntry>,
    path: String,
    addedAt: Long,
): WallpaperSelection {
    val next = sortedWallpaperHistory(
        history.filterNot { it.path == path } + WallpaperHistoryEntry(path, addedAt),
    )
    val kept = next.map { it.path }.toSet()
    val removed = history
        .map { it.path }
        .filter { it.isNotBlank() && it !in kept }
        .distinct()
    return WallpaperSelection(path = path, history = next, removedPaths = removed)
}

internal fun encodeWallpaperHistory(entries: List<WallpaperHistoryEntry>): String {
    return wallpaperHistoryJson.encodeToString(
        ListSerializer(WallpaperHistoryEntry.serializer()),
        entries,
    )
}

internal fun decodeWallpaperHistory(raw: String?): List<WallpaperHistoryEntry> {
    if (raw.isNullOrBlank()) return emptyList()
    return runCatching {
        wallpaperHistoryJson.decodeFromString(
            ListSerializer(WallpaperHistoryEntry.serializer()),
            raw,
        )
    }.getOrDefault(emptyList()).let(::sortedWallpaperHistory)
}
