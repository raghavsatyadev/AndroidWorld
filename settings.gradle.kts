rootProject.name = "android-world"

pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
        google()
    }
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
        google()
        mavenLocal { content { includeGroup("com.github.raghavsatyadev.LocalDiagnostics") } }
        maven("https://jitpack.io") { content { includeGroupByRegex("com\\.github\\.raghavsatyadev.*") } }
    }
}

// Backend modules (the core library):
// :desktop -> :application -> :domain; :adapters-* depend on :domain and are wired in by :desktop.
include(":domain", ":application", ":adapters-jvm", ":adapters-adb", ":adapters-emulator", ":desktop")
