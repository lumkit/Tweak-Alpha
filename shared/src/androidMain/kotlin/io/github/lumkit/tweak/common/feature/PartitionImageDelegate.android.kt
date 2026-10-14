package io.github.lumkit.tweak.common.feature

import io.github.lumkit.tweak.service.PartitionImageService

actual fun commitFlashPartition(imagePath: String, partition: String) {
    PartitionImageService.startFlash(imagePath, partition)
}

actual fun commitBackupPartitions(partitions: List<String>, outputDir: String) {
    PartitionImageService.startBackup(partitions, outputDir)
}
