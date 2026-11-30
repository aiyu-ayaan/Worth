plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.room) apply false
}

// Hard rule 1 (CLAUDE.md): user-visible strings live only in :ui so the app can be translated in one place.
val checkStringsOnlyInUi by tasks.registering {
    val offenders = listOf("app", "core").flatMap { m ->
        fileTree("$m/src") { include("**/res/values*/strings.xml", "**/res/values*/plurals.xml") }.files
    }
    doLast { check(offenders.isEmpty()) { "String resources must live in :ui only, found: $offenders" } }
}
subprojects {
    tasks.matching { it.name == "preBuild" }.configureEach { dependsOn(rootProject.tasks.named("checkStringsOnlyInUi")) }
}
