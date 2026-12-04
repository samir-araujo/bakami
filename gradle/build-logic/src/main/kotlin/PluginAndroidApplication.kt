import bakami.gradle.extensions.alias
import bakami.gradle.extensions.bakamix
import bakami.gradle.extensions.libs
import bakami.gradle.extensions.plugins
import org.gradle.api.Plugin
import org.gradle.api.Project

@Suppress("UNUSED")
class PluginAndroidApplication : Plugin<Project> {
    override fun apply(target: Project): Unit = with(target) {
        plugins {
            alias(libs.plugins.android.application)
            alias(bakamix.plugins.android.base)
        }
    }
}
