package com.android.coreapp.convention

import kotlinx.kover.gradle.plugin.dsl.KoverProjectExtension
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/**
 * Name of the report variant every module reports under, and the suffix of the merged task the
 * root project exposes: `./gradlew :koverXmlReportCoverage` (AND-116).
 *
 * It has to be a variant the modules *create*, not one AGP already gave them. Kover matches a
 * merged report to its modules by variant name **and origin**, so a root project asking for a
 * custom `debug` finds a library offering an Android `debug` and resolution fails outright.
 */
internal const val COVERAGE_REPORT_VARIANT = "coverage"

/**
 * The debug Android build variant, under both names it goes by in this build.
 *
 * Most modules have no flavors and call it `debug`. `:app`, `:core:network` and `:feature:auth`
 * carry the `environment` dimension, so theirs is `developmentDebug`. Both are offered as optional,
 * which keeps this independent of when a module's own `android { }` block is evaluated — a module
 * simply contributes whichever of the two it actually has.
 */
private val DEBUG_BUILD_VARIANTS = arrayOf("debug", "developmentDebug")

/**
 * Applies Kover to a module and points [COVERAGE_REPORT_VARIANT] at its debug build variant, the
 * only one coverage is measured and reported for.
 */
internal fun Project.configureKover() {
    pluginManager.apply("org.jetbrains.kotlinx.kover")

    extensions.configure<KoverProjectExtension> {
        currentProject {
            createVariant(COVERAGE_REPORT_VARIANT) {
                add(*DEBUG_BUILD_VARIANTS, optional = true)
            }

            instrumentation {
                // Kover skips `android.*` and `com.android.*` when instrumenting, so that a JVM
                // unit test never loads an instrumented Android SDK stub. Every module here is
                // namespaced `com.android.*`, so that second pattern would silently leave the
                // whole app at 0%. gradle.properties switches the pair off with
                // `kover.android.excludes.disable`, and the half that was actually protecting
                // something — the SDK stubs — is put back by hand right here.
                excludedClasses.addAll("android.*", "com.android.internal.*")
            }
        }
    }
}
