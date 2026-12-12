package flare.client.app.singbox

import android.content.Context
import android.net.ConnectivityManager
import android.net.VpnService
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.util.Log
import flare.client.app.data.SettingsManager
import io.nekohasekai.libbox.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File

object SingBoxManager {

    private const val TAG = "SingBoxManager"
    private var boxService: CommandServer? = null
    private val mutex = Mutex()
    
    @Volatile
    internal var tunPfd: ParcelFileDescriptor? = null
    internal var currentVpnService: VpnService? = null
    internal var lastPermissionError: Boolean = false
    internal var tunInterfaceName: String? = null
    internal var appContext: Context? = null

    internal data class DefaultInterfaceInfo(val name: String, val index: Int, val expensive: Boolean)

    @Volatile
    internal var lastDefaultInterface: DefaultInterfaceInfo? = null

    private val networkCallbacks = HashMap<InterfaceUpdateListener, ConnectivityManager.NetworkCallback>()

    internal fun unregisterNetworkCallback(listener: InterfaceUpdateListener): ConnectivityManager.NetworkCallback? =
        synchronized(networkCallbacks) { networkCallbacks.remove(listener) }

    internal fun registerNetworkCallback(listener: InterfaceUpdateListener, callback: ConnectivityManager.NetworkCallback) =
        synchronized(networkCallbacks) { networkCallbacks[listener] = callback }

    @Volatile
    var isRunning: Boolean = false
        private set

    @Volatile
    var startTime: Long = 0L
        private set

    val isProtected: Boolean
        get() = tunPfd != null

    @Volatile
    var primaryProxyTag: String = "proxy"
        private set

    @Volatile
    var clashSecret: String = ""
        private set

    private var setupDone = false
    private var logFile: File? = null

    internal fun ensureSetup(context: Context) {
        appContext = context.applicationContext
        if (setupDone) return
        try {
            val settings = SettingsManager(context)
            val version =
                    try {
                        Libbox.version()
                    } catch (e: Exception) {
                        "unknown: ${e.message}"
                    }
            Log.i(TAG, "sing-box libbox version: $version")

            val options =
                    SetupOptions().apply {
                        basePath = context.filesDir.absolutePath
                        workingPath = context.filesDir.absolutePath
                        tempPath = context.cacheDir.absolutePath
                        fixAndroidStack = true
                        logMaxLines = 500
                    }
            Libbox.setup(options)

            val lf = File(context.filesDir, "sing-box.log")
            logFile = lf
            val shouldWriteCoreLogs = settings.isCoreLogEnabled && settings.coreLogLevel != "none"
            try {
                if (shouldWriteCoreLogs) {
                    lf.delete()
                }
            } catch (_: Exception) {}
            
            if (shouldWriteCoreLogs) {
                Log.i(TAG, "sing-box log file: ${lf.absolutePath}")
            }

            setupDone = true
            if (flare.client.app.BuildConfig.DEBUG) Log.i(TAG, "Libbox.setup() done")
        } catch (e: Exception) {
            Log.e(TAG, "Libbox.setup() failed: ${e.message}", e)
        }
    }

    suspend fun start(configContent: String, context: Context): Boolean {
        return mutex.withLock {
            ensureSetup(context)
            LocalResolver.init(context)

            currentVpnService = context as? VpnService
            val appContext = context.applicationContext
            val previousTun = tunPfd

            try {
                if (boxService == null) {
                    boxService = createCommandServer(appContext)
                }

                val patchedConfig = patchConfig(configContent, context)

                Log.i(TAG, "Calling startOrReloadService…")
                lastPermissionError = false
                try {
                    boxService?.startOrReloadService(patchedConfig, OverrideOptions())
                    if (flare.client.app.BuildConfig.DEBUG) Log.i(TAG, "startOrReloadService completed")
                } catch (e: Exception) {
                    if (lastPermissionError) {
                        Log.e(TAG, "startOrReloadService failed due to VPN permission")
                        throw Exception("VPN_PERMISSION_MISSING")
                    }
                    Log.e(TAG, "startOrReloadService failed: ${e.message}", e)
                    throw e
                }

                isRunning = true
                startTime = SystemClock.elapsedRealtime()
                // Rebinding the stream to the new clash secret of the reloaded config
                stopTrafficStream()
                startTrafficStream(context)
                if (flare.client.app.BuildConfig.DEBUG) Log.i(TAG, "sing-box started via AAR")
                true
            } catch (e: Exception) {
                isRunning = false
                startTime = 0L
                stopTrafficStream()
                // Releasing only the descriptor created by this attempt, the previous
                // tunnel stays as a blackhole until recovery replaces it
                if (tunPfd !== previousTun) {
                    try {
                        tunPfd?.close()
                    } catch (_: Exception) {}
                    tunPfd = null
                }

                if (e.message == "VPN_PERMISSION_MISSING") {
                    throw e
                }
                Log.e(TAG, "Failed to start sing-box: ${e.message}", e)
                false
            }
        }
    }

    private fun createCommandServer(context: Context): CommandServer {
        val handler = FlareCommandServerHandler(getVpnContext = { currentVpnService ?: context })
        val server = Libbox.newCommandServer(handler, FlarePlatformInterface())
        try {
            server.start()
            if (flare.client.app.BuildConfig.DEBUG) Log.i(TAG, "CommandServer started")
        } catch (e: Exception) {
            Log.e(TAG, "CommandServer.start() failed: ${e.message}", e)
        }
        return server
    }

    fun markCoreLost() {
        isRunning = false
        startTime = 0L
        stopTrafficStream()
    }

    fun validateConfig(configContent: String, context: Context) {
        val secret = java.util.UUID.randomUUID().toString()
        Libbox.checkConfig(
            SingBoxConfigPatcher.patchConfig(configContent, context, logFile?.absolutePath, secret)
        )
    }

    suspend fun stop(owner: VpnService? = null) {
        mutex.withLock {
            if (owner != null && currentVpnService != null && currentVpnService !== owner) {
                Log.w(TAG, "stop ignored, engine already owned by a newer service")
                return@withLock
            }
            try {
                Log.i(TAG, "Stopping sing-box engine...")
                stopTrafficStream()

                withTimeoutOrNull(3000) {
                    boxService?.closeService()
                } ?: Log.w(TAG, "boxService.closeService() timed out, ignoring...")

                Log.i(TAG, "sing-box engine stopped successfully")
            } catch (e: Exception) {
                Log.e(TAG, "Error stopping sing-box: ${e.message}", e)
            } finally {
                isRunning = false
                startTime = 0L
                stopTrafficStream()
                // The core has released its duplicated descriptor, the app descriptor
                // is the last owner keeping the interface alive
                try {
                    tunPfd?.close()
                } catch (_: Exception) {}
                tunPfd = null
                tunInterfaceName = null
            }
            return@withLock
        }
    }

    suspend fun destroy(owner: VpnService? = null) {
        mutex.withLock {
            if (owner != null && currentVpnService != null && currentVpnService !== owner) {
                Log.w(TAG, "destroy ignored, engine already owned by a newer service")
                return@withLock
            }
            stopTrafficStream()

            val bs = boxService
            boxService = null
            currentVpnService = null

            if (bs != null) {
                try {
                    withTimeoutOrNull(3000) {
                        bs.closeService()
                    }
                } catch (_: Exception) {}
                try {
                    bs.close()
                } catch (_: Exception) {}
            }

            try {
                tunPfd?.close()
            } catch (_: Exception) {}
            tunPfd = null
            tunInterfaceName = null
            lastDefaultInterface = null

            isRunning = false
            startTime = 0L
        }
    }

    fun startTrafficStream(context: Context) {
        SingBoxTrafficMonitor.startTrafficStream(context, clashSecret)
    }

    fun stopTrafficStream() {
        SingBoxTrafficMonitor.stopTrafficStream()
    }

    fun getTraffic(callback: (Long, Long) -> Unit) {
        SingBoxTrafficMonitor.getTraffic(callback)
    }

    fun patchConfig(configContent: String, context: Context): String {
        val secret = java.util.UUID.randomUUID().toString()
        val patched = SingBoxConfigPatcher.patchConfig(configContent, context, logFile?.absolutePath, secret)

        val outboundsArr = try { org.json.JSONObject(patched).optJSONArray("outbounds") } catch (e: Exception) { null }
        val tag = SingBoxConfigChainer.findPrimaryProxyTag(outboundsArr ?: org.json.JSONArray())

        clashSecret = secret
        primaryProxyTag = tag
        return patched
    }

    fun getPrimaryOutbound(configJson: String) = SingBoxConfigChainer.getPrimaryOutbound(configJson)

    fun generateChainedConfig(primaryConfig: String, chainedConfigs: List<String>) = SingBoxConfigChainer.generateChainedConfig(primaryConfig, chainedConfigs)

    suspend fun prepareConfigWithChaining(context: Context, baseConfigJson: String, settings: SettingsManager) = SingBoxConfigChainer.prepareConfigWithChaining(context, baseConfigJson, settings)
}
