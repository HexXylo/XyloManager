package frb.xylo.manager.ui.viewmodel

import android.app.AppOpsManager
import android.app.ForegroundServiceStartNotAllowedException
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.wifi.WifiManager
import android.os.Build
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import androidx.annotation.RequiresApi
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.topjohnwu.superuser.Shell
import frb.xylo.adb.AdbPairingService
import frb.xylo.adb.util.AdbEnvironment
import frb.xylo.api.Xylo
import frb.xylo.api.XyloCommandSession
import frb.xylo.api.XyloInfo
import frb.xylo.api.core.XyloSettings
import frb.xylo.api.core.Starter
import frb.xylo.manager.adb.AdbStarter
import frb.xylo.manager.adb.AdbStarter.stopTcp
import frb.xylo.manager.adb.AdbStateInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext

class ActivateViewModel : ViewModel() {

    companion object {
        const val TAG = "AdbViewModel"
        const val ACTIVATE_FAILED = -1
        const val ACTIVATE_PROCESS = 0
        const val ACTIVATE_SUCCESS = 1

    }

    var activateStatus by mutableStateOf<ActivateStatus>(run {
        if (Xylo.pingBinder() && Xylo.getXyloInfo().isNeedUpdate()) {
            ActivateStatus.Updating(Xylo.getXyloInfo())
        }
        ActivateStatus.Disable
    })
        private set

    var xyloInfo by mutableStateOf(XyloInfo())
        private set

    var isShizukuActive by mutableStateOf(
        Xylo.getShizukuService() != null
    )
        private set

    fun setShizukuIntercept(enable: Boolean) {
        viewModelScope.launch(Dispatchers.Main) {
            isShizukuActive = enable
            Xylo.enableShizukuService(enable)
        }
    }

    fun checkShizukuIntercept() {
        viewModelScope.launch(Dispatchers.Main) {
            isShizukuActive = Xylo.pingBinder() && Xylo.getShizukuService() != null
        }
    }

    var isNotificationEnabled by mutableStateOf(false)
        private set

    var devSettings by mutableStateOf(false)
        private set

    fun setLaunchDevSettings(launch: Boolean) {
        viewModelScope.launch(Dispatchers.Main) {
            devSettings = launch
        }
    }

    var tryActivate by mutableStateOf(false)
        private set

    fun setTryToActivate(activate: Boolean) {
        viewModelScope.launch(Dispatchers.Main) {
            tryActivate = activate
        }
    }


    sealed class ActivateStatus {
        object Disable : ActivateStatus()
        object NeedExtraStep : ActivateStatus()
        class Updating(val xyloInfo: XyloInfo) : ActivateStatus()
        class Running(val xyloInfo: XyloInfo) : ActivateStatus()
    }

    fun xyloObserve(): Flow<ActivateStatus> = callbackFlow {
        if (Xylo.pingBinder()) {
            Log.i("XyloManagerBinder", "binderHasReceived")
            val xyloInfo = Xylo.getXyloInfo()
            when {
                xyloInfo.isNeedUpdate() -> {
                    trySend(ActivateStatus.Updating(xyloInfo))
                    setTryToActivate(true)
                    Xylo.newProcess(
                        XyloCommandSession.getQuickCmd(
                            Starter.internalCommand,
                            true,
                            false
                        ),
                        null,
                        null
                    )
                }

                xyloInfo.isRunning() -> {
                    trySend(ActivateStatus.Running(xyloInfo))
                }

                xyloInfo.isNeedExtraStep() -> {
                    trySend(ActivateStatus.NeedExtraStep)
                }
            }
        }
        val receivedListener = Xylo.OnBinderReceivedListener {
            Log.i("XyloManagerBinder", "onBinderReceived")
            val xyloInfo = Xylo.getXyloInfo()
            when {
                xyloInfo.isRunning() -> {
                    trySend(ActivateStatus.Running(xyloInfo))
                }

                xyloInfo.isNeedExtraStep() -> {
                    trySend(ActivateStatus.NeedExtraStep)
                }
            }
        }
        val deadListener = Xylo.OnBinderDeadListener {
            Log.i("XyloManagerBinder", "onBinderDead")
            trySend(ActivateStatus.Disable)
        }
        Xylo.addBinderReceivedListener(receivedListener)
        Xylo.addBinderDeadListener(deadListener)
        awaitClose {
            Xylo.removeBinderReceivedListener(receivedListener)
            Xylo.removeBinderDeadListener(deadListener)
        }
    }

    init {
        viewModelScope.launch {
            xyloObserve().collect { status ->
                val isStillUpdating =
                    status is ActivateStatus.Disable && activateStatus is ActivateStatus.Updating
                xyloInfo = when (status) {
                    is ActivateStatus.Running -> {
                        checkShizukuIntercept()
                        status.xyloInfo
                    }

                    is ActivateStatus.Updating -> {
                        status.xyloInfo
                    }

                    else -> {
                        if (isStillUpdating) {
                            (activateStatus as ActivateStatus.Updating).xyloInfo
                        } else {
                            XyloInfo()
                        }
                    }
                }
                if (isStillUpdating) return@collect
                Log.i("XyloManagerBinder", "status: $status")
                activateStatus = status
                setTryToActivate(false)
            }
        }
    }

    fun startRoot(result: (Int) -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                if (tryActivate) return@launch result(ACTIVATE_PROCESS)
                setTryToActivate(true)

                if (!Shell.getShell().isRoot) {
                    Shell.getCachedShell()?.close()
                    result(ACTIVATE_FAILED)
                    return@launch
                }

                Shell.cmd(Starter.internalCommand).submit {
                    if (it.isSuccess) {
                        XyloSettings.setLastLaunchMode(XyloSettings.LaunchMethod.ROOT)
                        result(ACTIVATE_SUCCESS)
                    } else {
                        result(ACTIVATE_FAILED)
                    }
                    Shell.getCachedShell()?.close()
                }
            }.onFailure {
                it.printStackTrace()
                result(ACTIVATE_FAILED)
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.R)
    fun updateNotificationState(context: Context) {
        viewModelScope.launch {
            isNotificationEnabled = checkNotificationEnabled(context)
        }
    }

    @RequiresApi(Build.VERSION_CODES.R)
    suspend fun startAdbWireless(
        context: Context, result: (AdbStateInfo) -> Unit = {}
    ) = withContext(Dispatchers.IO) {
        if (AdbEnvironment.isWifiRequired() && !isWifiEnabled(context)) return@withContext requestEnableWifi(
            context
        )
        if (tryActivate) return@withContext result(AdbStateInfo.Process("Trying to activate"))
        setTryToActivate(true)

        AdbStarter.startAdbWireless(context, result)
    }

    suspend fun startAdbTcp(
        context: Context, result: (AdbStateInfo) -> Unit = {}
    ) = withContext(Dispatchers.IO) {
        if (tryActivate) return@withContext result(AdbStateInfo.Process("Trying to activate"))
        setTryToActivate(true)

        val tcpPort = AdbEnvironment.getAdbTcpPort()

        AdbStarter.startAdbClient(context, tcpPort, result)
    }

    suspend fun stopAdbTcp(
        context: Context, result: (AdbStateInfo) -> Unit = {}
    ) = withContext(Dispatchers.IO) {
        if (tryActivate) return@withContext result(AdbStateInfo.Process("Trying to activate"))
        setTryToActivate(true)

        val tcpPort = AdbEnvironment.getAdbTcpPort()
        if (tcpPort > 0 && !XyloSettings.getTcpMode()) {
            stopTcp(context, tcpPort)
        }
    }

    fun isWifiEnabled(context: Context): Boolean {
        val wifiManager =
            context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        return wifiManager.isWifiEnabled
    }

    fun requestEnableWifi(context: Context) {
        val intent = Intent(Settings.ACTION_WIFI_SETTINGS).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_NO_HISTORY or
                    Intent.FLAG_ACTIVITY_CLEAR_TASK or
                    Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
        }
        context.startActivity(intent)
    }


    @RequiresApi(Build.VERSION_CODES.R)
    fun startPairingService(context: Context) = runBlocking(Dispatchers.IO) {
        if (!isNotificationEnabled) return@runBlocking
        setLaunchDevSettings(true)

        val intent = AdbPairingService.startIntent(context)
        try {
            context.startForegroundService(intent)
        } catch (e: Throwable) {
            Log.e("XyloManager", "startForegroundService", e)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                && e is ForegroundServiceStartNotAllowedException
            ) {
                val mode = context.getSystemService(AppOpsManager::class.java)
                    .noteOpNoThrow(
                        "android:start_foreground",
                        android.os.Process.myUid(),
                        context.packageName,
                        null,
                        null
                    )
                if (mode == AppOpsManager.MODE_ERRORED) {
                    Toast.makeText(
                        context,
                        "OP_START_FOREGROUND is denied. What are you doing?",
                        Toast.LENGTH_LONG
                    ).show()
                }
                context.startService(intent)
            }
        }
    }


    /**
     * Cek notifikasi aktif atau tidak
     */
    @RequiresApi(Build.VERSION_CODES.R)
    private fun checkNotificationEnabled(context: Context): Boolean {
        val nm = context.getSystemService(NotificationManager::class.java)
        val channel = nm.getNotificationChannel(AdbPairingService.NOTIFICATION_CHANNEL)
        return nm.areNotificationsEnabled() &&
                (channel == null || channel.importance != NotificationManager.IMPORTANCE_NONE)
    }
}