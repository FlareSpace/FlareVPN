package flare.client.app.data.parser

import android.util.Log
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

object SingBoxFixer {

    fun fixSingBox(obj: JSONObject): String {
        val route = obj.optJSONObject("route") ?: JSONObject().also { obj.put("route", it) }
        
        if (obj.has("rule_set")) {
            val ruleSets = obj.optJSONArray("rule_set")
            if (!route.has("rule_set")) {
                route.put("rule_set", ruleSets)
                Log.d("SingBoxFixer", "Moved rule_set from root to route")
            }
            obj.remove("rule_set")
        }

        if (obj.has("rule-set")) {
            val ruleSets = obj.optJSONArray("rule-set")
            if (!route.has("rule_set")) {
                route.put("rule_set", ruleSets)
                Log.d("SingBoxFixer", "Moved rule-set from root to route as rule_set")
            }
            obj.remove("rule-set")
        }

        if (route.has("rule-set")) {
            val ruleSets = route.optJSONArray("rule-set")
            if (!route.has("rule_set")) {
                route.put("rule_set", ruleSets)
                Log.d("SingBoxFixer", "Renamed rule-set to rule_set inside route")
            }
            route.remove("rule-set")
        }

        obj.optJSONArray("inbounds")?.let { inbs ->
            for (i in 0 until inbs.length()) {
                inbs.optJSONObject(i)?.takeIf { it.optString("type") == "tun" }?.apply {
                    put("auto_route", true)
                    put("strict_route", true)
                    remove("dns_hijack")
                    
                    remove("sniff")
                    remove("sniff_override_destination")
                    val mapping = optString("udp_mapping")
                    if (mapping.isNotEmpty() && mapping != "endpoint_independent" && mapping != "address_dependent" && mapping != "address_and_port_dependent") {
                        remove("udp_mapping")
                    }
                    remove("udp_nat_max")
                }
            }
        }

        val dns = obj.optJSONObject("dns") ?: JSONObject().also { obj.put("dns", it) }
        val dnsServers = dns.optJSONArray("servers")
        val rcodeServersMap = mutableMapOf<String, String>()
        if (dnsServers != null) {
            val migratedServers = JSONArray()
            for (i in 0 until dnsServers.length()) {
                val server = dnsServers.get(i)
                val processedServer = when (server) {
                    is JSONObject -> {
                        val address = server.optString("address", "")
                        if (address.contains("+local://")) {
                            server.put("address", address.replace("+local://", "://"))
                            if (!server.has("detour")) {
                                server.put("detour", "direct")
                            }
                        }
                        server
                    }
                    is String -> {
                        if (server.contains("+local://")) {
                            server.replace("+local://", "://")
                        } else {
                            server
                        }
                    }
                    else -> server
                }
                
                if (processedServer is JSONObject) {
                    val address = processedServer.optString("address", "")
                    if (address.startsWith("rcode://", ignoreCase = true)) {
                        val tag = processedServer.optString("tag", "")
                        if (tag.isNotEmpty()) {
                            val rcode = address.substring(8).uppercase(Locale.ROOT)
                            val finalRcode = when (rcode) {
                                "SUCCESS" -> "NOERROR"
                                "NOERROR" -> "NOERROR"
                                "NXDOMAIN" -> "NXDOMAIN"
                                "REFUSED" -> "REFUSED"
                                "SERVFAIL" -> "SERVFAIL"
                                "FORMERR" -> "FORMERR"
                                "NOTIMP" -> "NOTIMP"
                                else -> "NOERROR"
                            }
                            rcodeServersMap[tag] = finalRcode
                        }
                        continue
                    }
                } else if (processedServer is String) {
                    if (processedServer.startsWith("rcode://", ignoreCase = true)) {
                        continue
                    }
                }
                
                val migrated = DnsConverter.migrateDnsServer(processedServer)
                if (migrated != null) {
                    migratedServers.put(migrated)
                } else {
                    migratedServers.put(processedServer)
                }
            }
            dns.put("servers", migratedServers)
        }
        if (!dns.has("strategy")) {
            dns.put("strategy", "prefer_ipv4")
        }
        dns.remove("independent_cache")
        dns.put("optimistic", true)

        val dnsRules = dns.optJSONArray("rules") ?: JSONArray().also { dns.put("rules", it) }
        if (rcodeServersMap.isNotEmpty()) {
            for (i in 0 until dnsRules.length()) {
                val rule = dnsRules.optJSONObject(i) ?: continue
                val targetServer = rule.optString("server", "")
                if (targetServer.isNotEmpty() && rcodeServersMap.containsKey(targetServer)) {
                    val rcode = rcodeServersMap[targetServer] ?: "NOERROR"
                    rule.remove("server")
                    rule.put("action", "predefined")
                    rule.put("rcode", rcode)
                }
            }
        }
        val dnsRulesStr = dnsRules.toString()

        val outbounds = obj.optJSONArray("outbounds")
        var directDnsTag: String? = null
        if (outbounds != null) {
            val proxyDomainsSet = linkedSetOf<String>()
            for (i in 0 until outbounds.length()) {
                val ob = outbounds.optJSONObject(i) ?: continue
                val type = ob.optString("type", "")
                if (type == "vless") {
                    var flow = ob.optString("flow", "")
                    if (flow == "null") {
                        flow = ""
                        ob.put("flow", flow)
                    }
                    if (flow == "xtls-rprx-vision-udp443") {
                        ob.put("flow", "xtls-rprx-vision")
                        ob.put("packet_encoding", "xudp")
                    }
                    val pe = ob.optString("packet_encoding", "")
                    if (pe.isNotEmpty() && pe != "xudp" && pe != "packetaddr") {
                        ob.put("packet_encoding", "xudp")
                    }
                }
                val utls = ob.optJSONObject("tls")?.optJSONObject("utls")
                if (utls != null) {
                    val rawFingerprint = utls.optString("fingerprint", "")
                    if (rawFingerprint.isNotEmpty()) {
                        val normalizedFingerprint = UtlsFingerprint.normalize(rawFingerprint)
                        if (normalizedFingerprint != rawFingerprint) {
                            utls.put("fingerprint", normalizedFingerprint)
                            Log.d(
                                "SingBoxFixer",
                                "Normalized uTLS fingerprint '$rawFingerprint' -> '$normalizedFingerprint' for outbound '${ob.optString("tag")}'"
                            )
                        }
                    }
                }
                val server = ob.optString("server", "")
                if (server.isNotEmpty() && !server[0].isDigit() && !dnsRulesStr.contains(server)) {
                    proxyDomainsSet.add(server)
                }
            }
            directDnsTag = DnsConverter.computeRouteDomainResolver(obj)
            if (directDnsTag != null) {
                for (i in 0 until outbounds.length()) {
                    val ob = outbounds.optJSONObject(i) ?: continue
                    val server = ob.optString("server", "")
                    if (server.isNotEmpty() && !isIpAddress(server) && !ob.has("domain_resolver")) {
                        ob.put("domain_resolver", directDnsTag)
                    }
                }
            }
            val proxyDomains = JSONArray()
            proxyDomainsSet.forEach { proxyDomains.put(it) }
            if (proxyDomains.length() > 0 && directDnsTag != null) {
                val newDnsRules = JSONArray()
                newDnsRules.put(
                    JSONObject().apply {
                        put("domain", proxyDomains)
                        put("server", directDnsTag)
                    }
                )
                for (i in 0 until dnsRules.length()) newDnsRules.put(dnsRules.get(i))
                dns.put("rules", newDnsRules)
            }
        }
        if (directDnsTag != null && !route.has("default_domain_resolver")) {
            route.put("default_domain_resolver", directDnsTag)
        }
        DnsConverter.sanitizeDnsServerReferences(obj)

        
        DnsConverter.fixDnsRemoteDetour(obj)

        if (!route.has("auto_detect_interface")) {
            route.put("auto_detect_interface", true)
        }
        val rules = route.optJSONArray("rules") ?: JSONArray().also { route.put("rules", it) }

        
        
        val actionRulesFromOriginal = JSONArray()
        val regularRules = JSONArray()
        for (i in 0 until rules.length()) {
            val rule = rules.optJSONObject(i) ?: continue
            val action = rule.optString("action", "")
            if (action == "hijack-dns") continue  
            if (action.isNotEmpty()) {
                actionRulesFromOriginal.put(rule)  
            } else {
                regularRules.put(rule)
            }
        }

        
        sanitizeProtocolFields(regularRules)

        val newRules = JSONArray()
        
        newRules.put(JSONObject().apply { put("protocol", "dns"); put("action", "hijack-dns") })
        newRules.put(JSONObject().apply { put("port", 53); put("action", "hijack-dns") })
        
        var hasSniff = false
        for (i in 0 until actionRulesFromOriginal.length()) {
            val r = actionRulesFromOriginal.optJSONObject(i) ?: continue
            if (r.optString("action") == "sniff") { hasSniff = true; break }
        }
        if (!hasSniff) newRules.put(JSONObject().apply { put("action", "sniff") })
        
        for (i in 0 until actionRulesFromOriginal.length()) {
            val r = actionRulesFromOriginal.optJSONObject(i) ?: continue
            if (r.optString("action") != "sniff") newRules.put(r)
        }
        
        for (i in 0 until regularRules.length()) newRules.put(regularRules.opt(i))

        val sanitizedRules = sanitizeOutboundReferences(obj, route, newRules)
        route.put("rules", sanitizedRules)

        val extraPrivateRules = JSONArray()
        for (i in 0 until sanitizedRules.length()) {
            val rule = sanitizedRules.optJSONObject(i) ?: continue
            val ruleSetTags = JSONArray()
            val geosite = rule.optJSONArray("geosite")
            if (geosite != null) {
                for (j in 0 until geosite.length()) {
                    val tag = migrateLegacyRuleSet(route, "geosite", geosite.optString(j))
                    if (tag != null) ruleSetTags.put(tag)
                }
                rule.remove("geosite")
            }
            val geoip = rule.optJSONArray("geoip")
            if (geoip != null) {
                var hasPrivate = false
                var hasOtherGeoip = false
                for (j in 0 until geoip.length()) {
                    val value = geoip.optString(j)
                    if (value.equals("private", ignoreCase = true)) {
                        hasPrivate = true
                        continue
                    }
                    hasOtherGeoip = true
                    val tag = migrateLegacyRuleSet(route, "geoip", value)
                    if (tag != null) ruleSetTags.put(tag)
                }
                rule.remove("geoip")
                if (hasPrivate && !hasOtherGeoip) {
                    rule.put("ip_is_private", true)
                } else if (hasPrivate) {
                    extraPrivateRules.put(
                        JSONObject().apply {
                            put("ip_is_private", true)
                            val outbound = rule.optString("outbound", "")
                            if (outbound.isNotEmpty()) put("outbound", outbound)
                            val action = rule.optString("action", "")
                            if (action.isNotEmpty()) put("action", action)
                        }
                    )
                }
            }
            if (ruleSetTags.length() > 0) {
                val existing = rule.optJSONArray("rule_set") ?: JSONArray()
                for (j in 0 until ruleSetTags.length()) existing.put(ruleSetTags.get(j))
                rule.put("rule_set", existing)
            }
        }
        for (i in 0 until extraPrivateRules.length()) {
            sanitizedRules.put(extraPrivateRules.opt(i))
        }

        for (i in 0 until dnsRules.length()) {
            val rule = dnsRules.optJSONObject(i) ?: continue
            val geosite = rule.optJSONArray("geosite") ?: continue
            val ruleSetTags = JSONArray()
            for (j in 0 until geosite.length()) {
                val tag = migrateLegacyRuleSet(route, "geosite", geosite.optString(j))
                if (tag != null) ruleSetTags.put(tag)
            }
            rule.remove("geosite")
            if (ruleSetTags.length() > 0) {
                val existing = rule.optJSONArray("rule_set") ?: JSONArray()
                for (j in 0 until ruleSetTags.length()) existing.put(ruleSetTags.get(j))
                rule.put("rule_set", existing)
            }
        }

        return obj.toString(2).replace("\\/", "/")
    }

    private fun sanitizeOutboundReferences(
        obj: JSONObject,
        route: JSONObject,
        rules: JSONArray
    ): JSONArray {
        val outbounds = obj.optJSONArray("outbounds") ?: return rules
        val knownTags = mutableSetOf<String>()
        val outboundTypes = mutableMapOf<String, String>()
        for (i in 0 until outbounds.length()) {
            val tag = outbounds.optJSONObject(i)?.optString("tag", "") ?: ""
            if (tag.isEmpty()) continue
            knownTags.add(tag)
            outboundTypes[tag] = outbounds.optJSONObject(i)?.optString("type", "") ?: ""
        }
        obj.optJSONArray("endpoints")?.let { endpoints ->
            for (i in 0 until endpoints.length()) {
                endpoints.optJSONObject(i)?.optString("tag", "")
                    ?.takeIf { it.isNotEmpty() }
                    ?.let { knownTags.add(it) }
            }
        }

        val sanitized = JSONArray()
        for (i in 0 until rules.length()) {
            val rule = rules.optJSONObject(i) ?: continue
            val outbound = rule.optString("outbound", "")
            if (outbound.isEmpty()) {
                sanitized.put(rule)
                continue
            }
            val pointsToDnsOutbound = outbound == "dns-out" ||
                (outbound == "dns" && (outbound !in knownTags || outboundTypes[outbound] == "dns"))
            if (pointsToDnsOutbound) {
                rule.remove("outbound")
                val action = rule.optString("action", "")
                if (action.isEmpty() || action == "route") {
                    rule.put("action", "hijack-dns")
                }
                sanitized.put(rule)
                Log.d("SingBoxFixer", "Converted rule outbound '$outbound' to action hijack-dns")
                continue
            }
            if (outbound !in knownTags) {
                Log.w("SingBoxFixer", "Dropping rule with unknown outbound '$outbound'")
                continue
            }
            sanitized.put(rule)
        }

        val finalTag = route.optString("final", "")
        if (finalTag.isNotEmpty() && finalTag !in knownTags) {
            val fallback = OutboundConverter.findPrimaryProxyTag(outbounds)
            val newFinal = if (fallback in knownTags) fallback else "direct"
            route.put("final", newFinal)
            Log.w("SingBoxFixer", "Replaced unknown final outbound '$finalTag' with '$newFinal'")
        }

        return sanitized
    }

    private fun sanitizeProtocolFields(rules: JSONArray) {
        for (i in 0 until rules.length()) {
            val rule = rules.optJSONObject(i) ?: continue
            val proto = rule.optJSONArray("protocol") ?: continue
            val fixed = JSONArray()
            var changed = false
            for (j in 0 until proto.length()) {
                val s = proto.optString(j, "")
                if (s.startsWith("[") && s.endsWith("]")) {
                    
                    try {
                        val inner = JSONArray(s)
                        for (k in 0 until inner.length()) {
                            val v = inner.optString(k, "")
                            if (v.isNotEmpty()) fixed.put(v)
                        }
                        changed = true
                    } catch (_: Exception) {
                        fixed.put(s)
                    }
                } else if (s.isNotEmpty()) {
                    fixed.put(s)
                }
            }
            if (changed) rule.put("protocol", fixed)
        }
    }

    private fun migrateLegacyRuleSet(route: JSONObject, kind: String, rawValue: String): String? {
        val definition = LegacyRuleSetConverter.resolve(kind, rawValue) ?: return null
        LegacyRuleSetConverter.ensureDefinition(route, definition)
        Log.d("SingBoxFixer", "Migrated legacy $kind '$rawValue' to rule_set '${definition.tag}'")
        return definition.tag
    }

    private fun isIpAddress(host: String): Boolean {
        if (host.isEmpty()) return false
        if (host.count { it == ':' } >= 2) return true
        val parts = host.split(".")
        return parts.size == 4 && parts.all { part ->
            part.toIntOrNull()?.let { it in 0..255 } == true
        }
    }
}
