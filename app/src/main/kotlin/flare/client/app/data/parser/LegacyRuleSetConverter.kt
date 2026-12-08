package flare.client.app.data.parser

import org.json.JSONArray
import org.json.JSONObject

internal data class LegacyRuleSetDefinition(
    val tag: String,
    val localFile: String? = null,
    val remoteFile: String? = null
)

internal object LegacyRuleSetConverter {

    private const val GEOSITE_REPO = "https://raw.githubusercontent.com/SagerNet/sing-geosite/rule-set"
    private const val GEOIP_REPO = "https://raw.githubusercontent.com/SagerNet/sing-geoip/rule-set"

    fun resolve(kind: String, rawValue: String): LegacyRuleSetDefinition? {
        val value = rawValue.substringAfter(':').lowercase().trim()
        if (value.isEmpty()) return null
        if (kind == "geoip" && value == "private") return null

        if (kind == "geosite") {
            return when (value) {
                "ru", "category-ru" -> LegacyRuleSetDefinition("geosite-ru", localFile = "geosite-ru.srs")
                "ads", "category-ads", "category-ads-all" ->
                    LegacyRuleSetDefinition("geosite-ads", remoteFile = "geosite-category-ads-all.srs")
                "global", "geolocation-!cn" ->
                    LegacyRuleSetDefinition("geosite-global", remoteFile = "geosite-geolocation-!cn.srs")
                "cn", "category-cn" ->
                    LegacyRuleSetDefinition("geosite-cn", remoteFile = "geosite-cn.srs")
                else -> LegacyRuleSetDefinition(
                    tag = "geosite-${slug(value.removePrefix("category-"))}",
                    remoteFile = "geosite-$value.srs"
                )
            }
        }

        return when (value) {
            "ru" -> LegacyRuleSetDefinition("geoip-ru", localFile = "geoip-ru.srs")
            else -> LegacyRuleSetDefinition(
                tag = "geoip-${slug(value)}",
                remoteFile = "geoip-$value.srs"
            )
        }
    }

    fun ensureDefinition(route: JSONObject, definition: LegacyRuleSetDefinition) {
        val ruleSets = route.optJSONArray("rule_set") ?: JSONArray().also { route.put("rule_set", it) }
        for (i in 0 until ruleSets.length()) {
            if (ruleSets.optJSONObject(i)?.optString("tag") == definition.tag) return
        }
        ruleSets.put(
            JSONObject().apply {
                put("tag", definition.tag)
                put("format", "binary")
                if (definition.localFile != null) {
                    put("type", "local")
                    put("path", definition.localFile)
                } else {
                    put("type", "remote")
                    val repo = if (definition.tag.startsWith("geoip-")) GEOIP_REPO else GEOSITE_REPO
                    put("url", "$repo/${definition.remoteFile}")
                }
            }
        )
    }

    private fun slug(value: String): String {
        return value.replace(Regex("[^a-z0-9-]+"), "-").trim('-')
    }
}
