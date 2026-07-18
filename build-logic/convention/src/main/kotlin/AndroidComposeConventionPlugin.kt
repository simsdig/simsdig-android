import com.android.build.api.dsl.ApplicationExtension
import com.android.build.gradle.LibraryExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.getByType

/**
 * `coreapp.android.compose` — enables Jetpack Compose on top of an application or library
 * convention: applies the Compose compiler plugin and flips buildFeatures.compose.
 * Compose dependencies themselves stay in the module (via the `compose` bundle).
 */
class AndroidComposeConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("org.jetbrains.kotlin.plugin.compose")

            pluginManager.withPlugin("com.android.application") {
                extensions.getByType<ApplicationExtension>().buildFeatures.compose = true
            }
            pluginManager.withPlugin("com.android.library") {
                extensions.getByType<LibraryExtension>().buildFeatures.compose = true
            }
        }
    }
}
