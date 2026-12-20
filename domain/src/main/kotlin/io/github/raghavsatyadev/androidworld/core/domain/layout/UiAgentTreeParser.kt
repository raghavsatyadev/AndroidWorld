package io.github.raghavsatyadev.androidworld.core.domain.layout

import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject

/**
 * Parses the compact flat-node JSON produced by `UiAgentMain` into the same [UiNode] hierarchy
 * used by `UiAutomatorXmlParser` and `AndroidCliLayoutParser`.
 *
 * Wire format:
 * `{"ok":true,"nodes":[{"p":-1,"cls":"...","id":"...","text":"...","desc":"...","pkg":"...","b":[l,t,r,b],"f":"ce"}, ...]}`
 *
 * Flag characters in `f`:
 * - `c` clickable, `l` longClickable, `f` focusable, `e` enabled,
 * - `k` checkable, `K` checked, `s` selected, `S` scrollable, `p` password.
 */
object UiAgentTreeParser {
    private val json = Json { ignoreUnknownKeys = true }

    fun parseTree(line: String): UiNode? {
        val obj = runCatching { json.parseToJsonElement(line).jsonObject }.getOrNull() ?: return null
        if ((obj["ok"] as? JsonPrimitive)?.booleanOrNull != true) return null
        val rawNodes = (obj["nodes"] as? JsonArray) ?: return null
        if (rawNodes.isEmpty()) return null

        val count = rawNodes.size
        val childrenOf = Array(count) { mutableListOf<Int>() }
        val topLevelIndices = mutableListOf<Int>()
        val entries = arrayOfNulls<JsonObject>(count)

        for (i in 0 until count) {
            val item = rawNodes[i] as? JsonObject ?: return null
            entries[i] = item
            val parent = (item["p"] as? JsonPrimitive)?.intOrNull ?: -1
            if (parent in 0 until i) {
                childrenOf[parent] += i
            } else {
                topLevelIndices += i
            }
        }
        if (topLevelIndices.isEmpty()) return null

        var nextId = 0
        fun build(index: Int): UiNode {
            val id = nextId++
            val item = entries[index]!!
            val flagsText = item.str("f")
            val children = childrenOf[index].map(::build)
            return UiNode(
                id = id,
                className = item.str("cls"),
                resourceId = item.str("id"),
                text = item.str("text"),
                contentDescription = item.str("desc"),
                packageName = item.str("pkg"),
                bounds = parseBounds(item["b"] as? JsonArray),
                flags = UiNodeFlags(
                    clickable = 'c' in flagsText,
                    longClickable = 'l' in flagsText,
                    focusable = 'f' in flagsText,
                    focused = 'F' in flagsText,
                    editable = 'E' in flagsText,
                    enabled = 'e' in flagsText,
                    checkable = 'k' in flagsText,
                    checked = 'K' in flagsText,
                    selected = 's' in flagsText,
                    scrollable = 'S' in flagsText,
                    password = 'p' in flagsText,
                ),
                children = children,
            )
        }

        return if (topLevelIndices.size == 1) {
            build(topLevelIndices.single())
        } else {
            val rootId = nextId++
            val roots = topLevelIndices.map(::build)
            val nonEmpty = roots.map { it.bounds }.filterNot { it.isEmpty }
            val bounds = if (nonEmpty.isEmpty()) {
                PixelRect.EMPTY
            } else {
                PixelRect(
                    nonEmpty.minOf { it.left },
                    nonEmpty.minOf { it.top },
                    nonEmpty.maxOf { it.right },
                    nonEmpty.maxOf { it.bottom },
                )
            }
            UiNode(id = rootId, className = "hierarchy", bounds = bounds, children = roots)
        }
    }

    /** Returns `true` when an action response (`type`, `tap`, `swipe`, `key`, `ping`) reported `{"ok":true}`. */
    fun isOkResponse(line: String): Boolean {
        val obj = runCatching { json.parseToJsonElement(line).jsonObject }.getOrNull() ?: return false
        return (obj["ok"] as? JsonPrimitive)?.booleanOrNull == true
    }

    /** Decodes a PNG screenshot returned by `shot` (`{"ok":true,"png":"<base64>"}`), or `null` on failure. */
    @OptIn(ExperimentalEncodingApi::class)
    fun parseScreenshot(line: String): ByteArray? {
        val obj = runCatching { json.parseToJsonElement(line).jsonObject }.getOrNull() ?: return null
        if ((obj["ok"] as? JsonPrimitive)?.booleanOrNull != true) return null
        val encoded = (obj["png"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotEmpty() } ?: return null
        return runCatching { Base64.decode(encoded) }.getOrNull()?.takeIf { it.isNotEmpty() }
    }

    private fun parseBounds(array: JsonArray?): PixelRect {
        if (array == null || array.size < 4) return PixelRect.EMPTY
        val l = (array[0] as? JsonPrimitive)?.intOrNull ?: return PixelRect.EMPTY
        val t = (array[1] as? JsonPrimitive)?.intOrNull ?: return PixelRect.EMPTY
        val r = (array[2] as? JsonPrimitive)?.intOrNull ?: return PixelRect.EMPTY
        val b = (array[3] as? JsonPrimitive)?.intOrNull ?: return PixelRect.EMPTY
        return PixelRect(l, t, r, b)
    }

    private fun JsonObject.str(key: String): String = (this[key] as? JsonPrimitive)?.contentOrNull.orEmpty()
}
