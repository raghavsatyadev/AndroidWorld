package io.github.raghavsatyadev.androidworld.core.application.mcp.tools

import io.github.raghavsatyadev.androidworld.core.application.layout.LayoutCapture
import io.github.raghavsatyadev.androidworld.core.application.mcp.McpArgumentException
import io.github.raghavsatyadev.androidworld.core.application.mcp.McpCallContext
import io.github.raghavsatyadev.androidworld.core.application.mcp.McpContent
import io.github.raghavsatyadev.androidworld.core.application.mcp.McpTool
import io.github.raghavsatyadev.androidworld.core.application.mcp.McpToolResult
import io.github.raghavsatyadev.androidworld.core.application.mcp.optionalBoolean
import io.github.raghavsatyadev.androidworld.core.application.mcp.optionalDouble
import io.github.raghavsatyadev.androidworld.core.application.mcp.optionalString
import io.github.raghavsatyadev.androidworld.core.application.mcp.requireString
import io.github.raghavsatyadev.androidworld.core.domain.adb.DeviceSerial
import io.github.raghavsatyadev.androidworld.core.domain.capture.MarkBox
import io.github.raghavsatyadev.androidworld.core.domain.capture.PngSize
import io.github.raghavsatyadev.androidworld.core.domain.capture.ScreenMark
import io.github.raghavsatyadev.androidworld.core.domain.input.InputCommands
import io.github.raghavsatyadev.androidworld.core.domain.input.SystemKey
import io.github.raghavsatyadev.androidworld.core.domain.layout.AccessibilityAudit
import io.github.raghavsatyadev.androidworld.core.domain.layout.PixelRect
import io.github.raghavsatyadev.androidworld.core.domain.layout.UiAgentOutcomeUnknownException
import io.github.raghavsatyadev.androidworld.core.domain.layout.UiHierarchy
import io.github.raghavsatyadev.androidworld.core.domain.layout.UiNode
import io.github.raghavsatyadev.androidworld.core.domain.layout.UiTreeDiff
import io.github.raghavsatyadev.androidworld.core.domain.layout.UiTreeText
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonObject

/** A tool defined by its metadata and a block. */
class SimpleTool(
    override val name: String,
    override val description: String,
    override val readOnly: Boolean,
    override val inputSchema: JsonObject,
    override val destructive: Boolean = false,
    private val block: suspend (JsonObject, McpCallContext) -> McpToolResult,
) : McpTool {
    override suspend fun call(arguments: JsonObject, context: McpCallContext): McpToolResult = try {
        block(arguments, context)
    } catch (failure: McpToolFailure) {
        McpToolResult.error(failure.message.orEmpty())
    } catch (bad: McpArgumentException) {
        McpToolResult.error("Invalid arguments: ${bad.message}")
    }
}

/**
 * See and Act tools: screenshot, UI tree, accessibility audit, tap, swipe, typing and keys
 * (task 065). Positions are dp, like layout code; the device works in pixels.
 */
@OptIn(ExperimentalEncodingApi::class)
fun screenAndInputTools(env: McpToolEnvironment): List<McpTool> = listOf(
    SimpleTool(
        "screenshot",
        "Screenshot of the device screen, scaled so 1 px = 1 dp — the coordinates get_ui and tap use. " +
            "Prefer get_ui to read text or find elements; use this to check visuals. annotate=true draws numbered boxes: " +
            "tree elements with their get_ui ref, and m1, m2… for shapes the UI tree does not describe (games, canvas, Flutter) — tap mark=N.",
        readOnly = true,
        inputSchema = schema(SERIAL, bool("annotate", "Draw numbered boxes on elements.")),
    ) { args, context ->
        val serial = env.device(args)
        // Without a UI tree (a screen that never stops animating) the picture still comes, in dp (task 066).
        var source: String? = null
        val (raw, h, note) = when (val snapshot = env.layout.snapshot(serial)) {
            is LayoutCapture.Captured -> Triple(snapshot.value.png, snapshot.value.hierarchy, null).also { source = snapshot.source }
            is LayoutCapture.Failed -> when (val screen = env.layout.screen(serial)) {
                is LayoutCapture.Failed -> return@SimpleTool McpToolResult.error(snapshot.reason)
                is LayoutCapture.Captured -> {
                    source = "image: ${screen.source}"
                    val (w, hgt) = PngSize.of(screen.value.png) ?: return@SimpleTool McpToolResult.error(snapshot.reason)
                    val root = UiNode(id = 0, bounds = PixelRect(0, 0, w, hgt))
                    Triple(screen.value.png, UiHierarchy(root, screen.value.densityDpi), "UI tree unavailable: ${snapshot.reason}")
                }
            }
        }
        val width = h.dp(h.root.bounds.width).roundToInt()
        val height = h.dp(h.root.bounds.height).roundToInt()
        val png = env.imageScaler.scale(raw, width, height) ?: raw
        val result = if (args.optionalBoolean("annotate") == true) {
            env.remember(serial, h, context.sessionId)
            env.annotated(serial, png, h, context.sessionId)
        } else {
            McpToolResult(listOf(McpContent.Image(Base64.encode(png)), McpContent.Text(UiTreeText.screenSummary(h))))
        }
        result.withNote(listOfNotNull(note, sourceLine(source)).joinToString("\n"))
    },
    SimpleTool(
        "get_ui",
        "The screen's UI as compact text, one element per line: [ref] Class \"text\" #id @x,y WxH flags (dp). " +
            "Use the ref with tap and swipe. Works for Compose and Views.",
        readOnly = true,
        inputSchema = schema(
            SERIAL,
            bool("interactive_only", "Only elements you can tap, type into or scroll."),
            str("query", "Only elements whose text, description or id contains this."),
        ),
    ) { args, context ->
        val serial = env.device(args)
        val (h, source) = env.freshHierarchy(serial, sessionId = context.sessionId, store = true)
        val query = args.optionalString("query")
        val body = if (query != null) {
            UiTreeText.matches(query, h).joinToString("\n") { UiTreeText.line(it, h) }.ifEmpty { "Nothing on screen contains \"$query\"." }
        } else {
            UiTreeText.tree(h, interactiveOnly = args.optionalBoolean("interactive_only") ?: false)
        }
        McpToolResult.text(listOfNotNull(UiTreeText.screenSummary(h), body, sourceLine(source)).joinToString("\n"))
    },
    SimpleTool(
        "accessibility_audit",
        "TalkBack order of the screen with what each stop announces and its problems: missing labels, " +
            "touch targets under 48 dp, images without a description. Each stop has its get_ui ref and frame in dp. " +
            "Approximates TalkBack from the UI tree; vendor builds (e.g. Samsung) may word announcements differently. Markdown.",
        readOnly = true,
        inputSchema = schema(SERIAL),
    ) { args, context ->
        val serial = env.device(args)
        val (h, source) = env.freshHierarchy(serial, sessionId = context.sessionId, store = true)
        McpToolResult.text(listOfNotNull(AccessibilityAudit.audit(h).markdown(), sourceLine(source)).joinToString("\n\n"))
    },
    SimpleTool(
        "tap",
        "Tap an element by ref (from get_ui), by visible text, by mark (from screenshot annotate=true), or at x,y in dp. " +
            "Give one. long=true long-presses.",
        readOnly = false,
        inputSchema = schema(
            SERIAL, int("ref", "Element ref from get_ui."), str("text", "Visible text or description."), int("mark", "Mark mN from an annotated screenshot."),
            num("x", "dp"), num("y", "dp"), bool("long", "Long-press."), RETURN_UI, EXPECT_TEXT, EXPECT_GONE, TIMEOUT_MS,
        ),
    ) { args, context ->
        val serial = env.device(args)
        val target = env.point(serial, args, allowText = true, sessionId = context.sessionId)
        val before = env.lastHierarchy(serial, context.sessionId)
        val h = target.hierarchy
        val x = h.px(target.x).roundToInt()
        val y = h.px(target.y).roundToInt()
        val isLong = args.optionalBoolean("long") == true
        val injectedViaHelper = try {
            if (isLong) env.uiAgent?.longPress(serial, x, y) == true
            else env.uiAgent?.tap(serial, x, y) == true
        } catch (unknown: UiAgentOutcomeUnknownException) {
            throw McpToolFailure(unknown.message ?: "Tap sent to device, outcome unknown (not retried).")
        }
        if (!injectedViaHelper) {
            val request = if (isLong) InputCommands.longPress(serial, x, y) else InputCommands.tap(serial, x, y)
            env.requireShell(request, "tap")
        }
        env.reply(serial, args, "Tapped ${target.label} at ${target.x.roundToInt()},${target.y.roundToInt()} dp.", before, context.sessionId)
    },
    SimpleTool(
        "swipe",
        "Swipe or scroll: direction up/down/left/right over an element (ref) or the screen centre, or from x,y to x2,y2 in dp. " +
            "\"up\" moves content up (scrolls down the page).",
        readOnly = false,
        inputSchema = schema(
            SERIAL,
            str("direction", "Finger direction.", oneOf = listOf("up", "down", "left", "right")),
            int("ref", "Element to swipe over."),
            int("mark", "Mark to swipe over."),
            num("x", "Start x, dp"), num("y", "Start y, dp"), num("x2", "End x, dp"), num("y2", "End y, dp"),
            int("duration_ms", "Default 300."),
            RETURN_UI, EXPECT_TEXT, EXPECT_GONE, TIMEOUT_MS,
        ),
    ) { args, context ->
        val serial = env.device(args)
        val before = env.lastHierarchy(serial, context.sessionId)
        val duration = (args.optionalDouble("duration_ms") ?: 300.0).toInt().coerceIn(50, 5_000)
        val x2 = args.optionalDouble("x2")
        val y2 = args.optionalDouble("y2")
        val h: UiHierarchy
        val from: Pair<Double, Double>
        val to: Pair<Double, Double>
        if (x2 != null && y2 != null) {
            val start = env.point(serial, args, allowText = false, sessionId = context.sessionId)
            h = start.hierarchy
            from = start.x to start.y
            to = x2 to y2
        } else {
            val direction = args.optionalString("direction") ?: throw McpArgumentException("Give direction, or x,y and x2,y2.")
            val area = env.point(serial, args, allowText = false, sessionId = context.sessionId)
            h = area.hierarchy
            val reach = 0.35 * if (direction == "left" || direction == "right") area.width else area.height
            from = area.x to area.y
            to = when (direction) {
                "up" -> area.x to area.y - reach
                "down" -> area.x to area.y + reach
                "left" -> area.x - reach to area.y
                "right" -> area.x + reach to area.y
                else -> throw McpArgumentException("direction must be up, down, left or right")
            }
        }
        fun px(v: Double) = h.px(v).roundToInt()
        val x1 = px(from.first)
        val y1 = px(from.second)
        val x2Px = px(to.first)
        val y2Px = px(to.second)
        val swipedViaHelper = try {
            env.uiAgent?.swipe(serial, x1, y1, x2Px, y2Px, duration) == true
        } catch (unknown: UiAgentOutcomeUnknownException) {
            throw McpToolFailure(unknown.message ?: "Swipe sent to device, outcome unknown (not retried).")
        }
        if (!swipedViaHelper) {
            env.requireShell(InputCommands.swipe(serial, x1, y1, x2Px, y2Px, duration), "swipe")
        }
        env.reply(serial, args, "Swiped from ${from.first.roundToInt()},${from.second.roundToInt()} to ${to.first.roundToInt()},${to.second.roundToInt()} dp.", before, context.sessionId)
    },
    SimpleTool(
        "type_text",
        "Type into the focused field (tap it first). Supports Unicode and multiline text via the on-device helper, falling back to printable ASCII via adb.",
        readOnly = false,
        inputSchema = schema(
            SERIAL, str("text", "Text to type.", required = true), bool("submit", "Press Enter after typing."),
            RETURN_UI, EXPECT_TEXT, EXPECT_GONE, TIMEOUT_MS,
        ),
    ) { args, context ->
        val serial = env.device(args)
        val before = env.lastHierarchy(serial, context.sessionId)
        val text = args.requireString("text")
        val typedViaHelper = try {
            env.uiAgent?.typeText(serial, text) == true
        } catch (unknown: UiAgentOutcomeUnknownException) {
            throw McpToolFailure(unknown.message ?: "Text sent to device, outcome unknown (not retried).")
        }
        if (!typedViaHelper) {
            val requests = try {
                InputCommands.typeText(serial, text)
            } catch (e: IllegalArgumentException) {
                throw McpArgumentException("adb can type printable ASCII only. Use submit for Enter.")
            }
            requests.forEach { env.requireShell(it, "type_text") }
        }
        if (args.optionalBoolean("submit") == true) {
            val enterCode = SystemKey.Enter.keyCode
            val sent = try {
                enterCode != null && env.uiAgent?.pressKey(serial, enterCode) == true
            } catch (unknown: UiAgentOutcomeUnknownException) {
                throw McpToolFailure(unknown.message ?: "Enter key sent to device, outcome unknown (not retried).")
            }
            if (!sent) env.requireShell(InputCommands.key(serial, SystemKey.Enter), "press_key")
        }
        val chars = if (text.length == 1) "1 character" else "${text.length} characters"
        env.reply(serial, args, "Typed $chars.", before, context.sessionId)
    },
    SimpleTool(
        "press_key",
        "Press a system key. escape also hides the keyboard; delete is backspace.",
        readOnly = false,
        inputSchema = schema(
            SERIAL, str("key", "Key.", required = true, oneOf = SystemKey.entries.map { it.id }),
            int("times", "Repeat count, 1–50. Default 1."), RETURN_UI, EXPECT_TEXT, EXPECT_GONE, TIMEOUT_MS,
        ),
    ) { args, context ->
        val serial = env.device(args)
        val before = env.lastHierarchy(serial, context.sessionId)
        val key = SystemKey.of(args.requireString("key")) ?: throw McpArgumentException("unknown key")
        val times = (args.optionalDouble("times") ?: 1.0).toInt().coerceIn(1, 50)
        val keyCode = key.keyCode
        repeat(times) {
            val sent = try {
                keyCode != null && env.uiAgent?.pressKey(serial, keyCode) == true
            } catch (unknown: UiAgentOutcomeUnknownException) {
                throw McpToolFailure(unknown.message ?: "Key press sent to device, outcome unknown (not retried).")
            }
            if (!sent) env.requireShell(InputCommands.key(serial, key), "press_key")
        }
        env.reply(serial, args, "Pressed ${key.id}${if (times > 1) " $times times" else ""}.", before, context.sessionId)
    },
)

/** Where a gesture lands, in dp, with the element it belongs to. */
internal data class GestureTarget(
    val x: Double,
    val y: Double,
    val width: Double,
    val height: Double,
    val label: String,
    val hierarchy: UiHierarchy,
)

/** Resolves `mark`, `ref`, `text` or `x`/`y` to a point in dp; with none (and no text allowed), the screen centre. */
internal suspend fun McpToolEnvironment.point(
    serial: DeviceSerial,
    args: JsonObject,
    allowText: Boolean,
    sessionId: String? = null,
): GestureTarget {
    args.optionalDouble("mark")?.toInt()?.let { number ->
        val box = mark(serial, number, sessionId)
            ?: throw McpArgumentException("mark $number is not on the last annotated screenshot; take screenshot annotate=true again.")
        val h = lastHierarchy(serial, sessionId) ?: hierarchy(serial, sessionId = sessionId)
        return GestureTarget(box.centerX, box.centerY, box.width.toDouble(), box.height.toDouble(), "mark m$number", h)
    }
    args.optionalDouble("ref")?.let { ref ->
        val h = lastHierarchy(serial, sessionId)
            ?: throw McpArgumentException("ref ${ref.toInt()} is stale or unavailable; call get_ui first.")
        val node = h.node(ref.toInt()) ?: throw McpArgumentException("ref ${ref.toInt()} is not on the last get_ui; call get_ui again.")
        return target(node, h, UiTreeText.line(node, h))
    }
    if (allowText) {
        args.optionalString("text")?.let { text ->
            val h = hierarchy(serial, sessionId = sessionId)
            val (node, count) = UiTreeText.target(text, h) ?: throw McpToolFailure("No element shows \"$text\". Call get_ui to see the screen.")
            return target(node, h, UiTreeText.line(node, h) + if (count > 1) " (first of $count matches)" else "")
        }
    }
    val h = lastHierarchy(serial, sessionId) ?: hierarchy(serial, sessionId = sessionId)
    val width = h.dp(h.root.bounds.width)
    val height = h.dp(h.root.bounds.height)
    val x = args.optionalDouble("x")
    val y = args.optionalDouble("y")
    return when {
        x != null && y != null -> GestureTarget(x, y, width, height, "point", h)
        x != null || y != null -> throw McpArgumentException("Give both x and y.")
        allowText -> throw McpArgumentException("Give ref, text, or x and y.")
        else -> GestureTarget(width / 2, height / 2, width, height, "screen", h)
    }
}

private fun target(node: UiNode, h: UiHierarchy, label: String): GestureTarget {
    val b = node.bounds
    return GestureTarget(h.dp(b.centerX), h.dp(b.centerY), h.dp(b.width), h.dp(b.height), label, h)
}

private val RETURN_UI = bool("return_ui", "After acting, wait for the screen to settle and return its diff and interactive elements (saves a get_ui call).")
private val EXPECT_TEXT = str("expect_text", "Wait until visible text, description or id containing this appears.")
private val EXPECT_GONE = str("expect_gone", "Wait until visible text, description or id containing this disappears.")
private val TIMEOUT_MS = int("timeout_ms", "Max wait in ms for expect_text/expect_gone or settle (200–15000, default 3000).")

/** Fallback settle wait when the warm device helper is unavailable. */
private val SETTLE = 500.milliseconds
private val FAST_POLL_INTERVAL = 60.milliseconds
private const val DEFAULT_EXPECT_TIMEOUT_MS = 3_000
private const val DEFAULT_SETTLE_TIMEOUT_MS = 900

/** Pixel-found shapes kept per annotated screenshot. */
private const val MAX_MARKS = 60

/** Which tool served the capture, so the agent can tell the CLI path from the adb fallback. */
private fun sourceLine(source: String?): String? = source?.let { "Source: $it" }

/** The result with [note] appended to its text (unchanged when [note] is blank). */
private fun McpToolResult.withNote(note: String): McpToolResult = if (note.isBlank()) this else
    copy(content = content.map { if (it is McpContent.Text) McpContent.Text(it.text + "\n" + note) else it })

/**
 * [done], plus postcondition verification (`expect_text`/`expect_gone`), screen diff (`appeared`/`gone`),
 * and optionally the settled interactive tree when `return_ui=true`.
 */
private suspend fun McpToolEnvironment.reply(
    serial: DeviceSerial,
    args: JsonObject,
    done: String,
    before: UiHierarchy? = null,
    sessionId: String? = null,
): McpToolResult {
    val returnUi = args.optionalBoolean("return_ui") == true
    val expectText = args.optionalString("expect_text")?.takeIf { it.isNotBlank() }
    val expectGone = args.optionalString("expect_gone")?.takeIf { it.isNotBlank() }
    if (!returnUi && expectText == null && expectGone == null) return McpToolResult.text(done)

    val timeoutMs = (args.optionalDouble("timeout_ms")?.toInt()
        ?: if (expectText != null || expectGone != null) DEFAULT_EXPECT_TIMEOUT_MS else DEFAULT_SETTLE_TIMEOUT_MS)
        .coerceIn(200, 15_000)

    val started = TimeSource.Monotonic.markNow()
    val settled = try {
        settleHierarchy(serial, before, expectText, expectGone, timeoutMs)
    } catch (failure: McpToolFailure) {
        return if (expectText != null || expectGone != null) {
            McpToolResult.error("$done\n\nUI not captured: ${failure.message}")
        } else {
            McpToolResult.text("$done\n\nUI not captured: ${failure.message}")
        }
    }
    if (returnUi) remember(serial, settled.hierarchy, sessionId)
    val elapsedMs = started.elapsedNow().inWholeMilliseconds
    val diff = UiTreeDiff.diff(before, settled.hierarchy)

    val lines = mutableListOf(done)
    lines += "Settle: ${elapsedMs} ms | ${diff.formatLine()}"
    if (expectText != null || expectGone != null) {
        val status = if (settled.postconditionMatched) "matched" else "timed out after ${timeoutMs} ms"
        val target = listOfNotNull(expectText?.let { "expect_text=\"$it\"" }, expectGone?.let { "expect_gone=\"$it\"" }).joinToString(", ")
        lines += "Postcondition ($target): $status"
    }
    if (returnUi) {
        lines += ""
        lines += UiTreeText.screenSummary(settled.hierarchy)
        lines += UiTreeText.tree(settled.hierarchy, interactiveOnly = true)
    }
    val text = lines.joinToString("\n")
    return if ((expectText != null || expectGone != null) && !settled.postconditionMatched) {
        McpToolResult.error(text)
    } else {
        McpToolResult.text(text)
    }
}

private data class SettledUi(val hierarchy: UiHierarchy, val postconditionMatched: Boolean)

private suspend fun McpToolEnvironment.settleHierarchy(
    serial: DeviceSerial,
    before: UiHierarchy?,
    expectText: String?,
    expectGone: String?,
    timeoutMs: Int,
): SettledUi {
    fun matches(h: UiHierarchy): Boolean {
        val textOk = expectText == null || UiTreeDiff.containsText(h, expectText)
        val goneOk = expectGone == null || !UiTreeDiff.containsText(h, expectGone)
        return textOk && goneOk
    }

    if (uiAgent == null) {
        delay(SETTLE)
        val h = hierarchy(serial)
        return SettledUi(h, matches(h))
    }

    val beforeSig = before?.let(UiTreeDiff::signature)
    var lastSig: String? = null
    var stableCount = 0
    var latest: UiHierarchy? = null
    val mark = TimeSource.Monotonic.markNow()
    val maxPolls = (timeoutMs / FAST_POLL_INTERVAL.inWholeMilliseconds.toInt()).coerceAtLeast(1) + 2

    for (attempt in 0 until maxPolls) {
        delay(FAST_POLL_INTERVAL)
        val current = hierarchy(serial)
        latest = current
        if (expectText != null || expectGone != null) {
            if (matches(current)) return SettledUi(current, postconditionMatched = true)
        } else {
            val sig = UiTreeDiff.signature(current)
            if (sig == lastSig) {
                stableCount++
                // Once changed from before and stable across 2 consecutive polls (~120 ms), stop immediately.
                if ((beforeSig == null || sig != beforeSig) && stableCount >= 1) {
                    return SettledUi(current, postconditionMatched = true)
                }
                if (attempt >= 3 && stableCount >= 2) {
                    return SettledUi(current, postconditionMatched = true)
                }
            } else {
                lastSig = sig
                stableCount = 0
            }
        }
        if (mark.elapsedNow().inWholeMilliseconds >= timeoutMs) break
    }
    val finalTree = latest ?: hierarchy(serial)
    return SettledUi(finalTree, matches(finalTree))
}

/**
 * The screenshot with numbered boxes (task 066): interactive tree elements labelled with their ref,
 * and shapes found in the pixels that no such element covers (at least half) as m1, m2….
 */
@OptIn(ExperimentalEncodingApi::class)
private fun McpToolEnvironment.annotated(serial: DeviceSerial, png: ByteArray, h: UiHierarchy, sessionId: String? = null): McpToolResult {
    val tree = UiTreeText.interactive(h).map { node ->
        val b = node.bounds
        ScreenMark(
            node.id.toString(),
            MarkBox(h.dp(b.left).roundToInt(), h.dp(b.top).roundToInt(), h.dp(b.width).roundToInt(), h.dp(b.height).roundToInt()),
            fromTree = true,
        )
    }
    val found = marker.detect(png)
        .filter { shape -> tree.none { it.box.overlap(shape) * 2 >= shape.area } }
        .take(MAX_MARKS)
    rememberMarks(serial, found.withIndex().associate { (i, box) -> i + 1 to box }, sessionId)
    val marks = tree + found.mapIndexed { i, box -> ScreenMark("m${i + 1}", box, fromTree = false) }
    val image = marker.draw(png, marks) ?: png
    val listing = if (found.isEmpty()) {
        "No shapes outside the UI tree."
    } else {
        "Shapes outside the UI tree (tap mark=N):\n" + found.mapIndexed { i, b -> "m${i + 1} @${b.left},${b.top} ${b.width}x${b.height}" }.joinToString("\n")
    }
    val legend = if (tree.isEmpty()) "" else "Numbered boxes are get_ui refs (tap ref=N):\n" + UiTreeText.tree(h, interactiveOnly = true) + "\n"
    val text = UiTreeText.screenSummary(h) + "\n" + legend + listing
    return McpToolResult(listOf(McpContent.Image(Base64.encode(image)), McpContent.Text(text)))
}
