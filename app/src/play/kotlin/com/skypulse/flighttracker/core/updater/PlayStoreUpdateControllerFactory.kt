package com.skypulse.flighttracker.core.updater

import android.app.Activity
import android.content.Context
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Official Google Play In-App Updates API controller (`play` flavor only).
 * Supports flexible background downloads with zero extra permissions and 100% Play compliance.
 * Works automatically on Internal / Closed / Open Testing and Production installs from Google Play.
 */
object PlayStoreUpdateControllerFactory {
    fun create(context: Context): PlayStoreUpdateController = RealPlayStoreUpdateController(context.applicationContext)
}

private class RealPlayStoreUpdateController(context: Context) : PlayStoreUpdateController {
    private val appUpdateManager: AppUpdateManager = AppUpdateManagerFactory.create(context)
    private val _state = MutableStateFlow<PlayStoreUpdateState>(PlayStoreUpdateState.Idle)
    override val state: StateFlow<PlayStoreUpdateState> = _state.asStateFlow()
    override val isSupported: Boolean = true

    private var cachedInfo: AppUpdateInfo? = null

    private val installListener = InstallStateUpdatedListener { installState ->
        when (installState.installStatus()) {
            InstallStatus.DOWNLOADING -> {
                val total = installState.totalBytesToDownload()
                val done = installState.bytesDownloaded()
                val pct = if (total > 0L) ((done * 100L) / total).toInt().coerceIn(0, 100) else 0
                _state.value = PlayStoreUpdateState.Downloading(pct)
            }
            InstallStatus.DOWNLOADED -> _state.value = PlayStoreUpdateState.ReadyToRestart
            InstallStatus.INSTALLED -> _state.value = PlayStoreUpdateState.UpToDate
            InstallStatus.FAILED, InstallStatus.CANCELED -> {
                _state.value = PlayStoreUpdateState.Idle
            }
            else -> Unit
        }
    }

    init {
        runCatching { appUpdateManager.registerListener(installListener) }
    }

    override fun checkForUpdate(quiet: Boolean) {
        if (_state.value is PlayStoreUpdateState.Downloading) return
        if (!quiet) _state.value = PlayStoreUpdateState.Checking
        runCatching {
            appUpdateManager.appUpdateInfo
                .addOnSuccessListener { info ->
                    cachedInfo = info
                    when {
                        info.installStatus() == InstallStatus.DOWNLOADED -> {
                            _state.value = PlayStoreUpdateState.ReadyToRestart
                        }
                        info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE &&
                            info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE) -> {
                            _state.value = PlayStoreUpdateState.Available
                        }
                        !quiet -> {
                            _state.value = PlayStoreUpdateState.UpToDate
                        }
                    }
                }
                .addOnFailureListener {
                    if (!quiet) {
                        _state.value = PlayStoreUpdateState.Unavailable(
                            "Play Store update check unavailable on this install. Check Google Play for updates."
                        )
                    }
                }
        }.onFailure {
            if (!quiet) {
                _state.value = PlayStoreUpdateState.Unavailable("Google Play services unavailable.")
            }
        }
    }

    override fun startFlexibleUpdate(activity: Activity) {
        val info = cachedInfo ?: run {
            checkForUpdate(quiet = false)
            return
        }
        runCatching {
            appUpdateManager.startUpdateFlowForResult(
                info,
                activity,
                AppUpdateOptions.newBuilder(AppUpdateType.FLEXIBLE).build(),
                UPDATE_REQUEST_CODE
            )
        }.onFailure {
            _state.value = PlayStoreUpdateState.Unavailable("Could not launch Play Store update dialog.")
        }
    }

    override fun completeUpdate() {
        runCatching { appUpdateManager.completeUpdate() }
    }

    override fun onResume() {
        runCatching {
            appUpdateManager.appUpdateInfo.addOnSuccessListener { info ->
                cachedInfo = info
                if (info.installStatus() == InstallStatus.DOWNLOADED) {
                    _state.value = PlayStoreUpdateState.ReadyToRestart
                }
            }
        }
    }

    override fun dispose() {
        runCatching { appUpdateManager.unregisterListener(installListener) }
    }

    companion object {
        private const val UPDATE_REQUEST_CODE = 4340
    }
}
