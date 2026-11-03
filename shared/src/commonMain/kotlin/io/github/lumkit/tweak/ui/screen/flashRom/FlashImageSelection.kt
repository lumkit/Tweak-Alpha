package io.github.lumkit.tweak.ui.screen.flashRom

const val FLASH_IMAGE_PICK_LIMIT = 200
const val FLASH_IMAGE_PAGE_LIMIT = 1000

data class FlashImageItem(
    val path: String,
    val partition: String,
)

data class FlashImageAdmit(
    val items: List<FlashImageItem>,
    val dropped: Int,
)

fun admitFlashImages(
    existing: List<FlashImageItem>,
    incomingPaths: List<String>,
    pageLimit: Int = FLASH_IMAGE_PAGE_LIMIT,
): FlashImageAdmit {
    val kept = existing.toMutableList()
    val seen = kept.mapTo(mutableSetOf()) { it.path }
    var dropped = 0
    for (path in incomingPaths) {
        if (path in seen) continue
        if (kept.size >= pageLimit) {
            dropped++
            continue
        }
        // 文件名能明确对应分区时直接带上，省掉每个镜像都要手选一次的麻烦
        kept += FlashImageItem(path = path, partition = inferPartitionFromFileName(path))
        seen += path
    }
    return FlashImageAdmit(kept, dropped)
}

fun renameFlashImage(
    items: List<FlashImageItem>,
    path: String,
    partition: String,
): List<FlashImageItem> {
    val name = partition.trim()
    if (name.isEmpty()) return items
    return items.map { item ->
        if (item.path == path) item.copy(partition = name) else item
    }
}

fun removeFlashImage(items: List<FlashImageItem>, path: String): List<FlashImageItem> {
    return items.filterNot { it.path == path }
}

fun canStartImageFlash(hasDevice: Boolean, items: List<FlashImageItem>): Boolean {
    return hasDevice && items.isNotEmpty() && items.all { it.partition.isNotBlank() }
}
