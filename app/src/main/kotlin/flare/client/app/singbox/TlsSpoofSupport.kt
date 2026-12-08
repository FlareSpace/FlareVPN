package flare.client.app.singbox

import android.util.Log
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * TLS spoofing needs CAP_NET_RAW in the process that creates the sockets.
 * Root access alone is not enough because libbox runs inside the app process.
 */
object TlsSpoofSupport {

    private const val TAG = "TlsSpoofSupport"
    private const val CAP_NET_RAW_BIT = 13

    @Volatile
    private var cachedAvailability: Boolean? = null

    fun isAvailable(): Boolean {
        cachedAvailability?.let { return it }
        return synchronized(this) {
            cachedAvailability?.let { return it }
            val hasRoot = canExecuteAsRoot()
            val hasRawCapability = hasNetRawCapability()
            val available = hasRoot && hasRawCapability
            Log.i(
                TAG,
                "TLS spoof availability: root=$hasRoot, capNetRaw=$hasRawCapability, enabled=$available"
            )
            cachedAvailability = available
            available
        }
    }

    fun invalidate() {
        cachedAvailability = null
    }

    private fun canExecuteAsRoot(): Boolean {
        return try {
            val process = ProcessBuilder("su", "-c", "id")
                .redirectErrorStream(true)
                .start()
            if (!process.waitFor(2, TimeUnit.SECONDS)) {
                process.destroyForcibly()
                return false
            }
            val output = process.inputStream.bufferedReader().readText()
            process.exitValue() == 0 && output.contains("uid=0")
        } catch (e: Exception) {
            Log.d(TAG, "Root check failed: ${e.message}")
            false
        }
    }

    private fun hasNetRawCapability(): Boolean {
        return try {
            val capabilityLine = File("/proc/self/status").useLines { lines ->
                lines.firstOrNull { it.startsWith("CapEff:") }
            } ?: return false
            val mask = capabilityLine.substringAfter(':').trim().toLong(16)
            mask and (1L shl CAP_NET_RAW_BIT) != 0L
        } catch (e: Exception) {
            Log.d(TAG, "Capability check failed: ${e.message}")
            false
        }
    }
}
