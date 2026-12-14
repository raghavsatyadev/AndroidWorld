plugins {
    base
    alias(appkit.plugins.kotlin.jvm) apply false
    alias(appkit.plugins.kotlin.serialization) apply false
    alias(appkit.plugins.compose.multiplatform) apply false
    alias(appkit.plugins.compose.compiler) apply false
}

tasks.wrapper {
    gradleVersion = "9.6.1"
    distributionType = Wrapper.DistributionType.BIN
}
