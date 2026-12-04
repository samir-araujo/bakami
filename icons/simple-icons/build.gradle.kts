plugins {
    alias(bakamix.plugins.android.library)
    alias(bakamix.plugins.compose)

    alias(bakamix.plugins.spotless)

    alias(libs.plugins.valkyrie)
}

android {
    namespace = "bakami.icons.simpleicons"
}

spotless {
    format("svg") {
        target("src/**/*.svg")
        trimTrailingWhitespace()
        endWithNewline()
    }
}

valkyrie {
    packageName = "bakami.icons.simpleicons"
    generateAtSync = true

    imageVector {
        suppressUnusedReceiverWarning = true
    }

    iconPack {
        name = "SimpleIcons"
        targetSourceSet = "main"
    }
}

dependencies {
    api(libs.androidx.compose.ui)
}
