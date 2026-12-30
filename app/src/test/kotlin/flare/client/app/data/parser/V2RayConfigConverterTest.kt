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

    @Test
    fun convertsWrappedConfigWithTcpFragmentLoopbacksAndPortRanges() {
        val wrapped = """
            {
              "name": "Auto",
              "config": {
                "dns": {
                  "servers": ["1.1.1.1", "8.8.8.8"],
                  "queryStrategy": "UseIPv4"
                },
                "routing": {
                  "rules": [
                    { "type": "field", "ruleTag": "STAGE_AI", "inboundTag": ["lb-ai"], "balancerTag": "AUTO" },
                    { "type": "field", "ruleTag": "STAGE_SD", "inboundTag": ["lb-sd"], "balancerTag": "CSD" },
                    { "type": "field", "port": "6881-6889,6969", "outboundTag": "block" },
                    { "type": "field", "domain": ["domain:example.org"], "outboundTag": "lb-sd" },
                    { "type": "field", "network": "tcp,udp", "balancerTag": "AUTO" }
                  ],
                  "balancers": [
                    { "tag": "AUTO", "selector": ["proxy"], "fallbackTag": "lb-sd" },
                    { "tag": "CSD", "selector": ["csd"] },
                    { "tag": "FAST", "selector": ["csd"], "fallbackTag": "lb-ai" }
                  ]
                },
                "outbounds": [
                  {
                    "tag": "proxy",
                    "protocol": "vless",
                    "settings": {
                      "vnext": [
                        {
                          "address": "192.0.2.10",
                          "port": 443,
                          "users": [{ "id": "11111111-1111-1111-1111-111111111111", "encryption": "none" }]
                        }
                      ]
                    },
                    "streamSettings": {
                      "network": "grpc",
                      "grpcSettings": { "serviceName": "cdn.v2.AssetSync" },
                      "security": "reality",
                      "realitySettings": { "serverName": "example.org", "publicKey": "AQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQE", "fingerprint": "ios" },
                      "finalmask": {
                        "tcp": [{ "type": "fragment", "settings": { "packets": "tlshello", "length": "3-5", "delay": "10-20", "maxSplit": "3-6" } }]
                      }
                    }
                  },
                  {
                    "tag": "csd",
                    "protocol": "vless",
                    "settings": {
                      "vnext": [
                        {
                          "address": "192.0.2.20",
                          "port": 443,
                          "users": [{ "id": "11111111-1111-1111-1111-111111111111", "encryption": "none", "flow": "xtls-rprx-vision" }]
                        }
                      ]
                    },
                    "streamSettings": {
                      "network": "tcp",
                      "security": "reality",
                      "realitySettings": { "serverName": "example.org", "publicKey": "AQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQE", "fingerprint": "chrome" },
                      "finalmask": {
                        "tcp": [{ "type": "fragment", "settings": { "packets": "1-3" } }]
                      }
                    }
                  },
                  {
                    "tag": "my-proxy-alt",
                    "protocol": "vless",
                    "settings": {
                      "vnext": [
                        {
                          "address": "192.0.2.30",
                          "port": 443,
                          "users": [{ "id": "11111111-1111-1111-1111-111111111111", "encryption": "none" }]
                        }
                      ]
                    },
                    "streamSettings": {
                      "network": "tcp",
                      "security": "tls",
                      "tlsSettings": { "serverName": "example.org" },
                      "finalmask": {
                        "tcp": [{ "type": "header-custom" }]
                      }
                    }
                  },
                  { "tag": "direct", "protocol": "freedom" },
                  { "tag": "block", "protocol": "blackhole" },
                  { "tag": "lb-sd", "protocol": "loopback", "settings": { "inboundTag": "lb-sd" } },
                  { "tag": "lb-ai", "protocol": "loopback", "settings": { "inboundTag": "lb-ai" } }
                ],
                "burstObservatory": {
                  "pingConfig": { "destination": "https://www.gstatic.com/generate_204" }
                }
              }
            }
        """.trimIndent()

        val converted = JSONObject(V2RayConfigConverter.convertIfNeeded(wrapped))
        val outbounds = converted.getJSONArray("outbounds")
        val byTag = (0 until outbounds.length()).associate {
            val ob = outbounds.getJSONObject(it)
            ob.getString("tag") to ob
        }

        assertFalse(byTag.containsKey("lb-sd"))
        assertFalse(byTag.containsKey("lb-ai"))
        assertTrue(byTag.getValue("proxy").getJSONObject("tls").optBoolean("fragment"))
        assertFalse(byTag.getValue("csd").getJSONObject("tls").optBoolean("fragment"))
        assertFalse(byTag.getValue("my-proxy-alt").getJSONObject("tls").optBoolean("fragment"))

        val auto = byTag.getValue("AUTO")
        assertEquals("urltest", auto.getString("type"))
        assertEquals("https://www.gstatic.com/generate_204", auto.getString("url"))
        assertEquals(listOf("proxy", "csd"), auto.getJSONArray("outbounds").let { arr -> (0 until arr.length()).map { arr.getString(it) } })

        val fast = byTag.getValue("FAST")
        assertEquals(listOf("csd", "proxy"), fast.getJSONArray("outbounds").let { arr -> (0 until arr.length()).map { arr.getString(it) } })

        val rules = converted.getJSONObject("route").getJSONArray("rules")
        val ruleList = (0 until rules.length()).map { rules.getJSONObject(it) }
        assertTrue(ruleList.none { it.has("inbound") })
        assertTrue(ruleList.any { it.optJSONArray("domain_suffix")?.optString(0) == "example.org" && it.optString("outbound") == "CSD" })
        assertTrue(ruleList.any { it.optJSONArray("port_range")?.optString(0) == "6881:6889" })
    }
}
