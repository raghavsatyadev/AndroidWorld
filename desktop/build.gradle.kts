import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(appkit.plugins.kotlin.jvm)
    alias(appkit.plugins.kotlin.serialization)
    alias(appkit.plugins.compose.multiplatform)
    alias(appkit.plugins.compose.compiler)
}

/** ProGuard for `packageRelease*`; the Compose plugin's default (7.x) is older. */
val PROGUARD_VERSION = "7.10.0"

kotlin {
    jvmToolchain(21)
    compilerOptions.optIn.addAll(
        "androidx.compose.material3.ExperimentalMaterial3ExpressiveApi",
        "androidx.compose.material3.ExperimentalMaterial3Api",
    )
}

dependencies {
    implementation(project(":domain"))
    implementation(project(":application"))
    implementation(project(":adapters-jvm"))
    implementation(project(":adapters-adb"))
    implementation(project(":adapters-emulator"))
    implementation(compose.desktop.currentOs)
    implementation(appkit.compose.material3)
    implementation(appkit.compose.constraint.mp)
    implementation(libs.compose.icons.extended)
    implementation(appkit.compose.ui.tooling.preview)
    implementation(appkit.kotlinx.coroutines.core)
    implementation(appkit.kotlinx.coroutines.swing)
    implementation(appkit.kotlinx.serialization.json)
    implementation(libs.jcodec)
    implementation(libs.zxing.core)
    implementation(appkit.jna.platform)
    implementation(appkit.filekit.dialogs)
    implementation(appkit.bundles.appkit.diagnostics)
    implementation(appkit.bundles.appkit.energy)
    implementation(appkit.bundles.appkit.theme)
    implementation(appkit.appkit.ui.components)
    implementation(appkit.appkit.ui.motion)
    implementation(appkit.appkit.onboarding)
    implementation(appkit.bundles.appkit.desktop)
    implementation(appkit.appkit.settings.transfer)
    testImplementation(appkit.junit.jupiter)
    testImplementation(libs.kotest.assertions.core)
    testImplementation(appkit.kotlinx.coroutines.test)
    testRuntimeOnly(appkit.junit.platform.launcher)
}

tasks.test {
    useJUnitPlatform()
}

val isDevVariant = providers.gradleProperty("appVariant").orNull.equals("dev", ignoreCase = true)

val generateBuildInfo by tasks.registering {
    val versionProp = providers.gradleProperty("appVersion")
    val outDir = layout.buildDirectory.dir("generated/source/buildInfo/main/kotlin")
    inputs.property("appVersion", versionProp)
    outputs.dir(outDir)
    doLast {
        val pkgDir = outDir.get().dir("io/github/raghavsatyadev/androidworld/desktop").asFile
        pkgDir.mkdirs()
        val escaped = versionProp.get().replace("\\", "\\\\").replace("\"", "\\\"")
        pkgDir.resolve("BuildInfo.kt").writeText(
            """
            package io.github.raghavsatyadev.androidworld.desktop

            internal object BuildInfo {
                const val APP_VERSION: String = "$escaped"
            }

            /** Installed jpackage version when packaged, falling back to `gradle.properties` `appVersion`. */
            fun resolveAppVersion(): String =
                System.getProperty("jpackage.app-version")?.takeIf { it.isNotBlank() } ?: BuildInfo.APP_VERSION
            """.trimIndent() + "\n"
        )
    }
}

kotlin.sourceSets.named("main") {
    kotlin.srcDir(generateBuildInfo)
}

compose.desktop {
    application {
        mainClass = "io.github.raghavsatyadev.androidworld.desktop.MainKt"
        // `packageReleaseMsi`: ProGuard only shrinks, dropping unused classes (most of the extended
        // icons). No optimization: it emits bytecode that JVM 21+ rejects with a VerifyError. No
        // obfuscation: classes the libraries load by name keep their names.
        buildTypes.release.proguard {
            version.set(PROGUARD_VERSION)
            configurationFiles.from(project.file("proguard-rules.pro"))
            obfuscate.set(false)
            optimize.set(false)
        }
        nativeDistributions {
            targetFormats(TargetFormat.Msi, TargetFormat.Exe, TargetFormat.Dmg, TargetFormat.Deb)
            packageName = if (isDevVariant) "AndroidWorld [D]" else "AndroidWorld"
            packageVersion = providers.gradleProperty("appVersion").get()
            vendor = "Raghav Satyadev"
            description = "Android device and emulator toolkit"
            // From ./gradlew :desktop:suggestRuntimeModules, plus jdk.crypto.ec for HTTPS
            // and jdk.accessibility so Compose content is exposed to Windows UIA.
            modules(
                "java.instrument", "java.net.http", "java.sql", "jdk.accessibility",
                "jdk.httpserver", "jdk.management", "jdk.unsupported", "jdk.crypto.ec",
            )
            macOS {
                bundleID =
                    if (isDevVariant) "io.github.raghavsatyadev.androidworld.debug"
                    else "io.github.raghavsatyadev.androidworld"
            }
            linux {
                iconFile.set(project.file("icons/app.png"))
                packageName = if (isDevVariant) "androidworld-debug" else "androidworld"
            }
            windows {
                menu = true
                menuGroup = if (isDevVariant) "AndroidWorld [D]" else "AndroidWorld"
                shortcut = true
                dirChooser = true
                perUserInstall = true
                iconFile.set(project.file("icons/app.ico"))
                // Must never change: lets newer MSIs upgrade older installs in place.
                upgradeUuid =
                    if (isDevVariant) "e1a4c9f2-8b3d-4e7a-9c1f-2d6b5e8a3c01"
                    else "442bd94c-5591-49e8-9783-c5ae2387fe20"
            }
        }
    }
}

/**
 * ProGuard cannot read the Kotlin 2.5 stdlib's metadata yet (proguard-core fails on a new
 * contract effect). It only reads metadata when `kotlin.Metadata` is kept, and Compose's default
 * rules keep all of `kotlin.**`, so the release build uses a copy of those rules without it. The
 * app does no full Kotlin reflection, so the stripped metadata is not missed.
 */
val composeRulesWithoutMetadata by tasks.registering {
    val unpacked = tasks.named("unpackDefaultComposeDesktopJvmApplicationResources").map {
        it.outputs.files.asFileTree.matching { include("**/default-compose-desktop-rules.pro") }
    }
    val out = layout.buildDirectory.file("compose/proguard/compose-rules.pro")
    inputs.files(unpacked)
    outputs.file(out)
    doLast {
        val original = unpacked.get().singleFile
        val text = original.readText()
        val keepKotlin = "-keep class kotlin.** { *; }"
        check(keepKotlin in text) { "Compose's ProGuard rules changed: recheck $original" }
        out.get().asFile.writeText(text.replace(keepKotlin, "-keep class !kotlin.Metadata,kotlin.** { *; }"))
    }
}

apply(from = "msix.gradle.kts")

// After the Compose plugin, which sets its own rules file in afterEvaluate.
afterEvaluate {
    tasks.withType<org.jetbrains.compose.desktop.application.tasks.AbstractProguardTask>().configureEach {
        defaultComposeRulesFile.set(composeRulesWithoutMetadata.map { RegularFile { it.outputs.files.singleFile } })
    }
}

apply(from = "msi-ui.gradle.kts")
