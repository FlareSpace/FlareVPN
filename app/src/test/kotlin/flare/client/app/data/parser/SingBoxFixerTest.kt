package flare.client.app.data.parser

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SingBoxFixerTest {

    @Test
    fun normalizesRawUtlsClientHelloNames() {
        assertEquals("edge", UtlsFingerprint.normalize("helloedge_106"))
        assertEquals("firefox", UtlsFingerprint.normalize("hellofirefox_120"))
        assertEquals("chrome", UtlsFingerprint.normalize("HelloChrome_120"))
        assertEquals("safari", UtlsFingerprint.normalize("hello_safari_16_0"))
        assertEquals("firefox", UtlsFingerprint.normalize("firefox"))
        assertEquals("chrome", UtlsFingerprint.normalize(""))
        assertEquals("chrome", UtlsFingerprint.normalize("unknown"))
    }

    @Test
    fun fixesFingerprintsAndDnsOutRule() {
        val config = JSONObject(
            """
            {
              "outbounds": [
                {
                  "tag": "proxy",
                  "type": "vless",
                  "server": "example.com",
                  "server_port": 443,
                  "uuid": "00000000-0000-0000-0000-000000000000",
                  "tls": {
                    "enabled": true,
                    "utls": {
                      "enabled": true,
                      "fingerprint": "helloedge_106"
                    }
                  }
                },
                {
                  "tag": "proxy-2",
                  "type": "vless",
                  "server": "example.org",
                  "server_port": 443,
                  "uuid": "00000000-0000-0000-0000-000000000000",
                  "tls": {
                    "enabled": true,
                    "utls": {
                      "enabled": true,
                      "fingerprint": "hellofirefox_120"
                    }
                  }
                },
                {"tag": "direct", "type": "direct"},
                {"tag": "block", "type": "block"}
              ],
              "route": {
                "final": "proxy",
                "rules": [
                  {"port": 53, "outbound": "dns-out"},
                  {"port": 443, "outbound": "missing-outbound"}
                ]
              }
            }
            """.trimIndent()
        )

        val fixed = JSONObject(SingBoxFixer.fixSingBox(config))
        val outbounds = fixed.getJSONArray("outbounds")

        assertEquals(
            "edge",
            outbounds.getJSONObject(0).getJSONObject("tls").getJSONObject("utls").getString("fingerprint")
        )
        assertEquals(
            "firefox",
            outbounds.getJSONObject(1).getJSONObject("tls").getJSONObject("utls").getString("fingerprint")
        )

        val rules = fixed.getJSONObject("route").getJSONArray("rules")
        var dnsHijackFound = false
        for (i in 0 until rules.length()) {
            val rule = rules.getJSONObject(i)
            assertFalse(rule.optString("outbound") == "dns-out")
            assertFalse(rule.optString("outbound") == "missing-outbound")
            if (rule.optString("action") == "hijack-dns" && rule.optInt("port", 0) == 53) {
                dnsHijackFound = true
            }
        }
        assertTrue(dnsHijackFound)
    }
}
