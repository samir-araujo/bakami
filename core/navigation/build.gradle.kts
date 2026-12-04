plugins {
    alias(bakamix.plugins.android.library)
    alias(bakamix.plugins.compose)
    alias(bakamix.plugins.spotless)

    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "bakami.core.navigation"
}

dependencies {
    implementation(projects.presentationCore)
    implementation(libs.bundles.androidx.navigation3)

    api(libs.composeMaterialMotion)
    api(libs.androidx.compose.ui)
}
