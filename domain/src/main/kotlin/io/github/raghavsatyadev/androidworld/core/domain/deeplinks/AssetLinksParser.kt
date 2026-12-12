package io.github.raghavsatyadev.androidworld.core.domain.deeplinks

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject

sealed interface AssetLinksResult {
    data class Valid(val rules: List<DynamicRule>) : AssetLinksResult
    data class Invalid(val reason: String) : AssetLinksResult
}

object AssetLinksParser {
    private const val RELATION = "delegate_permission/common.handle_all_urls"

    fun parse(json: String, packageName: String, certificatesSha256: Set<String>): AssetLinksResult {
        val statements = runCatching { Json.parseToJsonElement(json) as? JsonArray }.getOrNull()
            ?: return AssetLinksResult.Invalid("assetlinks.json is not a JSON array")
        val normalizedCertificates = certificatesSha256.map(::normalizeCertificate).toSet()
        val statement = statements.mapNotNull { it as? JsonObject }.firstOrNull { item ->
            val relations = (item["relation"] as? JsonArray)?.mapNotNull { it.constraint() }.orEmpty()
            val target = item["target"] as? JsonObject
            val remoteCerts = (target?.get("sha256_cert_fingerprints") as? JsonArray)
                ?.mapNotNull { it.constraint() }?.map(::normalizeCertificate).orEmpty()
            RELATION in relations && target?.get("namespace").constraint() == "android_app" &&
                target?.get("package_name").constraint() == packageName && remoteCerts.any { it in normalizedCertificates }
        } ?: return AssetLinksResult.Invalid("no matching handle_all_urls statement for package and certificate")
        val extension = (statement["relation_extensions"] as? JsonObject)?.get(RELATION) as? JsonObject
        val components = extension?.get("dynamic_app_link_components") as? JsonArray ?: return AssetLinksResult.Valid(emptyList())
        val rules = components.mapNotNull { element ->
            val rule = element as? JsonObject ?: return@mapNotNull null
            DynamicRule(
                exclude = (rule["exclude"] as? JsonPrimitive)?.booleanOrNull == true,
                path = rule["/"].constraint(),
                fragment = rule["#"].constraint(),
                query = (rule["?"] as? JsonObject)?.mapValues { (it.value as? JsonPrimitive)?.content ?: it.value.toString() }.orEmpty(),
            )
        }
        return AssetLinksResult.Valid(rules)
    }

    private fun normalizeCertificate(value: String) = value.filter(Char::isLetterOrDigit).uppercase()

    /** Primitive values as text; a non-primitive value (object or array) is kept as its JSON text so it cannot match, instead of throwing. */
    private fun JsonElement?.constraint(): String? = when (this) {
        null, JsonNull -> null
        is JsonPrimitive -> contentOrNull
        else -> toString()
    }
}

fun AssetLinksResult.Valid.allows(path: String, query: String, fragment: String): Boolean {
    if (rules.isEmpty()) return true
    val queryValues = query.split('&').filter(String::isNotEmpty).associate { part ->
        part.substringBefore('=') to part.substringAfter('=', "")
    }
    val matched = rules.firstOrNull { rule ->
        glob(rule.path, path) && glob(rule.fragment, fragment) && rule.query.all { (key, expected) ->
            queryValues[key]?.let { glob(expected, it) } == true
        }
    } ?: return false
    return !matched.exclude
}

fun AppLinkVerification.allows(uri: String): Boolean {
    if (remoteValid != true || dynamicRules.isEmpty()) return true
    val parsed = Regex("""^[A-Za-z][A-Za-z0-9+.-]*://[^/?#]+([^?#]*)(?:\?([^#]*))?(?:#(.*))?$""").matchEntire(uri)
        ?: return false
    return AssetLinksResult.Valid(dynamicRules).allows(parsed.groupValues[1], parsed.groupValues[2], parsed.groupValues[3])
}

private fun glob(pattern: String?, value: String): Boolean {
    if (pattern == null) return true
    val regex = buildString {
        append('^')
        pattern.forEach { character -> when (character) {
            '*' -> append(".*")
            '?' -> append('.')
            else -> append(Regex.escape(character.toString()))
        } }
        append('$')
    }
    return Regex(regex).matches(value)
}
