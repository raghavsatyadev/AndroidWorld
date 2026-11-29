package io.github.raghavsatyadev.androidworld.core.adapters.adb.packages

import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbDeviceRequest
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbOperation
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbOutcome
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbRequest
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbStreamEvent
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbTextResult
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbTransport
import io.github.raghavsatyadev.androidworld.core.domain.adb.DeviceSerial
import io.github.raghavsatyadev.androidworld.core.domain.layout.UiAgentCommand
import io.github.raghavsatyadev.androidworld.core.domain.process.ByteSink
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetAddress
import java.net.ServerSocket
import java.nio.charset.StandardCharsets
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test

class UiAgentHelperTest {

    private val serial = DeviceSerial.of("emulator-5554")
    private val bundle = AppInfoHelperBundle("testver") { "/tmp/fake.jar" }

    @Test
    fun `reuses warm session across tree and Unicode typeText calls`() = runBlocking {
        val commandsSeen = CopyOnWriteArrayList<String>()
        val server = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
        val serverThread = thread(isDaemon = true) {
            runCatching {
                server.accept().use { client ->
                    val input = BufferedReader(InputStreamReader(client.getInputStream(), StandardCharsets.UTF_8))
                    val output = BufferedWriter(OutputStreamWriter(client.getOutputStream(), StandardCharsets.UTF_8))
                    while (true) {
                        val line = input.readLine() ?: break
                        commandsSeen += line
                        val response = when {
                            line == "tree" -> """{"ok":true,"nodes":[{"p":-1,"cls":"android.widget.TextView","text":"Hi","b":[0,0,100,50],"f":"e"}]}"""
                            line.startsWith("type ") -> """{"ok":true}"""
                            line == "quit" -> {
                                output.write("""{"ok":true}""" + "\n")
                                output.flush()
                                break
                            }
                            else -> """{"ok":false}"""
                        }
                        output.write(response)
                        output.write('\n'.code)
                        output.flush()
                    }
                }
            }
        }

        val streamStarts = AtomicInteger(0)
        val transport = fakeTransport(
            forwardPort = server.localPort,
            onServe = { streamStarts.incrementAndGet() },
        )
        val helper = UiAgentHelper(transport, DeviceHelperDeployment(transport, bundle))
        try {
            val tree1 = helper.readTree(serial)!!
            tree1.text shouldBe "Hi"
            helper.typeText(serial, "żółw 🚀") shouldBe true
            val tree2 = helper.readTree(serial)!!
            tree2.text shouldBe "Hi"

            // Daemon was started only once and reused for all 3 calls.
            streamStarts.get() shouldBe 1
            commandsSeen.size shouldBe 3
            commandsSeen[0] shouldBe "tree"
            commandsSeen[1] shouldBe UiAgentCommand.encodeTypeCommand("żółw 🚀")
            commandsSeen[2] shouldBe "tree"
        } finally {
            helper.disconnect(serial)
            helper.close()
            server.close()
            serverThread.join(2_000)
        }
    }

    @Test
    fun `returns null and false when helper daemon never becomes ready`() = runBlocking {
        val transport = fakeTransport(forwardPort = 0, emitReady = false)
        val helper = UiAgentHelper(
            transport = transport,
            deployment = DeviceHelperDeployment(transport, bundle),
            startTimeoutMs = 200,
        )
        try {
            helper.readTree(serial).shouldBeNull()
            helper.typeText(serial, "hello") shouldBe false
        } finally {
            helper.close()
        }
    }

    private fun fakeTransport(
        forwardPort: Int,
        emitReady: Boolean = true,
        onServe: () -> Unit = {},
    ): AdbTransport = object : AdbTransport {
        override suspend fun executeText(request: AdbRequest): AdbTextResult {
            val op = (request as? AdbDeviceRequest)?.operation
            return when {
                op is AdbOperation.Host && op.arguments.firstOrNull() == "forward" && op.arguments.getOrNull(1) == "tcp:0" ->
                    AdbTextResult(stdout = "$forwardPort\n", stderr = "", outcome = AdbOutcome.Completed(0))
                op is AdbOperation.Shell && op.command.render().startsWith("[ -f ") ->
                    AdbTextResult(stdout = "present\n", stderr = "", outcome = AdbOutcome.Completed(0))
                else ->
                    AdbTextResult(stdout = "", stderr = "", outcome = AdbOutcome.Completed(0))
            }
        }

        override fun executeStream(request: AdbRequest): Flow<AdbStreamEvent> = flow {
            onServe()
            if (emitReady) {
                emit(AdbStreamEvent.Line(UiAgentCommand.READY_HEADER))
                awaitCancellation()
            }
        }

        override suspend fun executeBinary(request: AdbRequest, sink: ByteSink): AdbOutcome = AdbOutcome.Completed(0)
    }
}
