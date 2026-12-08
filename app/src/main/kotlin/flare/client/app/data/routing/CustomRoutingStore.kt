package flare.client.app.data.routing

import flare.client.app.data.SettingsManager
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

const val OUTBOUND_PROXY = "proxy"
const val OUTBOUND_DIRECT = "direct"
const val OUTBOUND_BLOCK = "block"

data class CustomRuleSet(
    val id: String,
    val name: String,
    val url: String,
    val fileName: String,
    val outbound: String,
    val enabled: Boolean,
    val lastUpdate: Long = 0L
) {
    val ruleTag: String
        get() = "custom-$id"
}

data class CustomRuleGroup(
    val outbound: String,
    val domains: List<String> = emptyList(),
    val ips: List<String> = emptyList()
) {
    val isEmpty: Boolean
        get() = domains.isEmpty() && ips.isEmpty()
}

data class CustomRoutingConfig(
    val ruleSets: List<CustomRuleSet> = emptyList(),
    val groups: List<CustomRuleGroup> = defaultGroups()
) {
    fun group(outbound: String): CustomRuleGroup =
        groups.firstOrNull { it.outbound == outbound } ?: CustomRuleGroup(outbound)

    fun withGroup(outbound: String, domains: List<String>, ips: List<String>): CustomRoutingConfig {
        val updated = CustomRuleGroup(outbound, domains, ips)
        val exists = groups.any { it.outbound == outbound }
        val newGroups = if (exists) {
            groups.map { if (it.outbound == outbound) updated else it }
        } else {
            groups + updated
        }
        return copy(groups = newGroups.sortedBy { outboundOrder(it.outbound) })
    }
}

private fun defaultGroups(): List<CustomRuleGroup> = listOf(
    CustomRuleGroup(OUTBOUND_PROXY),
    CustomRuleGroup(OUTBOUND_DIRECT),
    CustomRuleGroup(OUTBOUND_BLOCK)
)

private fun outboundOrder(outbound: String): Int = when (outbound) {
    OUTBOUND_PROXY -> 0
    OUTBOUND_DIRECT -> 1
    OUTBOUND_BLOCK -> 2
    else -> 3
}

object CustomRoutingStore {

    fun load(settings: SettingsManager): CustomRoutingConfig = parse(settings.customRoutingConfig)

    fun save(settings: SettingsManager, config: CustomRoutingConfig) {
        settings.customRoutingConfig = serialize(config)
    }

    fun parse(raw: String): CustomRoutingConfig {
        if (raw.isBlank()) return CustomRoutingConfig()
        return try {
            val root = JSONObject(raw)
            val ruleSets = root.optJSONArray("ruleSets")?.let { array ->
                (0 until array.length()).mapNotNull { index ->
                    array.optJSONObject(index)?.let { parseRuleSet(it) }
                }
            }.orEmpty()
            val groups = root.optJSONArray("groups")?.let { array ->
                (0 until array.length()).mapNotNull { index ->
                    array.optJSONObject(index)?.let { parseGroup(it) }
                }
            }.orEmpty()
            CustomRoutingConfig(
                ruleSets = ruleSets,
                groups = mergeGroups(groups)
            )
        } catch (_: Exception) {
            CustomRoutingConfig()
        }
    }

    fun serialize(config: CustomRoutingConfig): String {
        val root = JSONObject()
        root.put("ruleSets", JSONArray().also { array ->
            config.ruleSets.forEach { ruleSet ->
                array.put(JSONObject().apply {
                    put("id", ruleSet.id)
                    put("name", ruleSet.name)
                    put("url", ruleSet.url)
                    put("fileName", ruleSet.fileName)
                    put("outbound", ruleSet.outbound)
                    put("enabled", ruleSet.enabled)
                    put("lastUpdate", ruleSet.lastUpdate)
                })
            }
        })
        root.put("groups", JSONArray().also { array ->
            config.groups.forEach { group ->
                array.put(JSONObject().apply {
                    put("outbound", group.outbound)
                    put("domains", JSONArray(group.domains))
                    put("ips", JSONArray(group.ips))
                })
            }
        })
        return root.toString()
    }

    fun newId(): String = UUID.randomUUID().toString().replace("-", "").take(12)

    fun newFileName(id: String, extension: String): String {
        val normalized = extension.trim().lowercase().ifBlank { "srs" }
        return "custom-routing-$id.$normalized"
    }

    fun extensionFor(source: String): String {
        val clean = source.substringBefore('?').substringBefore('#')
        val extension = clean.substringAfterLast('.', "")
        return if (extension.equals("json", ignoreCase = true)) "json" else "srs"
    }

    private fun parseRuleSet(obj: JSONObject): CustomRuleSet = CustomRuleSet(
        id = obj.optString("id"),
        name = obj.optString("name"),
        url = obj.optString("url"),
        fileName = obj.optString("fileName"),
        outbound = obj.optString("outbound").ifBlank { OUTBOUND_PROXY },
        enabled = obj.optBoolean("enabled", true),
        lastUpdate = obj.optLong("lastUpdate", 0L)
    )

    private fun parseGroup(obj: JSONObject): CustomRuleGroup = CustomRuleGroup(
        outbound = obj.optString("outbound"),
        domains = obj.optJSONArray("domains").toStringList(),
        ips = obj.optJSONArray("ips").toStringList()
    )

    private fun mergeGroups(groups: List<CustomRuleGroup>): List<CustomRuleGroup> {
        return defaultGroups().map { default ->
            groups.firstOrNull { it.outbound == default.outbound } ?: default
        }
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return (0 until length()).mapNotNull { optString(it).takeIf(String::isNotBlank) }
    }
}
