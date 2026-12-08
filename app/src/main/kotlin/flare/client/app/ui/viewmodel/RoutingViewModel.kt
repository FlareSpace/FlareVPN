package flare.client.app.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import flare.client.app.data.SettingsManager
import flare.client.app.data.routing.CustomRoutingConfig
import flare.client.app.data.routing.CustomRoutingStore
import flare.client.app.data.routing.CustomRuleSet
import flare.client.app.singbox.GeoFileManager
import flare.client.app.ui.i18n.I18n
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File

data class RoutingRuleState(
    val id: String,
    val title: () -> String,
    val description: (() -> String)? = null,
    val isEnabled: Boolean,
    val mode: String,
    val lastUpdate: Long,
    val isBuiltin: Boolean = false,
    val isDownloading: Boolean = false,
    val progress: Int = 0,
    val fileNames: List<String>,
    val urls: List<String>
)

const val ROUTING_MODE_RULES = "rules"
const val ROUTING_MODE_GLOBAL = "global"
const val ROUTING_MODE_DIRECT = "direct"

private const val DEFAULT_ROUTING_MODE = ROUTING_MODE_RULES
private val RULE_IDS = listOf("main", "global", "media", "social", "ads", "cn")

class RoutingViewModel(application: Application) : AndroidViewModel(application) {

    private val _routingRules = MutableStateFlow<List<RoutingRuleState>>(emptyList())
    val routingRules: StateFlow<List<RoutingRuleState>> = _routingRules.asStateFlow()

    private val _routingMode = MutableStateFlow(DEFAULT_ROUTING_MODE)
    val routingMode: StateFlow<String> = _routingMode.asStateFlow()

    private val _isLanBypassEnabled = MutableStateFlow(false)
    val isLanBypassEnabled: StateFlow<Boolean> = _isLanBypassEnabled.asStateFlow()

    private val _customRouting = MutableStateFlow(CustomRoutingConfig())
    val customRouting: StateFlow<CustomRoutingConfig> = _customRouting.asStateFlow()

    private val _downloadingRuleSets = MutableStateFlow<Set<String>>(emptySet())
    val downloadingRuleSets: StateFlow<Set<String>> = _downloadingRuleSets.asStateFlow()

    init {
        val settings = SettingsManager(getApplication())
        _routingMode.value = settings.routingMode
        _isLanBypassEnabled.value = settings.isRoutingLanBypassEnabled
        _customRouting.value = CustomRoutingStore.load(settings)
        initRoutingRules()
    }

    private fun initRoutingRules() {
        val app = getApplication<Application>()
        val settings = SettingsManager(app)
        
        _routingRules.value = listOf(
            RoutingRuleState(
                id = "main",
                title = { I18n.strings.routing_card_ru },
                description = { "geoip-ru · geosite-ru" },
                isEnabled = settings.isRoutingMainEnabled,
                mode = settings.routingMainMode,
                lastUpdate = settings.lastRoutingUpdateMain,
                isBuiltin = true,
                fileNames = listOf("geoip-ru.srs", "geosite-ru.srs"),
                urls = listOf(
                    "https://github.com/SagerNet/sing-geoip/raw/rule-set/geoip-ru.srs",
                    "https://github.com/SagerNet/sing-geosite/raw/rule-set/geosite-category-ru.srs"
                )
            ),
            RoutingRuleState(
                id = "global",
                title = { I18n.strings.routing_card_global },
                description = { I18n.strings.routing_card_global_desc },
                isEnabled = settings.isRoutingGlobalEnabled,
                mode = settings.routingGlobalMode,
                lastUpdate = settings.lastRoutingUpdateGlobal,
                fileNames = listOf("geosite-global.srs"),
                urls = listOf("https://github.com/SagerNet/sing-geosite/raw/rule-set/geosite-geolocation-!cn.srs")
            ),
            RoutingRuleState(
                id = "media",
                title = { I18n.strings.routing_card_media },
                description = { I18n.strings.routing_card_media_desc },
                isEnabled = settings.isRoutingMediaEnabled,
                mode = settings.routingMediaMode,
                lastUpdate = settings.lastRoutingUpdateMedia,
                fileNames = listOf("geosite-youtube.srs", "geosite-netflix.srs", "geosite-twitch.srs", "geosite-disney.srs"),
                urls = listOf("geosite-youtube.srs", "geosite-netflix.srs", "geosite-twitch.srs", "geosite-disney.srs").map { "https://github.com/SagerNet/sing-geosite/raw/rule-set/$it" }
            ),
            RoutingRuleState(
                id = "social",
                title = { I18n.strings.routing_card_social },
                description = { I18n.strings.routing_card_social_desc },
                isEnabled = settings.isRoutingSocialEnabled,
                mode = settings.routingSocialMode,
                lastUpdate = settings.lastRoutingUpdateSocial,
                fileNames = listOf("geosite-telegram.srs", "geosite-facebook.srs", "geosite-instagram.srs", "geosite-twitter.srs", "geosite-tiktok.srs"),
                urls = listOf("geosite-telegram.srs", "geosite-facebook.srs", "geosite-instagram.srs", "geosite-twitter.srs", "geosite-tiktok.srs").map { "https://github.com/SagerNet/sing-geosite/raw/rule-set/$it" }
            ),
            RoutingRuleState(
                id = "ads",
                title = { I18n.strings.routing_card_ads },
                description = { I18n.strings.routing_card_ads_desc },
                isEnabled = settings.isRoutingAdsEnabled,
                mode = settings.routingAdsMode,
                lastUpdate = settings.lastRoutingUpdateAds,
                fileNames = listOf("geosite-ads.srs"),
                urls = listOf("https://github.com/SagerNet/sing-geosite/raw/rule-set/geosite-category-ads-all.srs")
            ),
            RoutingRuleState(
                id = "cn",
                title = { I18n.strings.routing_card_cn },
                description = { I18n.strings.routing_card_cn_desc },
                isEnabled = settings.isRoutingCnEnabled,
                mode = settings.routingCnMode,
                lastUpdate = settings.lastRoutingUpdateCn,
                fileNames = listOf("geoip-cn.srs", "geosite-cn.srs"),
                urls = listOf(
                    "https://github.com/SagerNet/sing-geoip/raw/rule-set/geoip-cn.srs",
                    "https://github.com/SagerNet/sing-geosite/raw/rule-set/geosite-cn.srs"
                )
            )
        )
    }

    fun setRoutingMode(mode: String) {
        val settings = SettingsManager(getApplication())
        settings.routingMode = mode
        _routingMode.value = mode
    }

    fun setLanBypassEnabled(enabled: Boolean) {
        val settings = SettingsManager(getApplication())
        settings.isRoutingLanBypassEnabled = enabled
        _isLanBypassEnabled.value = enabled
    }

    fun applyPreset(presetId: String) {
        val settings = SettingsManager(getApplication())
        val rules = when (presetId) {
            "smart" -> mapOf(
                "main" to ("direct" to true),
                "global" to ("proxy" to true),
                "media" to ("proxy" to true),
                "social" to ("proxy" to true),
                "ads" to ("block" to true),
                "cn" to ("direct" to false)
            )
            "reset" -> RULE_IDS.associateWith { modeForRule(it) to false }
            else -> return
        }

        settings.routingMode = DEFAULT_ROUTING_MODE
        settings.isRoutingLanBypassEnabled = presetId == "smart"
        _routingMode.value = DEFAULT_ROUTING_MODE
        _isLanBypassEnabled.value = presetId == "smart"

        rules.forEach { (ruleId, config) ->
            val (mode, enabled) = config
            setRuleEnabled(settings, ruleId, enabled)
            setRuleMode(settings, ruleId, mode)
        }
        _routingRules.update { list ->
            list.map { rule ->
                val config = rules[rule.id] ?: return@map rule
                rule.copy(isEnabled = config.second, mode = config.first)
            }
        }
    }

    fun downloadAllRules() {
        _routingRules.value
            .filter { it.isEnabled && !it.isDownloading }
            .forEach { downloadRoutingRule(it.id) }
    }

    fun saveCustomRuleGroup(outbound: String, domainsText: String, ipsText: String) {
        val domains = normalizeDomains(domainsText)
        val ips = normalizeIps(ipsText)
        updateCustomRouting { config -> config.withGroup(outbound, domains, ips) }
    }

    fun addCustomRuleSet(
        name: String,
        url: String,
        outbound: String,
        localUri: Uri?,
        localFileName: String?
    ) {
        val app = getApplication<Application>()
        val id = CustomRoutingStore.newId()
        val trimmedUrl = url.trim()
        val resolvedName = name.trim().ifBlank {
            localFileName?.substringBeforeLast('.') ?: I18n.strings.routing_custom_untitled
        }

        if (localUri != null) {
            val rawExtension = localFileName?.substringAfterLast('.', "")?.lowercase().orEmpty()
            if (rawExtension != "srs" && rawExtension != "json") {
                showNotification(
                    flare.client.app.ui.notification.NotificationType.ERROR,
                    I18n.strings.routing_custom_unsupported_file,
                    3
                )
                return
            }
            val extension = CustomRoutingStore.extensionFor(localFileName.orEmpty())
            val fileName = CustomRoutingStore.newFileName(id, extension)
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    val target = File(app.filesDir, fileName)
                    app.contentResolver.openInputStream(localUri)?.use { input ->
                        target.outputStream().use { output -> input.copyTo(output) }
                    } ?: error("Cannot open file")
                    if (!isValidRuleSetFile(target)) {
                        target.delete()
                        error(I18n.strings.routing_custom_invalid_rule_set)
                    }
                    val ruleSet = CustomRuleSet(
                        id = id,
                        name = resolvedName,
                        url = "",
                        fileName = fileName,
                        outbound = outbound,
                        enabled = true,
                        lastUpdate = System.currentTimeMillis()
                    )
                    updateCustomRouting { config -> config.copy(ruleSets = config.ruleSets + ruleSet) }
                } catch (e: Exception) {
                    showNotification(
                        flare.client.app.ui.notification.NotificationType.ERROR,
                        I18n.strings.routing_custom_import_error.format(e.message ?: resolvedName),
                        3
                    )
                }
            }
            return
        }

        if (trimmedUrl.isEmpty()) return
        val extension = CustomRoutingStore.extensionFor(trimmedUrl)
        val fileName = CustomRoutingStore.newFileName(id, extension)
        val ruleSet = CustomRuleSet(
            id = id,
            name = resolvedName,
            url = trimmedUrl,
            fileName = fileName,
            outbound = outbound,
            enabled = true
        )
        updateCustomRouting { config -> config.copy(ruleSets = config.ruleSets + ruleSet) }
        startRuleSetDownload(ruleSet)
    }

    fun removeCustomRuleSet(id: String) {
        val app = getApplication<Application>()
        val ruleSet = _customRouting.value.ruleSets.firstOrNull { it.id == id } ?: return
        File(app.filesDir, ruleSet.fileName).delete()
        _downloadingRuleSets.update { it - id }
        updateCustomRouting { config ->
            config.copy(ruleSets = config.ruleSets.filterNot { it.id == id })
        }
    }

    fun toggleCustomRuleSet(id: String, enabled: Boolean) {
        updateCustomRouting { config ->
            config.copy(ruleSets = config.ruleSets.map {
                if (it.id == id) it.copy(enabled = enabled) else it
            })
        }
    }

    fun setCustomRuleSetOutbound(id: String, outbound: String) {
        updateCustomRouting { config ->
            config.copy(ruleSets = config.ruleSets.map {
                if (it.id == id) it.copy(outbound = outbound) else it
            })
        }
    }

    fun updateCustomRuleSet(id: String) {
        val ruleSet = _customRouting.value.ruleSets.firstOrNull { it.id == id } ?: return
        if (ruleSet.url.isBlank() || id in _downloadingRuleSets.value) return
        startRuleSetDownload(ruleSet)
    }

    private fun startRuleSetDownload(ruleSet: CustomRuleSet) {
        val app = getApplication<Application>()
        _downloadingRuleSets.update { it + ruleSet.id }
        GeoFileManager.downloadFile(
            app,
            ruleSet.url,
            ruleSet.fileName,
            onProgress = {},
            onSuccess = {
                val now = System.currentTimeMillis()
                val downloadedFile = File(app.filesDir, ruleSet.fileName)
                if (!isValidRuleSetFile(downloadedFile)) {
                    downloadedFile.delete()
                    _downloadingRuleSets.update { it - ruleSet.id }
                    updateCustomRouting { config ->
                        config.copy(ruleSets = config.ruleSets.filterNot { it.id == ruleSet.id })
                    }
                    viewModelScope.launch {
                        showNotification(
                            flare.client.app.ui.notification.NotificationType.ERROR,
                            I18n.strings.routing_custom_download_error.format(
                                ruleSet.name,
                                I18n.strings.routing_custom_invalid_rule_set
                            ),
                            3
                        )
                    }
                    return@downloadFile
                }
                updateCustomRouting { config ->
                    config.copy(ruleSets = config.ruleSets.map {
                        if (it.id == ruleSet.id) it.copy(lastUpdate = now) else it
                    })
                }
                _downloadingRuleSets.update { it - ruleSet.id }
                viewModelScope.launch {
                    showNotification(
                        flare.client.app.ui.notification.NotificationType.SUCCESS,
                        I18n.strings.routing_custom_downloaded.format(ruleSet.name),
                        2
                    )
                }
            },
            onError = { error ->
                File(app.filesDir, ruleSet.fileName).delete()
                _downloadingRuleSets.update { it - ruleSet.id }
                viewModelScope.launch {
                    showNotification(
                        flare.client.app.ui.notification.NotificationType.ERROR,
                        I18n.strings.routing_custom_download_error.format(ruleSet.name, error),
                        3
                    )
                }
            }
        )
    }

    private fun updateCustomRouting(transform: (CustomRoutingConfig) -> CustomRoutingConfig) {
        val settings = SettingsManager(getApplication())
        val updated = transform(_customRouting.value)
        _customRouting.value = updated
        CustomRoutingStore.save(settings, updated)
    }

    private fun showNotification(type: flare.client.app.ui.notification.NotificationType, message: String, duration: Int) {
        flare.client.app.ui.notification.AppNotificationManager.showNotification(type, message, duration)
    }

    private fun isValidRuleSetFile(file: File): Boolean {
        if (!file.exists() || file.length() == 0L) return false
        return try {
            if (file.extension.equals("json", ignoreCase = true)) {
                val root = JSONObject(file.readText())
                if (!root.has("rules")) return false
                if (!root.has("version")) {
                    val normalized = JSONObject()
                        .put("version", 1)
                        .put("rules", root.get("rules"))
                    file.writeText(normalized.toString())
                }
                true
            } else {
                file.inputStream().use { input ->
                    val header = ByteArray(3)
                    input.read(header) == 3 &&
                        header.contentEquals(byteArrayOf('S'.code.toByte(), 'R'.code.toByte(), 'S'.code.toByte()))
                }
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun normalizeDomains(text: String): List<String> {        return text.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") && !it.startsWith("//") }
            .mapNotNull { raw ->
                var value = raw.substringBefore('#').substringBefore(' ').trim().lowercase()
                if (value.contains("://")) value = value.substringAfter("://")
                value = value.substringBefore('/').substringBefore('?').trim()
                    .trimStart('.').removePrefix("*.")
                value.takeIf {
                    it.isNotEmpty() && !it.startsWith("geosite:") && !it.startsWith("geoip:")
                }
            }
            .distinct()
            .toList()
    }

    private fun normalizeIps(text: String): List<String> {
        val ipv4Regex = Regex("^\\d{1,3}(\\.\\d{1,3}){3}$")
        val ipv6Regex = Regex("^[0-9a-fA-F:]+$")
        return text.lineSequence()
            .map { it.substringBefore('#').substringBefore(' ').trim() }
            .filter { it.isNotEmpty() }
            .mapNotNull { value ->
                val address = value.substringBefore('/')
                val prefix = value.substringAfter('/', "")
                val isIpv4 = ipv4Regex.matches(address) &&
                    address.split('.').all { octet -> octet.toIntOrNull()?.let { it in 0..255 } == true }
                val isIpv6 = address.contains(':') && ipv6Regex.matches(address)
                if (!isIpv4 && !isIpv6) return@mapNotNull null
                if (prefix.isEmpty()) {
                    return@mapNotNull if (isIpv4) "$address/32" else "$address/128"
                }
                val prefixValue = prefix.toIntOrNull() ?: return@mapNotNull null
                if (isIpv4 && prefixValue !in 0..32) return@mapNotNull null
                if (isIpv6 && prefixValue !in 0..128) return@mapNotNull null
                "$address/$prefixValue"
            }
            .distinct()
            .toList()
    }

    private fun modeForRule(ruleId: String): String = when (ruleId) {
        "global" -> "proxy"
        "ads" -> "block"
        else -> "direct"
    }

    private fun setRuleEnabled(settings: SettingsManager, ruleId: String, enabled: Boolean) {
        when (ruleId) {
            "main" -> settings.isRoutingMainEnabled = enabled
            "global" -> settings.isRoutingGlobalEnabled = enabled
            "media" -> settings.isRoutingMediaEnabled = enabled
            "social" -> settings.isRoutingSocialEnabled = enabled
            "ads" -> settings.isRoutingAdsEnabled = enabled
            "cn" -> settings.isRoutingCnEnabled = enabled
        }
    }

    private fun setRuleMode(settings: SettingsManager, ruleId: String, mode: String) {
        when (ruleId) {
            "main" -> settings.routingMainMode = mode
            "global" -> settings.routingGlobalMode = mode
            "media" -> settings.routingMediaMode = mode
            "social" -> settings.routingSocialMode = mode
            "ads" -> settings.routingAdsMode = mode
            "cn" -> settings.routingCnMode = mode
        }
    }

    fun toggleRoutingRule(ruleId: String, enabled: Boolean) {
        val settings = SettingsManager(getApplication())
        setRuleEnabled(settings, ruleId, enabled)
        _routingRules.update { list ->
            list.map { if (it.id == ruleId) it.copy(isEnabled = enabled) else it }
        }
    }

    fun setRoutingRuleMode(ruleId: String, mode: String) {
        val settings = SettingsManager(getApplication())
        setRuleMode(settings, ruleId, mode)
        _routingRules.update { list ->
            list.map { if (it.id == ruleId) it.copy(mode = mode) else it }
        }
    }

    fun downloadRoutingRule(ruleId: String) {
        val app = getApplication<Application>()
        val rule = _routingRules.value.find { it.id == ruleId } ?: return
        if (rule.isDownloading) return

        _routingRules.update { list ->
            list.map { if (it.id == ruleId) it.copy(isDownloading = true, progress = 0) else it }
        }

        val fileNames = rule.fileNames
        val urls = rule.urls
        val totalFiles = fileNames.size
        val progressMap = java.util.concurrent.ConcurrentHashMap<Int, Int>()
        val completedFiles = java.util.concurrent.atomic.AtomicInteger(0)
        val hasError = java.util.concurrent.atomic.AtomicBoolean(false)

        for (i in 0 until totalFiles) {
            flare.client.app.singbox.GeoFileManager.downloadFile(
                app,
                urls[i],
                fileNames[i],
                onProgress = { p ->
                    if (hasError.get()) return@downloadFile
                    progressMap[i] = p
                    val totalProgress = if (totalFiles > 0) progressMap.values.sum() / totalFiles else 0
                    _routingRules.update { list ->
                        list.map { if (it.id == ruleId) it.copy(progress = totalProgress) else it }
                    }
                },
                onSuccess = {
                    if (hasError.get()) return@downloadFile
                    if (completedFiles.incrementAndGet() == totalFiles) {
                        val now = System.currentTimeMillis()
                        val settings = SettingsManager(app)
                        viewModelScope.launch {
                            when (ruleId) {
                                "main" -> settings.lastRoutingUpdateMain = now
                                "global" -> settings.lastRoutingUpdateGlobal = now
                                "media" -> settings.lastRoutingUpdateMedia = now
                                "social" -> settings.lastRoutingUpdateSocial = now
                                "ads" -> settings.lastRoutingUpdateAds = now
                                "cn" -> settings.lastRoutingUpdateCn = now
                            }
                            _routingRules.update { list ->
                                list.map { if (it.id == ruleId) it.copy(isDownloading = false, progress = 100, lastUpdate = now) else it }
                            }
                            flare.client.app.ui.notification.AppNotificationManager.showNotification(
                                flare.client.app.ui.notification.NotificationType.SUCCESS,
                                I18n.strings.routing_success_generic.format(rule.title()), 2
                            )
                        }
                    }
                },
                onError = { err ->
                    if (hasError.compareAndSet(false, true)) {
                        viewModelScope.launch {
                            _routingRules.update { list ->
                                list.map { if (it.id == ruleId) it.copy(isDownloading = false, progress = 0) else it }
                            }
                            flare.client.app.ui.notification.AppNotificationManager.showNotification(
                                flare.client.app.ui.notification.NotificationType.ERROR,
                                I18n.strings.error_downloading_rule.format(rule.title(), err), 3
                            )
                        }
                    }
                }
            )
        }
    }
}
