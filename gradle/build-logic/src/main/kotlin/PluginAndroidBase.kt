import bakami.gradle.configurations.configureKotlin
import bakami.gradle.extensions.android
import bakami.gradle.extensions.bakamix
import bakami.gradle.extensions.configureTest
import bakami.gradle.extensions.coreLibraryDesugaring
import bakami.gradle.extensions.libs
import bakami.gradle.extensions.release
import com.android.build.api.dsl.ApplicationDefaultConfig
import com.android.build.api.dsl.CommonExtension
import com.android.build.api.dsl.CompileOptions
import com.android.build.api.dsl.DefaultConfig
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies

@Suppress("UNUSED")
class PluginAndroidBase : Plugin<Project> {
    override fun apply(target: Project): Unit = with(target) {
        configureKotlin()
        configureTest()

        android {
            defaultConfig {
                minSdk = bakamix.versions.android.sdk.min.get().toInt()
                if (this is ApplicationDefaultConfig) {
                    targetSdk = bakamix.versions.android.sdk.target.get().toInt()
                }

                ndkVersion = bakamix.versions.android.ndk.get()
            }

            compileSdk {
                version = release(bakamix.versions.android.sdk.compile)
            }

            compileOptions {
                isCoreLibraryDesugaringEnabled = true
            }
        }

        dependencies {
            coreLibraryDesugaring(libs.android.desugar)
        }
    }
}

private fun CommonExtension.defaultConfig(block: DefaultConfig.() -> Unit) {
    defaultConfig.apply(block)
}

private fun CommonExtension.compileOptions(block: CompileOptions.() -> Unit) {
    compileOptions.apply(block)
}
