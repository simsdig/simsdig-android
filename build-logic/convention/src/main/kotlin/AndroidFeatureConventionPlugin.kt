import org.gradle.api.Plugin
import org.gradle.api.Project

/**
 * `coreapp.android.feature` — one-line convention for feature modules:
 * an Android library with Compose enabled. Feature-specific dependencies
 * (koin, navigation, coil, etc.) stay in the module.
 */
class AndroidFeatureConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            with(pluginManager) {
                apply("coreapp.android.library")
                apply("coreapp.android.compose")
            }
        }
    }
}
