package com.android.coreapp.convention

import kotlinx.kover.gradle.plugin.dsl.KoverProjectExtension
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/**
 * Must be a variant the modules create, not one AGP gave them: Kover matches a merged report by
 * variant name and origin, so a root `debug` meets an Android `debug` and resolution fails (AND-116).
 */
internal const val COVERAGE_REPORT_VARIANT = "coverage"

// Flavored modules call it `developmentDebug`. Both are optional, so the order in which a module's
// own `android { }` block is evaluated does not matter.
private val DEBUG_BUILD_VARIANTS = arrayOf("debug", "developmentDebug")

internal fun Project.configureKover() {
    pluginManager.apply("org.jetbrains.kotlinx.kover")

    extensions.configure<KoverProjectExtension> {
        currentProject {
            createVariant(COVERAGE_REPORT_VARIANT) {
                add(*DEBUG_BUILD_VARIANTS, optional = true)
            }

            instrumentation {
                // Kover's default excludes cover `com.android.*`, which is every module here, so
                // gradle.properties turns them off (`kover.android.excludes.disable`) and the SDK
                // stubs are excluded again by hand.
                excludedClasses.addAll("android.*", "com.android.internal.*")
            }
        }
    }
}
