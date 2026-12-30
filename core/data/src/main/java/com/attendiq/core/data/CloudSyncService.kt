package com.attendiq.core.data

import javax.inject.Inject
import javax.inject.Singleton

/**
 * Clean abstraction for optional cloud synchronization (Firebase Authentication & Cloud Firestore).
 * No credentials or API keys are hardcoded. By default AttendIQ runs 100% offline in LocalOnlyCloudSyncService.
 * To enable cloud sync, add your own google-services.json and swap the Hilt binding in DataModule.
 */
sealed interface CloudSyncResult {
    data class Success(val message: String) : CloudSyncResult
    data class LocalOnly(val message: String) : CloudSyncResult
    data class Error(val message: String) : CloudSyncResult
}

interface CloudSyncService {
    val isConfigured: Boolean
    suspend fun syncNow(): CloudSyncResult
    suspend fun deleteCloudAccount(): CloudSyncResult
}

@Singleton
class LocalOnlyCloudSyncService @Inject constructor() : CloudSyncService {
    override val isConfigured: Boolean = false

    override suspend fun syncNow(): CloudSyncResult =
        CloudSyncResult.LocalOnly(
            "Running in private offline-first mode. Connect Firebase (google-services.json) to enable encrypted cloud sync."
        )

    override suspend fun deleteCloudAccount(): CloudSyncResult =
        CloudSyncResult.LocalOnly("No cloud account linked.")
}
