package io.github.lumkit.tweak.common.database.battery

actual object BatteryRecordLogSync {
    actual suspend fun syncAll() =
        BatteryLogSyncSignals.track(gateNotice = false) { BatteryRecordLogImporter.syncOnStartup() }
    actual suspend fun syncIncremental() =
        BatteryLogSyncSignals.track(gateNotice = false) { BatteryRecordLogImporter.syncOnStartup() }
    actual suspend fun syncOnStartup() =
        BatteryLogSyncSignals.track(gateNotice = false) { BatteryRecordLogImporter.syncOnStartup() }
    actual suspend fun syncActiveSessionLogs() =
        BatteryLogSyncSignals.track(gateNotice = true) { BatteryRecordLogImporter.syncActiveSessionLogs() }
    actual suspend fun syncOnLogAppended(path: String) = BatteryRecordLogImporter.syncOnLogAppended(path)
    actual suspend fun syncOnLogCreated(path: String) = BatteryRecordLogImporter.syncOnLogCreated(path)
    actual suspend fun syncOnLogRemoved(path: String) = BatteryRecordLogImporter.syncOnLogRemoved(path)
    actual suspend fun deleteLogsForSession(
        startedAt: Long,
        state: Int,
        sessionId: Long?,
    ) = BatteryRecordLogImporter.deleteLogsForSession(startedAt, state, sessionId)
}
