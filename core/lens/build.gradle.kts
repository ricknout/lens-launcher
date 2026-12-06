plugins {
    alias(libs.plugins.kotlin.jvm)
    // Lets Android Lint analyze this module as part of the app, rather than as an external dependency.
    alias(libs.plugins.android.lint)
}

lint {
    warningsAsErrors = true
    abortOnError = true
    // Dependabot proposes updates; these online checks would fail the build whenever a new version ships.
    disable += setOf("AndroidGradlePluginVersion", "GradleDependency", "NewerVersionAvailable")
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    testImplementation(libs.junit)
    testImplementation(libs.truth)
}
