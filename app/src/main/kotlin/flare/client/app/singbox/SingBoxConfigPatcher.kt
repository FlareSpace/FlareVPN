package flare.client.app.singbox

import android.content.Context
import android.util.Log
import flare.client.app.data.SettingsManager
import flare.client.app.data.parser.DnsConverter
import flare.client.app.data.parser.LegacyRuleSetConverter
import flare.client.app.data.parser.UtlsFingerprint
import flare.client.app.data.parser.V2RayConfigConverter
import flare.client.app.data.routing.CustomRoutingStore
import flare.client.app.data.routing.OUTBOUND_BLOCK
import flare.client.app.data.routing.OUTBOUND_PROXY
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

object SingBoxConfigPatcher {

    private const val TAG = "SingBoxConfigPatcher"

    private val ruleSetMagic = byteArrayOf('S'.code.toByte(), 'R'.code.toByte(), 'S'.code.toByte())

    private val ruleSetHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    fun patchConfig(
        configContent: String,
        context: Context,
        logFilePath: String?,
        clashSecret: String
    ): String {
        val settings = SettingsManager(context)
        var patchedConfig =
            if (logFilePath != null) {
                injectLogOutput(configContent, logFilePath, settings)
            } else configContent

        return injectAdvancedSettings(patchedConfig, context, clashSecret)
    }

    private fun injectLogOutput(configJson: String, logFilePath: String, settings: SettingsManager): String {
        return try {
            val obj = JSONObject(configJson)
            val log = obj.optJSONObject("log") ?: JSONObject()
            
            val level = settings.coreLogLevel
            if (settings.isCoreLogEnabled && level != "none") {
                log.put("disabled", false)
                log.put("level", level)
                log.put("output", logFilePath)
            } else {
                log.put("disabled", true)
                log.remove("level")
                log.remove("output")
            }
            
            obj.put("log", log)
            obj.toString().replace("\\/", "/")
        } catch (e: Exception) {
            Log.w(TAG, "injectLogOutput failed (non-fatal): ${e.message}")
            configJson
        }
    }

    private fun injectAdvancedSettings(configJson: String, context: Context, clashSecret: String): String {
        return try {
            val settings = SettingsManager(context)
            val obj = JSONObject(configJson)

            sanitizeOutboundTags(obj)

            run {
                val route = obj.optJSONObject("route")
                val ruleSets = route?.optJSONArray("rule_set")
                if (ruleSets != null) {
                    val filesDir = context.filesDir.absolutePath
                    for (i in 0 until ruleSets.length()) {
                        val rs = ruleSets.optJSONObject(i) ?: continue
                        val path = rs.optString("path", "")
                        if (path.isNotEmpty() && !path.startsWith("/") && !path.startsWith("http")) {
                            rs.put("path", "$filesDir/$path")
                        }
                        if (rs.optString("type") == "remote") {
                            val initialPath = rs.optString("initial_path", "")
                            if (initialPath.isEmpty()) {
                                val tag = rs.optString("tag", "")
                                val fallbackFile = java.io.File(filesDir, "$tag.srs")
                                if (fallbackFile.exists()) {
                                    rs.put("initial_path", fallbackFile.absolutePath)
                                }
                            } else if (!initialPath.startsWith("/")) {
                                rs.put("initial_path", "$filesDir/$initialPath")
                            }
                        }
                    }
                }
            }

            val experimental = obj.optJSONObject("experimental") ?: JSONObject().also { obj.put("experimental", it) }
            val clashApi = experimental.optJSONObject("clash_api") ?: JSONObject().also { experimental.put("clash_api", it) }
            clashApi.put("external_controller", "127.0.0.1:9092")
            if (clashSecret.isNotEmpty()) {
                clashApi.put("secret", clashSecret)
            }
            val cacheFile = experimental.optJSONObject("cache_file") ?: JSONObject().also { experimental.put("cache_file", it) }
            cacheFile.put("enabled", true)
            if (!cacheFile.has("path") || cacheFile.optString("path").isBlank()) {
                cacheFile.put("path", java.io.File(context.filesDir, "sing_box_cache.db").absolutePath)
            }
            cacheFile.put("store_dns", true)
            // Preserving FakeIP mappings across reloads, cached answers would
            // otherwise outlive the new core store
            cacheFile.put("store_fakeip", true)

            val outboundsArr = obj.optJSONArray("outbounds") ?: JSONArray()
            val primaryProxyTag = SingBoxConfigChainer.findPrimaryProxyTag(outboundsArr)

            run {
                val dns = obj.optJSONObject("dns")
                if (dns != null) {
                    dns.remove("independent_cache")
                    dns.put("optimistic", true)
                    dns.put("timeout", "4s")
                }
                val servers = dns?.optJSONArray("servers")
                val outbounds = obj.optJSONArray("outbounds")
                if (dns != null && servers != null && outbounds != null) {
                    val hasProxyOutbound = (0 until outbounds.length()).any {
                        outbounds.optJSONObject(it)?.optString("tag") == "proxy"
                    }
                    if (!hasProxyOutbound) {
                        val realProxyTag = SingBoxConfigChainer.findPrimaryProxyTag(outbounds)
                        if (realProxyTag != "proxy") {
                            Log.i(TAG, "injectAdvancedSettings: fixing dns-remote detour 'proxy' → '$realProxyTag'")
                            for (i in 0 until servers.length()) {
                                val server = servers.optJSONObject(i) ?: continue
                                if (server.optString("detour") == "proxy") {
                                    server.put("detour", realProxyTag)
                                }
                            }
                        }
                    }
                }
            }

            if (settings.isSplitTunnelingEnabled && settings.splitTunnelingSites.isNotEmpty()) {
                val modeSites = settings.splitTunnelingModeSites
                val sites = settings.splitTunnelingSites.toList()
                val domainsToAdd = sites.toHashSet()
                val route = obj.optJSONObject("route")
                if (route != null) {
                    val rules = route.optJSONArray("rules") ?: JSONArray().also { route.put("rules", it) }

                    val proxyTag = SingBoxConfigChainer.findPrimaryProxyTag(obj.optJSONArray("outbounds") ?: JSONArray())
                    val targetOutbound = if (modeSites == "whitelist") proxyTag else "direct"

                    val actionRules = JSONArray()
                    val routingRules = mutableListOf<JSONObject>()
                    for (i in 0 until rules.length()) {
                        val rule = rules.optJSONObject(i) ?: continue
                        if (rule.has("action")) actionRules.put(rule)
                        else routingRules.add(rule)
                    }

                    var merged = false
                    for (rule in routingRules) {
                        val ruleOutbound = rule.optString("outbound", "")
                        val hasDomainField = rule.has("domain_suffix") || rule.has("domain")
                        
                        val isPureDomainRule = hasDomainField &&
                            !rule.has("rule_set") && !rule.has("ip_is_private") &&
                            !rule.has("port") && !rule.has("network") && !rule.has("process_name")
                        if (ruleOutbound == targetOutbound && isPureDomainRule) {
                            val existing = rule.optJSONArray("domain_suffix") ?: JSONArray()
                            val existingSet = (0 until existing.length()).map { existing.optString(it) }.toSet()
                            domainsToAdd.forEach { if (it !in existingSet) existing.put(it) }
                            rule.put("domain_suffix", existing)
                            
                            if (rule.has("domain") && !rule.has("domain_suffix")) {
                                rule.put("domain_suffix", existing)
                            }
                            merged = true
                            Log.i(TAG, "injectAdvancedSettings: merged sites into existing '$targetOutbound' rule")
                            break
                        }
                    }

                    if (!merged) {
                        val siteRule = JSONObject().apply {
                            put("domain_suffix", JSONArray().also { sites.forEach(it::put) })
                            put("outbound", targetOutbound)
                        }
                        routingRules.add(0, siteRule)
                        Log.i(TAG, "injectAdvancedSettings: created new '$targetOutbound' domain rule")
                    }

                    route.put("final", if (modeSites == "whitelist") "direct" else proxyTag)

                    val newRules = JSONArray()
                    for (i in 0 until actionRules.length()) newRules.put(actionRules.opt(i))
                    routingRules.forEach { newRules.put(it) }
                    route.put("rules", newRules)

                    val dns = obj.optJSONObject("dns")
                    if (dns != null) {
                        val dnsDirectTag = DnsConverter.ensureDirectDnsTag(obj)
                        val dnsRemoteTag = if (modeSites == "whitelist") {
                            DnsConverter.findRemoteDnsTag(obj, proxyTag)
                                ?: DnsConverter.ensureRemoteDnsTag(obj, proxyTag)
                        } else null
                        val dnsRules = dns.optJSONArray("rules") ?: JSONArray().also { dns.put("rules", it) }
                        val domainsArray = JSONArray().also { sites.forEach(it::put) }
                        val dnsRule = JSONObject().apply {
                            put("domain_suffix", domainsArray)
                            put("server", dnsRemoteTag ?: dnsDirectTag)
                        }
                        
                        val newDnsRules = JSONArray()
                        var dnsInserted = false
                        for (i in 0 until dnsRules.length()) {
                            val dr = dnsRules.optJSONObject(i) ?: continue
                            newDnsRules.put(dr)
                            if (!dnsInserted) {
                                newDnsRules.put(dnsRule)
                                dnsInserted = true
                            }
                        }
                        if (!dnsInserted) newDnsRules.put(dnsRule)
                        dns.put("rules", newDnsRules)
                    }

                    Log.i(TAG, "injectAdvancedSettings: sites split tunneling done, mode=$modeSites, proxyTag=$proxyTag, merged=$merged, sites=$sites")
                }
            }
 
            val routingByRules = settings.routingMode == "rules"

            if (routingByRules) {
                injectCustomRouting(obj, settings, context)
            }

            if (routingByRules && settings.isRoutingMainEnabled) {
                val mode = settings.routingMainMode
                val route = obj.optJSONObject("route")
                if (route != null) {
                    val rules = route.optJSONArray("rules") ?: JSONArray().also { route.put("rules", it) }
                    val proxyTag = SingBoxConfigChainer.findPrimaryProxyTag(obj.optJSONArray("outbounds") ?: JSONArray())
                    val targetOutbound = when (mode) {
                        "proxy" -> proxyTag
                        "block" -> "block"
                        else -> "direct"
                    }
                    injectOrUpdateRuleSet(rules, route, "geoip-ru", targetOutbound, "geoip-ru.srs", context)
                    injectOrUpdateRuleSet(rules, route, "geosite-ru", targetOutbound, "geosite-ru.srs", context)
                    Log.i(TAG, "injectAdvancedSettings: Main routing, mode=$mode, target=$targetOutbound")
                }
            }

            if (routingByRules && settings.isRoutingGlobalEnabled) {
                val mode = settings.routingGlobalMode
                val route = obj.optJSONObject("route")
                if (route != null) {
                    val rules = route.optJSONArray("rules") ?: JSONArray().also { route.put("rules", it) }
                    val proxyTag = SingBoxConfigChainer.findPrimaryProxyTag(obj.optJSONArray("outbounds") ?: JSONArray())
                    val targetOutbound = when (mode) {
                        "proxy" -> proxyTag
                        "block" -> "block"
                        else -> "direct"
                    }
                    injectOrUpdateRuleSet(rules, route, "geosite-global", targetOutbound, "geosite-global.srs", context)
                    Log.i(TAG, "injectAdvancedSettings: Global routing, mode=$mode, target=$targetOutbound")
                }
            }

            if (routingByRules && settings.isRoutingMediaEnabled) {
                val mode = settings.routingMediaMode
                val route = obj.optJSONObject("route")
                if (route != null) {
                    val rules = route.optJSONArray("rules") ?: JSONArray().also { route.put("rules", it) }
                    val proxyTag = SingBoxConfigChainer.findPrimaryProxyTag(obj.optJSONArray("outbounds") ?: JSONArray())
                    val targetOutbound = when (mode) {
                        "proxy" -> proxyTag
                        "block" -> "block"
                        else -> "direct"
                    }
                    
                    listOf("youtube", "netflix", "twitch", "disney").forEach { tag ->
                        injectOrUpdateRuleSet(rules, route, "geosite-$tag", targetOutbound, "geosite-$tag.srs", context)
                    }
                    Log.i(TAG, "injectAdvancedSettings: Media routing, mode=$mode, target=$targetOutbound")
                }
            }

            if (routingByRules && settings.isRoutingSocialEnabled) {
                val mode = settings.routingSocialMode
                val route = obj.optJSONObject("route")
                if (route != null) {
                    val rules = route.optJSONArray("rules") ?: JSONArray().also { route.put("rules", it) }
                    val proxyTag = SingBoxConfigChainer.findPrimaryProxyTag(obj.optJSONArray("outbounds") ?: JSONArray())
                    val targetOutbound = when (mode) {
                        "proxy" -> proxyTag
                        "block" -> "block"
                        else -> "direct"
                    }
                    
                    listOf("telegram", "facebook", "instagram", "twitter", "tiktok").forEach { tag ->
                        injectOrUpdateRuleSet(rules, route, "geosite-$tag", targetOutbound, "geosite-$tag.srs", context)
                    }
                    Log.i(TAG, "injectAdvancedSettings: Social routing, mode=$mode, target=$targetOutbound")
                }
            }

            if (routingByRules && settings.isRoutingAdsEnabled) {
                val mode = settings.routingAdsMode
                val route = obj.optJSONObject("route")
                if (route != null) {
                    val rules = route.optJSONArray("rules") ?: JSONArray().also { route.put("rules", it) }
                    val proxyTag = SingBoxConfigChainer.findPrimaryProxyTag(obj.optJSONArray("outbounds") ?: JSONArray())
                    val targetOutbound = when (mode) {
                        "proxy" -> proxyTag
                        "block" -> "block"
                        else -> "direct"
                    }
                    injectOrUpdateRuleSet(rules, route, "geosite-ads", targetOutbound, "geosite-ads.srs", context)
                    Log.i(TAG, "injectAdvancedSettings: Ads routing, mode=$mode, target=$targetOutbound")
                }
            }

            if (routingByRules && settings.isRoutingCnEnabled) {
                val mode = settings.routingCnMode
                val route = obj.optJSONObject("route")
                if (route != null) {
                    val rules = route.optJSONArray("rules") ?: JSONArray().also { route.put("rules", it) }
                    val proxyTag = SingBoxConfigChainer.findPrimaryProxyTag(obj.optJSONArray("outbounds") ?: JSONArray())
                    val targetOutbound = when (mode) {
                        "proxy" -> proxyTag
                        "block" -> "block"
                        else -> "direct"
                    }
                    injectOrUpdateRuleSet(rules, route, "geoip-cn", targetOutbound, "geoip-cn.srs", context)
                    injectOrUpdateRuleSet(rules, route, "geosite-cn", targetOutbound, "geosite-cn.srs", context)
                    Log.i(TAG, "injectAdvancedSettings: CN routing, mode=$mode, target=$targetOutbound")
                }
            }

            val modeRoute = obj.optJSONObject("route")
            if (modeRoute != null) {
                if (settings.isRoutingLanBypassEnabled) {
                    val lanRules = modeRoute.optJSONArray("rules") ?: JSONArray().also { modeRoute.put("rules", it) }
                    injectOrUpdatePrivateIpRule(lanRules, "direct")
                    Log.i(TAG, "injectAdvancedSettings: LAN bypass enabled")
                }

                // Site split tunneling owns the final outbound, so the global mode must not override it
                val splitSitesActive = settings.isSplitTunnelingEnabled && settings.splitTunnelingSites.isNotEmpty()
                if (!splitSitesActive) {
                    when (settings.routingMode) {
                        "global" -> {
                            val proxyTag = SingBoxConfigChainer.findPrimaryProxyTag(obj.optJSONArray("outbounds") ?: JSONArray())
                            modeRoute.put("final", proxyTag)
                            Log.i(TAG, "injectAdvancedSettings: routing mode global, final=$proxyTag")
                        }
                        "direct" -> {
                            modeRoute.put("final", "direct")
                            Log.i(TAG, "injectAdvancedSettings: routing mode direct")
                        }
                    }
                }
            }

            if (settings.isTlsSpoofEnabled) {
                val domain = settings.tlsSpoofDomain.trim()
                val method = settings.tlsSpoofMethod.trim()
                if (domain.isEmpty()) {
                    Log.w(TAG, "injectAdvancedSettings: TLS Spoof skipped, domain is empty")
                } else if (!TlsSpoofSupport.isAvailable()) {
                    Log.w(
                        TAG,
                        "injectAdvancedSettings: TLS Spoof skipped, root and CAP_NET_RAW are required"
                    )
                } else {
                    val route = obj.optJSONObject("route")
                    val rules = route?.optJSONArray("rules")
                    val sniffIndex = rules?.let { array ->
                        (0 until array.length()).firstOrNull { index ->
                            array.optJSONObject(index)?.optString("action") == "sniff"
                        }
                    }
                    if (route == null || rules == null) {
                        Log.w(TAG, "injectAdvancedSettings: TLS Spoof skipped, route rules are missing")
                    } else if (sniffIndex == null) {
                        Log.w(TAG, "injectAdvancedSettings: TLS Spoof skipped, sniff rule is missing")
                    } else {
                        val spoofRule = JSONObject().apply {
                            put("action", "route-options")
                            put("tls_spoof", domain)
                            if (method.isNotEmpty()) put("tls_spoof_method", method)
                            put("protocol", JSONArray().put("tls"))
                        }
                        val newRules = JSONArray()
                        for (i in 0 until rules.length()) {
                            newRules.put(rules.opt(i))
                            if (i == sniffIndex) newRules.put(spoofRule)
                        }
                        route.put("rules", newRules)
                        Log.i(
                            TAG,
                            "injectAdvancedSettings: TLS Spoof injected after sniff, domain=$domain"
                        )
                    }
                }
            }

            val fingerprint = settings.fingerprint
            if (fingerprint != "auto") {
                val outbounds = obj.optJSONArray("outbounds")
                if (outbounds != null) {
                    for (i in 0 until outbounds.length()) {
                        val ob = outbounds.optJSONObject(i) ?: continue
                        
                        val type = ob.optString("type")
                        if (type == "hysteria" || type == "hysteria2" || type == "tuic") {
                            continue
                        }
                        
                        val tls = ob.optJSONObject("tls")
                        if (tls != null) {
                            var utls = tls.optJSONObject("utls")
                            if (utls == null) {
                                utls = JSONObject().apply { put("enabled", true) }
                                tls.put("utls", utls)
                            } else {
                                utls.put("enabled", true)
                            }
                            utls.put("fingerprint", fingerprint)
                            Log.i(TAG, "injectAdvancedSettings: set utls fingerprint to $fingerprint for outbound '${ob.optString("tag")}'")
                        }
                    }
                }
            }

            sanitizeUtlsFingerprints(obj)

            val primaryDnsUrl = resolveDnsUrl(settings.remoteDnsMode, settings.remoteDnsType, settings.remoteDnsUrl)
            val isParallelDns = settings.isParallelDnsEnabled
            val secondaryDnsUrl = if (isParallelDns) {
                var sec = resolveDnsUrl(settings.secondaryRemoteDnsMode, settings.secondaryRemoteDnsType, settings.secondaryRemoteDnsUrl)
                if (sec.isBlank() || sec == primaryDnsUrl) {
                    sec = if (primaryDnsUrl.contains("google")) "https://1.1.1.1/dns-query" else "https://dns.google/dns-query"
                }
                sec
            } else ""

            val dnsObj = obj.optJSONObject("dns")
            if (dnsObj != null) {
                val servers = dnsObj.optJSONArray("servers") ?: JSONArray().also { dnsObj.put("servers", it) }
                val remoteDnsTag = DnsConverter.findRemoteDnsTag(obj, primaryProxyTag)
                    ?: DnsConverter.ensureRemoteDnsTag(obj, primaryProxyTag)
                val hasPrimaryProxy = outboundsArr.let { outbounds ->
                    (0 until outbounds.length()).any {
                        outbounds.optJSONObject(it)?.optString("tag") == primaryProxyTag
                    }
                }

                fun configureRemoteServer(tag: String, url: String) {
                    for (i in 0 until servers.length()) {
                        val server = servers.optJSONObject(i) ?: continue
                        if (server.optString("tag") != tag) continue
                        server.remove("type")
                        server.remove("server")
                        server.remove("server_port")
                        server.remove("path")
                        server.remove("responses")
                        server.put("address", url)
                        if (hasPrimaryProxy) server.put("detour", primaryProxyTag) else server.remove("detour")
                        V2RayConfigConverter.migrateDnsServerObject(server)
                        return
                    }
                }

                if (primaryDnsUrl.isNotBlank()) {
                    configureRemoteServer(remoteDnsTag, primaryDnsUrl)
                    Log.i(TAG, "injectAdvancedSettings: overridden $remoteDnsTag address to $primaryDnsUrl")
                } else {
                    for (i in 0 until servers.length()) {
                        val server = servers.optJSONObject(i) ?: continue
                        if (server.optString("tag") != remoteDnsTag) continue
                        val currentType = server.optString("type", "")
                        val currentServer = server.optString("server", "")
                        if ((currentType == "udp" || currentType == "tcp") && currentServer.isNotBlank()) {
                            server.remove("type")
                            server.remove("server")
                            server.remove("server_port")
                            server.remove("path")
                            server.remove("responses")
                            server.put("address", "https://$currentServer/dns-query")
                            V2RayConfigConverter.migrateDnsServerObject(server)
                            Log.i(TAG, "injectAdvancedSettings: converted auto $remoteDnsTag to DoH")
                        }
                        break
                    }
                }

                if (isParallelDns && secondaryDnsUrl.isNotBlank()) {
                    val secondaryTag = DnsConverter.findSecondaryDnsTag(obj, remoteDnsTag, primaryProxyTag)
                        ?: DnsConverter.ensureSecondaryDnsTag(obj, primaryProxyTag)
                    configureRemoteServer(secondaryTag, secondaryDnsUrl)
                    Log.i(TAG, "injectAdvancedSettings: overridden $secondaryTag address to $secondaryDnsUrl")
                } else {
                    for (i in servers.length() - 1 downTo 0) {
                        if (servers.optJSONObject(i)?.optString("tag") == DnsConverter.SECONDARY_DNS_TAG) {
                            servers.remove(i)
                        }
                    }
                }

                val routeResolverTag = DnsConverter.computeRouteDomainResolver(obj)
                if (routeResolverTag != null) {
                    val secondaryResolverTag = DnsConverter.findSecondaryDnsTag(obj, remoteDnsTag, primaryProxyTag)
                    for (i in 0 until servers.length()) {
                        val server = servers.optJSONObject(i) ?: continue
                        val tag = server.optString("tag")
                        if ((tag == remoteDnsTag || tag == secondaryResolverTag) && !server.has("domain_resolver")) {
                            server.put("domain_resolver", routeResolverTag)
                        }
                    }
                    obj.optJSONObject("route")?.put("default_domain_resolver", routeResolverTag)
                }

                if (settings.isRemoteDnsStrictlyTun) {
                    dnsObj.put("final", remoteDnsTag)
                    Log.i(TAG, "injectAdvancedSettings: applied strictly TUN mode for DNS (final = $remoteDnsTag)")
                }
                DnsConverter.sanitizeDnsServerReferences(obj)
            }

            val mtuValue = settings.mtu.toIntOrNull() ?: 1500
            val stackValue = settings.tunStack.ifBlank { "gvisor" }
            val fakeIpEnabled = settings.isFakeIpEnabled
            obj.optJSONObject("route")?.put("auto_detect_interface", true)
            val inbounds = obj.optJSONArray("inbounds")
            if (inbounds != null) {
                for (i in 0 until inbounds.length()) {
                    val inb = inbounds.optJSONObject(i) ?: continue
                    if (inb.optString("type") == "tun") {
                        inb.put("mtu", mtuValue)
                        inb.put("stack", stackValue)
                        inb.put("dns_mode", "hijack")
                        Log.i(
                                TAG,
                                "injectAdvancedSettings: set TUN mtu=$mtuValue, stack=$stackValue, dns_mode=hijack"
                        )
                        break
                    }
                }
            }

            if (fakeIpEnabled) {
                val dns = obj.optJSONObject("dns")
                if (dns != null) {
                    dns.put("reverse_mapping", true)
                    val servers =
                            dns.optJSONArray("servers")
                                    ?: JSONArray().also { dns.put("servers", it) }

                    var hasFakeIp = false
                    for (i in 0 until servers.length()) {
                        if (servers.optJSONObject(i)?.optString("tag") == "dns-fakeip") {
                            hasFakeIp = true
                            break
                        }
                    }
                    if (!hasFakeIp) {
                        servers.put(
                                JSONObject().apply {
                                    put("type", "fakeip")
                                    put("tag", "dns-fakeip")
                                    put("inet4_range", "198.18.0.0/15")
                                    put("inet6_range", "fc00::/18")
                                }
                        )
                        Log.i(TAG, "injectAdvancedSettings: added dns-fakeip server")
                    }

                    val dnsRules =
                            dns.optJSONArray("rules") ?: JSONArray().also { dns.put("rules", it) }
                    var hasQueryTypeRule = false
                    for (i in 0 until dnsRules.length()) {
                        val r = dnsRules.optJSONObject(i) ?: continue
                        val qt = r.optJSONArray("query_type")
                        if (qt != null && r.optString("server") == "dns-fakeip") {
                            hasQueryTypeRule = true
                            break
                        }
                    }
                    if (!hasQueryTypeRule) {
                        dnsRules.put(
                                JSONObject().apply {
                                    put("query_type", JSONArray().put("A").put("AAAA"))
                                    put("server", "dns-fakeip")
                                }
                        )
                        Log.i(TAG, "injectAdvancedSettings: added fakeip query_type DNS rule")
                    }
                } else {
                    Log.w(
                            TAG,
                            "injectAdvancedSettings: no dns section found, skipping fakeip injection"
                    )
                }
            }

            if (dnsObj != null) {
                val parallelRemoteTag = DnsConverter.findRemoteDnsTag(obj, primaryProxyTag)
                    ?: DnsConverter.ensureRemoteDnsTag(obj, primaryProxyTag)
                val dnsRules = dnsObj.optJSONArray("rules") ?: JSONArray().also { dnsObj.put("rules", it) }
                val filteredRules = JSONArray()
                for (i in 0 until dnsRules.length()) {
                    val r = dnsRules.optJSONObject(i) ?: continue
                    val tag = r.optString("tag")
                    val mr = r.optString("match_response")
                    if (tag == "resp_primary" || tag == "resp_secondary" || mr == "resp_primary" || mr == "resp_secondary") {
                        continue
                    }
                    if (r.optString("server") == parallelRemoteTag) {
                        r.put("remove_client_subnet", true)
                    }
                    filteredRules.put(r)
                }

                if (isParallelDns && secondaryDnsUrl.isNotBlank()) {
                    val parallelSecondaryTag = DnsConverter.findSecondaryDnsTag(obj, parallelRemoteTag, primaryProxyTag)
                        ?: DnsConverter.ensureSecondaryDnsTag(obj, primaryProxyTag)
                    filteredRules.put(
                        JSONObject().apply {
                            put("action", "evaluate")
                            put("server", parallelRemoteTag)
                            put("tag", "resp_primary")
                            put("remove_client_subnet", true)
                        }
                    )
                    filteredRules.put(
                        JSONObject().apply {
                            put("action", "evaluate")
                            put("server", parallelSecondaryTag)
                            put("tag", "resp_secondary")
                            put("remove_client_subnet", true)
                        }
                    )
                    filteredRules.put(
                        JSONObject().apply {
                            put("match_response", "resp_primary")
                            put("action", "respond")
                            put("race", true)
                        }
                    )
                    filteredRules.put(
                        JSONObject().apply {
                            put("match_response", "resp_secondary")
                            put("action", "respond")
                            put("race", true)
                        }
                    )
                    Log.i(TAG, "injectAdvancedSettings: injected Parallel DNS race rules ($parallelRemoteTag vs $parallelSecondaryTag)")
                }
                dnsObj.put("rules", filteredRules)
            }

            val outbounds = obj.optJSONArray("outbounds") ?: JSONArray()

            val isChromeParrotEnabled = settings.isChromeParrotEnabled
            for (i in 0 until outbounds.length()) {
                val ob = outbounds.optJSONObject(i) ?: continue
                val type = ob.optString("type")
                if (type == "hysteria2") {
                    if (!isChromeParrotEnabled) {
                        ob.put("disable_chrome_parrot", true)
                        Log.i(TAG, "injectAdvancedSettings: set disable_chrome_parrot for '${ob.optString("tag")}'")
                    } else {
                        ob.remove("disable_chrome_parrot")
                        Log.i(TAG, "injectAdvancedSettings: enabled chrome_parrot for '${ob.optString("tag")}'")
                    }
                }
                if (type != "urltest" && type != "selector" && type != "direct" && type != "block" && type != "dns") {
                    if (!ob.has("connect_timeout")) {
                        ob.put("connect_timeout", "5s")
                        Log.i(TAG, "injectAdvancedSettings: set connect_timeout to 5s for outbound '${ob.optString("tag")}'")
                    }
                }
            }

            if (settings.isFragmentationEnabled) {
                val intervalMs = settings.fragmentInterval.trim().toIntOrNull() ?: 10
                for (i in 0 until outbounds.length()) {
                    val ob = outbounds.optJSONObject(i) ?: continue
                    val tls = ob.optJSONObject("tls")
                    if (tls != null) {
                        tls.put("fragment", true)
                        tls.put("record_fragment", true)

                        if (settings.packetType != "disabled") {
                            tls.put("fragment_fallback_delay", "${intervalMs}ms")
                        }
                        
                        Log.i(TAG, "injectAdvancedSettings: fragment injected on '${ob.optString("tag")}'")
                    }
                }
            }

            if (settings.isMuxEnabled) {
                val maxStreams = settings.muxMaxStreams.toIntOrNull()?.coerceIn(1, 128) ?: 8
                val protocol = settings.muxProtocol.ifBlank { "smux" }
                val padding = settings.muxPadding

                for (i in 0 until outbounds.length()) {
                    val ob = outbounds.optJSONObject(i) ?: continue
                    val type = ob.optString("type")
                    if (type == "direct" || type == "block" || type == "dns" || type == "urltest" || type == "selector") continue
                    if (type == "hysteria" || type == "hysteria2") continue

                    val flow = ob.optString("flow", "")
                    val hasReality = ob.optJSONObject("tls")?.has("reality") ?: false

                    if (flow.contains("vision") || hasReality) {
                        continue
                    }

                    ob.put(
                            "multiplex",
                            JSONObject().apply {
                                put("enabled", true)
                                put("protocol", protocol)
                                put("max_connections", 4)
                                put("min_streams", 4)
                                put("max_streams", maxStreams)
                                if (protocol == "smux") {
                                    put("padding", padding)
                                }
                            }
                    )
                    Log.i(
                            TAG,
                            "injectAdvancedSettings: mux injected on '${ob.optString("tag")}' " +
                                    "(protocol=$protocol, max_streams=$maxStreams, padding=$padding)"
                    )
                }
            }

            cacheRemoteRuleSets(obj, context)

            sanitizeRouteOutboundReferences(obj)

            obj.toString().replace("\\/", "/")
        } catch (e: Exception) {
            Log.e(TAG, "injectAdvancedSettings failed: ${e.message}", e)
            configJson
        }
    }

    private fun sanitizeOutboundTags(obj: JSONObject) {
        val outbounds = obj.optJSONArray("outbounds") ?: return
        val seenTags = mutableSetOf<String>()

        for (i in 0 until outbounds.length()) {
            val outbound = outbounds.optJSONObject(i) ?: continue
            val tag = outbound.optString("tag", "")
            if (tag.isEmpty()) continue

            if (seenTags.contains(tag)) {
                var counter = 1
                var newTag = "${tag}_$counter"
                while (seenTags.contains(newTag)) {
                    counter++
                    newTag = "${tag}_$counter"
                }
                outbound.put("tag", newTag)
                Log.w(TAG, "Sanitizer: Duplicate tag found '$tag', renamed to '$newTag'")
                seenTags.add(newTag)
            } else {
                seenTags.add(tag)
            }
        }
    }

    private fun sanitizeUtlsFingerprints(obj: JSONObject) {
        val outbounds = obj.optJSONArray("outbounds") ?: return
        for (i in 0 until outbounds.length()) {
            val outbound = outbounds.optJSONObject(i) ?: continue
            val utls = outbound.optJSONObject("tls")?.optJSONObject("utls") ?: continue
            val rawFingerprint = utls.optString("fingerprint", "")
            if (rawFingerprint.isEmpty()) continue
            val normalized = UtlsFingerprint.normalize(rawFingerprint)
            if (normalized != rawFingerprint) {
                utls.put("fingerprint", normalized)
                Log.i(
                    TAG,
                    "Sanitizer: normalized uTLS fingerprint '$rawFingerprint' -> '$normalized' for '${outbound.optString("tag")}'"
                )
            }
        }
    }

    private fun sanitizeRouteOutboundReferences(obj: JSONObject) {
        val outbounds = obj.optJSONArray("outbounds") ?: JSONArray()
        val knownTags = mutableSetOf<String>()
        val outboundTypes = mutableMapOf<String, String>()
        for (i in 0 until outbounds.length()) {
            val outbound = outbounds.optJSONObject(i) ?: continue
            val tag = outbound.optString("tag", "")
            if (tag.isEmpty()) continue
            knownTags.add(tag)
            outboundTypes[tag] = outbound.optString("type", "")
        }
        obj.optJSONArray("endpoints")?.let { endpoints ->
            for (i in 0 until endpoints.length()) {
                endpoints.optJSONObject(i)?.optString("tag", "")
                    ?.takeIf { it.isNotEmpty() }
                    ?.let { knownTags.add(it) }
            }
        }

        for (i in 0 until outbounds.length()) {
            val outbound = outbounds.optJSONObject(i) ?: continue
            val detour = outbound.optString("detour", "")
            if (detour.isNotEmpty() && detour !in knownTags) {
                outbound.remove("detour")
                Log.w(TAG, "Sanitizer: removed unknown detour '$detour' from '${outbound.optString("tag")}'")
            }
            val type = outbound.optString("type")
            if (type != "selector" && type != "urltest") continue
            val members = outbound.optJSONArray("outbounds") ?: continue
            val valid = JSONArray()
            val seenMembers = mutableSetOf<String>()
            for (j in 0 until members.length()) {
                val member = members.optString(j, "")
                if (member in knownTags && seenMembers.add(member)) valid.put(member)
            }
            if (valid.length() == 0) {
                val fallback = SingBoxConfigChainer.findPrimaryProxyTag(outbounds)
                if (fallback in knownTags && fallback != outbound.optString("tag")) {
                    valid.put(fallback)
                } else if ("direct" in knownTags) {
                    valid.put("direct")
                }
            }
            if (valid.length() != members.length()) {
                outbound.put("outbounds", valid)
                Log.w(TAG, "Sanitizer: removed unknown members from '$type' '${outbound.optString("tag")}'")
            }
        }

        val primaryProxyTag = SingBoxConfigChainer.findPrimaryProxyTag(outbounds)
        obj.optJSONObject("dns")?.optJSONArray("servers")?.let { servers ->
            for (i in 0 until servers.length()) {
                val server = servers.optJSONObject(i) ?: continue
                val detour = server.optString("detour", "")
                if (detour.isEmpty() || detour in knownTags) continue
                val serverTag = server.optString("tag")
                if (primaryProxyTag in knownTags && primaryProxyTag != serverTag) {
                    server.put("detour", primaryProxyTag)
                    Log.w(TAG, "Sanitizer: replaced unknown DNS detour '$detour' with '$primaryProxyTag'")
                } else {
                    server.remove("detour")
                    Log.w(TAG, "Sanitizer: removed unknown DNS detour '$detour' from '$serverTag'")
                }
            }
        }

        val route = obj.optJSONObject("route") ?: return
        val rules = route.optJSONArray("rules") ?: JSONArray()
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
                Log.i(TAG, "Sanitizer: converted rule outbound '$outbound' to action hijack-dns")
                continue
            }
            if (outbound !in knownTags) {
                Log.w(TAG, "Sanitizer: dropping rule with unknown outbound '$outbound'")
                continue
            }
            sanitized.put(rule)
        }
        route.put("rules", sanitized)

        val finalTag = route.optString("final", "")
        if (finalTag.isNotEmpty() && finalTag !in knownTags && knownTags.isNotEmpty()) {
            val newFinal = when {
                primaryProxyTag in knownTags -> primaryProxyTag
                "direct" in knownTags -> "direct"
                else -> finalTag
            }
            if (newFinal != finalTag) {
                route.put("final", newFinal)
                Log.w(TAG, "Sanitizer: replaced unknown final outbound '$finalTag' with '$newFinal'")
            }
        }
    }

    private fun findActionRulesCount(rules: JSONArray): Int {
        var count = 0
        for (i in 0 until rules.length()) {
            val rule = rules.optJSONObject(i) ?: continue
            if (rule.has("action")) count++ else break
        }
        return count
    }

    private fun injectCustomRouting(obj: JSONObject, settings: SettingsManager, context: Context) {
        val config = CustomRoutingStore.load(settings)
        val hasGroups = config.groups.any { !it.isEmpty }
        val hasRuleSets = config.ruleSets.any { it.enabled }
        if (!hasGroups && !hasRuleSets) return

        val route = obj.optJSONObject("route") ?: return
        val rules = route.optJSONArray("rules") ?: JSONArray().also { route.put("rules", it) }
        val proxyTag = SingBoxConfigChainer.findPrimaryProxyTag(obj.optJSONArray("outbounds") ?: JSONArray())

        val customRules = mutableListOf<JSONObject>()

        for (group in config.groups) {
            if (group.isEmpty) continue
            val domains = group.domains.filter { it.isNotBlank() }
            val ips = group.ips.filter { it.isNotBlank() }
            if (domains.isEmpty() && ips.isEmpty()) continue
            customRules += JSONObject().apply {
                if (domains.isNotEmpty()) put("domain_suffix", JSONArray(domains))
                if (ips.isNotEmpty()) put("ip_cidr", JSONArray(ips))
                put("outbound", resolveCustomOutbound(group.outbound, proxyTag))
            }
            Log.i(TAG, "injectCustomRouting: group=${group.outbound}, domains=${domains.size}, ips=${ips.size}")
        }

        for (ruleSet in config.ruleSets) {
            if (!ruleSet.enabled) continue
            val file = File(context.filesDir, ruleSet.fileName)
            if (!file.exists() || file.length() == 0L) {
                Log.w(TAG, "injectCustomRouting: missing file for '${ruleSet.name}' (${ruleSet.fileName})")
                continue
            }
            ensureCustomRuleSetDef(route, ruleSet.ruleTag, file)
            customRules += JSONObject().apply {
                put("rule_set", JSONArray().put(ruleSet.ruleTag))
                put("outbound", resolveCustomOutbound(ruleSet.outbound, proxyTag))
            }
            Log.i(TAG, "injectCustomRouting: rule set '${ruleSet.name}' → ${ruleSet.outbound}")
        }

        insertRulesAfterActions(rules, customRules)
    }

    private fun resolveCustomOutbound(outbound: String, proxyTag: String): String = when (outbound) {
        OUTBOUND_PROXY -> proxyTag
        OUTBOUND_BLOCK -> "block"
        else -> "direct"
    }

    private fun ensureCustomRuleSetDef(route: JSONObject, tag: String, file: File) {
        val ruleSets = route.optJSONArray("rule_set") ?: JSONArray().also { route.put("rule_set", it) }
        for (i in 0 until ruleSets.length()) {
            if (ruleSets.optJSONObject(i)?.optString("tag") == tag) return
        }
        val format = if (file.extension.equals("json", ignoreCase = true)) "source" else "binary"
        ruleSets.put(JSONObject().apply {
            put("tag", tag)
            put("type", "local")
            put("format", format)
            put("path", file.absolutePath)
        })
    }

    private fun insertRulesAfterActions(rules: JSONArray, newRules: List<JSONObject>) {
        if (newRules.isEmpty()) return
        val insertPos = findActionRulesCount(rules)
        val rebuilt = JSONArray()
        for (i in 0 until insertPos) rebuilt.put(rules.opt(i))
        newRules.forEach { rebuilt.put(it) }
        for (i in insertPos until rules.length()) rebuilt.put(rules.opt(i))
        while (rules.length() > 0) rules.remove(0)
        for (i in 0 until rebuilt.length()) rules.put(rebuilt.opt(i))
    }

    private fun injectOrUpdateRuleSet(
        rules: JSONArray,
        route: JSONObject,
        ruleSetTag: String,
        targetOutbound: String,
        srsFileName: String,
        context: Context
    ) {
        for (i in 0 until rules.length()) {
            val rule = rules.optJSONObject(i) ?: continue
            val rs = rule.optJSONArray("rule_set") ?: continue
            for (j in 0 until rs.length()) {
                if (rs.optString(j) == ruleSetTag) {
                    rule.put("outbound", targetOutbound)
                    Log.i(TAG, "injectOrUpdateRuleSet: updated existing '$ruleSetTag' → outbound=$targetOutbound")
                    ensureRuleSetDef(route, ruleSetTag, srsFileName, context)
                    return
                }
            }
        }
        
        val newRule = JSONObject().apply {
            put("rule_set", JSONArray().put(ruleSetTag))
            put("outbound", targetOutbound)
        }
        rules.put(newRule)

        ensureRuleSetDef(route, ruleSetTag, srsFileName, context)
        Log.i(TAG, "injectOrUpdateRuleSet: appended '$ruleSetTag', outbound=$targetOutbound")
    }

    private fun injectOrUpdatePrivateIpRule(rules: JSONArray, targetOutbound: String) {
        for (i in 0 until rules.length()) {
            val rule = rules.optJSONObject(i) ?: continue
            if (rule.optBoolean("ip_is_private", false)) {
                rule.put("outbound", targetOutbound)
                Log.i(TAG, "injectOrUpdatePrivateIpRule: updated existing → outbound=$targetOutbound")
                return
            }
        }
        val insertPos = findActionRulesCount(rules)
        val newRule = JSONObject().apply {
            put("ip_is_private", true)
            put("outbound", targetOutbound)
        }
        val rebuilt = JSONArray()
        for (i in 0 until insertPos) rebuilt.put(rules.opt(i))
        rebuilt.put(newRule)
        for (i in insertPos until rules.length()) rebuilt.put(rules.opt(i))
        while (rules.length() > 0) rules.remove(0)
        for (i in 0 until rebuilt.length()) rules.put(rebuilt.opt(i))
        Log.i(TAG, "injectOrUpdatePrivateIpRule: inserted at pos=$insertPos, outbound=$targetOutbound")
    }

    private fun injectOrUpdateProtocolRule(rules: JSONArray, protocol: String, targetOutbound: String) {
        for (i in 0 until rules.length()) {
            val rule = rules.optJSONObject(i) ?: continue
            val proto = rule.optJSONArray("protocol") ?: continue
            for (j in 0 until proto.length()) {
                if (proto.optString(j) == protocol) {
                    rule.put("outbound", targetOutbound)
                    Log.i(TAG, "injectOrUpdateProtocolRule: updated existing '$protocol' → outbound=$targetOutbound")
                    return
                }
            }
        }
        val insertPos = findActionRulesCount(rules)
        val newRule = JSONObject().apply {
            put("protocol", JSONArray().put(protocol))
            put("outbound", targetOutbound)
        }
        val rebuilt = JSONArray()
        for (i in 0 until insertPos) rebuilt.put(rules.opt(i))
        rebuilt.put(newRule)
        for (i in insertPos until rules.length()) rebuilt.put(rules.opt(i))
        while (rules.length() > 0) rules.remove(0)
        for (i in 0 until rebuilt.length()) rules.put(rebuilt.opt(i))
        Log.i(TAG, "injectOrUpdateProtocolRule: inserted '$protocol' at pos=$insertPos, outbound=$targetOutbound")
    }

    private fun ensureRuleSetDef(route: JSONObject, tag: String, srsFileName: String, context: Context) {
        val ruleSets = route.optJSONArray("rule_set") ?: JSONArray().also { route.put("rule_set", it) }
        for (i in 0 until ruleSets.length()) {
            if (ruleSets.optJSONObject(i)?.optString("tag") == tag) return
        }
        val filesDir = context.filesDir.absolutePath
        val localFile = if (srsFileName.startsWith("/")) java.io.File(srsFileName)
        else java.io.File(filesDir, srsFileName)
        if (localFile.exists()) {
            ruleSets.put(JSONObject().apply {
                put("tag", tag)
                put("type", "local")
                put("format", "binary")
                put("path", localFile.absolutePath)
            })
            Log.i(TAG, "ensureRuleSetDef: added local definition for '$tag'")
            return
        }
        val separator = tag.indexOf('-')
        if (separator <= 0) {
            Log.w(TAG, "ensureRuleSetDef: no local file for '$tag'")
            return
        }
        val kind = tag.substring(0, separator)
        val definition = LegacyRuleSetConverter.resolve(kind, tag.substring(separator + 1))
        if (definition == null) {
            Log.w(TAG, "ensureRuleSetDef: no rule-set definition for '$tag'")
            return
        }
        LegacyRuleSetConverter.ensureDefinition(route, definition)
        Log.i(TAG, "ensureRuleSetDef: added remote definition for '$tag'")
    }

    // Sing-box initializes remote rule-sets before the tunnel exists, so the core cannot resolve
    // their URLs through the proxy. Caching them here keeps startup independent of the network.
    private fun cacheRemoteRuleSets(obj: JSONObject, context: Context) {
        val route = obj.optJSONObject("route") ?: return
        val ruleSets = route.optJSONArray("rule_set") ?: return
        val unavailable = mutableSetOf<String>()
        for (i in 0 until ruleSets.length()) {
            val definition = ruleSets.optJSONObject(i) ?: continue
            if (definition.optString("type") != "remote") continue
            val tag = definition.optString("tag")
            if (tag.isEmpty()) continue
            val target = File(context.filesDir, "$tag.srs")
            if (!isRuleSetFileValid(target)) {
                target.delete()
                if (!downloadRuleSet(definition.optString("url"), target)) {
                    unavailable.add(tag)
                    continue
                }
            }
            definition.put("type", "local")
            definition.put("format", "binary")
            definition.put("path", target.absolutePath)
            definition.remove("url")
            definition.remove("initial_path")
            definition.remove("download_detour")
            Log.i(TAG, "cacheRemoteRuleSets: '$tag' cached as local file")
        }
        if (unavailable.isEmpty()) return
        dropRuleSets(route, obj.optJSONObject("dns"), unavailable)
    }

    private fun downloadRuleSet(url: String, target: File): Boolean {
        if (url.isEmpty()) return false
        val temp = File(target.parentFile, "${target.name}.tmp")
        try {
            ruleSetHttpClient.newCall(Request.Builder().url(url).build()).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.w(TAG, "downloadRuleSet: HTTP ${response.code} for $url")
                    return false
                }
                response.body.byteStream().use { input -> temp.outputStream().use { input.copyTo(it) } }
            }
        } catch (e: Exception) {
            temp.delete()
            Log.w(TAG, "downloadRuleSet: failed for $url (${e.message})")
            return false
        }
        if (!isRuleSetFileValid(temp) || !temp.renameTo(target)) {
            temp.delete()
            Log.w(TAG, "downloadRuleSet: invalid rule-set from $url")
            return false
        }
        return true
    }

    // Binary rule-sets start with the "SRS" magic, which filters out HTML error and captive portal pages.
    private fun isRuleSetFileValid(file: File): Boolean {
        if (!file.isFile || file.length() < 4L) return false
        return try {
            file.inputStream().use { input ->
                val magic = ByteArray(3)
                input.read(magic) == magic.size && magic.contentEquals(ruleSetMagic)
            }
        } catch (e: Exception) {
            false
        }
    }

    private fun dropRuleSets(route: JSONObject, dns: JSONObject?, unavailable: Set<String>) {
        val ruleSets = route.optJSONArray("rule_set") ?: return
        val kept = JSONArray()
        for (i in 0 until ruleSets.length()) {
            val definition = ruleSets.optJSONObject(i) ?: continue
            if (definition.optString("tag") in unavailable) continue
            kept.put(definition)
        }
        route.put("rule_set", kept)
        removeRuleSetReferences(route.optJSONArray("rules"), unavailable)
        removeRuleSetReferences(dns?.optJSONArray("rules"), unavailable)
        Log.w(TAG, "dropRuleSets: removed unavailable rule-sets ${unavailable.joinToString()}")
    }

    private fun removeRuleSetReferences(rules: JSONArray?, unavailable: Set<String>) {
        if (rules == null) return
        for (i in rules.length() - 1 downTo 0) {
            val rule = rules.optJSONObject(i) ?: continue
            val ruleSets = rule.optJSONArray("rule_set")
            if (ruleSets == null) {
                if (rule.opt("rule_set") is String && rule.optString("rule_set") in unavailable) rules.remove(i)
                continue
            }
            val kept = JSONArray()
            for (j in 0 until ruleSets.length()) {
                val tag = ruleSets.optString(j)
                if (tag !in unavailable) kept.put(tag)
            }
            if (kept.length() == 0) rules.remove(i) else rule.put("rule_set", kept)
        }
    }

    private fun resolveDnsUrl(mode: String, type: String, customUrl: String): String {
        return when (mode) {
            "cloudflare", "cloudflare_doh" -> when (type) {
                "dot" -> "tls://1.1.1.1"
                else -> "https://1.1.1.1/dns-query"
            }
            "adguard", "adguard_doh" -> when (type) {
                "dot" -> "tls://94.140.14.14"
                "doq" -> "quic://dns.adguard-dns.com"
                else -> "https://94.140.14.14/dns-query"
            }
            "google", "google_dot" -> when (type) {
                "dot" -> "tls://dns.google"
                else -> "https://dns.google/dns-query"
            }
            "quad9" -> when (type) {
                "dot" -> "tls://dns.quad9.net"
                "doq" -> "quic://dns.quad9.net"
                else -> "https://dns.quad9.net/dns-query"
            }
            "custom" -> customUrl.trim()
            else -> ""
        }
    }
}
