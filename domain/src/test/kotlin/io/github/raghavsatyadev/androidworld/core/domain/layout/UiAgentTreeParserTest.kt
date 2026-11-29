package io.github.raghavsatyadev.androidworld.core.domain.layout

import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbOutcome
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbTextResult
import io.github.raghavsatyadev.androidworld.core.domain.adb.DeviceSerial
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class UiAgentTreeParserTest {

    @Test
    fun `parses single-window flat JSON tree with flags and bounds`() {
        val json = """
            {"ok":true,"nodes":[
              {"p":-1,"cls":"android.widget.FrameLayout","pkg":"com.example","b":[0,0,1080,2400],"f":"e"},
              {"p":0,"cls":"android.widget.Button","id":"com.example:id/send","text":"Send 🚀","desc":"Send message","pkg":"com.example","b":[100,200,400,320],"f":"clfe"},
              {"p":0,"cls":"android.widget.CheckBox","text":"Agree","b":[100,400,300,480],"f":"ekKsSp"}
            ]}
        """.trimIndent().replace("\n", "")

        val root = UiAgentTreeParser.parseTree(json)!!
        root.id shouldBe 0
        root.className shouldBe "android.widget.FrameLayout"
        root.packageName shouldBe "com.example"
        root.bounds shouldBe PixelRect(0, 0, 1080, 2400)
        root.children.size shouldBe 2

        val button = root.children[0]
        button.id shouldBe 1
        button.resourceId shouldBe "com.example:id/send"
        button.text shouldBe "Send 🚀"
        button.contentDescription shouldBe "Send message"
        button.bounds shouldBe PixelRect(100, 200, 400, 320)
        button.flags shouldBe UiNodeFlags(clickable = true, longClickable = true, focusable = true, enabled = true)

        val checkbox = root.children[1]
        checkbox.id shouldBe 2
        checkbox.flags shouldBe UiNodeFlags(
            enabled = true,
            checkable = true,
            checked = true,
            selected = true,
            scrollable = true,
            password = true,
        )
    }

    @Test
    fun `wraps multiple top-level windows in a synthetic root spanning their bounds`() {
        val json = """
            {"ok":true,"nodes":[
              {"p":-1,"cls":"android.widget.FrameLayout","b":[0,0,1080,1800],"f":"e"},
              {"p":-1,"cls":"android.widget.LinearLayout","b":[0,1800,1080,2400],"f":"e"}
            ]}
        """.trimIndent().replace("\n", "")

        val root = UiAgentTreeParser.parseTree(json)!!
        root.id shouldBe 0
        root.className shouldBe "hierarchy"
        root.bounds shouldBe PixelRect(0, 0, 1080, 2400)
        root.children.size shouldBe 2
        root.children[0].id shouldBe 1
        root.children[1].id shouldBe 2
    }

    @Test
    fun `returns null for error responses or malformed JSON`() {
        UiAgentTreeParser.parseTree("""{"ok":false,"error":"empty"}""").shouldBeNull()
        UiAgentTreeParser.parseTree("""{"ok":true,"nodes":[]}""").shouldBeNull()
        UiAgentTreeParser.parseTree("not json").shouldBeNull()
        UiAgentTreeParser.isOkResponse("""{"ok":true}""") shouldBe true
        UiAgentTreeParser.isOkResponse("""{"ok":false,"error":"no focus"}""") shouldBe false
    }

    @Test
    fun `builds serve command, forward port parsing, and UTF-8 base64 type command`() {
        val serial = DeviceSerial.of("emulator-5554")
        val serve = UiAgentCommand.serveRequest(serial, "/data/local/tmp/h.jar", "aw-ui-1")
        serve.operation.toString().contains("UiAgentMain") shouldBe true

        val okPort = AdbTextResult(stdout = "54321\n", stderr = "", outcome = AdbOutcome.Completed(0))
        UiAgentCommand.parseForwardPort(okPort) shouldBe 54321

        val badPort = AdbTextResult(stdout = "error\n", stderr = "", outcome = AdbOutcome.Completed(1))
        UiAgentCommand.parseForwardPort(badPort).shouldBeNull()

        val cmd = UiAgentCommand.encodeTypeCommand("żółw 🚀\nline2")
        cmd.startsWith("type ") shouldBe true
    }
}
