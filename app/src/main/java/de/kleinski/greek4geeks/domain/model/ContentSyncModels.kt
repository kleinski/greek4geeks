package de.kleinski.greek4geeks.domain.model

sealed interface ContentSyncResult {
    data class UpToDate(val version: String) : ContentSyncResult
    data class Updated(
        val oldVersion: String,
        val newVersion: String,
        val moduleCount: Int,
        val tableCount: Int
    ) : ContentSyncResult
    data class IncompatibleSchema(val remoteSchemaVersion: String) : ContentSyncResult
    data class Error(val message: String) : ContentSyncResult
}

data class ContentUpdateInfo(
    val currentVersion: String,
    val remoteVersion: String,
    val isUpdateAvailable: Boolean,
    val isFromCache: Boolean
)
