package io.github.raghavsatyadev.androidworld.core.domain.layout

import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class UiTreeDiffTest {

    private fun hierarchy(vararg labels: String): UiHierarchy {
        val children = labels.mapIndexed { idx, label ->
            UiNode(
                id = idx + 1,
                className = "android.widget.TextView",
                text = label,
                bounds = PixelRect(0, idx * 100, 400, (idx + 1) * 100),
            )
        }
        val root = UiNode(
            id = 0,
            className = "android.widget.FrameLayout",
            bounds = PixelRect(0, 0, 1080, 2400),
            children = children,
        )
        return UiHierarchy(root, densityDpi = 440)
    }

    @Test
    fun `computes appeared and gone visible labels and detects unchanged screens`() {
        val before = hierarchy("Sign in", "Email", "Password")
        val after = hierarchy("Welcome", "Dashboard", "Email")

        val diff = UiTreeDiff.diff(before, after)
        diff.changed shouldBe true
        diff.appeared shouldContainExactly listOf("\"Welcome\"", "\"Dashboard\"")
        diff.gone shouldContainExactly listOf("\"Sign in\"", "\"Password\"")

        val same = UiTreeDiff.diff(before, before)
        same.changed shouldBe false
        same.appeared shouldBe emptyList()
        same.gone shouldBe emptyList()
    }

    @Test
    fun `containsText matches text, content description, and resource id case-insensitively`() {
        val h = UiHierarchy(
            UiNode(
                id = 0,
                bounds = PixelRect(0, 0, 1080, 2400),
                children = listOf(
                    UiNode(
                        id = 1,
                        text = "Welcome back",
                        contentDescription = "Profile badge",
                        resourceId = "com.acme:id/welcome_header",
                        bounds = PixelRect(10, 10, 200, 80),
                    ),
                ),
            ),
            440,
        )
        UiTreeDiff.containsText(h, "welcome") shouldBe true
        UiTreeDiff.containsText(h, "PROFILE") shouldBe true
        UiTreeDiff.containsText(h, "welcome_header") shouldBe true
        UiTreeDiff.containsText(h, "missing") shouldBe false
    }
}
