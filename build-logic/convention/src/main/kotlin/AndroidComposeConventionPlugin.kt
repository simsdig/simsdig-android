import com.android.build.api.dsl.ApplicationExtension
import com.android.build.gradle.LibraryExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.getByType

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
