plugins {
    base
    alias(libs.plugins.kotlinJvm) apply false
    alias(libs.plugins.ktlint)
}

ktlint {
    version.set(libs.versions.ktlint)
}
