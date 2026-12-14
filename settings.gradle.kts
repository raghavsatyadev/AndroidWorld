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
        mavenLocal { content { includeGroup("com.github.raghavsatyadev.AppKit") } }
        maven("https://jitpack.io") { content { includeGroupByRegex("com\\.github\\.raghavsatyadev.*") } }
    }
    versionCatalogs {
        create("appkit") { from("com.github.raghavsatyadev.AppKit:catalog:0.1.0") }
    }
}

// Backend modules (the core library):
// :desktop -> :application -> :domain; :adapters-* depend on :domain and are wired in by :desktop.
include(":domain", ":application", ":adapters-jvm", ":adapters-adb", ":adapters-emulator", ":desktop")
