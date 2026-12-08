package flare.client.app.data.parser

import java.util.Locale

/**
 * Normalizes uTLS fingerprint names coming from third-party configs.
 *
 * Some generators export the raw uTLS ClientHelloID names (for example
 * "helloedge_106" or "hellofirefox_120") instead of the short names
 * understood by sing-box. sing-box rejects anything outside its small
 * supported list, so map such values back to a supported fingerprint.
 */
object UtlsFingerprint {

    private val supported = listOf(
        "chrome",
        "firefox",
        "edge",
        "safari",
        "360",
        "qq",
        "ios",
        "android",
        "randomized",
        "random"
    )

    fun normalize(raw: String?): String {
        val value = raw?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (value.isEmpty()) return "chrome"
        if (value in supported) return value

        var candidate = value
        if (candidate.startsWith("hello")) {
            candidate = candidate.removePrefix("hello")
        }
        candidate = candidate.trim('_', '-').replace('-', '_')
        if (candidate.isEmpty()) return "chrome"

        for (fingerprint in supported) {
            if (candidate == fingerprint || candidate.startsWith("${fingerprint}_")) {
                return fingerprint
            }
        }

        // Last resort: names like "edge106" / "firefox120" without a separator.
        for (fingerprint in supported) {
            if (candidate.startsWith(fingerprint)) {
                return fingerprint
            }
        }

        return "chrome"
    }
}
