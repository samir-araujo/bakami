plugins {
    alias(bakamix.plugins.android.library)
    alias(bakamix.plugins.spotless)

    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "bakami.core.archive"
}

dependencies {
    implementation(libs.jsoup)
    implementation(libs.archive)
    implementation(libs.unifile)
}
