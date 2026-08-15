import com.android.build.api.dsl.ApplicationExtension
import com.android.coreapp.convention.configureKotlinAndroid
import com.android.coreapp.convention.configureKover
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/**
 * `coreapp.android.application` — base convention for the app module.
 * Applies AGP application + Kotlin Android, the shared config, targetSdk, and Kover.
 */
class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            with(pluginManager) {
                apply("com.android.application")
                apply("org.jetbrains.kotlin.android")
            }
            extensions.configure<ApplicationExtension> {
                configureKotlinAndroid(this)
                defaultConfig.targetSdk = 36
            }
            configureKover()
        }
    }
}
