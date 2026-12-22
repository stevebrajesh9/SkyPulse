package com.skypulse.flighttracker.core.updater

import android.app.Activity
import android.content.Context
import kotlinx.coroutines.flow.StateFlow

sealed interface PlayStoreUpdateState {
    data object Idle : PlayStoreUpdateState
    data object Checking : PlayStoreUpdateState
    data object UpToDate : PlayStoreUpdateState
    data object Available : PlayStoreUpdateState
    data class Downloading(val progressPercent: Int) : PlayStoreUpdateState
    data object ReadyToRestart : PlayStoreUpdateState
    data class Unavailable(val message: String) : PlayStoreUpdateState
}

/**
 * Flavor-scoped bridge for Google Play In-App Updates (`play` flavor only).
 * On `github` builds this resolves to a lightweight no-op because GitHub Releases OTA handles updates.
 */
interface PlayStoreUpdateController {
    val state: StateFlow<PlayStoreUpdateState>
    val isSupported: Boolean
    fun checkForUpdate(quiet: Boolean = false)
    fun startFlexibleUpdate(activity: Activity)
    fun completeUpdate()
    fun onResume()
    fun dispose()
}
