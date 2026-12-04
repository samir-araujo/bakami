plugins {
    alias(bakamix.plugins.android.library)
    alias(bakamix.plugins.spotless)

    alias(libs.plugins.metro)
}

android {
    namespace = "bakami.core.metro"
}

dependencies {
    implementation(libs.metro.runtime)
}
