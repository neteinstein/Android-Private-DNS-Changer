import org.jlleitschuh.gradle.ktlint.KtlintExtension
import org.jlleitschuh.gradle.ktlint.reporter.ReporterType

plugins {
    alias(libs.plugins.android.application) apply false
    // Not applied (AGP 9 has built-in Kotlin); declared to pin the Kotlin Gradle Plugin version.
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.kover) apply false
    alias(libs.plugins.roborazzi) apply false
    alias(libs.plugins.play.publisher) apply false
    alias(libs.plugins.ktlint) apply false
}

// ktlint (official style + Compose rules) on every project, including this build script.
// `./gradlew ktlintCheck` is the CI gate, `./gradlew ktlintFormat` fixes what it can.
val ktlintVersion = libs.versions.ktlint.get()
val composeRules = libs.compose.rules.ktlint
allprojects {
    apply(plugin = "org.jlleitschuh.gradle.ktlint")
    extensions.configure<KtlintExtension> {
        version.set(ktlintVersion)
        reporters {
            reporter(ReporterType.PLAIN)
            reporter(ReporterType.CHECKSTYLE)
        }
        filter {
            exclude { entry -> entry.file.path.contains("${File.separatorChar}generated${File.separatorChar}") }
            exclude { entry -> entry.file.path.contains("${File.separatorChar}build${File.separatorChar}") }
        }
    }
    dependencies {
        "ktlintRuleset"(composeRules)
    }
}
