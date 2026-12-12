package flare.client.app.singbox

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.VpnService
import android.os.Build
import android.util.Log
import flare.client.app.data.SettingsManager
import io.nekohasekai.libbox.*

private val TUN_INTERFACE_PATTERN = Regex("""^tun\d+$""")

private fun isTunInterface(name: String) = TUN_INTERFACE_PATTERN.matches(name)

internal class FlareCommandServerHandler(
    private val getVpnContext: () -> Context?
) : CommandServerHandler {
    private val TAG = "SingBoxManager"

    override fun serviceStop() {
        Log.w(TAG, "serviceStop called from sing-box core, keeping TUN for leak protection")
        val ctx = getVpnContext() ?: return
        val intent = android.content.Intent(ctx, flare.client.app.service.FlareVpnService::class.java).apply {
            action = flare.client.app.service.FlareVpnService.ACTION_CORE_LOST
        }
        try {
            ctx.startService(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start FlareVpnService with ACTION_CORE_LOST", e)
        }
    }
    override fun serviceReload() {}
    override fun getSystemProxyStatus(): SystemProxyStatus = SystemProxyStatus()
    override fun setSystemProxyEnabled(enabled: Boolean) {}
    override fun writeDebugMessage(message: String?) {
        if (!message.isNullOrBlank()) Log.i(TAG, "[sb] $message")
    }
    override fun connectSSHAgent(): Int = -1
    override fun triggerNativeCrash() {}
}

internal fun listStringIterator(list: List<String>): StringIterator = object : StringIterator {
    private var idx = 0
    override fun hasNext() = idx < list.size
    override fun next(): String = list[idx++]
    override fun len(): Int = list.size
}

private fun collectStrings(iterator: StringIterator?): List<String> {
    if (iterator == null) return emptyList()
    return buildList {
        while (iterator.hasNext()) {
            val value = iterator.next().trim()
            if (value.isNotEmpty()) add(value)
        }
    }
}

private fun VpnService.Builder.addRouteRanges(iterator: RoutePrefixIterator, fallbackAddress: String) {
    var added = false
    while (iterator.hasNext()) {
        val prefix = iterator.next()
        addRoute(prefix.address(), prefix.prefix())
        added = true
    }
    if (!added) addRoute(fallbackAddress, 0)
}

internal object NetworkInterfaceHelper {
    fun getInterfaces(context: Context?): NetworkInterfaceIterator? {
        val cm = context?.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val nifs = try {
            java.net.NetworkInterface.getNetworkInterfaces()?.toList()
        } catch (e: Exception) {
            null
        } ?: return null

        val result = ArrayList<io.nekohasekai.libbox.NetworkInterface>()
        val capsMap = HashMap<String, NetworkCapabilities>()
        val linkPropsMap = HashMap<String, LinkProperties>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && cm != null) {
            try {
                for (network in cm.allNetworks) {
                    val caps = cm.getNetworkCapabilities(network) ?: continue
                    val lp = cm.getLinkProperties(network) ?: continue
                    val ifName = lp.interfaceName ?: continue
                    capsMap[ifName] = caps
                    linkPropsMap[ifName] = lp
                }
            } catch (_: Exception) {}
        }

        for (nif in nifs) {
            try {
                if (nif.isLoopback) continue
                val caps = capsMap[nif.name]
                if (caps != null && !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)) {
                    continue
                }
                // Stale VPN interfaces from a reload must not be advertised as upstream
                if (isTunInterface(nif.name)) {
                    continue
                }

                val libboxIf = io.nekohasekai.libbox.NetworkInterface()
                libboxIf.name = nif.name
                libboxIf.index = nif.index
                libboxIf.mtu = try { nif.mtu.takeIf { it > 0 } ?: 1500 } catch (_: Exception) { 1500 }

                var flags = 0
                if (nif.isUp) flags = flags or 1
                if (nif.isLoopback) flags = flags or 8
                if (nif.isPointToPoint) flags = flags or 16
                if (try { nif.supportsMulticast() } catch (_: Exception) { false }) flags = flags or 32
                libboxIf.flags = flags

                val addrs = ArrayList<String>()
                val lp = linkPropsMap[nif.name]
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && lp != null) {
                    for (la in lp.linkAddresses) {
                        val str = la.toString()
                        if (str.contains('/')) {
                            addrs.add(str)
                        }
                    }
                }
                if (addrs.isEmpty()) {
                    for (ia in nif.interfaceAddresses) {
                        val addr = ia.address ?: continue
                        val host = addr.hostAddress?.substringBefore('%') ?: continue
                        val prefix = ia.networkPrefixLength
                        val effectivePrefix = if (prefix > 0) prefix.toInt() else (if (addr is java.net.Inet6Address) 64 else 24)
                        addrs.add("$host/$effectivePrefix")
                    }
                }
                libboxIf.addresses = listStringIterator(addrs)

                var ifType = Libbox.InterfaceTypeOther
                var metered = false
                if (caps != null) {
                    metered = !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
                    ifType = when {
                        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> Libbox.InterfaceTypeWIFI
                        caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> Libbox.InterfaceTypeCellular
                        caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> Libbox.InterfaceTypeEthernet
                        else -> Libbox.InterfaceTypeOther
                    }
                } else {
                    val name = nif.name.lowercase()
                    if (name.startsWith("wlan") || name.startsWith("wifi")) {
                        ifType = Libbox.InterfaceTypeWIFI
                    } else if (name.startsWith("rmnet") || name.startsWith("ccmni") || name.startsWith("pdp") || name.startsWith("radio")) {
                        ifType = Libbox.InterfaceTypeCellular
                        metered = true
                    } else if (name.startsWith("eth")) {
                        ifType = Libbox.InterfaceTypeEthernet
                    }
                }
                libboxIf.type = ifType
                libboxIf.metered = metered

                val dnsList = ArrayList<String>()
                val gwList = ArrayList<String>()
                if (lp != null) {
                    for (dns in lp.dnsServers) {
                        dns.hostAddress?.substringBefore('%')?.let { dnsList.add(it) }
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                        for (r in lp.routes) {
                            if (r.isDefaultRoute) {
                                r.gateway?.hostAddress?.substringBefore('%')?.let { gwList.add(it) }
                            }
                        }
                    }
                }
                libboxIf.dnsServer = listStringIterator(dnsList)
                libboxIf.gateway = listStringIterator(gwList)

                result.add(libboxIf)
            } catch (_: Exception) {}
        }

        return object : NetworkInterfaceIterator {
            private var idx = 0
            override fun hasNext() = idx < result.size
            override fun next(): io.nekohasekai.libbox.NetworkInterface = result[idx++]
        }
    }
}

internal class FlarePlatformInterface : PlatformInterface {
    private val TAG = "SingBoxManager"

    override fun autoDetectInterfaceControl(fd: Int) {
        SingBoxManager.currentVpnService?.protect(fd)
    }

    override fun clearDNSCache() {}

    override fun findConnectionOwner(
        ipProtocol: Int,
        sourceAddress: String?,
        sourcePort: Int,
        destinationAddress: String?,
        destinationPort: Int
    ): ConnectionOwner? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val vpn = SingBoxManager.currentVpnService
            val cm = (vpn ?: SingBoxManager.appContext)?.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val src = sourceAddress
            val dst = destinationAddress
            if (cm != null && src != null && dst != null) {
                try {
                    val srcAddr = java.net.InetSocketAddress(src, sourcePort)
                    val dstAddr = java.net.InetSocketAddress(dst, destinationPort)
                    val uid = cm.getConnectionOwnerUid(ipProtocol, srcAddr, dstAddr)
                    if (uid > 0) {
                        val packages = vpn?.packageManager?.getPackagesForUid(uid)
                        return ConnectionOwner().apply {
                            this.userId = uid
                            if (!packages.isNullOrEmpty()) {
                                this.userName = packages[0]
                                this.setAndroidPackageNames(listStringIterator(packages.toList()))
                            }
                        }
                    }
                } catch (_: Exception) {}
            }
        }
        throw java.util.NoSuchElementException("owner not found")
    }

    override fun getInterfaces(): NetworkInterfaceIterator? =
        NetworkInterfaceHelper.getInterfaces(SingBoxManager.currentVpnService ?: SingBoxManager.appContext)
    override fun includeAllNetworks(): Boolean = false
    override fun localDNSTransport(): LocalDNSTransport? = LocalResolver

    override fun openTun(options: TunOptions?): Int {
        Log.i(
            TAG,
            "openTun called, mtu=${options?.mtu}, autoRoute=${options?.autoRoute}"
        )

        val vpn = SingBoxManager.currentVpnService
        if (vpn == null) {
            Log.e(TAG, "openTun: currentVpnService is null")
            return -1
        }

        try {
            val builder = vpn.Builder().setSession("Flare")

            val profileIncludes = collectStrings(options?.includePackage)
            val profileExcludes = collectStrings(options?.excludePackage).toSet()
            val allowedPackages = profileIncludes.filterNot { it in profileExcludes }.distinct()

            fun addAllowed(pkg: String): Boolean {
                return try {
                    builder.addAllowedApplication(pkg)
                    true
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to allow application: $pkg", e)
                    false
                }
            }

            fun addDisallowed(pkg: String) {
                try {
                    builder.addDisallowedApplication(pkg)
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to disallow application: $pkg", e)
                }
            }

            val settings = SettingsManager(vpn)
            val modeApps = settings.splitTunnelingModeApps
            val whitelistPackages = when {
                allowedPackages.isNotEmpty() -> allowedPackages
                profileExcludes.isEmpty() && settings.isSplitTunnelingEnabled &&
                    settings.splitTunnelingApps.isNotEmpty() && modeApps == "whitelist" ->
                    settings.splitTunnelingApps.toList()
                else -> emptyList()
            }

            if (whitelistPackages.isNotEmpty()) {
                var allowedCount = 0
                whitelistPackages.distinct().forEach { if (addAllowed(it)) allowedCount++ }
                if (allowedCount == 0) addDisallowed(vpn.packageName)
            } else {
                val excluded = if (profileExcludes.isNotEmpty()) {
                    profileExcludes
                } else if (settings.isSplitTunnelingEnabled && settings.splitTunnelingApps.isNotEmpty()) {
                    settings.splitTunnelingApps
                } else {
                    emptySet()
                }
                excluded.forEach { addDisallowed(it) }
                addDisallowed(vpn.packageName)
            }

            options?.let { opts ->
                builder.setMtu(opts.mtu)

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    builder.setMetered(false)
                }

                val inet4 = opts.inet4Address
                while (inet4.hasNext()) {
                    val addr = inet4.next()
                    builder.addAddress(addr.address(), addr.prefix())
                    Log.d(TAG, "openTun: added address ${addr.address()}/${addr.prefix()}")
                }

                val inet6 = opts.inet6Address
                while (inet6.hasNext()) {
                    val addr = inet6.next()
                    builder.addAddress(addr.address(), addr.prefix())
                    Log.d(TAG, "openTun: added IPv6 address ${addr.address()}/${addr.prefix()}")
                }

                if (opts.autoRoute) {
                    var dnsAdded = false
                    try {
                        val dnsIterator = opts.dnsServerAddress
                        if (dnsIterator != null) {
                            while (dnsIterator.hasNext()) {
                                val dnsAddr = dnsIterator.next()?.trim()
                                if (!dnsAddr.isNullOrEmpty()) {
                                    builder.addDnsServer(dnsAddr)
                                    Log.d(TAG, "openTun: added DNS server $dnsAddr")
                                    dnsAdded = true
                                }
                            }
                        }
                    } catch (e: Exception) {
                        Log.w(TAG, "Failed to get dnsServerAddress: ${e.message}")
                    }
                    if (!dnsAdded) {
                        Log.w(
                            TAG,
                            "openTun: dnsServerAddress is empty, using 1.1.1.1 fallback"
                        )
                        builder.addDnsServer("1.1.1.1")
                    }

                    // Route ranges already exclude route_exclude_address on every API level.
                    builder.addRouteRanges(opts.inet4RouteRange, "0.0.0.0")
                    builder.addRouteRanges(opts.inet6RouteRange, "::")
                } else {
                    builder.addRoute("0.0.0.0", 0)
                    builder.addRoute("::", 0)
                    builder.addDnsServer("1.1.1.1")
                    builder.addDnsServer("8.8.8.8")
                }
            } ?: run {
                builder.addAddress("172.19.0.1", 30)
                builder.addAddress("fdfe:dcba:9876::1", 126)
                builder.addRoute("0.0.0.0", 0)
                builder.addRoute("::", 0)
                builder.addDnsServer("1.1.1.1")
                builder.addDnsServer("8.8.8.8")
            }

            val previousPfd = SingBoxManager.tunPfd
            val previousFd = try { previousPfd?.fd } catch (_: Exception) { null }
            val pfd = builder.establish()
            if (pfd == null) {
                SingBoxManager.lastPermissionError = true
                Log.e(TAG, "openTun: VPN permission missing (establish returned null)")
                return -1
            }

            // Keeping the old descriptor for the whole reload leaves a second VPN network
            // and its per-UID rules behind, so the replacement must release it
            try {
                previousPfd?.close()
            } catch (e: Exception) {
                Log.w(TAG, "openTun: failed to release previous tun: ${e.message}")
            }
            SingBoxManager.tunPfd = pfd

            Log.i(TAG, "openTun: established fd=${pfd.fd}, replaced fd=$previousFd")
            return pfd.fd
        } catch (e: Exception) {
            Log.e(TAG, "openTun failed: ${e.message}", e)
            return -1
        }
    }

    override fun readWIFIState(): WIFIState? = null
    override fun sendNotification(notification: Notification?) {}

    override fun startDefaultInterfaceMonitor(listener: InterfaceUpdateListener?) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return
        val cm = (SingBoxManager.currentVpnService ?: SingBoxManager.appContext)
            ?.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val target = listener ?: return

        SingBoxManager.unregisterNetworkCallback(target)?.let {
            try {
                cm.unregisterNetworkCallback(it)
            } catch (_: Exception) {}
        }

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) = updateDefaultInterface(cm, network, target)
            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) =
                updateDefaultInterface(cm, network, target)
            override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) =
                updateDefaultInterface(cm, network, target)
            override fun onLost(network: Network) {
                // Falling back to the remaining default network after the current one is lost
                cm.activeNetwork?.let { updateDefaultInterface(cm, it, target) }
            }
        }
        SingBoxManager.registerNetworkCallback(target, callback)
        try {
            cm.registerDefaultNetworkCallback(callback)
        } catch (e: Exception) {
            Log.e(TAG, "registerDefaultNetworkCallback failed", e)
        }

        // A reloaded instance may never receive a connectivity callback, so the last
        // working interface is replayed for the new core to dial immediately
        SingBoxManager.lastDefaultInterface?.let { cached ->
            target.updateDefaultInterface(cached.name, cached.index, cached.expensive, false)
        }
        cm.activeNetwork?.let { updateDefaultInterface(cm, it, target) }
    }

    private fun updateDefaultInterface(
        cm: ConnectivityManager,
        network: Network,
        listener: InterfaceUpdateListener
    ) {
        try {
            val caps = cm.getNetworkCapabilities(network) ?: return
            val resolved = if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)) {
                network
            } else {
                resolveUnderlyingNetwork(cm) ?: run {
                    Log.w(TAG, "updateDefaultInterface: no underlying network for VPN")
                    return
                }
            }
            val props = cm.getLinkProperties(resolved) ?: return
            val interfaceName = props.interfaceName ?: return
            if (isTunInterface(interfaceName)) return
            val index = try {
                java.net.NetworkInterface.getByName(interfaceName)?.index ?: -1
            } catch (_: Exception) {
                -1
            }
            if (index == -1) return
            val resolvedCaps = cm.getNetworkCapabilities(resolved)
            val isExpensive =
                resolvedCaps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) == false

            val previous = SingBoxManager.lastDefaultInterface
            SingBoxManager.lastDefaultInterface =
                SingBoxManager.DefaultInterfaceInfo(interfaceName, index, isExpensive)
            if (previous?.name != interfaceName || previous.index != index) {
                Log.i(TAG, "Default interface: $interfaceName (index=$index)")
            }
            try {
                SingBoxManager.currentVpnService?.setUnderlyingNetworks(arrayOf(resolved))
            } catch (_: Exception) {}
            listener.updateDefaultInterface(interfaceName, index, isExpensive, false)
        } catch (e: Exception) {
            Log.e(TAG, "updateDefaultInterface failed", e)
        }
    }

    private fun resolveUnderlyingNetwork(cm: ConnectivityManager): Network? {
        // Public API exposes no underlying networks for a VPN, so the best validated
        // physical network is used as its upstream
        var best: Network? = null
        var bestRank = -1
        for (candidate in cm.allNetworks) {
            val caps = cm.getNetworkCapabilities(candidate) ?: continue
            if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)) continue
            if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) continue
            val transportRank = when {
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> 4
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> 3
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> 2
                else -> 1
            }
            val rank = (if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) 10 else 0) +
                transportRank
            if (rank > bestRank) {
                bestRank = rank
                best = candidate
            }
        }
        return best
    }

    override fun closeDefaultInterfaceMonitor(listener: InterfaceUpdateListener?) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return
        val target = listener ?: return
        val cm = (SingBoxManager.currentVpnService ?: SingBoxManager.appContext)
            ?.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        SingBoxManager.unregisterNetworkCallback(target)?.let {
            try {
                cm.unregisterNetworkCallback(it)
            } catch (e: Exception) {
                Log.e(TAG, "unregisterNetworkCallback failed", e)
            }
        }
    }

    override fun cancelNotification(identifier: String?, typeID: Int) {}
    override fun checkPlatformShell() {}
    override fun closeNeighborMonitor(listener: NeighborUpdateListener?) {}
    override fun createBridge(options: BridgeOptions?): BridgeSession? = null
    override fun lookupSFTPServer(): String = ""
    override fun lookupUser(username: String?): PlatformUser? = null
    override fun openShellSession(
        user: PlatformUser?,
        command: String?,
        environ: StringIterator?,
        term: String?,
        rows: Int,
        cols: Int
    ): ShellSession? = null
    override fun readSystemSSHHostKey(): String = ""
    override fun registerMyInterface(name: String?) {
        Log.i(TAG, "registerMyInterface: $name")
        SingBoxManager.tunInterfaceName = name
    }
    override fun startNeighborMonitor(listener: NeighborUpdateListener?) {}
    override fun tailscaleHostname(): String = ""
    override fun underAppStore(): Boolean = false
    override fun underNetworkExtension(): Boolean = false
    override fun usePlatformAutoDetectInterfaceControl(): Boolean = true
    override fun usePlatformBridge(): Boolean = false
    override fun usePlatformShell(): Boolean = false
}
