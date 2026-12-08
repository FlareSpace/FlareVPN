package flare.client.app.data.parser

import android.util.Log
import org.json.JSONObject

object DnsConverter {

    const val DIRECT_DNS_TAG = "dns-direct"
    const val REMOTE_DNS_TAG = "dns-remote"
    const val SECONDARY_DNS_TAG = "dns-remote-secondary"

    fun fixDnsRemoteDetour(obj: JSONObject) {
        val dns = obj.optJSONObject("dns") ?: return
        val servers = dns.optJSONArray("servers") ?: return
        val outbounds = obj.optJSONArray("outbounds") ?: return

        val hasProxyOutbound = (0 until outbounds.length()).any {
            outbounds.optJSONObject(it)?.optString("tag") == "proxy"
        }
        if (hasProxyOutbound) return

        val realProxyTag = OutboundConverter.findPrimaryProxyTag(outbounds)
        if (realProxyTag == "proxy") return

        Log.d("DnsConverter", "fixDnsRemoteDetour: replacing detour 'proxy' with '$realProxyTag'")
        for (i in 0 until servers.length()) {
            val server = servers.optJSONObject(i) ?: continue
            if (server.optString("detour") == "proxy") {
                server.put("detour", realProxyTag)
            }
        }
    }

    fun findDirectDnsTag(obj: JSONObject): String? {
        val servers = obj.optJSONObject("dns")?.optJSONArray("servers") ?: return null
        var fallback: String? = null
        for (i in 0 until servers.length()) {
            val server = servers.optJSONObject(i) ?: continue
            val tag = server.optString("tag", "")
            if (tag.isEmpty()) continue
            if (tag == DIRECT_DNS_TAG) return tag
            if (server.optString("type") == "local") return tag
            val address = server.optString("address", "")
            if (address.startsWith("local://", ignoreCase = true)) return tag
            val detour = server.optString("detour", "")
            if (detour.isEmpty() || detour == "direct") {
                val host = server.optString("server", "")
                if (host.isNotEmpty() && isIpAddress(host)) {
                    fallback = tag
                }
            }
        }
        return fallback
    }

    fun ensureDirectDnsTag(obj: JSONObject): String {
        findDirectDnsTag(obj)?.let { return it }
        val dns = obj.optJSONObject("dns") ?: JSONObject().also { obj.put("dns", it) }
        val servers = dns.optJSONArray("servers") ?: org.json.JSONArray().also { dns.put("servers", it) }
        servers.put(
            JSONObject().apply {
                put("type", "udp")
                put("tag", DIRECT_DNS_TAG)
                put("server", "8.8.8.8")
            }
        )
        Log.d("DnsConverter", "Added $DIRECT_DNS_TAG server")
        return DIRECT_DNS_TAG
    }

    fun findRemoteDnsTag(obj: JSONObject, proxyTag: String?): String? {
        val servers = obj.optJSONObject("dns")?.optJSONArray("servers") ?: return null
        var fallback: String? = null
        for (i in 0 until servers.length()) {
            val server = servers.optJSONObject(i) ?: continue
            val tag = server.optString("tag", "")
            if (tag.isEmpty()) continue
            if (tag == REMOTE_DNS_TAG) return tag
            val detour = server.optString("detour", "")
            if (proxyTag != null && detour == proxyTag) return tag
            if (detour.isNotEmpty() && detour != "direct" && tag != DIRECT_DNS_TAG) {
                fallback = tag
            }
        }
        return fallback
    }

    fun findSecondaryDnsTag(obj: JSONObject, remoteTag: String?, proxyTag: String?): String? {
        val servers = obj.optJSONObject("dns")?.optJSONArray("servers") ?: return null
        var fallback: String? = null
        for (i in 0 until servers.length()) {
            val server = servers.optJSONObject(i) ?: continue
            val tag = server.optString("tag", "")
            if (tag.isEmpty() || tag == remoteTag) continue
            if (tag == SECONDARY_DNS_TAG) return tag
            val detour = server.optString("detour", "")
            if (proxyTag != null && detour == proxyTag) fallback = tag
        }
        return fallback
    }

    fun ensureRemoteDnsTag(obj: JSONObject, proxyTag: String?): String {
        findRemoteDnsTag(obj, proxyTag)?.let { return it }
        val dns = obj.optJSONObject("dns") ?: JSONObject().also { obj.put("dns", it) }
        val servers = dns.optJSONArray("servers") ?: org.json.JSONArray().also { dns.put("servers", it) }
        servers.put(
            JSONObject().apply {
                put("tag", REMOTE_DNS_TAG)
                put("type", "udp")
                put("server", "1.1.1.1")
                if (proxyTag != null) put("detour", proxyTag)
            }
        )
        return REMOTE_DNS_TAG
    }

    fun ensureSecondaryDnsTag(obj: JSONObject, proxyTag: String?): String {
        findSecondaryDnsTag(obj, findRemoteDnsTag(obj, proxyTag), proxyTag)?.let { return it }
        val dns = obj.optJSONObject("dns") ?: JSONObject().also { obj.put("dns", it) }
        val servers = dns.optJSONArray("servers") ?: org.json.JSONArray().also { dns.put("servers", it) }
        servers.put(
            JSONObject().apply {
                put("tag", SECONDARY_DNS_TAG)
                put("type", "udp")
                put("server", "8.8.8.8")
                if (proxyTag != null) put("detour", proxyTag)
            }
        )
        return SECONDARY_DNS_TAG
    }

    fun sanitizeDnsServerReferences(obj: JSONObject) {
        val dns = obj.optJSONObject("dns") ?: return
        val servers = dns.optJSONArray("servers") ?: return
        val serverTags = mutableSetOf<String>()
        for (i in 0 until servers.length()) {
            servers.optJSONObject(i)?.optString("tag", "")
                ?.takeIf { it.isNotEmpty() }
                ?.let { serverTags.add(it) }
        }
        val directTag = findDirectDnsTag(obj)
            ?: serverTags.firstOrNull { it == DIRECT_DNS_TAG }

        for (i in 0 until servers.length()) {
            val server = servers.optJSONObject(i) ?: continue
            val resolver = server.optString("domain_resolver", "")
            if (resolver.isEmpty() || resolver in serverTags) continue
            val tag = server.optString("tag")
            if (directTag != null && directTag != tag) {
                server.put("domain_resolver", directTag)
            } else {
                server.remove("domain_resolver")
            }
            Log.w("DnsConverter", "Replaced unknown DNS domain_resolver '$resolver' with '$directTag'")
        }

        obj.optJSONArray("outbounds")?.let { outbounds ->
            for (i in 0 until outbounds.length()) {
                val outbound = outbounds.optJSONObject(i) ?: continue
                val resolver = outbound.optString("domain_resolver", "")
                if (resolver.isEmpty() || resolver in serverTags) continue
                if (directTag != null) {
                    outbound.put("domain_resolver", directTag)
                } else {
                    outbound.remove("domain_resolver")
                }
                Log.w("DnsConverter", "Replaced unknown outbound domain_resolver '$resolver' with '$directTag'")
            }
        }

        obj.optJSONObject("route")?.let { route ->
            val resolver = route.optString("default_domain_resolver", "")
            if (resolver.isNotEmpty() && resolver !in serverTags) {
                if (directTag != null) {
                    route.put("default_domain_resolver", directTag)
                } else {
                    route.remove("default_domain_resolver")
                }
                Log.w("DnsConverter", "Replaced unknown default_domain_resolver '$resolver' with '$directTag'")
            }
        }

        val finalTag = dns.optString("final", "")
        if (finalTag.isNotEmpty() && finalTag !in serverTags) {
            val fallback = findRemoteDnsTag(obj, null) ?: directTag ?: serverTags.firstOrNull()
            if (fallback != null) {
                dns.put("final", fallback)
                Log.w("DnsConverter", "Replaced unknown DNS final '$finalTag' with '$fallback'")
            } else {
                dns.remove("final")
            }
        }
        val rules = dns.optJSONArray("rules") ?: return
        for (i in 0 until rules.length()) {
            val rule = rules.optJSONObject(i) ?: continue
            val server = rule.optString("server", "")
            if (server.isEmpty() || server !in serverTags) {
                if (server.isNotEmpty()) {
                    val fallback = directTag ?: serverTags.firstOrNull()
                    if (fallback != null) rule.put("server", fallback)
                    else rule.remove("server")
                    Log.w("DnsConverter", "Replaced unknown DNS rule server '$server' with '$fallback'")
                }
            }
        }
    }

    fun parseDnsAddress(address: String): JSONObject {
        val result = JSONObject()
        val cleanAddr = address.trim()
        when {
            cleanAddr.startsWith("https://", ignoreCase = true) -> {
                result.put("type", "https")
                val url = cleanAddr.substring(8)
                val slashIdx = url.indexOf('/')
                val hostPort = if (slashIdx != -1) url.substring(0, slashIdx) else url
                val path = if (slashIdx != -1) url.substring(slashIdx) else "/dns-query"
                parseHostPort(hostPort, result)
                result.put("path", path)
            }
            cleanAddr.startsWith("tls://", ignoreCase = true) -> {
                result.put("type", "tls")
                parseHostPort(cleanAddr.substring(6), result)
            }
            cleanAddr.startsWith("tcp://", ignoreCase = true) -> {
                result.put("type", "tcp")
                parseHostPort(cleanAddr.substring(6), result)
            }
            cleanAddr.startsWith("quic://", ignoreCase = true) -> {
                result.put("type", "quic")
                parseHostPort(cleanAddr.substring(7), result)
            }
            cleanAddr.startsWith("h3://", ignoreCase = true) -> {
                result.put("type", "h3")
                val url = cleanAddr.substring(5)
                val slashIdx = url.indexOf('/')
                val hostPort = if (slashIdx != -1) url.substring(0, slashIdx) else url
                val path = if (slashIdx != -1) url.substring(slashIdx) else "/dns-query"
                parseHostPort(hostPort, result)
                result.put("path", path)
            }
            cleanAddr.startsWith("rcode://", ignoreCase = true) -> {
                result.put("address", cleanAddr)
            }
            cleanAddr.equals("local", ignoreCase = true) ||
                cleanAddr.equals("localhost", ignoreCase = true) -> {
                result.put("type", "local")
            }
            else -> {
                result.put("type", "udp")
                parseHostPort(cleanAddr, result)
            }
        }
        return result
    }

    private fun parseHostPort(hostPort: String, result: JSONObject) {
        var host = hostPort
        var port: Int? = null
        if (hostPort.startsWith("[")) {
            val endBracket = hostPort.indexOf(']')
            if (endBracket > 0) {
                host = hostPort.substring(1, endBracket)
                val after = hostPort.substring(endBracket + 1)
                if (after.startsWith(":")) port = after.substring(1).toIntOrNull()
            }
        } else if (hostPort.count { it == ':' } == 1) {
            val colonIdx = hostPort.lastIndexOf(':')
            val candidatePort = hostPort.substring(colonIdx + 1).toIntOrNull()
            if (candidatePort != null) {
                host = hostPort.substring(0, colonIdx)
                port = candidatePort
            }
        }
        if (host.isNotEmpty()) result.put("server", host)
        if (port != null) result.put("server_port", port)
    }

    private fun isIpAddress(host: String): Boolean {
        if (host.isEmpty()) return false
        if (host.count { it == ':' } >= 2) return true
        val parts = host.split(".")
        return parts.size == 4 && parts.all { it.toIntOrNull()?.let { value -> value in 0..255 } == true }
    }

    fun computeRouteDomainResolver(obj: JSONObject): String? {
        val servers = obj.optJSONObject("dns")?.optJSONArray("servers")
        val dnsNeedsResolver = if (servers == null) false else {
            (0 until servers.length()).any { i ->
                val server = servers.optJSONObject(i) ?: return@any false
                val host = server.optString("server", "")
                val type = server.optString("type", "")
                host.isNotEmpty() && !isIpAddress(host) &&
                    (type == "https" || type == "tls" || type == "quic" || type == "h3" || type == "tcp")
            }
        }
        val outbounds = obj.optJSONArray("outbounds")
        val outboundNeedsResolver = if (outbounds == null) false else {
            (0 until outbounds.length()).any { i ->
                val server = outbounds.optJSONObject(i)?.optString("server", "") ?: return@any false
                server.isNotEmpty() && !isIpAddress(server)
            }
        }
        if (!dnsNeedsResolver && !outboundNeedsResolver) return null
        return ensureDirectDnsTag(obj)
    }

    fun migrateDnsServerObject(serverObj: JSONObject): JSONObject {
        if (serverObj.has("port")) {
            val port = serverObj.opt("port")
            if (port != null) {
                serverObj.put("server_port", port)
            }
            serverObj.remove("port")
        }
        if (serverObj.has("address_resolver")) {
            val ar = serverObj.opt("address_resolver")
            if (ar != null) {
                serverObj.put("domain_resolver", ar)
            }
            serverObj.remove("address_resolver")
        }
        if (serverObj.optString("detour", "") == "direct") {
            serverObj.remove("detour")
        }
        val address = serverObj.optString("address", "")
        if (address.startsWith("rcode://", ignoreCase = true)) {
            return serverObj
        }
        if (serverObj.has("type") && serverObj.has("server")) {
            serverObj.remove("address")
            return normalizeLocalDns(serverObj)
        }
        if (address.isEmpty()) {
            return normalizeLocalDns(serverObj)
        }
        val parsed = parseDnsAddress(address)
        val keys = parsed.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            if (!serverObj.has(key)) {
                serverObj.put(key, parsed.get(key))
            }
        }
        serverObj.remove("address")

        val parsedServer = serverObj.optString("server", "")
        if (parsedServer.equals("localhost", ignoreCase = true)) {
            serverObj.put("server", "127.0.0.1")
        }
        return normalizeLocalDns(serverObj)
    }

    private fun normalizeLocalDns(serverObj: JSONObject): JSONObject {
        if (serverObj.optString("type") == "local") {
            serverObj.remove("server")
            serverObj.remove("server_port")
            serverObj.remove("detour")
            serverObj.remove("domain_resolver")
            serverObj.remove("path")
        }
        return serverObj
    }

    fun migrateDnsServer(server: Any?): JSONObject? {
        if (server == null) return null
        return when (server) {
            is JSONObject -> migrateDnsServerObject(server)
            is String -> {
                if (server.startsWith("rcode://", ignoreCase = true)) {
                    JSONObject().put("address", server)
                } else {
                    parseDnsAddress(server)
                }
            }
            else -> null
        }
    }
}
