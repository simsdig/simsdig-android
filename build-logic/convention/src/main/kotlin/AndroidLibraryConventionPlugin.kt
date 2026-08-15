import com.android.build.gradle.LibraryExtension
import com.android.coreapp.convention.configureKotlinAndroid
import com.android.coreapp.convention.configureKover
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/**
 * `coreapp.android.library` — base convention for every Android library module.
 * Applies AGP library + Kotlin Android, the shared SDK/Java/Kotlin config, and Kover.
 */
class AndroidLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            with(pluginManager) {
                apply("com.android.library")
                apply("org.jetbrains.kotlin.android")
            }
            extensions.configure<LibraryExtension> {
                configureKotlinAndroid(this)
            }
            configureKover()
        }
    }
}
