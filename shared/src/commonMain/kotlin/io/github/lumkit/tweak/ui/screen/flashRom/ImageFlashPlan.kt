package io.github.lumkit.tweak.ui.screen.flashRom

data class ImageFlashTaskRef(
    val id: String,
    val stepIndex: Int,
    val label: String,
)

fun imageFlashTargets(items: List<FlashImageItem>): List<FlashImageItem> {
    return items.map { it.copy(partition = it.partition.trim()) }
}

fun imageFlashTaskRefs(targets: List<FlashImageItem>): List<ImageFlashTaskRef> {
    return targets.mapIndexed { index, item ->
        val fileName = item.path.substringAfterLast('/').substringAfterLast('\\')
        ImageFlashTaskRef(
            id = "image-$index",
            stepIndex = index,
            label = "${item.partition} $fileName",
        )
    }
}

/** 镜像刷入只保留镜像任务。已选线刷脚本不得替换这份列表。 */
fun tasksForImageFlashing(
    imageTasks: List<ImageFlashTaskRef>,
    selectedScriptTasks: List<ImageFlashTaskRef>,
): List<ImageFlashTaskRef> = imageTasks

/** 镜像刷入不额外锁住线刷包的 ROM 选择。 */
fun romSelectionLockedDuringImageFlash(currentLocked: Boolean): Boolean = currentLocked

/**
 * 只有线刷包模式、且当前仍有校验过的 ROM 包时，Ready/Success 才表示立刻刷脚本。
 * 镜像刷入留下的 Success 在没有 romPackage 时不得走 runFlash。
 */
fun packagePipelineFlashesScript(
    packageMode: Boolean,
    phaseReadyOrSuccess: Boolean,
    romPackageValid: Boolean,
): Boolean = packageMode && romPackageValid && phaseReadyOrSuccess

/** 离开镜像模式时恢复进入前的阶段；没有当前 romPackage 则回到 Idle。 */
fun phaseNameAfterImageMode(
    romPackagePresent: Boolean,
    phaseBeforeImage: String,
): String {
    if (!romPackagePresent) return "Idle"
    return phaseBeforeImage
}

fun imageFlashFailureMessage(
    partition: String,
    path: String,
    fastbootMessage: String,
): String {
    return "镜像刷入失败\n分区: $partition\n文件: $path\n$fastbootMessage"
}
