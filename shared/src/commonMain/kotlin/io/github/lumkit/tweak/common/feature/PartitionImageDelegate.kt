package io.github.lumkit.tweak.common.feature

expect fun commitFlashPartition(imagePath: String, partition: String)

expect fun commitBackupPartitions(partitions: List<String>, outputDir: String)
