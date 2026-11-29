package io.github.raghavsatyadev.androidworld.core.application.mcp.tools

import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import org.junit.jupiter.api.Test

class DiagnosticsToolsTest {

    @Test
    fun `summarizes scheduled WorkManager jobs with unsatisfied constraints`() {
        val dumpsys = """
            JOB #u0a214/42: 9a3f21 com.acme.app/androidx.work.impl.background.systemjob.SystemJobService
              u0a214 tag=*job*/com.acme.app/androidx.work.impl.background.systemjob.SystemJobService
              Service: com.acme.app/androidx.work.impl.background.systemjob.SystemJobService
              Required constraints: TIMING_DELAY CONNECTIVITY [0x90000000]
              Satisfied constraints: TIMING_DELAY [0x80000000]
              Unsatisfied constraints: CONNECTIVITY [0x10000000]
              Ready: false
        """.trimIndent()

        val summary = summarizeJobScheduler("com.acme.app", dumpsys)
        summary shouldContain "Jobs for com.acme.app (1):"
        summary shouldContain "SystemJobService"
        summary shouldContain "Unsatisfied constraints: CONNECTIVITY"
    }

    @Test
    fun `extracts only the latest fatal crash matching the requested package`() {
        val logcat = """
            --------- beginning of crash
            E/AndroidRuntime( 100): FATAL EXCEPTION: main
            E/AndroidRuntime( 100): Process: com.other.app, PID: 100
            E/AndroidRuntime( 100): java.lang.NullPointerException: old
            E/AndroidRuntime( 200): FATAL EXCEPTION: main
            E/AndroidRuntime( 200): Process: com.acme.app, PID: 200
            E/AndroidRuntime( 200): java.lang.IllegalStateException: boom
            E/AndroidRuntime( 200):     at com.acme.app.MainActivity.onCreate(MainActivity.kt:42)
        """.trimIndent()

        val summary = summarizeLastCrash(logcat, "com.acme.app")
        summary shouldContain "IllegalStateException: boom"
        summary shouldContain "MainActivity.kt:42"
        summary shouldNotContain "com.other.app"
    }
}
