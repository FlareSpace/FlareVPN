package flare.client.app.data.parser

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class V2RayConfigConverterTest {

    @Test
    fun convertsDnsOutRuleToHijackDnsAndNormalizesFingerprint() {
        val xray = JSONObject(
            """
            {
              "outbounds": [
                {
                  "protocol": "vless",
                  "tag": "proxy",
                  "settings": {
                    "vnext": [
                      {
                        "address": "example.com",
                        "port": 443,
                        "users": [
                          {
                            "id": "00000000-0000-0000-0000-000000000000",
                            "encryption": "none"
                          }
                        ]
                      }
                    ]
                  },
                  "streamSettings": {
                    "network": "tcp",
                    "security": "tls",
                    "tlsSettings": {
                      "serverName": "example.com",
                      "fingerprint": "helloedge_106"
                    }
                  }
                }
              ],
              "routing": {
                "rules": [
                  {
                    "type": "field",
                    "port": "53",
                    "outboundTag": "dns-out"
                  }
                ]
              }
            }
            """.trimIndent()
        )

        val converted = JSONObject(V2RayConfigConverter.convertV2RayToSingBox(xray))

        val outbounds = converted.getJSONArray("outbounds")
        assertEquals(
            "edge",
            outbounds.getJSONObject(0).getJSONObject("tls").getJSONObject("utls").getString("fingerprint")
        )

        val rules = converted.getJSONObject("route").getJSONArray("rules")
        var convertedDnsRuleFound = false
        for (i in 0 until rules.length()) {
            val rule = rules.getJSONObject(i)
            assertFalse(rule.optString("outbound") == "dns-out")
            val port = rule.opt("port")
            if (rule.optString("action") == "hijack-dns" && port is org.json.JSONArray &&
                (0 until port.length()).any { port.optInt(it) == 53 }
            ) {
                convertedDnsRuleFound = true
            }
        }
        assertTrue(convertedDnsRuleFound)
    }
}
