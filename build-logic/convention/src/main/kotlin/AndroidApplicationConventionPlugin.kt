import com.android.build.api.dsl.ApplicationExtension
import com.android.coreapp.convention.TARGET_SDK
import com.android.coreapp.convention.configureKotlinAndroid
import com.android.coreapp.convention.configureKover
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            with(pluginManager) {
                apply("com.android.application")
                apply("org.jetbrains.kotlin.android")
            }
            extensions.configure<ApplicationExtension> {
                configureKotlinAndroid(this)
                defaultConfig.targetSdk = TARGET_SDK
            }
            configureKover()
        }
    }
}
