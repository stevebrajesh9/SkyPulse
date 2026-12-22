package com.skypulse.flighttracker.core.updater

import android.app.Activity
import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** No-op Play Store update controller for the `github` flavor (GitHub Releases OTA is used instead). */
object PlayStoreUpdateControllerFactory {
    fun create(context: Context): PlayStoreUpdateController = object : PlayStoreUpdateController {
        private val _state = MutableStateFlow<PlayStoreUpdateState>(PlayStoreUpdateState.Idle)
        override val state: StateFlow<PlayStoreUpdateState> = _state.asStateFlow()
        override val isSupported: Boolean = false
        override fun checkForUpdate(quiet: Boolean) = Unit
        override fun startFlexibleUpdate(activity: Activity) = Unit
        override fun completeUpdate() = Unit
        override fun onResume() = Unit
        override fun dispose() = Unit
    }
}
