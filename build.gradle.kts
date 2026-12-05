// Top-level build file where you can add configuration options common to all sub-projects/modules.
// Kotlin itself is built into AGP 9; declaring the Compose compiler plugin here also sets the Kotlin version.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.google.services) apply false
}
