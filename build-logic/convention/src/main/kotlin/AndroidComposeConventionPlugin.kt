import com.android.build.api.dsl.ApplicationExtension
import com.android.build.gradle.LibraryExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.kotlin.dsl.getByType

/**
 * `coreapp.android.compose` — enables Jetpack Compose on top of an application or library
 * convention: applies the Compose compiler plugin and flips buildFeatures.compose.
 * Compose dependencies themselves stay in the module (via the `compose` bundle), with one
 * exception: the preview renderer, `androidx.compose.ui:ui-tooling`, goes on
 * `debugImplementation` right here for every Compose module (SG-42). The bundle's
 * `ui-tooling-preview` is only the `@Preview` annotation; without the renderer on the debug
 * classpath Android Studio cannot display a single preview. It is the same line for every
 * module, it must never become `implementation` (it would drag the preview machinery into a
 * release build), and no module can use Compose without this plugin — so this is the one place
 * it cannot be left out. Its version comes from the Compose BOM the module already declares.
 */
class AndroidComposeConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("org.jetbrains.kotlin.plugin.compose")

            pluginManager.withPlugin("com.android.application") {
                extensions.getByType<ApplicationExtension>().buildFeatures.compose = true
                addPreviewRenderer()
            }
            pluginManager.withPlugin("com.android.library") {
                extensions.getByType<LibraryExtension>().buildFeatures.compose = true
                addPreviewRenderer()
            }
        }
    }

    /**
     * `debugImplementation(libs.androidx.ui.tooling)`. The `debug` build type only, so on the
     * flavored modules (`:app`, `:feature:auth`) it reaches `developmentDebug` and
     * `productionDebug` and never a `*Release` variant.
     */
    private fun Project.addPreviewRenderer() {
        val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")
        dependencies.add("debugImplementation", libs.findLibrary("androidx-ui-tooling").get())
    }
}
